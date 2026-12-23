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
package org.flixelgdx.boot;

import org.flixelgdx.Flixel;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.runtime.FlixelRuntimeDevice;
import org.jetbrains.annotations.NotNull;

/**
 * The centralized startup manager for FlixelGDX, accessible via {@link Flixel#boot}.
 *
 * <p>This is the central area that every platform uses to configure the boot sequence.
 * Register {@link Runnable} callbacks that execute before and after {@link Flixel#start}
 * finishes, or supply the {@link FlixelGameRunner} that owns the update/draw loop.
 *
 * <p>Unless you are an advanced user who wishes to extend the framework in your game, you will
 * likely never interact with this class directly. Note that if you try to register callbacks after
 * the game has already started, this class will throw an exception.
 *
 * <p>Example:
 * <pre>{@code
 * Flixel.boot.beforeStart(() -> {
 *   Flixel.info("Setting up custom asset loader...");
 * });
 * Flixel.boot.afterStart(() -> {
 *   Flixel.debug.console.register("reload", args -> reloadLevel());
 * });
 * }</pre>
 *
 * @author stringdotjar
 */
public class FlixelBootManager {

  private final long createdMillis = System.currentTimeMillis();
  private final long createdNanos = System.nanoTime();

  private final FlixelArray<Runnable> beforeStart = new FlixelArray<>();
  private final FlixelArray<Runnable> afterStart = new FlixelArray<>();
  private boolean initialized = false;

  /**
   * Adds a new callback that runs <i>before</i> {@link Flixel#start} is executed.
   *
   * @param runnable The new callback to run before the start method is executed.
   * @throws RuntimeException If a callback is attempted to be added after the boot sequence finishes.
   */
  public void beforeStart(@NotNull Runnable runnable) {
    if (initialized) {
      throw new RuntimeException(
          "The game has already finished its boot sequence, this method can no longer be used.");
    }
    beforeStart.add(runnable);
  }

  /**
   * Adds a new callback that runs <i>after</i> {@link Flixel#start} is executed.
   *
   * @param runnable The new callback to run after the start method is executed.
   * @throws RuntimeException If a callback is attempted to be added after the boot sequence finishes.
   */
  public void afterStart(@NotNull Runnable runnable) {
    if (initialized) {
      throw new RuntimeException(
          "The game has already finished its boot sequence, this method can no longer be used.");
    }
    afterStart.add(runnable);
  }

  /**
   * Returns the registered before-start callbacks. Called internally by {@link Flixel#start}.
   *
   * @return The list of runnables scheduled to execute before the game starts.
   */
  @NotNull
  public FlixelArray<Runnable> getBeforeStart() {
    return beforeStart;
  }

  /**
   * Returns the registered after-start callbacks. Called internally by {@link Flixel#start}.
   *
   * @return The list of runnables scheduled to execute after the game starts.
   */
  @NotNull
  public FlixelArray<Runnable> getAfterStart() {
    return afterStart;
  }

  /** Marks the boot sequence as complete. Called internally by {@link Flixel#start}. */
  public void markInitialized() {
    initialized = true;
  }

  /**
   * Returns the moment this boot manager was created, in milliseconds since the Unix epoch.
   *
   * <p>The framework creates {@link Flixel#boot} as soon as the {@link Flixel} class loads, which is the first
   * thing a launcher does, so this is when the framework started. {@link FlixelRuntimeDevice#getStartTimeMillis()}
   * uses it on platforms that cannot report when the whole program started.
   *
   * @return The creation time in epoch milliseconds.
   */
  public long getCreatedMillis() {
    return createdMillis;
  }

  /**
   * Returns the value of {@link System#nanoTime()} when this boot manager was created.
   *
   * <p>Unlike a wall clock time, this never jumps when the system clock is changed, so the difference between it
   * and a later {@link System#nanoTime()} is a reliable measure of how long the framework has been running.
   *
   * @return The creation time from {@link System#nanoTime()}.
   */
  public long getCreatedNanos() {
    return createdNanos;
  }

  /**
   * Returns whether the boot sequence has finished.
   *
   * @return {@code true} if the boot sequence has completed, {@code false} otherwise.
   */
  public boolean isInitialized() {
    return initialized;
  }
}
