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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlixelHeapWatcherTest {

  private static final long SECOND = FlixelHeapWatcher.CHECK_INTERVAL_NANOS;
  private static final long MAX = 1000L;

  private static int[] countFires(FlixelHeapWatcher watcher) {
    int[] fires = new int[1];
    watcher.getSignal().add(data -> fires[0]++);
    return fires;
  }

  @Test
  void startsWithTheDefaultThreshold() {
    assertEquals(FlixelHeapWatcher.DEFAULT_THRESHOLD, new FlixelHeapWatcher().getThreshold());
  }

  @Test
  void firesOnceWhenTheThresholdIsCrossed() {
    FlixelHeapWatcher watcher = new FlixelHeapWatcher();
    int[] fires = countFires(watcher);
    watcher.update(0L, 500L, MAX);
    assertEquals(0, fires[0]);
    watcher.update(SECOND, 900L, MAX);
    assertEquals(1, fires[0]);
    watcher.update(2 * SECOND, 950L, MAX);
    assertEquals(1, fires[0]);
  }

  @Test
  void rearmsOnlyAfterDroppingPastTheMargin() {
    FlixelHeapWatcher watcher = new FlixelHeapWatcher();
    int[] fires = countFires(watcher);
    watcher.update(0L, 950L, MAX);
    assertEquals(1, fires[0]);
    watcher.update(SECOND, 810L, MAX);
    watcher.update(2 * SECOND, 950L, MAX);
    assertEquals(1, fires[0]);
    watcher.update(3 * SECOND, 790L, MAX);
    watcher.update(4 * SECOND, 950L, MAX);
    assertEquals(2, fires[0]);
  }

  @Test
  void ignoresCallsWithinTheCheckInterval() {
    FlixelHeapWatcher watcher = new FlixelHeapWatcher();
    int[] fires = countFires(watcher);
    watcher.update(0L, 100L, MAX);
    watcher.update(SECOND - 1L, 990L, MAX);
    assertEquals(0, fires[0]);
    watcher.update(SECOND, 990L, MAX);
    assertEquals(1, fires[0]);
  }

  @Test
  void ignoresAMissingOrUnlimitedMax() {
    FlixelHeapWatcher watcher = new FlixelHeapWatcher();
    int[] fires = countFires(watcher);
    watcher.update(0L, 990L, 0L);
    watcher.update(SECOND, 990L, -1L);
    watcher.update(2 * SECOND, Long.MAX_VALUE, Long.MAX_VALUE);
    assertEquals(0, fires[0]);
  }

  @Test
  void usesTheThresholdThatWasSet() {
    FlixelHeapWatcher watcher = new FlixelHeapWatcher();
    int[] fires = countFires(watcher);
    watcher.setThreshold(50);
    assertEquals(50, watcher.getThreshold());
    watcher.update(0L, 499L, MAX);
    assertEquals(0, fires[0]);
    watcher.update(SECOND, 500L, MAX);
    assertEquals(1, fires[0]);
  }

  @Test
  void acceptsTheEdgesOfTheThresholdRange() {
    FlixelHeapWatcher watcher = new FlixelHeapWatcher();
    watcher.setThreshold(1);
    assertEquals(1, watcher.getThreshold());
    watcher.setThreshold(100);
    assertEquals(100, watcher.getThreshold());
  }

  @Test
  void rejectsAThresholdOutsideTheRange() {
    FlixelHeapWatcher watcher = new FlixelHeapWatcher();
    assertThrows(IllegalArgumentException.class, () -> watcher.setThreshold(0));
    assertThrows(IllegalArgumentException.class, () -> watcher.setThreshold(101));
    assertEquals(FlixelHeapWatcher.DEFAULT_THRESHOLD, watcher.getThreshold());
  }

  @Test
  void theNoopRuntimeDelegatesToItsWatcher() {
    FlixelNoopRuntimeDevice device = FlixelNoopRuntimeDevice.INSTANCE;
    assertSame(device.onHeapNearlyFull(), device.onHeapNearlyFull());
    int before = device.getHeapWarningThreshold();
    device.setHeapWarningThreshold(75);
    assertEquals(75, device.getHeapWarningThreshold());
    assertThrows(IllegalArgumentException.class, () -> device.setHeapWarningThreshold(0));
    device.setHeapWarningThreshold(before);
  }

  @Test
  void theDefaultMethodsCheckTheRangeAndShareTheNoopSignal() {
    FlixelRuntimeDevice device = new FlixelRuntimeDevice() {
    };
    assertSame(FlixelNoopRuntimeDevice.INSTANCE.onHeapNearlyFull(), device.onHeapNearlyFull());
    assertEquals(FlixelHeapWatcher.DEFAULT_THRESHOLD, device.getHeapWarningThreshold());
    device.setHeapWarningThreshold(50);
    assertEquals(FlixelHeapWatcher.DEFAULT_THRESHOLD, device.getHeapWarningThreshold());
    assertThrows(IllegalArgumentException.class, () -> device.setHeapWarningThreshold(101));
  }
}
