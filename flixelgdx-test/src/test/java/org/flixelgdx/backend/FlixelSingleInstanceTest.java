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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelSingleInstanceTest {

  @Test
  void checkIdAcceptsANormalId() {
    assertDoesNotThrow(() -> FlixelSingleInstance.checkId("com.example.game"));
  }

  @Test
  void checkIdRejectsNullAndBlank() {
    assertThrows(NullPointerException.class, () -> FlixelSingleInstance.checkId(null));
    assertThrows(IllegalArgumentException.class, () -> FlixelSingleInstance.checkId(""));
    assertThrows(IllegalArgumentException.class, () -> FlixelSingleInstance.checkId("   "));
  }

  @Test
  void toFileNameKeepsSafeCharactersAndReplacesTheRest() {
    assertEquals("com.example_My_Game", FlixelSingleInstance.toFileName("com.example/My Game"));
    assertEquals("a-b_c.1", FlixelSingleInstance.toFileName("a-b_c.1"));
    assertEquals("x", FlixelSingleInstance.toFileName("  x  "));
  }

  @Test
  void toFileNameRejectsBlank() {
    assertThrows(IllegalArgumentException.class, () -> FlixelSingleInstance.toFileName(" "));
  }

  @Test
  void toArgsWritesOptionsThenPositionals() {
    FlixelLaunchArgs args = new FlixelLaunchArgs.Builder().put("level", "3").addPositional("save.json").build();
    assertArrayEquals(new String[] { "--level=3", "--", "save.json" }, FlixelSingleInstance.toArgs(args));
  }

  @Test
  void toArgsRoundTripsThroughParse() {
    FlixelLaunchArgs original = FlixelLaunchArgs.parse("--level=3", "--fullscreen", "--title=", "file", "--", "--odd");
    FlixelLaunchArgs copy = FlixelLaunchArgs.parse(FlixelSingleInstance.toArgs(original));
    assertEquals("3", copy.get("level"));
    assertEquals("true", copy.get("fullscreen"));
    assertEquals("", copy.get("title"));
    assertEquals(2, copy.getPositionalCount());
    assertEquals("file", copy.getPositional(0));
    assertEquals("--odd", copy.getPositional(1));
  }

  @Test
  void toArgsRejectsNull() {
    assertThrows(NullPointerException.class, () -> FlixelSingleInstance.toArgs(null));
  }

  @Test
  void theDefaultRuntimeIsAlwaysTheOnlyCopy() {
    assertTrue(FlixelNoopRuntimeDevice.INSTANCE.requestSingleInstance("com.example.game"));
    assertThrows(IllegalArgumentException.class, () -> FlixelNoopRuntimeDevice.INSTANCE.requestSingleInstance(" "));
  }

  @Test
  void theDefaultSecondLaunchSignalIsTheNoopOne() {
    FlixelRuntimeDevice device = new FlixelRuntimeDevice() {
    };
    assertSame(FlixelNoopRuntimeDevice.INSTANCE.onSecondLaunch(), device.onSecondLaunch());
  }
}
