/*
 * MIT License
 *
 * Copyright (c) 2026 stringdotjar
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.flixelgdx.input.gamepad;

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelIntArray;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;

/**
 * The standard {@link FlixelGamepadInputManager}, installed as {@code Flixel.gamepads} when the game starts.
 *
 * <p>It polls the active {@link FlixelGamepadProvider} every frame, resolves a {@link FlixelGamepadMapping} for each
 * gamepad when it connects (user resolvers first, then the built-in one), and keeps per-slot button, axis and trigger
 * state for the {@code just...} helpers.
 */
public class FlixelDefaultGamepadInputManager implements FlixelGamepadInputManager {

  private static final int MAX_BUTTONS = 256;
  private static final int MAX_AXES = 64;

  // Reserved button slots for synthesized trigger state. Used when the backend reports L2/R2 as
  // analog axes (e.g. Jamepad/SDL), leaving FlixelGamepadButton.L2/R2 unmapped as buttons.
  private static final int SYNTHETIC_TRIGGER_L = 249;
  private static final int SYNTHETIC_TRIGGER_R = 250;
  private static final float TRIGGER_BUTTON_THRESHOLD = 0.5f;

  private int numActiveGamepads;

  @Nullable
  private Float globalDeadZone;

  @NotNull
  private final FlixelSignal<GamepadConnectedEvent> deviceConnected = new FlixelSignal<>();

  @NotNull
  private final FlixelSignal<GamepadDisconnectedEvent> deviceDisconnected = new FlixelSignal<>();

  private final GamepadConnectedEvent connectPayload = new GamepadConnectedEvent();
  private final GamepadDisconnectedEvent disconnectPayload = new GamepadDisconnectedEvent();

  private final FlixelGamepad[] slotGamepads = new FlixelGamepad[MAX_GAMEPADS];
  private final FlixelGamepadMapping[] slotMappings = new FlixelGamepadMapping[MAX_GAMEPADS];
  private final FlixelGamepadModel[] slotModel = new FlixelGamepadModel[MAX_GAMEPADS];

  private final boolean[][] currentButtons = new boolean[MAX_GAMEPADS][MAX_BUTTONS];
  private final boolean[][] previousButtons = new boolean[MAX_GAMEPADS][MAX_BUTTONS];

  private final float[][] axisValues = new float[MAX_GAMEPADS][MAX_AXES];
  private final float[] triggerL = new float[MAX_GAMEPADS];
  private final float[] triggerR = new float[MAX_GAMEPADS];
  private final FlixelIntArray[] pressedOrder = new FlixelIntArray[MAX_GAMEPADS];

  @Nullable
  private final FlixelGamepadDevice[] ensuredDevices = new FlixelGamepadDevice[MAX_GAMEPADS];

  @NotNull
  private FlixelGamepadProvider gamepadProvider = FlixelNoopGamepadProvider.INSTANCE;

  private final FlixelArray<FlixelGamepadMappingResolver> mappingResolvers = new FlixelArray<>();

  private boolean enabled = true;

  /** Creates a new gamepad input manager with empty state for all supported gamepad slots. */
  public FlixelDefaultGamepadInputManager() {
    for (int i = 0; i < MAX_GAMEPADS; i++) {
      pressedOrder[i] = new FlixelIntArray();
    }
  }

  @Override
  public void setGamepadProvider(@NotNull FlixelGamepadProvider provider) {
    gamepadProvider = Objects.requireNonNull(provider, "provider cannot be null.");
  }

  @Override
  public void addMappingResolver(@NotNull FlixelGamepadMappingResolver resolver) {
    Objects.requireNonNull(resolver, "resolver cannot be null.");
    mappingResolvers.insert(0, resolver);
  }

  @Override
  public void removeMappingResolver(@NotNull FlixelGamepadMappingResolver resolver) {
    mappingResolvers.removeValue(resolver, true);
  }

