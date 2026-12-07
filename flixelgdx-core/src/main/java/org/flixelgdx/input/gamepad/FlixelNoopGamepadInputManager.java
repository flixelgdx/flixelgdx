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
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Safe default {@link FlixelGamepadInputManager} that {@link Flixel#gamepads Flixel.gamepads} holds before the game
 * starts.
 *
 * <p>It never sees a gamepad: no slot is ever active, every button reads as released, every axis and trigger reads
 * {@code 0}, and every call that would change state is ignored. That way code that reads gamepads before
 * {@link Flixel#start} never crashes.
 *
 * <p>Its connect and disconnect signals never dispatch, and they are not carried over to the real manager. Add
 * listeners after the game starts, for example in {@code Flixel.boot.afterStart(...)}.
 */
public enum FlixelNoopGamepadInputManager implements FlixelGamepadInputManager {

  /** Shared no-op instance. */
  INSTANCE;

  private final FlixelGamepadDevice[] devices = new FlixelGamepadDevice[MAX_GAMEPADS];
  private final FlixelSignal<GamepadConnectedEvent> deviceConnected = new FlixelSignal<>();
  private final FlixelSignal<GamepadDisconnectedEvent> deviceDisconnected = new FlixelSignal<>();

  @Override
  public void update() {}

  @Override
  public void endFrame() {}

  @Override
  public void addMappingResolver(@NotNull FlixelGamepadMappingResolver resolver) {}

  @Override
  public void removeMappingResolver(@NotNull FlixelGamepadMappingResolver resolver) {}

  /**
   * Returns {@code null}, since this manager never hands out cached devices.
   *
   * @param id Ignored.
   * @return Always {@code null}.
   */
  @Nullable
  @Override
  public FlixelGamepadDevice getById(int id) {
    return null;
  }

  /**
   * Returns a device for the slot that always reads as disconnected.
   *
   * @param id Slot id.
   * @return A device whose queries all report inactive state.
   * @throws IllegalArgumentException If {@code id} is not between {@code 0} and {@link #MAX_GAMEPADS} - 1.
   */
  @NotNull
  @Override
  public FlixelGamepadDevice ensureDevice(int id) {
    if (id < 0 || id >= MAX_GAMEPADS) {
      throw new IllegalArgumentException("gamepad id out of range: " + id);
    }
    FlixelGamepadDevice d = devices[id];
    if (d == null) {
      d = new FlixelGamepadDevice(this, id);
      devices[id] = d;
    }
    return d;
  }

  @Override
  public int getFirstActiveGamepadId() {
    return -1;
  }

  @Nullable
  @Override
  public FlixelGamepadDevice getFirstActiveGamepad() {
    return null;
  }

  @Override
  public int getActiveGamepadIds(int @Nullable [] reuseOut) {
    return 0;
  }

  @Override
  public int getActiveGamepads(@Nullable FlixelGamepadDevice[] reuseOut) {
    return 0;
  }

  @Override
  public boolean anyPressed(@NotNull FlixelGamepadButton button) {
    return false;
  }

  @Override
  public boolean anyJustPressed(@NotNull FlixelGamepadButton button) {
    return false;
  }

  @Override
  public boolean anyJustReleased(@NotNull FlixelGamepadButton button) {
    return false;
  }

  @Override
  public boolean anyInput() {
    return false;
  }

  @Override
  public boolean anyMovedXAxis() {
    return false;
  }

  @Override
  public boolean anyMovedYAxis() {
    return false;
  }

  @Override
  public boolean pressed(int gamepadId, @NotNull FlixelGamepadButton button) {
    return false;
  }

  @Override
  public boolean justPressed(int gamepadId, @NotNull FlixelGamepadButton button) {
    return false;
  }

  @Override
  public boolean justReleased(int gamepadId, @NotNull FlixelGamepadButton button) {
    return false;
  }

  @NotNull
  @Override
  public FlixelGamepadButton firstPressed(int gamepadId) {
    return FlixelGamepadButton.NONE;
  }

  @NotNull
  @Override
  public FlixelGamepadButton firstJustPressed(int gamepadId) {
    return FlixelGamepadButton.NONE;
  }

  @NotNull
  @Override
  public FlixelGamepadButton firstJustReleased(int gamepadId) {
    return FlixelGamepadButton.NONE;
  }

  @Override
  public float getAxis(int gamepadId, @NotNull FlixelGamepadAxis axis) {
    return 0f;
  }

  @NotNull
  @Override
  public FlixelGamepadModel getModel(int gamepadId) {
    return FlixelGamepadModel.UNKNOWN;
  }

  @Override
  public boolean canVibrate(int slot) {
    return false;
  }

  @Override
  public void vibrate(int slot, float durationSecs) {}

  @Override
  public void vibrate(int slot, float intensity, float durationSecs) {}

  @Override
  public void vibrate(int slot, float leftIntensity, float rightIntensity, float durationSecs) {}

  @Override
  public float getTriggerL(int gamepadId) {
    return 0f;
  }

  @Override
  public float getTriggerR(int gamepadId) {
    return 0f;
  }

  @Override
  public void stopVibration(int slot) {}

  @Nullable
  @Override
  public FlixelGamepad gamepadAt(int slot) {
    return null;
  }

  @Nullable
  @Override
  public FlixelGamepadMapping mappingAt(int slot) {
    return null;
  }

  @Override
  public boolean isConnected(int gamepadId) {
    return false;
  }

  /**
   * Checks the provider and then ignores it, since this manager never polls gamepads.
   *
   * @param provider Non-null gamepad source.
   * @throws NullPointerException If {@code provider} is {@code null}.
   */
  @Override
  public void setGamepadProvider(@NotNull FlixelGamepadProvider provider) {
    Objects.requireNonNull(provider, "provider cannot be null.");
  }

  @Override
  public int getNumActiveGamepads() {
    return 0;
  }

  @Nullable
  @Override
  public Float getGlobalDeadZone() {
    return null;
  }

  @Override
  public void setGlobalDeadZone(@Nullable Float globalDeadZone) {}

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

  /**
   * Returns {@code false}, since this manager never polls gamepads.
   *
   * @return Always {@code false}.
   */
  @Override
  public boolean isEnabled() {
    return false;
  }

  /**
   * Does nothing, since this manager never polls gamepads.
   *
   * @param enabled Ignored.
   */
  @Override
  public void setEnabled(boolean enabled) {}
}
