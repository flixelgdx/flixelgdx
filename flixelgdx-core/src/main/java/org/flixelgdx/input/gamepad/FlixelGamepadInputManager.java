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

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.input.FlixelInputDevice;
import org.flixelgdx.input.FlixelInputListener;
import org.flixelgdx.input.FlixelInputs;
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;

/**
 * Global gamepad manager, reached through {@link Flixel#gamepads Flixel.gamepads}. It polls connected
 * gamepads each frame through the active {@link FlixelGamepadProvider} and mirrors the keyboard and mouse
 * frame contract from {@link FlixelGame}.
 *
 * <p>{@code Flixel.gamepads} always holds a manager, so reading it early is safe: until a platform
 * installs its {@link FlixelGamepadProvider}, it never sees a gamepad.
 *
 * <p>The gamepad system is <strong>enabled by default</strong>. Call {@link #setEnabled(boolean)} with
 * {@code false} if a game never uses controllers and wants to skip polling entirely:
 *
 * <pre>{@code
 * Flixel.gamepads.setEnabled(false);
 * }</pre>
 *
 * <p>Use logical button and axis tokens from {@link FlixelGamepadButton} and {@link FlixelGamepadAxis}
 * (for example {@link FlixelGamepadButton#A}) with {@link #pressed(int, FlixelGamepadButton)}; each
 * slot's {@link FlixelGamepadMapping} (resolved at connect time) supplies native indices. The same
 * tokens are used to build custom mappings, so a button minted with {@link FlixelGamepadButton#of(String)}
 * can be registered and then polled through the exact same calls as the built-in buttons.
 *
 * <h2>Slot devices</h2>
 *
 * <p>Each of the {@link #MAX_GAMEPADS} slots is also a {@link FlixelGamepadDevice}, a full
 * {@link FlixelInputDevice} reached through {@link #ensureDevice(int)} or
 * {@link FlixelInputs#getDevice(int)}. The manager reads the controllers once per frame and reports
 * each native button and axis into the slot's device, so slots get frame edges, blocking,
 * {@link FlixelInputListener}s, and injection (the remote debugger can press gamepad buttons)
 * like every other device. The device's codes are the controller's native indices; the mapping
 * turns a {@link FlixelGamepadButton} into one of them.
 *
 * <h2>Custom mappings</h2>
 *
 * <p>The manager consults a {@link FlixelGamepadMappingResolver} chain when a gamepad connects.
 * Add resolvers with {@link #addMappingResolver} to support exotic or custom hardware without the
 * framework needing to know it exists. User-added resolvers are checked first and take priority
 * over the framework's built-in resolver.
 */
public class FlixelGamepadInputManager implements FlixelManager {

  /** Maximum supported simultaneous gamepads. */
  public static final int MAX_GAMEPADS = 8;

  /** How many native buttons each slot device has, including the two synthesized trigger buttons. */
  public static final int MAX_BUTTONS = 256;

  /** How many native axes each slot device has. */
  public static final int MAX_AXES = 64;

  /**
   * The native button a slot device holds down while the left trigger is pressed past half way,
   * used when the platform reports L2 only as an analog axis.
   */
  public static final int SYNTHETIC_TRIGGER_L = 249;

  /** The same as {@link #SYNTHETIC_TRIGGER_L}, for the right trigger. */
  public static final int SYNTHETIC_TRIGGER_R = 250;

  private static final float TRIGGER_BUTTON_THRESHOLD = 0.5f;

  /** The device of each slot, created the first time it is needed and kept for the life of the manager. */
  protected final FlixelGamepadDevice[] devices = new FlixelGamepadDevice[MAX_GAMEPADS];

  /** The gamepad bound to each slot, or {@code null} for an empty slot. */
  protected final FlixelGamepad[] slotGamepads = new FlixelGamepad[MAX_GAMEPADS];

  /** The mapping resolved for each slot when its gamepad connected. */
  protected final FlixelGamepadMapping[] slotMappings = new FlixelGamepadMapping[MAX_GAMEPADS];

  /** The model detected for each slot when its gamepad connected. */
  protected final FlixelGamepadModel[] slotModel = new FlixelGamepadModel[MAX_GAMEPADS];

  /** The left trigger pressure of each slot, from 0 to 1. */
  protected final float[] triggerL = new float[MAX_GAMEPADS];

  /** The right trigger pressure of each slot, from 0 to 1. */
  protected final float[] triggerR = new float[MAX_GAMEPADS];