  @Override
  public void reset() {
    numActiveGamepads = 0;
    Arrays.fill(slotGamepads, null);
    Arrays.fill(slotMappings, null);
    Arrays.fill(slotModel, FlixelGamepadModel.UNKNOWN);
    Arrays.fill(ensuredDevices, null);
    Arrays.fill(triggerL, 0f);
    Arrays.fill(triggerR, 0f);
    for (int i = 0; i < MAX_GAMEPADS; i++) {
      Arrays.fill(currentButtons[i], false);
      Arrays.fill(previousButtons[i], false);
      Arrays.fill(axisValues[i], 0f);
      pressedOrder[i].clear();
    }
  }

  /** Forgets every connected gamepad when the game closes, so a later session starts clean. */
  @Override
  public void destroy() {
    reset();
  }

  @Override
  public void update() {
    if (!enabled) {
      return;
    }
    syncGamepads();
    pollHardware();
    for (int i = 0; i < MAX_GAMEPADS; i++) {
      FlixelGamepadDevice device = ensuredDevices[i];
      if (device != null) {
        device.dispatchChanges();
      }
    }
  }

  @Override
  public void endFrame() {
    for (int s = 0; s < numActiveGamepads; s++) {
      System.arraycopy(currentButtons[s], 0, previousButtons[s], 0, MAX_BUTTONS);
    }
  }

  @Override
  @Nullable
  public FlixelGamepadDevice getById(int id) {
    if (id < 0 || id >= MAX_GAMEPADS) {
      return null;
    }
    return ensuredDevices[id];
  }

  @Override
  @NotNull
  public FlixelGamepadDevice ensureDevice(int id) {
    if (id < 0 || id >= MAX_GAMEPADS) {
      throw new IllegalArgumentException("gamepad id out of range: " + id);
    }
    FlixelGamepadDevice d = ensuredDevices[id];
    if (d == null) {
      d = new FlixelGamepadDevice(this, id);
      ensuredDevices[id] = d;
    }
    return d;
  }

  @Override
  public int getFirstActiveGamepadId() {
    for (int s = 0; s < numActiveGamepads; s++) {
      if (slotHasAnalogOrButtonActivity(s)) {
        return s;
      }
    }
    return -1;
  }

  @Override
  @Nullable
  public FlixelGamepadDevice getFirstActiveGamepad() {
    int id = getFirstActiveGamepadId();
    if (id < 0) {
      return null;
    }
    return getById(id);
  }

  @Override
  public int getActiveGamepadIds(int @Nullable [] reuseOut) {
    if (reuseOut == null) {
      return 0;
    }
    int n = Math.min(numActiveGamepads, reuseOut.length);
    for (int i = 0; i < n; i++) {
      reuseOut[i] = i;
    }
    return n;
  }

  @Override
  public int getActiveGamepads(@Nullable FlixelGamepadDevice[] reuseOut) {
    if (reuseOut == null) {
      return 0;
    }
    int w = 0;
    for (int i = 0; i < MAX_GAMEPADS && w < reuseOut.length; i++) {
      FlixelGamepadDevice d = ensuredDevices[i];
      if (d != null && isConnected(i)) {
        reuseOut[w++] = d;
      }
    }
    return w;
  }

