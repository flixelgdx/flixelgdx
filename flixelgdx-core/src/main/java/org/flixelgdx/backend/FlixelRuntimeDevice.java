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
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.ZoneId;

/**
 * The current machine and program layout, as seen by FlixelGDX: memory usage, where the game is
 * being loaded from, and where log files should go.
 *
 * <p>All of this is inherently platform-specific. A desktop JVM can inspect its heap and classpath;
 * a web browser cannot. So, like the other backend seams ({@link FlixelWindow},
 * {@link FlixelHostIntegration}), this is an interface the active backend fills in. Read it through
 * {@link Flixel#runtime}.
 *
 * <p>Every method has a safe default, so a backend only overrides what it can actually report, and
 * the no-op device ({@link FlixelNoopRuntimeDevice}) keeps calls safe before a backend is installed
 * and on platforms that cannot answer. Desktop builds install {@code FlixelJvmRuntimeDevice}
 * at startup.
 *
 * <p>Example:
 *
 * <pre>{@code
 * if (Flixel.runtime.isRunningFromJar()) {
 *   // Loading from a packaged distribution.
 * }
 * long heapUsed = Flixel.runtime.getJavaHeapBytes();
 * }</pre>
 *
 * @see FlixelNoopRuntimeDevice
 */
public interface FlixelRuntimeDevice {

  /**
   * Returns the bytes of managed (Java) heap currently in use, or {@code 0} when the platform
   * cannot report it.
   *
   * @return Used managed heap in bytes.
   */
  default long getJavaHeap() {
    return 0L;
  }

  /**
   * Returns the bytes of native (off-heap) memory currently in use, or {@code 0} when the platform
   * cannot report it.
   *
   * @return Used native memory in bytes.
   */
  default long getNativeHeap() {
    return 0L;
  }

  /**
   * Returns how far the local time zone is from UTC at the given moment, in milliseconds.
   *
   * <p>Log timestamps, and anything else that shows a clock time to a person, need to know the
   * player's local time. Computers keep time as a single count of milliseconds since the Unix epoch,
   * which is the same everywhere in the world (UTC). Adding this offset to that count gives the
   * wall clock time on the player's machine. Think of it as the number you add to a world clock to
   * read the clock on your own wall.
   *
   * <p>The value is positive east of UTC and negative west of it. For example, UTC-5 returns
   * {@code -18000000} and UTC+5:30 returns {@code 19800000}.
   *
   * <p>The method takes the moment you are asking about, instead of returning one fixed number,
   * because the offset changes during the year. Daylight saving time moves clocks forward and
   * backward, so the same place can be UTC-5 in winter and UTC-4 in summer.
   *
   * <p>The default asks the Java time zone rules for the system time zone, which is right on
   * desktop and Android. A backend whose Java runtime cannot see the real time zone (such as the
   * browser, where the Java time zone is always UTC) overrides this.
   *
   * <p>Example:
   *
   * <pre>{@code
   * long now = System.currentTimeMillis();
   * long localNow = now + Flixel.runtime.getUtcOffsetMillis(now);
   * }</pre>
   *
   * @param epochMillis The moment to look up, in milliseconds since the Unix epoch.
   * @return The offset of local time from UTC at that moment, in milliseconds.
   */
  default int getUtcOffsetMillis(long epochMillis) {
    return ZoneId.systemDefault().getRules().getOffset(Instant.ofEpochMilli(epochMillis)).getTotalSeconds() * 1000;
  }

  /**
   * Returns {@code true} when the game is running from a packaged distribution JAR. Defaults to
   * {@code false}.
   *
   * @return {@code true} if the game is running from a packaged JAR, {@code false} otherwise.
   */
  default boolean isRunningFromJar() {
    return false;
  }

  /**
   * Returns {@code true} when the game is running inside an IDE (IntelliJ, Eclipse, and similar).
   * Defaults to {@code false}.
   *
   * @return {@code true} if the game is running inside an IDE, {@code false} otherwise.
   */
  default boolean isRunningInIDE() {
    return false;
  }

  /**
   * Returns the options the game was launched with: command-line arguments on desktop, intent extras on Android,
   * and the URL query string on the web.
   *
   * <p>See {@link FlixelLaunchArgs} for how each platform's options are read and how to use them. The answer does
   * not change while the game runs.
   *
   * @return The launch arguments; never {@code null}. Defaults to {@link FlixelLaunchArgs#EMPTY}.
   */
  @NotNull
  default FlixelLaunchArgs getLaunchArgs() {
    return FlixelLaunchArgs.EMPTY;
  }

  /**
   * Makes sure only one copy of the game runs at a time.
   *
   * <p>Call this early, before the game loads anything heavy. The first copy of the game that asks with a given
   * {@code id} gets {@code true} and keeps running. When the player starts the game again while it is still open,
   * that second copy gets {@code false}: its launch arguments have already been handed to the first copy (which
   * hears about them on {@link #onSecondLaunch()}), and it should exit right away. Think of it like a shop with one
   * counter: a second customer does not open a new counter, they pass their order to the clerk who is already
   * there.
   *
   * <p>Use an {@code id} that belongs to your game, such as its package name, so two different games never block
   * each other. Asking again with the same {@code id} returns the first answer.
   *
   * <p>Only the desktop enforces this. Android already keeps one copy of an app open (set
   * {@code android:launchMode="singleTask"} on the game's activity), and a browser cannot see other tabs, so both
   * always return {@code true}.
   *
   * <p>Example:
   *
   * <pre>{@code
   * if (!Flixel.runtime.requestSingleInstance("com.example.mygame")) {
   *   Flixel.quit();
   *   return;
   * }
   * Flixel.runtime.onSecondLaunch().add(args -> openSaveFile(args.getPositional(0)));
   * }</pre>
   *
   * @param id A name that identifies the game; must not be {@code null} or blank.
   * @return {@code true} if this is the only running copy, {@code false} if another copy was already running.
   * @throws IllegalArgumentException If {@code id} is blank.
   * @throws NullPointerException If {@code id} is {@code null}.
   */
  default boolean requestSingleInstance(@NotNull String id) {
    FlixelSingleInstance.checkId(id);
    return true;
  }

