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
package org.flixelgdx.functional;

import org.flixelgdx.FlixelSprite;

/**
 * Something that can apply antialiasing on itself.
 *
 * @see FlixelSprite
 */
public interface FlixelAntialiasable {

  /**
   * Returns whether antialiasing is currently applied on {@code this} object.
   *
   * @return {@code true} if antialiasing is active, {@code false} otherwise.
   */
  boolean isAntialiasing();

  /**
   * Applies antialiasing to {@code this} object.
   *
   * @param antialiasing Whether antialiasing should be applied.
   */
  void setAntialiasing(boolean antialiasing);

  /**
   * Flips antialiasing on and off, depending on the current value.
   */
  void toggleAntialiasing();
}