  /** The resolvers asked for a mapping when a gamepad connects, newest first. */
  protected final FlixelArray<FlixelGamepadMappingResolver> mappingResolvers = new FlixelArray<>();

  /** Where the gamepads come from; each platform installs its own. */
  @NotNull
  protected FlixelGamepadProvider gamepadProvider = FlixelNoopGamepadProvider.INSTANCE;

  /** The dead zone applied to every axis read, or {@code null} for none. */
  @Nullable
  protected Float globalDeadZone;

  /** How many slots, from {@code 0}, the provider reports. */
  protected int numActiveGamepads;

  @NotNull
  private final FlixelSignal<GamepadConnectedEvent> deviceConnected = new FlixelSignal<>();

  @NotNull
  private final FlixelSignal<GamepadDisconnectedEvent> deviceDisconnected = new FlixelSignal<>();

  private final GamepadConnectedEvent connectPayload = new GamepadConnectedEvent();
  private final GamepadDisconnectedEvent disconnectPayload = new GamepadDisconnectedEvent();

  /** Whether the gamepad system polls and reports anything. */
  protected boolean enabled = true;

  /** Creates a manager with every slot empty. */
  public FlixelGamepadInputManager() {
    Arrays.fill(slotModel, FlixelGamepadModel.UNKNOWN);
  }

  /**
   * Binds newly connected gamepads to slots, then reports every slot's buttons and axes into its
   * device. Does nothing while the system is disabled.
   *
   * @param elapsed The seconds since the last frame.
   */
  @Override
  public void update(float elapsed) {
    if (!enabled) {
      return;
    }
    syncGamepads();
    pollHardware();
  }

  /** Advances every slot device to the next frame. */
  @Override
  public void endFrame() {
    for (FlixelGamepadDevice device : devices) {
      if (device != null) {
        device.endFrame();
      }
    }
  }

  /** Empties every slot and releases every button without telling the listeners. */
  public void reset() {
    numActiveGamepads = 0;
    Arrays.fill(slotGamepads, null);
    Arrays.fill(slotMappings, null);
    Arrays.fill(slotModel, FlixelGamepadModel.UNKNOWN);
    Arrays.fill(triggerL, 0f);
    Arrays.fill(triggerR, 0f);
    for (FlixelGamepadDevice device : devices) {
      if (device != null) {
        device.reset();
      }
    }
  }

  /** Empties every slot when the manager is destroyed. */
  @Override
  public void destroy() {
    reset();
  }

  /**
   * Adds a mapping resolver to the front of the resolver chain.
   *
   * <p>Resolvers added by user code are checked before any framework-installed resolvers, so a
   * user-supplied resolver always wins when it returns a non-null result.
   *
   * @param resolver The resolver to add; must not be {@code null}.
   */
  public void addMappingResolver(@NotNull FlixelGamepadMappingResolver resolver) {
    Objects.requireNonNull(resolver, "resolver cannot be null.");
    mappingResolvers.insert(0, resolver);
  }

  /**
   * Removes a previously added mapping resolver from the chain.
   *
   * @param resolver The resolver to remove.
   */
  public void removeMappingResolver(@NotNull FlixelGamepadMappingResolver resolver) {
    mappingResolvers.removeValue(resolver, true);
  }

  /**
   * Returns the input device of a slot.
   *
   * @param id Slot id.
   * @return The slot's device, or {@code null} for an id outside {@code 0} to {@link #MAX_GAMEPADS}
   *     minus one.
   */
  @Nullable
  public FlixelGamepadDevice getById(int id) {
    if (id < 0 || id >= MAX_GAMEPADS) {
      return null;
    }
    return ensureDevice(id);
  }

  /**
   * Returns the input device of a slot. Every slot has one device for the whole life of this
   * manager, whether or not a gamepad is connected to it.
   *
   * @param id Slot id.
   * @return The slot's device.
   * @throws IllegalArgumentException If {@code id} is not between {@code 0} and {@link #MAX_GAMEPADS}
   *     minus one.
   */
  @NotNull
  public FlixelGamepadDevice ensureDevice(int id) {
    if (id < 0 || id >= MAX_GAMEPADS) {
      throw new IllegalArgumentException("gamepad id out of range: " + id);
    }
    FlixelGamepadDevice device = devices[id];
    if (device == null) {
      device = new FlixelGamepadDevice(this, id);
      device.setDeadZone(deadZoneValue());
      devices[id] = device;
    }
    return device;
  }

