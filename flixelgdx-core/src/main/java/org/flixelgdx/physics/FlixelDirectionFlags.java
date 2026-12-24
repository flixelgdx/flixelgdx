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

package org.flixelgdx.physics;

/**
 * Bit flags for collision and touch sides.
 */
public final class FlixelDirectionFlags {

  // Facing flags.
  public static final int NONE = 0x0000;
  public static final int LEFT = 0x0001;
  public static final int RIGHT = 0x0010;
  public static final int UP = 0x0100;
  public static final int DOWN = 0x1000;
  public static final int ANY = LEFT | RIGHT | UP | DOWN;

  // Collision flags.
  public static final int FLOOR = DOWN;
  public static final int CEILING = UP;
  public static final int WALL = LEFT | RIGHT;

  private FlixelDirectionFlags() {}
}