  @Override
  public boolean anyPressed(@NotNull FlixelGamepadButton button) {
    if (!enabled) {
      return false;
    }
    for (int s = 0; s < numActiveGamepads; s++) {
      if (pressed(s, button)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean anyJustPressed(@NotNull FlixelGamepadButton button) {
    if (!enabled) {
      return false;
    }
    for (int s = 0; s < numActiveGamepads; s++) {
      if (justPressed(s, button)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean anyJustReleased(@NotNull FlixelGamepadButton button) {
    if (!enabled) {
      return false;
    }
    for (int s = 0; s < numActiveGamepads; s++) {
      if (justReleased(s, button)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean anyInput() {
    if (!enabled) {
      return false;
    }
    for (int s = 0; s < numActiveGamepads; s++) {
      if (slotHasAnalogOrButtonActivity(s)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean anyMovedXAxis() {
    if (!enabled) {
      return false;
    }
    float dz = deadZoneValue();
    for (int s = 0; s < numActiveGamepads; s++) {
      if (Math.abs(getAxisRaw(s, FlixelGamepadAxis.LEFT_X)) > dz) {
        return true;
      }
      if (Math.abs(getAxisRaw(s, FlixelGamepadAxis.RIGHT_X)) > dz) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean anyMovedYAxis() {
    if (!enabled) {
      return false;
    }
    float dz = deadZoneValue();
    for (int s = 0; s < numActiveGamepads; s++) {
      if (Math.abs(getAxisRaw(s, FlixelGamepadAxis.LEFT_Y)) > dz) {
        return true;
      }
      if (Math.abs(getAxisRaw(s, FlixelGamepadAxis.RIGHT_Y)) > dz) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean pressed(int gamepadId, @NotNull FlixelGamepadButton button) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return false;
    }

    FlixelGamepad g = slotGamepads[gamepadId];
    if (g == null) {
      return false;
    }
    if (button == FlixelGamepadButton.ANY) {
      return slotAnyPhysicalButton(gamepadId, g) || slotHasAxisBeyondDeadzone(gamepadId)
          || slotHasTriggerActivity(gamepadId);
    }

    int nativeCode = resolvedNativeButton(gamepadId, button);
    if (nativeCode < 0 || nativeCode >= MAX_BUTTONS) {
      return false;
    }
    return currentButtons[gamepadId][nativeCode];
  }

  @Override
  public boolean justPressed(int gamepadId, @NotNull FlixelGamepadButton button) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return false;
    }

    FlixelGamepad g = slotGamepads[gamepadId];
    if (g == null) {
      return false;
    }

    if (button == FlixelGamepadButton.ANY) {
      int min = g.getMinButtonIndex();
      int max = g.getMaxButtonIndex();
      for (int b = min; b <= max; b++) {
        if (b >= 0 && b < MAX_BUTTONS && currentButtons[gamepadId][b] && !previousButtons[gamepadId][b]) {
          return true;
        }
      }
      return false;
    }

    int nativeCode = resolvedNativeButton(gamepadId, button);
    if (nativeCode < 0 || nativeCode >= MAX_BUTTONS) {
      return false;
    }
    return currentButtons[gamepadId][nativeCode] && !previousButtons[gamepadId][nativeCode];
  }

  @Override
  public boolean justReleased(int gamepadId, @NotNull FlixelGamepadButton button) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return false;
    }

    FlixelGamepad g = slotGamepads[gamepadId];
    if (g == null) {
      return false;
    }

    if (button == FlixelGamepadButton.ANY) {
      int min = g.getMinButtonIndex();
      int max = g.getMaxButtonIndex();
      for (int b = min; b <= max; b++) {
        if (b >= 0 && b < MAX_BUTTONS && !currentButtons[gamepadId][b] && previousButtons[gamepadId][b]) {
          return true;
        }
      }
      return false;
    }

    int nativeCode = resolvedNativeButton(gamepadId, button);
    if (nativeCode < 0 || nativeCode >= MAX_BUTTONS) {
      return false;
    }
    return !currentButtons[gamepadId][nativeCode] && previousButtons[gamepadId][nativeCode];
  }

  @Override
  @NotNull
  public FlixelGamepadButton firstPressed(int gamepadId) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return FlixelGamepadButton.NONE;
    }
    FlixelGamepadMapping m = slotMappings[gamepadId];
    if (m == null) {
      return FlixelGamepadButton.NONE;
    }
    FlixelIntArray order = pressedOrder[gamepadId];
    if (order.getSize() == 0) {
      return FlixelGamepadButton.NONE;
    }
    return nativeButtonToButton(m, order.first());
  }

  @Override
  @NotNull
  public FlixelGamepadButton firstJustPressed(int gamepadId) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return FlixelGamepadButton.NONE;
    }
    FlixelGamepad g = slotGamepads[gamepadId];
    FlixelGamepadMapping m = slotMappings[gamepadId];
    if (g == null || m == null) {
      return FlixelGamepadButton.NONE;
    }
    int min = g.getMinButtonIndex();
    int max = g.getMaxButtonIndex();
    for (int b = min; b <= max; b++) {
      if (b >= 0 && b < MAX_BUTTONS && currentButtons[gamepadId][b] && !previousButtons[gamepadId][b]) {
        FlixelGamepadButton button = nativeButtonToButton(m, b);
        if (button != FlixelGamepadButton.NONE) {
          return button;
        }
      }
    }
    if (m.getButtonIndex(FlixelGamepadButton.L2) == FlixelGamepadMapping.UNDEFINED
        && currentButtons[gamepadId][SYNTHETIC_TRIGGER_L]
        && !previousButtons[gamepadId][SYNTHETIC_TRIGGER_L]) {
      return FlixelGamepadButton.L2;
    }
    if (m.getButtonIndex(FlixelGamepadButton.R2) == FlixelGamepadMapping.UNDEFINED
        && currentButtons[gamepadId][SYNTHETIC_TRIGGER_R]
        && !previousButtons[gamepadId][SYNTHETIC_TRIGGER_R]) {
      return FlixelGamepadButton.R2;
    }
    return FlixelGamepadButton.NONE;
  }

  @Override
  @NotNull
  public FlixelGamepadButton firstJustReleased(int gamepadId) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return FlixelGamepadButton.NONE;
    }
    FlixelGamepad g = slotGamepads[gamepadId];
    FlixelGamepadMapping m = slotMappings[gamepadId];
    if (g == null || m == null) {
      return FlixelGamepadButton.NONE;
    }
    int min = g.getMinButtonIndex();
    int max = g.getMaxButtonIndex();
    for (int b = min; b <= max; b++) {
      if (b >= 0 && b < MAX_BUTTONS && !currentButtons[gamepadId][b] && previousButtons[gamepadId][b]) {
        FlixelGamepadButton button = nativeButtonToButton(m, b);
        if (button != FlixelGamepadButton.NONE) {
          return button;
        }
      }
    }
    if (m.getButtonIndex(FlixelGamepadButton.L2) == FlixelGamepadMapping.UNDEFINED
        && !currentButtons[gamepadId][SYNTHETIC_TRIGGER_L]
        && previousButtons[gamepadId][SYNTHETIC_TRIGGER_L]) {
      return FlixelGamepadButton.L2;
    }
    if (m.getButtonIndex(FlixelGamepadButton.R2) == FlixelGamepadMapping.UNDEFINED
        && !currentButtons[gamepadId][SYNTHETIC_TRIGGER_R]
        && previousButtons[gamepadId][SYNTHETIC_TRIGGER_R]) {
      return FlixelGamepadButton.R2;
    }
    return FlixelGamepadButton.NONE;
  }

  @Override
  public float getAxis(int gamepadId, @NotNull FlixelGamepadAxis axis) {
    float v = getAxisRaw(gamepadId, axis);
    float dz = deadZoneValue();
    if (Math.abs(v) <= dz) {
      return 0f;
    }
    return v;
  }

  @Override
  @NotNull
  public FlixelGamepadModel getModel(int gamepadId) {
    if (gamepadId < 0 || gamepadId >= MAX_GAMEPADS) {
      return FlixelGamepadModel.UNKNOWN;
    }
    FlixelGamepadModel m = slotModel[gamepadId];
    return m != null ? m : FlixelGamepadModel.UNKNOWN;
  }

  @Override
  public boolean canVibrate(int slot) {
    if (!enabled || slot < 0 || slot >= numActiveGamepads) {
      return false;
    }
    FlixelGamepad g = slotGamepads[slot];
    return g != null && g.canVibrate();
  }

  @Override
  public void vibrate(int slot, float durationSecs) {
    vibrate(slot, 1f, 1f, durationSecs);
  }

  @Override
  public void vibrate(int slot, float intensity, float durationSecs) {
    vibrate(slot, intensity, intensity, durationSecs);
  }

  @Override
  public void vibrate(int slot, float leftIntensity, float rightIntensity, float durationSecs) {
    if (!enabled || slot < 0 || slot >= numActiveGamepads) {
      return;
    }
    FlixelGamepad g = slotGamepads[slot];
    if (g == null || !g.canVibrate()) {
      return;
    }
    float left = Math.max(0f, Math.min(1f, leftIntensity));
    float right = Math.max(0f, Math.min(1f, rightIntensity));
    g.startVibration((int) (durationSecs * 1000f), left, right);
  }

  @Override
  public float getTriggerL(int gamepadId) {
    return getAxis(gamepadId, FlixelGamepadAxis.L2);
  }

  @Override
  public float getTriggerR(int gamepadId) {
    return getAxis(gamepadId, FlixelGamepadAxis.R2);
  }

  @Override
  public void stopVibration(int slot) {
    if (!enabled || slot < 0 || slot >= numActiveGamepads) {
      return;
    }
    FlixelGamepad g = slotGamepads[slot];
    if (g != null) {
      g.cancelVibration();
    }
  }

  @Override
  public boolean isConnected(int gamepadId) {
    return gamepadId >= 0 && gamepadId < numActiveGamepads && slotGamepads[gamepadId] != null;
  }

  @Override
  @Nullable
  public FlixelGamepad gamepadAt(int slot) {
    if (slot < 0 || slot >= MAX_GAMEPADS) {
      return null;
    }
    return slotGamepads[slot];
  }

  @Override
  @Nullable
  public FlixelGamepadMapping mappingAt(int slot) {
    if (slot < 0 || slot >= MAX_GAMEPADS) {
      return null;
    }
    return slotMappings[slot];
  }

  private float deadZoneValue() {
    return globalDeadZone != null ? globalDeadZone : 0f;
  }

  @NotNull
  private FlixelGamepadButton nativeButtonToButton(@NotNull FlixelGamepadMapping m, int nativeButton) {
    if (nativeButton == SYNTHETIC_TRIGGER_L) {
      return FlixelGamepadButton.L2;
    }
    if (nativeButton == SYNTHETIC_TRIGGER_R) {
      return FlixelGamepadButton.R2;
    }
    FlixelGamepadButton button = m.getButtonForIndex(nativeButton);
    return button != null ? button : FlixelGamepadButton.NONE;
  }

  private int resolvedNativeButton(int gamepadId, @NotNull FlixelGamepadButton button) {
    FlixelGamepadMapping m = slotMappings[gamepadId];
    if (m == null) {
      return FlixelGamepadMapping.UNDEFINED;
    }
    int code = m.getButtonIndex(button);
    if (code != FlixelGamepadMapping.UNDEFINED) {
      return code;
    }
    // The mapping does not name L2/R2 as buttons when the backend reports them as analog axes;
    // fall back to the synthesized trigger button slots the poll loop maintains.
    if (button == FlixelGamepadButton.L2) {
      return SYNTHETIC_TRIGGER_L;
    }
    if (button == FlixelGamepadButton.R2) {
      return SYNTHETIC_TRIGGER_R;
    }
    return FlixelGamepadMapping.UNDEFINED;
  }

  private boolean slotHasTriggerActivity(int slot) {
    FlixelGamepadMapping m = slotMappings[slot];
    if (m == null) {
      return false;
    }
    if (m.getButtonIndex(FlixelGamepadButton.L2) == FlixelGamepadMapping.UNDEFINED
        && currentButtons[slot][SYNTHETIC_TRIGGER_L]) {
      return true;
    }
    return m.getButtonIndex(FlixelGamepadButton.R2) == FlixelGamepadMapping.UNDEFINED
        && currentButtons[slot][SYNTHETIC_TRIGGER_R];
  }

  private void syncGamepads() {
    int n = Math.min(gamepadProvider.getGamepadCount(), MAX_GAMEPADS);
    for (int i = 0; i < MAX_GAMEPADS; i++) {
      FlixelGamepad newG = i < n ? gamepadProvider.getGamepadAt(i) : null;
      if (slotGamepads[i] != newG) {
        if (slotGamepads[i] != null) {
          disconnectPayload.set(i);
          deviceDisconnected.dispatch(disconnectPayload);
          clearSlot(i);
        }
        slotGamepads[i] = newG;
        if (newG != null) {
          slotMappings[i] = resolveMapping(newG);
          FlixelGamepadModel model = FlixelGamepadDetector.detect(newG);
          slotModel[i] = model;
          connectPayload.set(i, model);
          deviceConnected.dispatch(connectPayload);
        } else {
          slotMappings[i] = null;
          slotModel[i] = FlixelGamepadModel.UNKNOWN;
        }
      }
    }
    numActiveGamepads = n;
  }

  private FlixelGamepadMapping resolveMapping(@NotNull FlixelGamepad gamepad) {
    Object[] resolvers = mappingResolvers.getItems();
    int count = mappingResolvers.getSize();
    for (int i = 0; i < count; i++) {
      FlixelGamepadMappingResolver resolver = (FlixelGamepadMappingResolver) resolvers[i];
      FlixelGamepadMapping result = resolver.resolve(gamepad);
      if (result != null) {
        return result;
      }
    }
    return new FlixelGamepadMapping();
  }

  private void clearSlot(int slot) {
    Arrays.fill(currentButtons[slot], false);
    Arrays.fill(previousButtons[slot], false);
    Arrays.fill(axisValues[slot], 0f);
    triggerL[slot] = 0f;
    triggerR[slot] = 0f;
    pressedOrder[slot].clear();
  }

  private void pollHardware() {
    for (int s = 0; s < numActiveGamepads; s++) {
      FlixelGamepad g = slotGamepads[s];
      if (g == null) {
        continue;
      }
      FlixelGamepadMapping m = slotMappings[s];
      if (m == null) {
        continue;
      }

      int minB = g.getMinButtonIndex();
      int maxB = g.getMaxButtonIndex();
      for (int b = minB; b <= maxB; b++) {
        if (b >= 0 && b < MAX_BUTTONS) {
          boolean newState = g.getButton(b);
          if (newState && !previousButtons[s][b]) {
            if (pressedOrder[s].indexOf(b) < 0) {
              pressedOrder[s].add(b);
            }
          } else if (!newState && previousButtons[s][b]) {
            pressedOrder[s].removeValue(b);
          }
          currentButtons[s][b] = newState;
        }
      }

      int ac = Math.min(g.getAxisCount(), MAX_AXES);
      for (int a = 0; a < ac; a++) {
        axisValues[s][a] = g.getAxis(a);
      }

      // Populate trigger pressure from the mapping.
      int l2Button = m.getButtonIndex(FlixelGamepadButton.L2);
      int r2Button = m.getButtonIndex(FlixelGamepadButton.R2);
      int l2Axis = m.getAxisIndex(FlixelGamepadAxis.L2);
      int r2Axis = m.getAxisIndex(FlixelGamepadAxis.R2);

      if (l2Axis != FlixelGamepadMapping.UNDEFINED && l2Axis < ac) {
        triggerL[s] = axisValues[s][l2Axis];
      } else if (l2Button != FlixelGamepadMapping.UNDEFINED && l2Button >= 0 && l2Button < MAX_BUTTONS) {
        triggerL[s] = currentButtons[s][l2Button] ? 1f : 0f;
      } else {
        triggerL[s] = 0f;
      }

      if (r2Axis != FlixelGamepadMapping.UNDEFINED && r2Axis < ac) {
        triggerR[s] = axisValues[s][r2Axis];
      } else if (r2Button != FlixelGamepadMapping.UNDEFINED && r2Button >= 0 && r2Button < MAX_BUTTONS) {
        triggerR[s] = currentButtons[s][r2Button] ? 1f : 0f;
      } else {
        triggerR[s] = 0f;
      }

      // Synthesize button state for triggers that are analog axes (e.g. Jamepad/SDL).
      if (l2Button == FlixelGamepadMapping.UNDEFINED) {
        boolean newTriggerL = triggerL[s] > TRIGGER_BUTTON_THRESHOLD;
        if (newTriggerL && !previousButtons[s][SYNTHETIC_TRIGGER_L]) {
          if (pressedOrder[s].indexOf(SYNTHETIC_TRIGGER_L) < 0) {
            pressedOrder[s].add(SYNTHETIC_TRIGGER_L);
          }
        } else if (!newTriggerL && previousButtons[s][SYNTHETIC_TRIGGER_L]) {
          pressedOrder[s].removeValue(SYNTHETIC_TRIGGER_L);
        }
        currentButtons[s][SYNTHETIC_TRIGGER_L] = newTriggerL;
      }

      if (r2Button == FlixelGamepadMapping.UNDEFINED) {
        boolean newTriggerR = triggerR[s] > TRIGGER_BUTTON_THRESHOLD;
        if (newTriggerR && !previousButtons[s][SYNTHETIC_TRIGGER_R]) {
          if (pressedOrder[s].indexOf(SYNTHETIC_TRIGGER_R) < 0) {
            pressedOrder[s].add(SYNTHETIC_TRIGGER_R);
          }
        } else if (!newTriggerR && previousButtons[s][SYNTHETIC_TRIGGER_R]) {
          pressedOrder[s].removeValue(SYNTHETIC_TRIGGER_R);
        }
        currentButtons[s][SYNTHETIC_TRIGGER_R] = newTriggerR;
      }
    }
  }

  private boolean slotAnyPhysicalButton(int slot, @NotNull FlixelGamepad g) {
    int min = g.getMinButtonIndex();
    int max = g.getMaxButtonIndex();
    for (int b = min; b <= max; b++) {
      if (b >= 0 && b < MAX_BUTTONS && currentButtons[slot][b]) {
        return true;
      }
    }
    return false;
  }

  private boolean slotHasAxisBeyondDeadzone(int slot) {
    FlixelGamepadMapping m = slotMappings[slot];
    if (m == null) {
      return false;
    }
    float dz = deadZoneValue();
    if (isAxisActive(slot, m.getAxisIndex(FlixelGamepadAxis.LEFT_X), dz)) {
      return true;
    }
    if (isAxisActive(slot, m.getAxisIndex(FlixelGamepadAxis.LEFT_Y), dz)) {
      return true;
    }
    if (isAxisActive(slot, m.getAxisIndex(FlixelGamepadAxis.RIGHT_X), dz)) {
      return true;
    }
    return isAxisActive(slot, m.getAxisIndex(FlixelGamepadAxis.RIGHT_Y), dz);
  }

  private boolean isAxisActive(int slot, int nativeAxis, float dz) {
    if (nativeAxis <= FlixelGamepadMapping.UNDEFINED || nativeAxis >= MAX_AXES) {
      return false;
    }
    return Math.abs(axisValues[slot][nativeAxis]) > dz;
  }

  private boolean slotHasAnalogOrButtonActivity(int slot) {
    FlixelGamepad g = slotGamepads[slot];
    if (g == null) {
      return false;
    }
    return slotAnyPhysicalButton(slot, g) || slotHasAxisBeyondDeadzone(slot)
        || slotHasTriggerActivity(slot);
  }

  private float getAxisRaw(int gamepadId, @NotNull FlixelGamepadAxis axis) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return 0f;
    }
    // Triggers are surfaced through the per-slot trigger pressure the poll loop maintains, so they
    // read consistently whether the backend exposes them as axes (desktop) or buttons (web).
    if (axis == FlixelGamepadAxis.L2) {
      return triggerL[gamepadId];
    }
    if (axis == FlixelGamepadAxis.R2) {
      return triggerR[gamepadId];
    }
    FlixelGamepadMapping m = slotMappings[gamepadId];
    if (m == null) {
      return 0f;
    }
    int nat = m.getAxisIndex(axis);
    if (nat < 0 || nat >= MAX_AXES) {
      return 0f;
    }
    return axisValues[gamepadId][nat];
  }

  @Override
  public int getNumActiveGamepads() {
    return numActiveGamepads;
  }

  @Nullable
  @Override
  public Float getGlobalDeadZone() {
    return globalDeadZone;
  }

  @Override
  public void setGlobalDeadZone(@Nullable Float globalDeadZone) {
    this.globalDeadZone = globalDeadZone;
  }

  @NotNull
  @Override
  public FlixelSignal<GamepadConnectedEvent> getDeviceConnected() {
    return deviceConnected;
  }

  @NotNull
  @Override
  public FlixelSignal<GamepadDisconnectedEvent> getDeviceDisconnected() {
    return deviceDisconnected;
  }

  @Override
  public boolean isEnabled() {
    return enabled;
  }

  @Override
  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }
}