  /**
   * First slot with any button beyond dead zone or analog movement this frame, or {@code -1}.
   *
   * @return Active id, or {@code -1} when none.
   */
  public int getFirstActiveGamepadId() {
    for (int s = 0; s < numActiveGamepads; s++) {
      if (slotHasAnalogOrButtonActivity(s)) {
        return s;
      }
    }
    return -1;
  }

  /**
   * Returns a device for {@link #getFirstActiveGamepadId()} only when that slot was already
   * {@linkplain #ensureDevice(int) ensured}.
   *
   * @return Device, or {@code null}.
   */
  @Nullable
  public FlixelGamepadDevice getFirstActiveGamepad() {
    int id = getFirstActiveGamepadId();
    if (id < 0) {
      return null;
    }
    return getById(id);
  }

  /**
   * Writes active slot ids in order to {@code reuseOut[0 .. count-1]}.
   *
   * @param reuseOut Caller buffer; length should be at least {@link #MAX_GAMEPADS}.
   * @return Number of ids written.
   */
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

  /**
   * Fills {@code reuseOut} with the devices of the connected slots, in slot order.
   *
   * @param reuseOut Caller buffer.
   * @return Number of entries written.
   */
  public int getActiveGamepads(@Nullable FlixelGamepadDevice[] reuseOut) {
    if (reuseOut == null) {
      return 0;
    }
    int w = 0;
    for (int i = 0; i < MAX_GAMEPADS && w < reuseOut.length; i++) {
      if (isConnected(i)) {
        reuseOut[w++] = ensureDevice(i);
      }
    }
    return w;
  }

  /**
   * Returns {@code true} when any active gamepad currently holds the given button.
   *
   * @param button A logical button token from {@link FlixelGamepadButton}, such as
   *     {@link FlixelGamepadButton#A}.
   * @return {@code true} when at least one gamepad is pressing the button this frame.
   */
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

  /**
   * Returns {@code true} when any active gamepad first pressed the given button this frame.
   *
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} when at least one gamepad transitioned to pressed this frame.
   */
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

  /**
   * Returns {@code true} when any active gamepad released the given button this frame.
   *
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} when at least one gamepad transitioned to released this frame.
   */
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

  /**
   * Returns {@code true} when any active gamepad has a button pressed or an analog input beyond
   * the dead zone this frame.
   *
   * @return {@code true} when at least one gamepad is producing input.
   */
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

  /**
   * Returns {@code true} when any active gamepad is moving a left or right stick horizontally
   * beyond the dead zone this frame.
   *
   * @return {@code true} when at least one gamepad has horizontal stick movement.
   */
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

  /**
   * Returns {@code true} when any active gamepad is moving a left or right stick vertically beyond
   * the dead zone this frame.
   *
   * @return {@code true} when at least one gamepad has vertical stick movement.
   */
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