  /**
   * Signal dispatched in the running copy of the game when the player starts it again.
   *
   * <p>The signal carries the second launch's arguments, such as a file the player double-clicked to open with the
   * game. It always fires on the game's main thread. On desktop it fires after
   * {@link #requestSingleInstance(String)} returned {@code true} and another copy started. On Android it fires when
   * the game's activity receives a new intent (see {@code FlixelAndroidLauncher.handleNewIntent(...)}). It never
   * fires on the web.
   *
   * <p>The default returns the signal of {@link FlixelNoopRuntimeDevice}, which never fires.
   *
   * @return The signal; never {@code null}.
   */
  @NotNull
  default FlixelSignal<FlixelLaunchArgs> onSecondLaunch() {
    return FlixelNoopRuntimeDevice.INSTANCE.onSecondLaunch();
  }

  /**
   * Returns the working directory of the game (its code source location: class output directory or
   * JAR path).
   *
   * @return The working directory, or {@code null} when it cannot be determined.
   */
  @Nullable
  default String getWorkingDirectory() {
    return null;
  }

  /**
   * Returns the default directory where log files should be written for the current layout.
   *
   * @return The absolute logs directory path (no trailing separator), or {@code null} when it
   *     cannot be determined.
   */
  @Nullable
  default String getDefaultLogsFolderPath() {
    return null;
  }

  /**
   * Returns the current runtime mode. Defaults to {@link FlixelRuntimeMode#RELEASE} when the
   * backend has not set one.
   *
   * @return The active runtime mode, never {@code null}.
   */
  @NotNull
  default FlixelRuntimeMode getMode() {
    return FlixelRuntimeMode.RELEASE;
  }

  /**
   * Sets the runtime mode. Called once by the platform launcher before {@link Flixel#start}.
   *
   * @param mode The runtime mode to apply.
   */
  default void setMode(@NotNull FlixelRuntimeMode mode) {}

  /**
   * Installs the supplied handler as the platform's unhandled-exception sink.
   *
   * <p>Each backend wires {@code handler} into whichever crash-detection mechanism its runtime
   * provides. On JVM desktop targets that is {@link Thread#setDefaultUncaughtExceptionHandler}; on
   * HTML5 targets via TeaVM a backend would additionally hook into {@code window.onerror} to catch
   * JavaScript-level exceptions that bypass the Java exception system.
   *
   * <p>The default implementation is a no-op, so platforms that cannot intercept crashes degrade
   * gracefully without errors.
   *
   * <p>This is called once by {@link Flixel#start}, before the runner is executed.
   *
   * @param handler The crash handler to install.
   */
  default void setCrashHandler(@NotNull FlixelCrashHandler handler) {}

  /**
   * Runs a task on the game's main thread at a safe point, before the next frame is updated and drawn.
   *
   * <p>The main thread is the one that runs your states' {@code update()} and {@code draw()}. Some work
   * finishes on a different thread: a file picker answering, a network reply arriving, or a loader
   * finishing in the background. Touching the game from there (changing a sprite, a text field, or
   * the GPU) is unsafe, because the main thread may be using the same objects at that very moment.
   * Hand the work to this method instead, and the framework runs it on the main thread at the start
   * of the next frame. It is like leaving a note for a coworker instead of grabbing the pen out of
   * their hand while they are writing.
   *
   * <p>This is safe to call from any thread, including the main thread itself (the task then runs at
   * the start of the next frame). Tasks run in the order they were queued. A task that queues another
   * task makes that one wait for the following frame.
   *
   * <p>On Android, the main thread is FlixelGDX's render thread ({@code flixel-render}), not the
   * Android UI thread.
   *
   * <p>The default implementation runs the task right away, because a device without a game loop
   * (such as {@link FlixelNoopRuntimeDevice} during headless tests) has no later frame to run it in.
   * Every platform backend overrides this, usually with a {@link FlixelMainThreadQueue}.
   *
   * <p>Example (showing pasted text, whose signal may fire on another thread):
   *
   * <pre>{@code
   * Flixel.host.onTextPasted().add(text -> {
   *   if (text != null) {
   *     Flixel.runtime.queueMainThread(() -> saveCodeField.setText(text));
   *   }
   * });
   * Flixel.host.pasteFromClipboard();
   * }</pre>
   *
   * @param action The task to run on the main thread; ignored when {@code null}.
   */
  default void queueMainThread(@NotNull Runnable action) {
    if (action != null) {
      action.run();
    }
  }

  /**
   * Runs every task queued with {@link #queueMainThread(Runnable)} since the last call.
   *
   * <p>The platform's game loop calls this once per frame on the main thread, right before the frame
   * starts. Game code never needs to call it. The default does nothing, matching the default
   * {@link #queueMainThread(Runnable)}, which runs tasks right away.
   */
  default void runMainThreadTasks() {}
}
