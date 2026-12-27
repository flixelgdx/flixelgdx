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

import org.jetbrains.annotations.NotNull;

/**
 * Hears input the moment it happens, from one {@link FlixelInputDevice} or from every device at
 * once.
 *
 * <p>Polling asks "is this button down?" once a frame; a listener is told "this button just went
 * down" right away. Listen when the order or timing of events matters, such as a text box reading
 * typed characters or a rebinding screen waiting for the next button. Every method does nothing by
 * default, so implement only the ones you need.
 *
 * <p>Add a listener to one device with {@link FlixelInputDevice#addListener(FlixelInputListener)},
 * or to every device with {@link FlixelInputs#addListener(FlixelInputListener)}. A device tells its
 * own listeners first, then the shared ones. Listeners run on the game thread.
 *
 * <p>Example of a rebinding screen that waits for any button on any device:
 *
 * <pre>{@code
 * FlixelInputListener waiter = new FlixelInputListener() {
 *   @Override
 *   public void buttonDown(FlixelInputDevice device, int code) {
 *     bind(device, code);
 *     Flixel.inputs.removeListener(this);
 *   }
 * };
 * Flixel.inputs.addListener(waiter);
 * }</pre>
 */
public interface FlixelInputListener {

  /**
   * Called when a button goes down.
   *
   * @param device The device the button belongs to.
   * @param code The button code.
   */
  default void buttonDown(@NotNull FlixelInputDevice device, int code) {}

  /**
   * Called when a button goes up.
   *
   * @param device The device the button belongs to.
   * @param code The button code.
   */
  default void buttonUp(@NotNull FlixelInputDevice device, int code) {}

  /**
   * Called while a held button repeats, the way a held key repeats while typing. Only devices that
   * repeat, such as the keyboard, call it.
   *
   * @param device The device the button belongs to.
   * @param code The button code.
   */
  default void buttonRepeated(@NotNull FlixelInputDevice device, int code) {}

  /**
   * Called when the value of an axis changes.
   *
   * @param device The device the axis belongs to.
   * @param code The axis code.
   * @param value The new value, after the device's dead zone.
   */
  default void axisMoved(@NotNull FlixelInputDevice device, int code, float value) {}

  /**
   * Called when a character is typed, for text entry. Text only arrives while
   * {@link FlixelInputs#startTextInput()} is active on platforms that need it.
   *
   * @param device The device the character came from.
   * @param character The typed character.
   */
  default void textTyped(@NotNull FlixelInputDevice device, char character) {}
}
