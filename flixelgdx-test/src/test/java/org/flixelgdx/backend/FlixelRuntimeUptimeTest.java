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

import org.flixelgdx.Flixel;
import org.flixelgdx.boot.FlixelBootManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelRuntimeUptimeTest {

  @Test
  void bootManagerRecordsWhenItWasCreated() {
    long before = System.currentTimeMillis();
    long beforeNanos = System.nanoTime();
    FlixelBootManager boot = new FlixelBootManager();
    long after = System.currentTimeMillis();
    long afterNanos = System.nanoTime();
    assertTrue(boot.getCreatedMillis() >= before && boot.getCreatedMillis() <= after);
    assertTrue(boot.getCreatedNanos() >= beforeNanos && boot.getCreatedNanos() <= afterNanos);
  }

  @Test
  void defaultStartTimeIsWhenTheFrameworkBooted() {
    Flixel.boot = new FlixelBootManager();
    assertEquals(Flixel.boot.getCreatedMillis(), FlixelNoopRuntimeDevice.INSTANCE.getStartTimeMillis());
  }

  @Test
  void defaultUptimeCountsFromTheBootManager() throws InterruptedException {
    Flixel.boot = new FlixelBootManager();
    long first = FlixelNoopRuntimeDevice.INSTANCE.getUptimeMillis();
    assertTrue(first >= 0L);
    Thread.sleep(20L);
    long second = FlixelNoopRuntimeDevice.INSTANCE.getUptimeMillis();
    assertTrue(second >= first + 15L);
    assertTrue(second < 60_000L);
  }
}
