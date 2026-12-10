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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelLaunchArgsTest {

  @Test
  void parsesOptionsWithValues() {
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("--level=3", "--name=Player One");
    assertEquals("3", args.get("level"));
    assertEquals("Player One", args.get("name"));
    assertTrue(args.has("level"));
  }

  @Test
  void aBareOptionMeansTrue() {
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("--fullscreen");
    assertEquals("true", args.get("fullscreen"));
  }

  @Test
  void anOptionMayHaveAnEmptyValue() {
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("--title=");
    assertTrue(args.has("title"));
    assertEquals("", args.get("title"));
  }

  @Test
  void onlyTheFirstEqualsSignSplitsTheOption() {
    assertEquals("a=b", FlixelLaunchArgs.parse("--expr=a=b").get("expr"));
  }

  @Test
  void otherArgumentsArePositional() {
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("save1.json", "-v", "--=x", "--level=2", "other");
    assertEquals(4, args.getPositionalCount());
    assertEquals("save1.json", args.getPositional(0));
    assertEquals("-v", args.getPositional(1));
    assertEquals("--=x", args.getPositional(2));
    assertEquals("other", args.getPositional(3));
    assertEquals("2", args.get("level"));
  }

  @Test
  void aLoneDoubleDashEndsTheOptions() {
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("--a", "--", "--b", "c");
    assertTrue(args.has("a"));
    assertFalse(args.has("b"));
    assertEquals(2, args.getPositionalCount());
    assertEquals("--b", args.getPositional(0));
    assertEquals("c", args.getPositional(1));
  }

  @Test
  void theLastValueOfARepeatedOptionWins() {
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("--level=1", "--other", "--level=5");
    assertEquals("5", args.get("level"));
    assertEquals(2, args.getKeys().getSize());
    assertEquals("level", args.getKeys().get(0));
    assertEquals("other", args.getKeys().get(1));
  }

  @Test
  void nullInputAndNullEntriesAreSkipped() {
    assertEquals(0, FlixelLaunchArgs.parse((String[]) null).getPositionalCount());
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("a", null, "--b");
    assertEquals(1, args.getPositionalCount());
    assertTrue(args.has("b"));
  }

  @Test
  void getWithFallbackReturnsTheFallbackOnlyWhenMissing() {
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("--level=3");
    assertEquals("3", args.get("level", "1"));
    assertEquals("1", args.get("missing", "1"));
    assertNull(args.get("missing"));
    assertFalse(args.has("missing"));
  }

  @Test
  void aMissingPositionalThrows() {
    FlixelLaunchArgs args = FlixelLaunchArgs.parse("only");
    assertThrows(IndexOutOfBoundsException.class, () -> args.getPositional(1));
    assertThrows(IndexOutOfBoundsException.class, () -> args.getPositional(-1));
  }

  @Test
  void theEmptyArgsHaveNothing() {
    assertEquals(0, FlixelLaunchArgs.EMPTY.getPositionalCount());
    assertTrue(FlixelLaunchArgs.EMPTY.getKeys().isEmpty());
  }

  @Test
  void theBuilderCollectsOptionsAndPositionals() {
    FlixelLaunchArgs args = new FlixelLaunchArgs.Builder().put("level", "3").addPositional("file").build();
    assertEquals("3", args.get("level"));
    assertEquals("file", args.getPositional(0));
  }

  @Test
  void aBuiltResultDoesNotChangeWhenTheBuilderIsReused() {
    FlixelLaunchArgs.Builder builder = new FlixelLaunchArgs.Builder().put("a", "1");
    FlixelLaunchArgs first = builder.build();
    builder.put("b", "2").addPositional("x");
    FlixelLaunchArgs second = builder.build();
    assertFalse(first.has("b"));
    assertEquals(0, first.getPositionalCount());
    assertFalse(second.has("a"));
    assertTrue(second.has("b"));
  }

  @Test
  void theBuilderRejectsNulls() {
    FlixelLaunchArgs.Builder builder = new FlixelLaunchArgs.Builder();
    assertThrows(NullPointerException.class, () -> builder.put(null, "v"));
    assertThrows(NullPointerException.class, () -> builder.put("k", null));
    assertThrows(NullPointerException.class, () -> builder.addPositional(null));
  }

  @Test
  void theDefaultRuntimeHasEmptyLaunchArgs() {
    assertSame(FlixelLaunchArgs.EMPTY, FlixelNoopRuntimeDevice.INSTANCE.getLaunchArgs());
  }
}
