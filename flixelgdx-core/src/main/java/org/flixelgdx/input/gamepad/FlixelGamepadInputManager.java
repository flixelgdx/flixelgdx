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
import org.flixelgdx.backend.FlixelGameRunner;
import org.flixelgdx.input.FlixelInputManager;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Global gamepad manager, reached through {@link Flixel#gamepads Flixel.gamepads}. It polls connected
 * gamepads each frame through the active {@link FlixelGamepadProvider} and mirrors the keyboard and mouse
 * frame contract from {@link FlixelGame}.
 *
 * <p>Until {@link Flixel#start(FlixelGame, FlixelGameRunner)} runs, {@code Flixel.gamepads} holds
 * {@link FlixelNoopGamepadInputManager}, which never sees a gamepad, so reading it early never crashes.
 * Starting the game replaces it with a {@link FlixelDefaultGamepadInputManager}.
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
 * {@link FlixelGamepadDevice} is optional; call {@link #ensureDevice(int)} once per slot you want
 * a facade for.
 *
 * <h2>Custom mappings</h2>
 *
 * <p>The manager consults a {@link FlixelGamepadMappingResolver} chain when a gamepad connects.
 * Add resolvers with {@link #addMappingResolver} to support exotic or custom hardware without the
 * framework needing to know it exists. User-added resolvers are checked first and take priority
 * over the framework's built-in resolver.
 */
public interface FlixelGamepadInputManager extends FlixelInputManager {

  /** Maximum supported simultaneous gamepads. */
  int MAX_GAMEPADS = 8;

  @Override
  default int getOrder() {
    return ORDER_GAMEPADS;
  }

  @NotNull
  @Override
  default String getName() {
    return "flixel.gamepads";
  }

  /**
   * Adds a mapping resolver to the front of the resolver chain.
   *
   * <p>Resolvers added by user code are checked before any framework-installed resolvers, so a
   * user-supplied resolver always wins when it returns a non-null result.
   *
   * @param resolver The resolver to add; must not be {@code null}.
   */
  void addMappingResolver(@NotNull FlixelGamepadMappingResolver resolver);

  /**
   * Removes a previously added mapping resolver from the chain.
   *
   * @param resolver The resolver to remove.
   */
  void removeMappingResolver(@NotNull FlixelGamepadMappingResolver resolver);

  /**
   * Returns the cached {@link FlixelGamepadDevice} for a slot if the game previously called
   * {@link #ensureDevice(int)}.
   *
   * @param id Slot id.
   * @return Cached device, or {@code null}.
   */
  @Nullable
  FlixelGamepadDevice getById(int id);

  /**
   * Ensures a {@link FlixelGamepadDevice} exists for the given slot. At most one instance is
   * created per id for the lifetime of this manager (until {@link #reset()}).
   *
   * @param id Slot id.
   * @return Non-null device facade.
   * @throws IllegalArgumentException If {@code id} is not between {@code 0} and {@link #MAX_GAMEPADS} - 1.
   */
  @NotNull
  FlixelGamepadDevice ensureDevice(int id);

  /**
   * First slot with any button beyond dead zone or analog movement this frame, or {@code -1}.
   *
   * @return Active id, or {@code -1} when none.
   */
  int getFirstActiveGamepadId();

  /**
   * Returns a device for {@link #getFirstActiveGamepadId()} only when that slot was already
   * {@linkplain #ensureDevice(int) ensured}.
   *
   * @return Device, or {@code null}.
   */
  @Nullable
  FlixelGamepadDevice getFirstActiveGamepad();

  /**
   * Writes active slot ids in order to {@code reuseOut[0 .. count-1]}.
   *
   * @param reuseOut Caller buffer; length should be at least {@link #MAX_GAMEPADS}.
   * @return Number of ids written.
   */
  int getActiveGamepadIds(int @Nullable [] reuseOut);

  /**
   * Fills {@code reuseOut} with {@link FlixelGamepadDevice} instances that were previously ensured
   * and are still connected.
   *
   * @param reuseOut Caller buffer.
   * @return Number of entries written.
   */
  int getActiveGamepads(@Nullable FlixelGamepadDevice[] reuseOut);

  /**
   * Returns {@code true} when any active gamepad currently holds the given button.
   *
   * @param button A logical button token from {@link FlixelGamepadButton}, such as
   *     {@link FlixelGamepadButton#A}.
   * @return {@code true} when at least one gamepad is pressing the button this frame.
   */
  boolean anyPressed(@NotNull FlixelGamepadButton button);

  /**
   * Returns {@code true} when any active gamepad first pressed the given button this frame.
   *
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} when at least one gamepad transitioned to pressed this frame.
   */
  boolean anyJustPressed(@NotNull FlixelGamepadButton button);

  /**
   * Returns {@code true} when any active gamepad released the given button this frame.
   *
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} when at least one gamepad transitioned to released this frame.
   */
  boolean anyJustReleased(@NotNull FlixelGamepadButton button);

  /**
   * Returns {@code true} when any active gamepad has a button pressed or an analog input beyond
   * the dead zone this frame.
   *
   * @return {@code true} when at least one gamepad is producing input.
   */
  boolean anyInput();

  /**
   * Returns {@code true} when any active gamepad is moving a left or right stick horizontally
   * beyond the dead zone this frame.
   *
   * @return {@code true} when at least one gamepad has horizontal stick movement.
   */
  boolean anyMovedXAxis();

  /**
   * Returns {@code true} when any active gamepad is moving a left or right stick vertically beyond
   * the dead zone this frame.
   *
   * @return {@code true} when at least one gamepad has vertical stick movement.
   */
  boolean anyMovedYAxis();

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
  boolean pressed(int gamepadId, @NotNull FlixelGamepadButton button);

  /**
   * Returns {@code true} when the given slot first pressed the button this frame (was not pressed
   * last frame).
   *
   * @param gamepadId Slot index.
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} on the first frame the button is pressed.
   */
  boolean justPressed(int gamepadId, @NotNull FlixelGamepadButton button);

  /**
   * Returns {@code true} when the given slot released the button this frame (was pressed last
   * frame, not pressed now).
   *
   * @param gamepadId Slot index.
   * @param button A logical button token from {@link FlixelGamepadButton}.
   * @return {@code true} on the first frame the button is no longer pressed.
   */
  boolean justReleased(int gamepadId, @NotNull FlixelGamepadButton button);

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
  FlixelGamepadButton firstPressed(int gamepadId);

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
  FlixelGamepadButton firstJustPressed(int gamepadId);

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
  FlixelGamepadButton firstJustReleased(int gamepadId);

  /**
   * Returns the current value of a logical axis on the given slot, after applying the global dead
   * zone. Returns {@code 0f} when the value is within the dead zone or the slot is out of range.
   *
   * @param gamepadId Slot index.
   * @param axis A logical axis token from {@link FlixelGamepadAxis}, such as
   *     {@link FlixelGamepadAxis#LEFT_X}.
   * @return Axis value in the range {@code [-1, 1]}, or {@code 0f} when inactive.
   */
  float getAxis(int gamepadId, @NotNull FlixelGamepadAxis axis);

  /**
   * Model detected for the given slot the last time the slot was (re)bound.
   *
   * @param gamepadId Slot index.
   * @return Detected model, or {@link FlixelGamepadModel#UNKNOWN} when out of range or unrecognized.
   */
  @NotNull
  FlixelGamepadModel getModel(int gamepadId);

  /**
   * Returns whether the gamepad in the given slot reports vibration support.
   *
   * @param slot Slot index.
   * @return {@code true} when the system is enabled, the slot is in range, and the hardware
   *     reports haptics capability.
   */
  boolean canVibrate(int slot);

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
  void vibrate(int slot, float durationSecs);

  /**
   * Vibrates the gamepad in the given slot at the given intensity on both motors.
   *
   * @param slot Slot index.
   * @param intensity Motor strength in the range {@code [0, 1]}.
   * @param durationSecs How long to vibrate in seconds.
   */
  void vibrate(int slot, float intensity, float durationSecs);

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
  void vibrate(int slot, float leftIntensity, float rightIntensity, float durationSecs);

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
  float getTriggerL(int gamepadId);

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
  float getTriggerR(int gamepadId);

  /**
   * Stops any active vibration on the gamepad in the given slot immediately.
   *
   * @param slot Slot index.
   */
  void stopVibration(int slot);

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
  FlixelGamepad gamepadAt(int slot);

  /**
   * Returns the resolved {@link FlixelGamepadMapping} for the given slot, or {@code null} when
   * none. Useful for resolver implementations and advanced diagnostics.
   *
   * @param slot Slot index.
   * @return The mapping for that slot, or {@code null} when the slot is empty.
   */
  @Nullable
  FlixelGamepadMapping mappingAt(int slot);

  /**
   * Returns whether a gamepad is connected to the given slot this frame.
   *
   * @param gamepadId The slot index.
   * @return {@code true} if the slot is in use by a connected gamepad.
   */
  boolean isConnected(int gamepadId);

  /**
   * Installs the platform's gamepad source. Each backend launcher installs one automatically at
   * startup. Until then the manager sees no gamepads and reports zero active slots.
   *
   * <p>The manager enumerates the source every frame, so a newly installed provider is picked up
   * on the next {@link #update()} without any extra wiring.
   *
   * @param provider Non-null gamepad source.
   * @throws NullPointerException If {@code provider} is {@code null}.
   */
  void setGamepadProvider(@NotNull FlixelGamepadProvider provider);

  /**
   * Returns how many gamepads are mapped to slots {@code 0} up to {@code getNumActiveGamepads() - 1} this frame.
   *
   * @return The number of active gamepad slots.
   */
  int getNumActiveGamepads();

  /**
   * Returns the analog dead zone applied to every axis read.
   *
   * @return The dead zone, or {@code null} when only exact zero input reads as zero.
   */
  @Nullable
  Float getGlobalDeadZone();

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
  void setGlobalDeadZone(@Nullable Float globalDeadZone);

  /**
   * Returns the signal dispatched when a gamepad connects.
   *
   * <p>The event object is reused, so do not keep it past the callback. Add listeners after the game starts,
   * because the no-op manager that {@code Flixel.gamepads} holds before then never dispatches.
   *
   * @return The connect signal.
   */
  @NotNull
  FlixelSignal<GamepadConnectedEvent> getDeviceConnected();

  /**
   * Returns the signal dispatched when a gamepad disconnects.
   *
   * <p>The event object is reused, so do not keep it past the callback. Add listeners after the game starts,
   * because the no-op manager that {@code Flixel.gamepads} holds before then never dispatches.
   *
   * @return The disconnect signal.
   */
  @NotNull
  FlixelSignal<GamepadDisconnectedEvent> getDeviceDisconnected();

  /**
   * Returns whether the gamepad system is active.
   *
   * @return {@code true} if gamepads are polled; when {@code false}, every query reports inactive state.
   */
  boolean isEnabled();

  /**
   * Turns the gamepad system on or off.
   *
   * <p>While it is off, no hardware is polled and every query reports inactive state.
   *
   * @param enabled {@code true} to poll gamepads, {@code false} to skip them.
   */
  void setEnabled(boolean enabled);

  /** Mutable payload reused for {@link #getDeviceConnected()}; do not retain past the callback. */
  final class GamepadConnectedEvent {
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
  final class GamepadDisconnectedEvent {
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
