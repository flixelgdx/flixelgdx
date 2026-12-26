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
package org.flixelgdx.input;

import org.flixelgdx.input.action.FlixelDigitalBinding;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An input device the game can read the same way as any other: a set of numbered buttons and a set
 * of numbered axes.
 *
 * <p>The keyboard, the mouse, each gamepad slot, and devices you add yourself (a MIDI pad, a dance
 * mat, an arcade board on a serial port, a motion sensor) all share this shape. Because of that, one
 * {@link FlixelButtonListener} can hear any of them, an input action can bind to any of them through
 * {@link FlixelDigitalBinding#button(FlixelDeviceInputManager, int)}, and the remote debugger can
 * list and press their buttons without knowing what they are. Think of every device as a panel of
 * numbered switches and dials: the numbers mean something different on each panel, but you read
 * them all the same way.
 *
 * <p>Richer devices add their own extras on top. The keyboard also reports typed text, and the mouse
 * also reports a pointer position, through their own interfaces.
 *
 * <p>To write a device, extend {@link FlixelBaseDeviceInputManager}, which does all the bookkeeping,
 * instead of implementing this interface directly.
 *
 * <p>All methods must be called from the game's main thread.
 *
 * @see FlixelBaseDeviceInputManager
 * @see FlixelButtonStates
 * @see FlixelAxisStates
 */
public interface FlixelDeviceInputManager extends FlixelInputManager {

  /**
   * Returns the device's name, which must be unique among the game's devices. The debugger shows it,
   * and code can look the device up by it.
   *
   * @return The device's name, for example {@code "flixel.keys"} or {@code "midi"}.
   */
  @NotNull
  @Override
  String getName();

  /**
   * Returns how many buttons the device has. Buttons are numbered from {@code 0} to this count minus
   * one.
   *
   * @return The number of buttons.
   */
  int getButtonCount();

  /**
   * Returns how many axes the device has. Axes are numbered from {@code 0} to this count minus one.
   *
   * @return The number of axes, which may be {@code 0}.
   */
  default int getAxisCount() {
    return 0;
  }

  /**
   * Returns whether the device is plugged in and reporting. A device that is not connected reports
   * every button as released and every axis as {@code 0}.
   *
   * @return {@code true} by default.
   */
  default boolean isConnected() {
    return true;
  }

  /**
   * Returns whether a button is held.
   *
   * @param code The button.
   * @return {@code true} when the button is held, the device is enabled, and the button is not
   *     hidden from the game.
   */
  boolean pressed(int code);

  /**
   * Returns whether a button went down this frame.
   *
   * @param code The button.
   * @return {@code true} when the button was just pressed and the game may see it.
   */
  boolean justPressed(int code);

  /**
   * Returns whether a button came up this frame.
   *
   * @param code The button.
   * @return {@code true} when the button was just released and the game may see it.
   */
  boolean justReleased(int code);

  /**
   * Returns an axis's value.
   *
   * @param code The axis.
   * @return The value with the device's dead zone applied, or {@code 0} when the device is disabled
   *     or the code is out of range.
   */
  default float getAxis(int code) {
    return 0f;
  }

  /**
   * Returns a readable name for a button, for tools such as the debugger.
   *
   * @param code The button.
   * @return The name, for example {@code "SPACE"}, or {@code null} when the button has none.
   */
  @Nullable
  default String getButtonName(int code) {
    return null;
  }

  /**
   * Returns a readable name for an axis, for tools such as the debugger.
   *
   * @param code The axis.
   * @return The name, for example {@code "LeftX"}, or {@code null} when the axis has none.
   */
  @Nullable
  default String getAxisName(int code) {
    return null;
  }

  /**
   * Finds a button by its {@linkplain #getButtonName(int) name}.
   *
   * @param name The name to look for. Case matters.
   * @return The button's code, or {@code -1} when no button has that name.
   */
  default int findButton(@NotNull String name) {
    for (int i = 0, n = getButtonCount(); i < n; i++) {
      if (name.equals(getButtonName(i))) {
        return i;
      }
    }
    return -1;
  }

  /**
   * Presses or releases a button on the player's behalf, as if the device had reported it.
   *
   * <p>This is for tools that drive the game, such as the remote debugger. An injected button is
   * never hidden from the game, and it stays held until it is injected up or
   * {@link #releaseInjected()} runs, even when the real device reports it as released.
   *
   * @param code The button. A code out of range is ignored.
   * @param down {@code true} to press, {@code false} to release.
   */
  void injectButton(int code, boolean down);

  /**
   * Moves an axis on the player's behalf, as if the device had reported it. The value lasts until
   * the device reports a new one.
   *
   * @param code The axis. A code out of range is ignored.
   * @param value The new value.
   */
  default void injectAxis(int code, float value) {}

  /** Releases every button that {@link #injectButton(int, boolean)} is holding. */
  void releaseInjected();

  /**
   * Returns whether a button is being held through {@link #injectButton(int, boolean)}.
   *
   * @param code The button.
   * @return {@code true} when a tool is holding the button.
   */
  boolean isInjected(int code);

  /**
   * Starts sending this device's button events to a listener. Adding the same listener twice does
   * nothing.
   *
   * @param listener The listener.
   */
  void addButtonListener(@NotNull FlixelButtonListener listener);

  /**
   * Stops sending this device's button events to a listener.
   *
   * @param listener The listener.
   */
  void removeButtonListener(@NotNull FlixelButtonListener listener);

  /**
   * Starts sending this device's axis events to a listener. Adding the same listener twice does
   * nothing.
   *
   * @param listener The listener.
   */
  void addAxisListener(@NotNull FlixelAxisListener listener);

  /**
   * Stops sending this device's axis events to a listener.
   *
   * @param listener The listener.
   */
  void removeAxisListener(@NotNull FlixelAxisListener listener);

  /**
   * Returns whether the device reports input. A disabled device reports every button as released
   * and every axis as {@code 0}, but it keeps tracking the hardware so nothing is stale when it is
   * enabled again.
   *
   * @return {@code true} when the device is enabled.
   */
  boolean isEnabled();

  /**
   * Turns the device's input on or off.
   *
   * @param enabled {@code true} to report input, {@code false} to report nothing.
   */
  void setEnabled(boolean enabled);
}
