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
import org.jetbrains.annotations.Nullable;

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
 * <p>To follow every step on the way instead of a certain one, use {@link #onStageChanged(FlixelBootStageListener)}.
 * If any step fails, the {@link #onFailure(FlixelBootFailureListener)} listeners are told which one and why.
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
  private final FlixelArray<FlixelBootFailureListener> onFailure = new FlixelArray<>();
  private final FlixelArray<FlixelBootProgressListener> onPreloadProgress = new FlixelArray<>();
  private final FlixelArray<FlixelBootStageListener> onStageChanged = new FlixelArray<>();

  @Nullable
  private Throwable failureCause;

  // A crash can be reported from any thread, so the thread that reports it must see the latest stage.
  @NotNull
  private volatile FlixelBootStage stage = FlixelBootStage.LAUNCH;

  private boolean initialized = false;
  private boolean ready = false;
  private boolean firstFramePresented = false;
  private boolean failureHandled = false;
  private volatile boolean failed = false;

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
    enter(FlixelBootStage.READY);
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
    enter(FlixelBootStage.RUNNING);
  }

  /**
   * Adds a listener that follows the download of the bundled assets, for example to drive a custom loading bar.
   *
   * <p>Only the web downloads its assets before the game starts, so on every other platform the listener is never
   * called. To follow the assets your game loads itself, use {@link Flixel#assets} instead.
   *
   * <pre>{@code
   * Flixel.boot.onPreloadProgress((loaded, total) -> Flixel.info("Downloaded {} of {} files", loaded, total));
   * }</pre>
   *
   * <p>The game has not been created yet, so do not draw here. An exception in a listener stops the startup, and is
   * reported to the {@link #onFailure(FlixelBootFailureListener)} listeners.
   *
   * @param listener The listener to add.
   */
  public void onPreloadProgress(@NotNull FlixelBootProgressListener listener) {
    onPreloadProgress.add(Objects.requireNonNull(listener, "The listener cannot be null."));
  }

  /**
   * Tells every {@link #onPreloadProgress(FlixelBootProgressListener)} listener how far the download has come. Called
   * by platforms that download their assets first.
   *
   * @param loaded How many files have been downloaded so far.
   * @param total How many files there are.
   */
  public void reportPreloadProgress(int loaded, int total) {
    for (int i = 0; i < onPreloadProgress.getSize(); i++) {
      onPreloadProgress.get(i).onProgress(loaded, total);
    }
  }

  /**
   * Adds a listener that is told when the game could not start, whichever step failed.
   *
   * <p>This covers both problems a platform reports, such as a computer without a usable GPU, and exceptions thrown
   * by any code that runs before the first frame is on the screen: a boot callback, a manager, or the first state.
   * Think of it as a pre-flight checklist: whichever item fails, the same person is told, together with the name of
   * the item.
   *
   * <pre>{@code
   * Flixel.boot.onFailure((stage, reason, cause) -> {
   *   if (stage == FlixelBootStage.GPU) {
   *     Flixel.alert.error("Graphics problem", "Please update your graphics driver.");
   *     return true; // The player was told, so skip the framework's own message.
   *   }
   *   return false;
   * });
   * }</pre>
   *
   * <p>Every listener is told, in the order they were added, at most once per launch. The framework shows its own
   * message unless at least one of them returned {@code true}. An exception in a listener is logged and does not stop
   * the others. A listener cannot rescue the startup: the game still stops.
   *
   * <p>Exceptions thrown after startup are regular crashes, and are not reported here. A listener added after the
   * failure is never told.
   *
   * @param listener The listener to add.
   */
  public void onFailure(@NotNull FlixelBootFailureListener listener) {
    onFailure.add(Objects.requireNonNull(listener, "The listener cannot be null."));
  }

  /**
   * Adds a listener that is told every time the startup moves on to its next stage, for example to log or measure it.
   *
   * <p>Think of the announcements on a train: each one names the station you just left and the one you are heading
   * for.
   *
   * <pre>{@code
   * Flixel.boot.onStageChanged((previous, current) -> Flixel.info("Startup: {} -> {}", previous, current));
   * }</pre>
   *
   * <p>A listener added in the constructor of your {@link FlixelGame} hears every stage from
   * {@link FlixelBootStage#BEFORE_START} to {@link FlixelBootStage#RUNNING}. Stages that a platform does not have,
   * such as {@link FlixelBootStage#PRELOAD} on desktop, are skipped, and stages that began before the listener was
   * added are not repeated. A failed startup does not move on, so it is reported to the
   * {@link #onFailure(FlixelBootFailureListener)} listeners instead.
   *
   * <p>Listeners are called in the order they were added, on the thread that does the work of the new stage, and before
   * the other callbacks of that stage run. An exception in a listener is logged and does not stop the startup.
   *
   * @param listener The listener to add.
   */
  public void onStageChanged(@NotNull FlixelBootStageListener listener) {
    onStageChanged.add(Objects.requireNonNull(listener, "The listener cannot be null."));
  }

  /**
   * Moves the boot sequence on to a stage and tells every {@link #onStageChanged(FlixelBootStageListener)} listener.
   * Called internally and by each platform's {@link FlixelGameRunner}.
   *
   * <p>Stages only ever move forward. Going back to an earlier one is ignored, so a platform that builds its GPU
   * device again in the middle of the game does not appear to be starting up again. After a failure the stage no
   * longer changes, so {@link #getStage()} keeps naming the step that failed.
   *
   * @param next The stage that is about to begin.
   */
  public void enter(@NotNull FlixelBootStage next) {
    FlixelBootStage previous = stage;
    if (failed || next.compareTo(previous) <= 0) {
      return;
    }
    stage = next;
    for (int i = 0; i < onStageChanged.getSize(); i++) {
      try {
        onStageChanged.get(i).onStageChanged(previous, next);
      } catch (Throwable listenerError) {
        Flixel.error("A boot stage listener threw an exception.", listenerError);
      }
    }
  }

  /**
   * Reports that an exception stopped the startup. See {@link #fail(String, Throwable)}.
   *
   * @param cause The exception.
   * @return {@code true} if a listener told the player, {@code false} if the caller should show its own message.
   */
  public boolean fail(@NotNull Throwable cause) {
    return fail(cause.toString(), cause);
  }

  /**
   * Reports that the current stage failed and tells every {@link #onFailure(FlixelBootFailureListener)} listener.
   * Called by the launchers, the platform runners, and the framework's crash handler.
   *
   * <p>Once the game is running this does nothing and returns {@code false}, so a crash handler can call it for every
   * exception. Only the first failure is reported to the listeners. Reporting the same exception again returns the
   * same answer as the first time, because an exception can pass through more than one handler.
   *
   * @param reason What went wrong, in a technical sentence.
   * @param cause The exception behind it, or {@code null} if there is none.
   * @return {@code true} if a listener told the player, {@code false} if the caller should show its own message.
   */
  public synchronized boolean fail(@NotNull String reason, @Nullable Throwable cause) {
    if (failed) {
      return cause != null && cause == failureCause && failureHandled;
    }
    if (stage == FlixelBootStage.RUNNING) {
      return false;
    }
    failed = true;
    failureCause = cause;
    boolean handled = false;
    for (int i = 0; i < onFailure.getSize(); i++) {
      try {
        handled |= onFailure.get(i).onFailure(stage, reason, cause);
      } catch (Throwable listenerError) {
        Flixel.error("A boot failure listener threw an exception.", listenerError);
      }
    }
    failureHandled = handled;
    return handled;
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

  /**
   * Returns the {@link #onReady(Runnable)} callbacks that have not run yet.
   *
   * @return The live list of callbacks. It is empty once they have run.
   */
  @NotNull
  public FlixelArray<Runnable> getOnReady() {
    return onReady;
  }

  /**
   * Returns the {@link #onFirstFrame(Runnable)} callbacks that have not run yet.
   *
   * @return The live list of callbacks. It is empty once they have run.
   */
  @NotNull
  public FlixelArray<Runnable> getOnFirstFrame() {
    return onFirstFrame;
  }

  /**
   * Returns the listeners added with {@link #onFailure(FlixelBootFailureListener)}.
   *
   * @return The live list of listeners.
   */
  @NotNull
  public FlixelArray<FlixelBootFailureListener> getOnFailure() {
    return onFailure;
  }

  /**
   * Returns the listeners added with {@link #onPreloadProgress(FlixelBootProgressListener)}.
   *
   * @return The live list of listeners.
   */
  @NotNull
  public FlixelArray<FlixelBootProgressListener> getOnPreloadProgress() {
    return onPreloadProgress;
  }

  /**
   * Returns the listeners added with {@link #onStageChanged(FlixelBootStageListener)}.
   *
   * @return The live list of listeners.
   */
  @NotNull
  public FlixelArray<FlixelBootStageListener> getOnStageChanged() {
    return onStageChanged;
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
   * Returns the step the boot sequence is in, or the one it failed in when {@link #isFailed()} is {@code true}.
   *
   * @return The current stage; {@link FlixelBootStage#RUNNING} once startup is over.
   */
  @NotNull
  public FlixelBootStage getStage() {
    return stage;
  }

  /**
   * Returns whether startup failed. {@link #getStage()} then names the step that did.
   *
   * @return {@code true} if the game could not start.
   */
  public boolean isFailed() {
    return failed;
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
