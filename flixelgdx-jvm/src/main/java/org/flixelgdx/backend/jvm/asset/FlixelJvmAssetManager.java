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
package org.flixelgdx.backend.jvm.asset;

import org.flixelgdx.asset.FlixelAssetManager;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/// The asset manager both JVM backends (desktop and Android) use: the shared [FlixelAssetManager] pipeline with
/// stage-one loads running on background worker threads.
///
/// Think of it as a kitchen with a few prep cooks: the workers read and decode files (chopping vegetables) in the
/// background, and the main thread does the final plating (GPU uploads and registering the content) inside
/// [#update()], so systems that only work on the main or GL thread are never touched from a worker.
///
/// The launchers install one for you. Create your own only to pick a different number of workers:
///
/// ```java
/// Flixel.assets = new FlixelJvmAssetManager(4); // Before anything is queued.
/// ```
///
public class FlixelJvmAssetManager extends FlixelAssetManager {

  /// The default worker cap: loading is mostly I/O-bound, and two workers keep the queue moving.
  public static final int DEFAULT_WORKERS = 2;

  private final int workerCount;

  @NotNull
  private final ExecutorService workers;

  /// Creates a manager with up to [#DEFAULT_WORKERS] daemon workers, fewer on machines with fewer cores.
  public FlixelJvmAssetManager() {
    this(Math.min(DEFAULT_WORKERS, Runtime.getRuntime().availableProcessors()));
  }

  /// Creates a manager with its own pool of `workerCount` daemon workers.
  ///
  /// @param workerCount How many files may load at the same time.
  /// @throws IllegalArgumentException if `workerCount` is less than `1`.
  public FlixelJvmAssetManager(int workerCount) {
    if (workerCount < 1) {
      throw new IllegalArgumentException("workerCount must be at least 1, but was " + workerCount + ".");
    }
    this.workerCount = workerCount;
    ThreadFactory factory = new ThreadFactory() {
      private final AtomicInteger counter = new AtomicInteger();

      @Override
      public Thread newThread(@NotNull Runnable runnable) {
        Thread thread = new Thread(runnable, "flixel-asset-loader-" + counter.incrementAndGet());
        thread.setDaemon(true);
        return thread;
      }
    };
    workers = Executors.newFixedThreadPool(workerCount, factory);
  }

  @Override
  protected void submitLoad(@NotNull PendingLoad task) {
    workers.execute(task::run);
  }

  @Override
  protected void waitForLoads() {
    try {
      Thread.sleep(1);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public void destroy() {
    super.destroy();
    workers.shutdownNow();
  }

  public int getWorkerCount() {
    return workerCount;
  }
}
