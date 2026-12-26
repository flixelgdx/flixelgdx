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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAxisStatesTest {

  @Test
  void rejectsANegativeCountButAllowsZero() {
    assertThrows(IllegalArgumentException.class, () -> new FlixelAxisStates(-1));
    assertEquals(0, new FlixelAxisStates(0).getCount());
  }

  @Test
  void setStoresTheValueAndReportsChanges() {
    FlixelAxisStates axes = new FlixelAxisStates(2);
    assertTrue(axes.set(1, 0.5f));
    assertEquals(0.5f, axes.get(1));
    assertFalse(axes.set(1, 0.5f));
  }

  @Test
  void nonFiniteAndOutOfRangeValuesAreIgnored() {
    FlixelAxisStates axes = new FlixelAxisStates(1);
    assertFalse(axes.set(0, Float.NaN));
    assertFalse(axes.set(0, Float.POSITIVE_INFINITY));
    assertFalse(axes.set(3, 1f));
    assertEquals(0f, axes.get(3));
    assertEquals(0f, axes.getRaw(-1));
    assertEquals(0f, axes.getPrevious(3));
    assertFalse(axes.isValid(1));
  }

  @Test
  void deadZoneHidesSmallValuesButNotRaw() {
    FlixelAxisStates axes = new FlixelAxisStates(1);
    axes.setDeadZone(0.2f);
    assertFalse(axes.set(0, 0.1f));
    assertEquals(0f, axes.get(0));
    assertEquals(0.1f, axes.getRaw(0));
    assertTrue(axes.set(0, -0.6f));
    assertEquals(-0.6f, axes.get(0));
  }

  @Test
  void invalidDeadZonesCountAsZero() {
    FlixelAxisStates axes = new FlixelAxisStates(1);
    axes.setDeadZone(-1f);
    assertEquals(0f, axes.getDeadZone());
    axes.setDeadZone(Float.NaN);
    assertEquals(0f, axes.getDeadZone());
  }

  @Test
  void deltaComparesWithTheEndOfLastFrame() {
    FlixelAxisStates axes = new FlixelAxisStates(1);
    axes.set(0, 0.25f);
    axes.endFrame();
    axes.set(0, 1f);
    assertEquals(0.25f, axes.getPrevious(0));
    assertEquals(0.75f, axes.getDelta(0));
    axes.endFrame();
    assertEquals(0f, axes.getDelta(0));
  }

  @Test
  void clearSetsEverythingBackToZero() {
    FlixelAxisStates axes = new FlixelAxisStates(1);
    axes.set(0, 1f);
    axes.endFrame();
    axes.clear();
    assertEquals(0f, axes.get(0));
    assertEquals(0f, axes.getPrevious(0));
  }
}
