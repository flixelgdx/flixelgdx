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

import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;

/**
 * Watches how full the Java heap is and fires a signal once when it gets close to its limit, which a
 * {@link FlixelRuntimeDevice} uses to implement {@link FlixelRuntimeDevice#onHeapNearlyFull()}.
 *
 * <p>Think of it like the fuel light in a car: it turns on once when the tank drops below a mark, stays on
 * instead of blinking at every bump, and only resets after you refill well past the mark. Here the "tank" is
 * the heap, the mark is the {@linkplain #setThreshold(int) threshold}, and "well past" means
 * {@value #REARM_MARGIN} percentage points below it. Without that margin, a heap that hovers right at the
 * threshold would fire the signal over and over.
 *
 * <p>Game code never uses this class directly. Backend authors keep one watcher per runtime device and feed it
 * the heap numbers once per frame, from the main thread:
 *
 * <pre>{@code
 * private final FlixelHeapWatcher heapWatcher = new FlixelHeapWatcher();
 *
 * @Override
 * public void runMainThreadTasks() {
 *   mainThreadQueue.run();
 *   Runtime runtime = Runtime.getRuntime();
 *   heapWatcher.update(System.nanoTime(), runtime.totalMemory() - runtime.freeMemory(), runtime.maxMemory());
 * }
 * }</pre>
 *
 * <p>The watcher only looks at the numbers about once per second, and it never allocates, so calling
 * {@link #update(long, long, long)} every frame is cheap.
 */
public final class FlixelHeapWatcher {

  /** How long the watcher waits between two looks at the heap, in nanoseconds. */
  public static final long CHECK_INTERVAL_NANOS = 1_000_000_000L;

  /** How far below the threshold, in percentage points, the heap must drop before the signal can fire again. */
  public static final int REARM_MARGIN = 10;

  /** The threshold a new watcher starts with, in percent of the heap limit. */
  public static final int DEFAULT_THRESHOLD = 90;

  private long checkedAt;

  private final FlixelSignal<Void> signal = new FlixelSignal<>();
  private int threshold = DEFAULT_THRESHOLD;

  private boolean checked;
  private boolean armed = true;

  /**
   * Looks at the heap numbers and fires the signal when the heap has just crossed the threshold.
   *
   * <p>Calls that come less than {@link #CHECK_INTERVAL_NANOS} after the last look are ignored. A
   * {@code max} of zero or less, or {@link Long#MAX_VALUE} (a runtime with no limit), is ignored too, since
   * there is no limit to compare against.
   *
   * @param nowNanos The current time from {@link System#nanoTime()}.
   * @param used The bytes of heap in use.
   * @param max The heap limit in bytes.
   */
  public void update(long nowNanos, long used, long max) {
    if (checked && nowNanos - checkedAt < CHECK_INTERVAL_NANOS) {
      return;
    }
    checked = true;
    checkedAt = nowNanos;
    if (max <= 0L || max == Long.MAX_VALUE) {
      return;
    }
    long percent = Math.max(0L, used) * 100L / max;
    if (armed && percent >= threshold) {
      armed = false;
      signal.dispatch();
    } else if (!armed && percent < threshold - REARM_MARGIN) {
      armed = true;
    }
  }

  /**
   * Sets how full the heap must be, in percent of its limit, before the signal fires.
   *
   * <p>The new value applies from the next look at the heap. It does not re-arm a signal that already fired.
   *
   * @param percent The threshold, from {@code 1} to {@code 100}.
   * @throws IllegalArgumentException If {@code percent} is below {@code 1} or above {@code 100}.
   */
  public void setThreshold(int percent) {
    if (percent < 1 || percent > 100) {
      throw new IllegalArgumentException("The heap warning threshold must be from 1 to 100, but was " + percent + ".");
    }
    threshold = percent;
  }

  /**
   * Returns the signal fired when the heap crosses the threshold. It carries no data.
   *
   * @return The signal; never {@code null}.
   */
  @NotNull
  public FlixelSignal<Void> getSignal() {
    return signal;
  }

  /**
   * Returns how full the heap must be, in percent of its limit, before the signal fires.
   *
   * @return The threshold, from {@code 1} to {@code 100}.
   */
  public int getThreshold() {
    return threshold;
  }
}
