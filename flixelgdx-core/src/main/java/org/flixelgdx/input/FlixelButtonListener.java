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

/**
 * Receives button presses and releases from any input device.
 *
 * <p>This is the universal listener: it works the same for the keyboard, the mouse, a gamepad slot,
 * and devices you write yourself, because every one of them reports buttons as plain numbers. Each
 * call names the device that sent it, so one listener can watch several devices and tell them apart
 * with {@code device == myPad}. Every method has a do-nothing default, so an implementation only
 * overrides what it needs.
 *
 * <p>Devices with richer events keep their own listeners on top of this one, such as
 * {@link FlixelKeyboardListener} for typed text and {@link FlixelMouseListener} for pointer
 * positions.
 *
 * <p>Example - flash the screen when any button of a custom drum pad is hit:
 *
 * <pre>{@code
 * drumPad.addButtonListener(new FlixelButtonListener() {
 *   @Override
 *   public void buttonDown(FlixelDeviceInputManager device, int code) {
 *     Flixel.cameras.first().flash();
 *   }
 * });
 * }</pre>
 *
 * <p>Calls arrive on the game's main thread, while the device updates near the start of a frame.
 *
 * @see FlixelDeviceInputManager#addButtonListener(FlixelButtonListener)
 * @see FlixelAxisListener
 */
public interface FlixelButtonListener {

  /**
   * Called when a button goes down.
   *
   * @param device The device the button belongs to.
   * @param code The button, numbered the way that device numbers its buttons.
   */
  default void buttonDown(FlixelDeviceInputManager device, int code) {}

  /**
   * Called when a button comes up.
   *
   * @param device The device the button belongs to.
   * @param code The button, numbered the way that device numbers its buttons.
   */
  default void buttonUp(FlixelDeviceInputManager device, int code) {}
}
