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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlixelGamepadAxisTest {

  @Test
  void ofReturnsTheBuiltInConstantForItsId() {
    assertSame(FlixelGamepadAxis.LEFT_X, FlixelGamepadAxis.of("LeftX"));
    assertEquals("LeftX", FlixelGamepadAxis.LEFT_X.getId());
  }

  @Test
  void ofInternsCustomIds() {
    FlixelGamepadAxis first = FlixelGamepadAxis.of(new String("CustomFlixelGamepadAxis"));
    FlixelGamepadAxis second = FlixelGamepadAxis.of(new String("CustomFlixelGamepadAxis"));
    assertSame(first, second);
    assertEquals("CustomFlixelGamepadAxis", first.getId());
  }

  @Test
  void differentIdsGiveDifferentInstances() {
    assertNotSame(FlixelGamepadAxis.of("FirstFlixelGamepadAxis"), FlixelGamepadAxis.of("SecondFlixelGamepadAxis"));
  }

  @Test
  void ofRejectsNull() {
    assertThrows(NullPointerException.class, () -> FlixelGamepadAxis.of(null));
  }
}
