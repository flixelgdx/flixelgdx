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
 * Receives analog value changes, such as a stick, trigger, knob, or slider moving, from any input
 * device.
 *
 * <p>This is the analog partner of {@link FlixelButtonListener}. It is called only when the value
 * the game would read changes, so a stick resting inside its dead zone stays quiet.
 *
 * <p>Example:
 *
 * <pre>{@code
 * mixer.addAxisListener((device, code, value) -> music.setVolume(value));
 * }</pre>
 *
 * <p>Calls arrive on the game's main thread, while the device updates near the start of a frame.
 *
 * @see FlixelDeviceInputManager#addAxisListener(FlixelAxisListener)
 */
@FunctionalInterface
public interface FlixelAxisListener {

  /**
   * Called when an axis moves.
   *
   * @param device The device the axis belongs to.
   * @param code The axis, numbered the way that device numbers its axes.
   * @param value The new value, with the device's dead zone applied.
   */
  void axisMoved(FlixelDeviceInputManager device, int code, float value);
}
