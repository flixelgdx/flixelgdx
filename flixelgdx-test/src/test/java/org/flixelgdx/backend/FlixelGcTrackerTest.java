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

class FlixelGcTrackerTest {

  @Test
  void reportsUnknownBeforeAnyUpdate() {
    assertEquals(-1L, new FlixelGcTracker().getLastMillis());
  }

  @Test
  void ignoresUnknownTotals() {
    FlixelGcTracker tracker = new FlixelGcTracker();
    tracker.update(-1L, 40L);
    tracker.update(5L, -1L);
    assertEquals(-1L, tracker.getLastMillis());
  }

  @Test
  void firstKnownUpdateOnlyRecordsTotals() {
    FlixelGcTracker tracker = new FlixelGcTracker();
    tracker.update(10L, 500L);
    assertEquals(0L, tracker.getLastMillis());
  }

  @Test
  void reportsTimeOfSingleNewCollection() {
    FlixelGcTracker tracker = new FlixelGcTracker();
    tracker.update(10L, 500L);
    tracker.update(11L, 512L);
    assertEquals(12L, tracker.getLastMillis());
  }

  @Test
  void averagesSeveralCollectionsBetweenUpdates() {
    FlixelGcTracker tracker = new FlixelGcTracker();
    tracker.update(10L, 50L);
    tracker.update(12L, 80L);
    assertEquals(15L, tracker.getLastMillis());
  }

  @Test
  void keepsLastResultWhenNoNewCollection() {
    FlixelGcTracker tracker = new FlixelGcTracker();
    tracker.update(10L, 50L);
    tracker.update(11L, 58L);
    tracker.update(11L, 58L);
    tracker.update(11L, 60L);
    assertEquals(8L, tracker.getLastMillis());
  }

  @Test
  void measuresFromLatestTotalsAfterQuietUpdates() {
    FlixelGcTracker tracker = new FlixelGcTracker();
    tracker.update(10L, 50L);
    tracker.update(11L, 58L);
    tracker.update(11L, 58L);
    tracker.update(12L, 61L);
    assertEquals(3L, tracker.getLastMillis());
  }

  @Test
  void recordsTotalsAgainWhenTheyGoDown() {
    FlixelGcTracker tracker = new FlixelGcTracker();
    tracker.update(10L, 50L);
    tracker.update(11L, 58L);
    tracker.update(2L, 10L);
    assertEquals(8L, tracker.getLastMillis());
    tracker.update(3L, 14L);
    assertEquals(4L, tracker.getLastMillis());
  }

  @Test
  void ignoresTimeGoingDownWhileCountGoesUp() {
    FlixelGcTracker tracker = new FlixelGcTracker();
    tracker.update(10L, 50L);
    tracker.update(11L, 58L);
    tracker.update(12L, 40L);
    assertEquals(8L, tracker.getLastMillis());
    tracker.update(13L, 45L);
    assertEquals(5L, tracker.getLastMillis());
  }

  @Test
  void noopRuntimeReportsUnknownLastCollection() {
    assertEquals(-1L, FlixelNoopRuntimeDevice.INSTANCE.getLastGcTimeMillis());
  }
}
