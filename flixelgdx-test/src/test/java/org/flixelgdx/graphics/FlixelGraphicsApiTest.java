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
package org.flixelgdx.graphics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlixelGraphicsApiTest {

  @Test
  void ofReturnsTheBuiltInConstantForItsId() {
    assertSame(FlixelGraphicsApi.OPENGL, FlixelGraphicsApi.of("OpenGL"));
    assertEquals("OpenGL", FlixelGraphicsApi.OPENGL.getId());
  }

  @Test
  void ofInternsCustomIds() {
    FlixelGraphicsApi first = FlixelGraphicsApi.of(new String("CustomFlixelGraphicsApi"));
    FlixelGraphicsApi second = FlixelGraphicsApi.of(new String("CustomFlixelGraphicsApi"));
    assertSame(first, second);
    assertEquals("CustomFlixelGraphicsApi", first.getId());
  }

  @Test
  void differentIdsGiveDifferentInstances() {
    assertNotSame(FlixelGraphicsApi.of("FirstFlixelGraphicsApi"), FlixelGraphicsApi.of("SecondFlixelGraphicsApi"));
  }

  @Test
  void ofRejectsNull() {
    assertThrows(NullPointerException.class, () -> FlixelGraphicsApi.of(null));
  }
}
