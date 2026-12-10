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
package org.flixelgdx.backend;

/**
 * Describes whether the device is running on battery power or plugged in.
 *
 * <p>Read it with {@link FlixelHostIntegration#getBatteryState() Flixel.host.getBatteryState()}. Pair it
 * with {@link FlixelHostIntegration#getBatteryLevel()} to decide, for example, whether to lower the frame
 * rate when the player is unplugged.
 *
 * @see FlixelHostIntegration#getBatteryState()
 */
public enum FlixelBatteryState {

  /** The platform cannot report the power state. */
  UNKNOWN,

  /** The device has no battery and runs from wall power, like most desktop computers. */
  NO_BATTERY,

  /** The device is running on its battery and is not plugged in. */
  DISCHARGING,

  /** The device is plugged in and its battery is charging. */
  CHARGING,

  /** The device is plugged in and its battery is full. */
  CHARGED
}