  /**
   * Returns {@code true} when the given slot is currently pressing the given button.
   *
   * <p>Pass {@link FlixelGamepadButton#ANY} as the button to check whether the slot has any
   * button pressed or meaningful analog movement this frame.
   *
   * @param gamepadId Slot index.
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} when that button is pressed on the given slot this frame.
   */
  public boolean pressed(int gamepadId, @NotNull FlixelGamepadButton button) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return false;
    }

    FlixelGamepad g = slotGamepads[gamepadId];
    if (g == null) {
      return false;
    }
    FlixelGamepadDevice device = ensureDevice(gamepadId);
    if (button == FlixelGamepadButton.ANY) {
      return slotAnyPhysicalButton(gamepadId, g) || slotHasAxisBeyondDeadzone(gamepadId)
          || slotHasTriggerActivity(gamepadId);
    }

    int nativeCode = resolvedNativeButton(gamepadId, button);
    if (nativeCode < 0 || nativeCode >= MAX_BUTTONS) {
      return false;
    }
    return device.pressed(nativeCode);
  }

  /**
   * Returns {@code true} when the given slot first pressed the button this frame (was not pressed
   * last frame).
   *
   * @param gamepadId Slot index.
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} on the first frame the button is pressed.
   */
  public boolean justPressed(int gamepadId, @NotNull FlixelGamepadButton button) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return false;
    }

    FlixelGamepad g = slotGamepads[gamepadId];
    if (g == null) {
      return false;
    }
    FlixelGamepadDevice device = ensureDevice(gamepadId);

    if (button == FlixelGamepadButton.ANY) {
      int min = g.getMinButtonIndex();
      int max = g.getMaxButtonIndex();
      for (int b = min; b <= max; b++) {
        if (b >= 0 && b < MAX_BUTTONS && device.justPressed(b)) {
          return true;
        }
      }
      return false;
    }

    int nativeCode = resolvedNativeButton(gamepadId, button);
    if (nativeCode < 0 || nativeCode >= MAX_BUTTONS) {
      return false;
    }
    return device.justPressed(nativeCode);
  }

  /**
   * Returns {@code true} when the given slot released the button this frame (was pressed last
   * frame, not pressed now).
   *
   * @param gamepadId Slot index.
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} on the first frame the button is no longer pressed.
   */
  public boolean justReleased(int gamepadId, @NotNull FlixelGamepadButton button) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return false;
    }

    FlixelGamepad g = slotGamepads[gamepadId];
    if (g == null) {
      return false;
    }
    FlixelGamepadDevice device = ensureDevice(gamepadId);

    if (button == FlixelGamepadButton.ANY) {
      int min = g.getMinButtonIndex();
      int max = g.getMaxButtonIndex();
      for (int b = min; b <= max; b++) {
        if (b >= 0 && b < MAX_BUTTONS && device.justReleased(b)) {
          return true;
        }
      }
      return false;
    }

    int nativeCode = resolvedNativeButton(gamepadId, button);
    if (nativeCode < 0 || nativeCode >= MAX_BUTTONS) {
      return false;
    }
    return device.justReleased(nativeCode);
  }

  /**
   * Returns the logical button that has been held the longest on the given slot, or
   * {@link FlixelGamepadButton#NONE} when no button is currently held.
   *
   * <p>Press order is tracked across frames: the first physical button detected as pressed since
   * the slot was connected (or last cleared) is always returned first, regardless of how many
   * buttons are held simultaneously.
   *
   * <pre>{@code
   * FlixelGamepadButton btn = Flixel.gamepads.firstPressed(0);
   * if (btn != FlixelGamepadButton.NONE) {
   *   System.out.println("Oldest held button: " + btn);
   * }
   * }</pre>
   *
   * @param gamepadId Slot index.
   * @return Logical button token from {@link FlixelGamepadButton}, or {@link FlixelGamepadButton#NONE}
   *     when no button is held or the slot is inactive.
   */
  @NotNull
  public FlixelGamepadButton firstPressed(int gamepadId) {
    if (!enabled || gamepadId < 0 || gamepadId >= numActiveGamepads) {
      return FlixelGamepadButton.NONE;
    }
    FlixelGamepadMapping m = slotMappings[gamepadId];
    if (m == null) {
      return FlixelGamepadButton.NONE;
    }
    int first = ensureDevice(gamepadId).firstPressed();
    if (first == FlixelInputDevice.NONE) {
      return FlixelGamepadButton.NONE;
    }
    return nativeButtonToButton(m, first);
  }

  /**
   * Returns the logical button that transitioned to pressed this frame on the given slot, or
   * {@link FlixelGamepadButton#NONE} when no button was just pressed.
   *
   * <p>When multiple buttons are pressed in the same frame, the one with the lowest native index
   * is returned. Native buttons the mapping does not name are skipped.
   *
   * <pre>{@code
   * FlixelGamepadButton btn = Flixel.gamepads.firstJustPressed(0);
   * if (btn == FlixelGamepadButton.A) {
   *   jump();
   * }
   * }</pre>
   *
   * @param gamepadId Slot index.
   * @return Logical button token from {@link FlixelGamepadButton}, or {@link FlixelGamepadButton#NONE}
   *     when no button was just pressed or the slot is inactive.
   */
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
    FlixelGamepadDevice device = ensureDevice(gamepadId);
    int min = g.getMinButtonIndex();
    int max = g.getMaxButtonIndex();
    for (int b = min; b <= max; b++) {
      if (b >= 0 && b < MAX_BUTTONS && device.justPressed(b)) {
        FlixelGamepadButton button = nativeButtonToButton(m, b);
        if (button != FlixelGamepadButton.NONE) {
          return button;
        }
      }
    }
    if (m.getButtonIndex(FlixelGamepadButton.L2) == FlixelGamepadMapping.UNDEFINED
        && device.justPressed(SYNTHETIC_TRIGGER_L)) {
      return FlixelGamepadButton.L2;
    }
    if (m.getButtonIndex(FlixelGamepadButton.R2) == FlixelGamepadMapping.UNDEFINED
        && device.justPressed(SYNTHETIC_TRIGGER_R)) {
      return FlixelGamepadButton.R2;
    }
    return FlixelGamepadButton.NONE;
  }

  /**
   * Returns the logical button that was released this frame on the given slot, or
   * {@link FlixelGamepadButton#NONE} when no button was just released.
   *
   * <p>When multiple buttons are released in the same frame, the one with the lowest native index
   * is returned. Native buttons the mapping does not name are skipped.
   *
   * <pre>{@code
   * FlixelGamepadButton btn = Flixel.gamepads.firstJustReleased(0);
   * if (btn == FlixelGamepadButton.A) {
   *   stopCharge();
   * }
   * }</pre>
   *
   * @param gamepadId Slot index.
   * @return Logical button token from {@link FlixelGamepadButton}, or {@link FlixelGamepadButton#NONE}
   *     when no button was just released or the slot is inactive.
   */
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
    FlixelGamepadDevice device = ensureDevice(gamepadId);
    int min = g.getMinButtonIndex();
    int max = g.getMaxButtonIndex();
    for (int b = min; b <= max; b++) {
      if (b >= 0 && b < MAX_BUTTONS && device.justReleased(b)) {
        FlixelGamepadButton button = nativeButtonToButton(m, b);
        if (button != FlixelGamepadButton.NONE) {
          return button;
        }
      }
    }
    if (m.getButtonIndex(FlixelGamepadButton.L2) == FlixelGamepadMapping.UNDEFINED
        && device.justReleased(SYNTHETIC_TRIGGER_L)) {
      return FlixelGamepadButton.L2;
    }
    if (m.getButtonIndex(FlixelGamepadButton.R2) == FlixelGamepadMapping.UNDEFINED
        && device.justReleased(SYNTHETIC_TRIGGER_R)) {
      return FlixelGamepadButton.R2;
    }
    return FlixelGamepadButton.NONE;
  }

  /**
   * Returns the current value of a logical axis on the given slot, after applying the global dead
   * zone. Returns {@code 0f} when the value is within the dead zone or the slot is out of range.
   *
   * @param gamepadId Slot index.
   * @param axis A logical axis token from {@link FlixelGamepadAxis}, such as
   *     {@link FlixelGamepadAxis#LEFT_X}.
   * @return Axis value in the range {@code [-1, 1]}, or {@code 0f} when inactive.
   */
  public float getAxis(int gamepadId, @NotNull FlixelGamepadAxis axis) {
    float v = getAxisRaw(gamepadId, axis);
    float dz = deadZoneValue();
    if (Math.abs(v) <= dz) {
      return 0f;
    }
    return v;
  }

  /**
   * Model detected for the given slot the last time the slot was (re)bound.
   *
   * @param gamepadId Slot index.
   * @return Detected model, or {@link FlixelGamepadModel#UNKNOWN} when out of range or unrecognized.
   */
  @NotNull
  public FlixelGamepadModel getModel(int gamepadId) {
    if (gamepadId < 0 || gamepadId >= MAX_GAMEPADS) {
      return FlixelGamepadModel.UNKNOWN;
    }
    FlixelGamepadModel m = slotModel[gamepadId];
    return m != null ? m : FlixelGamepadModel.UNKNOWN;
  }

  /**
   * Returns whether the gamepad in the given slot reports vibration support.
   *
   * @param slot Slot index.
   * @return {@code true} when the system is enabled, the slot is in range, and the hardware
   *     reports haptics capability.
   */
  public boolean canVibrate(int slot) {
    if (!enabled || slot < 0 || slot >= numActiveGamepads) {
      return false;
    }
    FlixelGamepad g = slotGamepads[slot];
    return g != null && g.canVibrate();
  }

  /**
   * Vibrates the gamepad in the given slot at full intensity on both motors for the given
   * duration.
   *
   * <pre>{@code
   * // Short full-strength rumble on the first controller.
   * Flixel.gamepads.vibrate(0, 0.3f);
   * }</pre>
   *
   * @param slot Slot index.
   * @param durationSecs How long to vibrate in seconds.
   */
  public void vibrate(int slot, float durationSecs) {
    vibrate(slot, 1f, 1f, durationSecs);
  }

  /**
   * Vibrates the gamepad in the given slot at the given intensity on both motors.
   *
   * @param slot Slot index.
   * @param intensity Motor strength in the range {@code [0, 1]}.
   * @param durationSecs How long to vibrate in seconds.
   */
  public void vibrate(int slot, float intensity, float durationSecs) {
    vibrate(slot, intensity, intensity, durationSecs);
  }

  /**
   * Vibrates the gamepad in the given slot with independent left and right motor intensities.
   *
   * <pre>{@code
   * // Rumble only the left (low-frequency) motor at half strength for half a second.
   * Flixel.gamepads.vibrate(0, 0.5f, 0f, 0.5f);
   * }</pre>
   *
   * @param slot Slot index.
   * @param leftIntensity Strength for the left (low-frequency) motor, in the range {@code [0, 1]}.
   * @param rightIntensity Strength for the right (high-frequency) motor, in the range {@code [0, 1]}.
   * @param durationSecs How long to vibrate in seconds.
   */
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

  /**
   * Returns the current analog pressure of the left trigger (L2) on the given slot, in the
   * range {@code [0, 1]}, after applying the global dead zone.
   *
   * <p>On backends that report triggers as analog axes (desktop), this reflects the actual hardware
   * pressure as a float. On backends that report them as digital buttons (web), this returns exactly
   * {@code 0f} or {@code 1f} depending on the button state, meaning intermediate values are
   * possible because the hardware has no analog resolution.
   *
   * <pre>{@code
   * float howHardL2 = Flixel.gamepads.getTriggerL(0);
   * }</pre>
   *
   * @param gamepadId Slot index.
   * @return Trigger pressure in {@code [0, 1]}, or {@code 0f} when inactive or within dead zone.
   */
  public float getTriggerL(int gamepadId) {
    return getAxis(gamepadId, FlixelGamepadAxis.L2);
  }

  /**
   * Returns the current analog pressure of the right trigger (R2) on the given slot, in the
   * range {@code [0, 1]}, after applying the global dead zone.
   *
   * <p>On backends that report triggers as analog axes (desktop), this reflects the actual hardware
   * pressure as a float. On backends that report them as digital buttons (web), this returns exactly
   * {@code 0f} or {@code 1f} depending on the button state; no intermediate values are possible
   * because the hardware has no analog resolution.
   *
   * <pre>{@code
   * float howHardR2 = Flixel.gamepads.getTriggerR(0);
   * }</pre>
   *
   * @param gamepadId Slot index.
   * @return Trigger pressure in {@code [0, 1]}, or {@code 0f} when inactive or within dead zone.
   */
  public float getTriggerR(int gamepadId) {
    return getAxis(gamepadId, FlixelGamepadAxis.R2);
  }

  /**
   * Stops any active vibration on the gamepad in the given slot immediately.
   *
   * @param slot Slot index.
   */
  public void stopVibration(int slot) {
    if (!enabled || slot < 0 || slot >= numActiveGamepads) {
      return;
    }
    FlixelGamepad g = slotGamepads[slot];
    if (g != null) {
      g.cancelVibration();
    }
  }

  /**
   * Returns the {@link FlixelGamepad} bound to the given slot, or {@code null} when none.
   *
   * <p>This is the low-level accessor for advanced or platform-specific gamepad work. Ordinary
   * games use the higher-level query methods on this manager instead.
   *
   * @param slot Slot index.
   * @return The gamepad at the given slot, or {@code null} if there is none.
   */
  @Nullable
  public FlixelGamepad gamepadAt(int slot) {
    if (slot < 0 || slot >= MAX_GAMEPADS) {
      return null;
    }
    return slotGamepads[slot];
  }

  /**
   * Returns the resolved {@link FlixelGamepadMapping} for the given slot, or {@code null} when
   * none. Useful for resolver implementations and advanced diagnostics.
   *
   * @param slot Slot index.
   * @return The mapping for that slot, or {@code null} when the slot is empty.
   */
  @Nullable
  public FlixelGamepadMapping mappingAt(int slot) {
    if (slot < 0 || slot >= MAX_GAMEPADS) {
      return null;
    }
    return slotMappings[slot];
  }

  /**
   * Returns whether a gamepad is connected to the given slot this frame.
   *
   * @param gamepadId The slot index.
   * @return {@code true} if the slot is in use by a connected gamepad.
   */
  public boolean isConnected(int gamepadId) {
    return gamepadId >= 0 && gamepadId < numActiveGamepads && slotGamepads[gamepadId] != null;
  }

  /**
   * Installs the platform's gamepad source. Each backend launcher installs one automatically at
   * startup. Until then the manager sees no gamepads and reports zero active slots.
   *
   * <p>The manager enumerates the source every frame, so a newly installed provider is picked up
   * on the next {@link #update(float)} without any extra wiring.
   *
   * @param provider Non-null gamepad source.
   * @throws NullPointerException If {@code provider} is {@code null}.
   */
  public void setGamepadProvider(@NotNull FlixelGamepadProvider provider) {
    gamepadProvider = Objects.requireNonNull(provider, "provider cannot be null.");
  }

  /**
   * Sets the analog dead zone applied to every axis read.
   *
   * <p>Axis values whose magnitude is below the dead zone read as exactly {@code 0f}, which hides stick drift.
   *
   * <pre>{@code
   * Flixel.gamepads.setGlobalDeadZone(0.15f); // Ignore values below 15% of full deflection.
   * }</pre>
   *
   * @param globalDeadZone The dead zone, or {@code null} to turn it off.
   */
  public void setGlobalDeadZone(@Nullable Float globalDeadZone) {
    this.globalDeadZone = globalDeadZone;
    float deadZone = deadZoneValue();
    for (FlixelGamepadDevice device : devices) {
      if (device != null) {
        device.setDeadZone(deadZone);
      }
    }
  }

  /**
   * Gamepads keep running while the game is paused, so menus can still read them.
   *
   * @return {@code false}.
   */
  @Override
  public boolean isPausable() {
    return false;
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
    FlixelGamepadDevice device = ensureDevice(slot);
    if (m.getButtonIndex(FlixelGamepadButton.L2) == FlixelGamepadMapping.UNDEFINED
        && device.pressed(SYNTHETIC_TRIGGER_L)) {
      return true;
    }
    return m.getButtonIndex(FlixelGamepadButton.R2) == FlixelGamepadMapping.UNDEFINED
        && device.pressed(SYNTHETIC_TRIGGER_R);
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
    for (int i = 0, count = mappingResolvers.getSize(); i < count; i++) {
      FlixelGamepadMapping result = mappingResolvers.get(i).resolve(gamepad);
      if (result != null) {
        return result;
      }
    }
    return new FlixelGamepadMapping();
  }

  private void clearSlot(int slot) {
    ensureDevice(slot).reset();
    triggerL[slot] = 0f;
    triggerR[slot] = 0f;
  }

  private void pollHardware() {
    for (int s = 0; s < numActiveGamepads; s++) {
      FlixelGamepad g = slotGamepads[s];
      FlixelGamepadMapping m = slotMappings[s];
      if (g == null || m == null) {
        continue;
      }
      FlixelGamepadDevice device = ensureDevice(s);
      int maxB = Math.min(g.getMaxButtonIndex(), MAX_BUTTONS - 1);
      for (int b = Math.max(g.getMinButtonIndex(), 0); b <= maxB; b++) {
        device.setButton(b, g.getButton(b));
      }
      int ac = Math.min(g.getAxisCount(), MAX_AXES);
      for (int a = 0; a < ac; a++) {
        device.setAxis(a, g.getAxis(a));
      }
      int l2Button = m.getButtonIndex(FlixelGamepadButton.L2);
      int r2Button = m.getButtonIndex(FlixelGamepadButton.R2);
      triggerL[s] = triggerPressure(device, m.getAxisIndex(FlixelGamepadAxis.L2), l2Button, ac);
      triggerR[s] = triggerPressure(device, m.getAxisIndex(FlixelGamepadAxis.R2), r2Button, ac);
      // Synthesize button state for triggers that are analog axes (e.g. SDL).
      if (l2Button == FlixelGamepadMapping.UNDEFINED) {
        device.setButton(SYNTHETIC_TRIGGER_L, triggerL[s] > TRIGGER_BUTTON_THRESHOLD);
      }
      if (r2Button == FlixelGamepadMapping.UNDEFINED) {
        device.setButton(SYNTHETIC_TRIGGER_R, triggerR[s] > TRIGGER_BUTTON_THRESHOLD);
      }
    }
  }

  private static float triggerPressure(FlixelGamepadDevice device, int axis, int button, int axisCount) {
    if (axis != FlixelGamepadMapping.UNDEFINED && axis < axisCount) {
      return device.getRawAxis(axis);
    }
    if (button != FlixelGamepadMapping.UNDEFINED && button >= 0 && button < MAX_BUTTONS) {
      return device.rawPressed(button) ? 1f : 0f;
    }
    return 0f;
  }

  private boolean slotAnyPhysicalButton(int slot, @NotNull FlixelGamepad g) {
    FlixelGamepadDevice device = ensureDevice(slot);
    int max = Math.min(g.getMaxButtonIndex(), MAX_BUTTONS - 1);
    for (int b = Math.max(g.getMinButtonIndex(), 0); b <= max; b++) {
      if (device.pressed(b)) {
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
    return isAxisActive(slot, m.getAxisIndex(FlixelGamepadAxis.LEFT_X), dz)
        || isAxisActive(slot, m.getAxisIndex(FlixelGamepadAxis.LEFT_Y), dz)
        || isAxisActive(slot, m.getAxisIndex(FlixelGamepadAxis.RIGHT_X), dz)
        || isAxisActive(slot, m.getAxisIndex(FlixelGamepadAxis.RIGHT_Y), dz);
  }

  private boolean isAxisActive(int slot, int nativeAxis, float dz) {
    if (nativeAxis <= FlixelGamepadMapping.UNDEFINED || nativeAxis >= MAX_AXES) {
      return false;
    }
    return Math.abs(ensureDevice(slot).getRawAxis(nativeAxis)) > dz;
  }

  private boolean slotHasAnalogOrButtonActivity(int slot) {
    FlixelGamepad g = slotGamepads[slot];
    if (g == null) {
      return false;
    }
    return slotAnyPhysicalButton(slot, g) || slotHasAxisBeyondDeadzone(slot) || slotHasTriggerActivity(slot);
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
    FlixelGamepadDevice device = ensureDevice(gamepadId);
    return device.isEnabled() ? device.getRawAxis(nat) : 0f;
  }

  /**
   * Gamepads update after the keyboard, mouse, and touch screen.
   *
   * @return {@link #ORDER_GAMEPADS}.
   */
  @Override
  public int getOrder() {
    return ORDER_GAMEPADS;
  }

  /**
   * Returns the name of the gamepad manager.
   *
   * @return {@code "flixel.gamepads"}.
   */
  @NotNull
  @Override
  public String getName() {
    return "flixel.gamepads";
  }

  /**
   * Returns how many gamepads are mapped to slots {@code 0} up to {@code getNumActiveGamepads() - 1} this frame.
   *
   * @return The number of active gamepad slots.
   */
  public int getNumActiveGamepads() {
    return numActiveGamepads;
  }

  /**
   * Returns the analog dead zone applied to every axis read.
   *
   * @return The dead zone, or {@code null} when only exact zero input reads as zero.
   */
  @Nullable
  public Float getGlobalDeadZone() {
    return globalDeadZone;
  }

  /**
   * Returns the signal dispatched when a gamepad connects.
   *
   * <p>The event object is reused, so do not keep it past the callback. Add listeners after the game starts,
   * because the no-op manager that {@code Flixel.gamepads} holds before then never dispatches.
   *
   * @return The connect signal.
   */
  @NotNull
  public FlixelSignal<GamepadConnectedEvent> getDeviceConnected() {
    return deviceConnected;
  }

  /**
   * Returns the signal dispatched when a gamepad disconnects.
   *
   * <p>The event object is reused, so do not keep it past the callback. Add listeners after the game starts,
   * because the no-op manager that {@code Flixel.gamepads} holds before then never dispatches.
   *
   * @return The disconnect signal.
   */
  @NotNull
  public FlixelSignal<GamepadDisconnectedEvent> getDeviceDisconnected() {
    return deviceDisconnected;
  }

  /**
   * Returns whether the gamepad system is active.
   *
   * @return {@code true} if gamepads are polled; when {@code false}, every query reports inactive state.
   */
  public boolean isEnabled() {
    return enabled;
  }

  /**
   * Turns the gamepad system on or off.
   *
   * <p>While it is off, no hardware is polled and every query reports inactive state.
   *
   * @param enabled {@code true} to poll gamepads, {@code false} to skip them.
   */
  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  /** Mutable payload reused for {@link #getDeviceConnected()}; do not retain past the callback. */
  public static final class GamepadConnectedEvent {
    private int gamepadId;
    private FlixelGamepadModel model;

    /**
     * Returns the ID of the connected gamepad.
     *
     * @return The platform-assigned ID of the gamepad that connected.
     */
    public int gamepadId() {
      return gamepadId;
    }

    /**
     * Returns the model of the connected gamepad.
     *
     * @return The detected model of the gamepad that connected; never {@code null}.
     */
    @NotNull
    public FlixelGamepadModel model() {
      return model;
    }

    void set(int gamepadId, @NotNull FlixelGamepadModel model) {
      this.gamepadId = gamepadId;
      this.model = model;
    }
  }

  /** Mutable payload reused for {@link #getDeviceDisconnected()}; do not retain past the callback. */
  public static final class GamepadDisconnectedEvent {
    private int gamepadId;

    /**
     * Returns the ID of the disconnected gamepad.
     *
     * @return The platform-assigned ID of the gamepad that disconnected.
     */
    public int gamepadId() {
      return gamepadId;
    }

    void set(int gamepadId) {
      this.gamepadId = gamepadId;
    }
  }
}
