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
package org.flixelgdx.input.mouse;

/**
 * Mouse button codes for {@link FlixelMouseInputManager}, which are its button codes as an input
 * device.
 *
 * <p>These are plain integer constants so they cost nothing and read clearly at the call site, for
 * example {@code Flixel.mouse.pressed(FlixelMouseButton.LEFT)}.
 */
public final class FlixelMouseButton {

  /** The primary (usually left) mouse button. */
  public static final int LEFT = 0;

  /** The secondary (usually right) mouse button. */
  public static final int RIGHT = 1;

  /** The middle mouse button, typically the scroll-wheel click. */
  public static final int MIDDLE = 2;

  /** The "back" side button found on many mice. */
  public static final int BACK = 3;

  /** The "forward" side button found on many mice. */
  public static final int FORWARD = 4;

  /** How many mouse buttons there are; button codes run from {@code 0} to {@code COUNT - 1}. */
  public static final int COUNT = 5;

  private static final String[] NAMES = { "Left", "Right", "Middle", "Back", "Forward" };

  private FlixelMouseButton() {}

  /**
   * Returns the readable name of a mouse button, for menus and tools.
   *
   * @param button The button code, such as {@link #LEFT}.
   * @return The name, such as {@code "Left"}, or {@code null} for a code that is not a mouse button.
   */
  public static String toString(int button) {
    return button >= 0 && button < COUNT ? NAMES[button] : null;
  }
}
