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
import org.flixelgdx.FlixelGame;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.runtime.FlixelRuntimeDevice;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * The centralized startup manager for FlixelGDX, accessible via {@link Flixel#boot}.
 *
 * <p>This is the central area that every platform uses to configure the boot sequence.
 * Register callbacks that run once, at a certain moment on the way up:
 *
 * <ol>
 *   <li>{@link #beforeStart(Runnable)}: before the core managers exist.</li>
 *   <li>{@link #afterStart(Runnable)}: the core managers exist, but the window and the GPU do not.</li>
 *   <li>{@link #onReady(Runnable)}: everything works, and the first state is about to be created.</li>
 *   <li>{@link #onFirstFrame(Runnable)}: the player can see the game.</li>
 * </ol>
 *
 * <p>Think of a theater. {@code beforeStart} is choosing the crew, {@code afterStart} is briefing them in an empty
 * building, and {@code onReady} is the moment the lights and the sound work but the curtain is still closed.
 * {@code onFirstFrame} is the curtain going up.
 *
 * <p>Register callbacks before the launcher runs. The constructor of your {@link FlixelGame} is a convenient place.
 *
 * <p>Example:
 * <pre>{@code
 * Flixel.boot.beforeStart(() -> {
 *   Flixel.info("Setting up custom asset loader...");
 * });
 * Flixel.boot.afterStart(() -> {
 *   Flixel.debug.console.register("reload", args -> reloadLevel());
 * });
 * Flixel.boot.onReady(() -> {
 *   logo = Flixel.graphics.createTexture(logoImage); // The GPU exists, so this is safe here.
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
  private final FlixelArray<Runnable> onReady = new FlixelArray<>();
  private final FlixelArray<Runnable> onFirstFrame = new FlixelArray<>();

  private boolean initialized = false;
  private boolean ready = false;
  private boolean firstFramePresented = false;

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
   * Adds a callback that runs once the whole framework works, right before the first state is created.
   *
   * <p>The window, the GPU device, and every manager exist at this point, so this is the place for global setup that
   * needs them, such as creating a texture or a shader that every state shares. {@link Flixel#state} is still
   * {@code null}.
   *
   * <p>Callbacks run in the order they were added, on the game's main thread. A callback added after this moment has
   * passed runs immediately, on the calling thread, so code that may be set up late does not have to check
   * {@link #isReady()} first.
   *
   * @param callback The callback to run.
   */
  public void onReady(@NotNull Runnable callback) {
    Objects.requireNonNull(callback, "The callback cannot be null.");
    if (ready) {
      callback.run();
      return;
    }
    onReady.add(callback);
  }

  /**
   * Runs the {@link #onReady(Runnable)} callbacks. Called internally by {@link FlixelGame#create()}.
   *
   * <p>Only the first call does anything, so the callbacks never run twice.
   */
  public void markReady() {
    if (ready) {
      return;
    }
    ready = true;
    runAndClear(onReady);
  }

  /**
   * Adds a callback that runs once, right after the first frame of the game was drawn and sent to the screen.
   *
   * <p>Use it for anything that should wait until the player sees the game, such as closing a splash screen or
   * measuring how long startup took:
   *
   * <pre>{@code
   * Flixel.boot.onFirstFrame(() -> Flixel.info("Started in {} ms", Flixel.runtime.getUptimeMillis()));
   * }</pre>
   *
   * <p>A frame the screen could not show (for example because the window is not visible yet) does not count.
   * Callbacks run in the order they were added, on the game's main thread. A callback added after this moment has
   * passed runs immediately, on the calling thread. Headless games draw no frames, so it never runs there.
   *
   * @param callback The callback to run.
   */
  public void onFirstFrame(@NotNull Runnable callback) {
    Objects.requireNonNull(callback, "The callback cannot be null.");
    if (firstFramePresented) {
      callback.run();
      return;
    }
    onFirstFrame.add(callback);
  }

  /**
   * Runs the {@link #onFirstFrame(Runnable)} callbacks. A platform's {@link FlixelGameRunner} calls this after every
   * frame it presented.
   *
   * <p>Only the first call does anything, so a runner does not have to keep track of the first frame itself.
   */
  public void markFramePresented() {
    if (firstFramePresented) {
      return;
    }
    firstFramePresented = true;
    runAndClear(onFirstFrame);
  }

  /** Runs every callback in order, then lets go of them, since each one only ever runs once. */
  private static void runAndClear(FlixelArray<Runnable> callbacks) {
    for (int i = 0; i < callbacks.getSize(); i++) {
      callbacks.get(i).run();
    }
    callbacks.clear();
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

  /**
   * Returns whether the window, the GPU, and every manager exist.
   *
   * @return {@code true} from the moment the {@link #onReady(Runnable)} callbacks run.
   */
  public boolean isReady() {
    return ready;
  }

  /**
   * Returns whether the first frame of the game was sent to the screen.
   *
   * @return {@code true} from the moment the {@link #onFirstFrame(Runnable)} callbacks run.
   */
  public boolean isFirstFramePresented() {
    return firstFramePresented;
  }
}
