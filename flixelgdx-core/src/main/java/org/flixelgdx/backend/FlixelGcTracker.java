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

/**
 * Works out how long the most recent garbage collection took from the running totals a platform reports.
 *
 * <p>Platforms only report two running totals: how many collections have happened, and how much time they took
 * altogether. Both only ever go up. This class remembers the totals from the previous check, so when the count goes
 * up it can tell how much time the new collections added. It is a bit like reading a car's trip meter twice: the
 * difference between the two readings is the length of the last drive.
 *
 * <p>Runtime devices call {@link #update(long, long)} once per frame with the latest totals, and answer
 * {@link FlixelRuntimeDevice#getLastGcTimeMillis()} from {@link #getLastMillis()}. Nothing is allocated.
 *
 * <p>Example:
 *
 * <pre>{@code
 * FlixelGcTracker tracker = new FlixelGcTracker();
 * tracker.update(10, 50);     // The first check only records the totals.
 * tracker.update(12, 80);     // Two collections took 30 ms together.
 * tracker.getLastMillis();    // 15, their average.
 * }</pre>
 */
public final class FlixelGcTracker {

  private long lastCount = -1L;
  private long lastTime = -1L;
  private long lastMillis = -1L;

  /**
   * Records the latest running totals and, if new collections happened since the previous call, works out how long
   * they took.
   *
   * <p>The first call with known totals only records them, and {@link #getLastMillis()} becomes {@code 0}.
   * If several collections happened since the previous call, the result is their average. Totals of {@code -1}
   * mean the platform cannot tell, and are ignored. If either total goes down (which a platform should never
   * report), the totals are recorded again without changing the result.
   *
   * @param count How many collections have happened so far, or {@code -1} when unknown.
   * @param timeMillis The total time all collections took so far, in milliseconds, or {@code -1} when unknown.
   */
  public void update(long count, long timeMillis) {
    if (count < 0L || timeMillis < 0L) {
      return;
    }
    if (lastCount < 0L) {
      lastMillis = 0L;
    } else if (count > lastCount && timeMillis >= lastTime) {
      lastMillis = (timeMillis - lastTime) / (count - lastCount);
    } else if (count == lastCount && timeMillis >= lastTime) {
      return;
    }
    lastCount = count;
    lastTime = timeMillis;
  }

  /**
   * Returns how long the most recent garbage collection took, in milliseconds.
   *
   * @return The duration of the latest collection (or the average of the latest few, if several happened between
   *     two updates), {@code 0} before any collection has been seen, or {@code -1} before the first update with
   *     known totals.
   */
  public long getLastMillis() {
    return lastMillis;
  }
}
