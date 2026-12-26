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

import java.util.Arrays;

/**
 * Tracks the analog values of one input device, such as sticks, triggers, knobs, and sliders.
 *
 * <p>This is the analog partner of {@link FlixelButtonStates}. Each axis holds one number, usually
 * from {@code -1} to {@code 1} for a stick or {@code 0} to {@code 1} for a trigger or knob, and this
 * class remembers last frame's value too, so the game can ask how far an axis moved. Think of a
 * mixing desk: each fader has a position, and the class notes where every fader was at the end of
 * the last frame.
 *
 * <p>Axes are numbered from {@code 0} to {@link #getCount()} minus one. A device with no axes uses a
 * count of {@code 0}. A code outside the range always reads as {@code 0}, and setting it does
 * nothing.
 *
 * <h2>Dead zone</h2>
 *
 * <p>Real sticks rarely rest at exactly zero. Any value whose size is below the
 * {@linkplain #setDeadZone(float) dead zone} reads as {@code 0} through {@link #get(int)} and
 * {@link #getDelta(int)}, so a resting stick does not make a character drift. {@link #getRaw(int)}
 * always returns the value as the device reported it.
 *
 * <p>Example of a device with one knob:
 *
 * <pre>{@code
 * FlixelAxisStates axes = new FlixelAxisStates(1);
 * axes.setDeadZone(0.05f);
 *
 * // Each frame, before the game updates:
 * axes.set(0, hardware.readKnob());
 *
 * // In game code:
 * music.setVolume(axes.get(0));
 *
 * // At the end of the frame:
 * axes.endFrame();
 * }</pre>
 *
 * <p>No method allocates, so this is safe to use every frame. It is not thread-safe: use it from the
 * game's main thread only.
 */
public class FlixelAxisStates {

  private final float[] current;
  private final float[] previous;

  private float deadZone;

  /**
   * Creates the states for a device with the given number of axes, all at {@code 0}.
   *
   * @param count How many axes the device has. May be {@code 0}.
   * @throws IllegalArgumentException If {@code count} is negative.
   */
  public FlixelAxisStates(int count) {
    if (count < 0) {
      throw new IllegalArgumentException("The axis count cannot be negative, but it was " + count + ".");
    }
    current = new float[count];
    previous = new float[count];
  }

  /**
   * Records an axis's new value.
   *
   * @param code The axis.
   * @param value The new value. A value that is not a finite number is ignored.
   * @return {@code true} when the value the game reads through {@link #get(int)} changed.
   */
  public boolean set(int code, float value) {
    if (!isValid(code) || !Float.isFinite(value)) {
      return false;
    }
    float before = get(code);
    current[code] = value;
    return get(code) != before;
  }

  /**
   * Returns an axis's value, or {@code 0} while it is inside the dead zone.
   *
   * @param code The axis.
   * @return The value, or {@code 0} for a code out of range.
   */
  public float get(int code) {
    return isValid(code) ? applyDeadZone(current[code]) : 0f;
  }

  /**
   * Returns an axis's value exactly as the device reported it, ignoring the dead zone.
   *
   * @param code The axis.
   * @return The raw value, or {@code 0} for a code out of range.
   */
  public float getRaw(int code) {
    return isValid(code) ? current[code] : 0f;
  }

  /**
   * Returns the value an axis had at the end of the last frame, with the dead zone applied.
   *
   * @param code The axis.
   * @return Last frame's value, or {@code 0} for a code out of range.
   */
  public float getPrevious(int code) {
    return isValid(code) ? applyDeadZone(previous[code]) : 0f;
  }

  /**
   * Returns how far an axis moved since the end of the last frame, with the dead zone applied to
   * both values.
   *
   * @param code The axis.
   * @return This frame's value minus last frame's value.
   */
  public float getDelta(int code) {
    return get(code) - getPrevious(code);
  }

  /**
   * Returns whether a code names one of this device's axes.
   *
   * @param code The code to check.
   * @return {@code true} when {@code code} is between {@code 0} and {@link #getCount()} minus one.
   */
  public boolean isValid(int code) {
    return code >= 0 && code < current.length;
  }

  /** Remembers this frame's values for the next frame's {@link #getDelta(int)}. Call it once at the end of every frame. */
  public void endFrame() {
    System.arraycopy(current, 0, previous, 0, current.length);
  }

  /** Sets every axis back to {@code 0}, now and for last frame. */
  public void clear() {
    Arrays.fill(current, 0f);
    Arrays.fill(previous, 0f);
  }

  private float applyDeadZone(float value) {
    return Math.abs(value) < deadZone ? 0f : value;
  }

  /**
   * Sets the size below which a value reads as {@code 0}.
   *
   * @param deadZone The dead zone, from {@code 0} (off) up. Negative values and values that are not
   *     finite numbers count as {@code 0}.
   */
  public void setDeadZone(float deadZone) {
    this.deadZone = Float.isFinite(deadZone) && deadZone > 0f ? deadZone : 0f;
  }

  /**
   * Returns how many axes the device has.
   *
   * @return The axis count given to the constructor.
   */
  public int getCount() {
    return current.length;
  }

  public float getDeadZone() {
    return deadZone;
  }
}
