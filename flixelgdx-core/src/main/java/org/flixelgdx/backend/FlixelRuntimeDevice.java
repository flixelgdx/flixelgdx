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
import org.flixelgdx.host.FlixelHostIntegration;
import org.flixelgdx.host.FlixelWindow;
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
 * if (Flixel.runtime.getEnvironment() == FlixelRuntimeEnvironment.JAR) {
 *   // Loading from a packaged distribution.
 * }
 * long heapUsed = Flixel.runtime.getJavaHeapBytes();
 * }</pre>
 *
 * @see FlixelNoopRuntimeDevice
 * @see FlixelRuntimeEnvironment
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
   * Returns which program is executing the game's code, such as a Java virtual machine or TeaVM in a browser.
   *
   * <p>See {@link FlixelRuntimeKind} for the values and how they differ from {@link FlixelRuntimeEnvironment}. Desktop,
   * Android, and the web all report it.
   *
   * @return The runtime kind; never {@code null}. Defaults to {@link FlixelRuntimeKind#UNKNOWN}.
   */
  @NotNull
  default FlixelRuntimeKind getKind() {
    return FlixelRuntimeKind.UNKNOWN;
  }

  /**
   * Returns the version of the Java runtime running the game, such as {@code "25.0.1"}.
   *
   * <p>This is useful in bug reports. Only the desktop reports a real Java version. Android's runtime does not
   * follow Java's version numbers, and the web has no Java runtime at all, so both return {@code null}.
   *
   * @return The Java version, or {@code null} when it is unknown or does not apply.
   */
  @Nullable
  default String getJavaVersion() {
    return null;
  }

  /**
   * Returns who made the Java runtime running the game, such as {@code "Eclipse Adoptium"}.
   *
   * <p>Desktop and Android report it. The web has no Java runtime, so it returns {@code null}.
   *
   * @return The Java vendor, or {@code null} when it is unknown or does not apply.
   */
  @Nullable
  default String getJavaVendor() {
    return null;
  }

  /**
   * Returns {@code true} when Java {@code assert} statements are being checked in the framework's code.
   *
   * <p>An {@code assert} statement checks something that should always be true, and throws an error when it is
   * not. Java skips these checks unless they are switched on (on desktop, with the {@code -ea} option), so they
   * cost nothing in a shipped game. Android and the web never check them, so this returns {@code false} there.
   *
   * @return {@code true} if assertions are enabled, {@code false} otherwise.
   */
  @SuppressWarnings("AssertionSideEffect")
  default boolean isAssertionsEnabled() {
    boolean enabled = false;
    // The assignment only runs when assertions are on, which is how Java code finds out.
    assert enabled = true;
    return enabled;
  }

  /**
   * Returns when the game's program started, in milliseconds since the Unix epoch.
   *
   * <p>Desktop, Android, and the web report when the operating system or browser started the program (or opened
   * the page). The default, used before a backend is installed, is the moment the framework loaded, from
   * {@link FlixelBootManager#getCreatedMillis()}. The value does not change while the game runs.
   *
   * @return The start time in epoch milliseconds.
   */
  default long getStartTimeMillis() {
    return Flixel.boot.getCreatedMillis();
  }

  /**
   * Returns how long the game's program has been running, in milliseconds.
   *
   * <p>This is measured with a steady clock, so it keeps counting correctly even if the player changes the system
   * time. It counts from the same moment as {@link #getStartTimeMillis()}. Use it in bug reports, or to tell how
   * long a play session has lasted.
   *
   * @return The time since the program started, in milliseconds; never negative.
   */
  default long getUptimeMillis() {
    return Math.max(0L, (System.nanoTime() - Flixel.boot.getCreatedNanos()) / 1_000_000L);
  }

  /**
   * Returns the largest size the managed (Java) heap is allowed to grow to, in bytes.
   *
   * <p>The Java heap is where every object your game creates lives. It starts small and grows as needed, up to
   * this limit (set on desktop with the {@code -Xmx} option). When the heap is full and the garbage collector
   * cannot free enough space, the game crashes with an {@code OutOfMemoryError}, so comparing
   * {@link #getJavaHeap()} with this value tells you how close the game is to that edge.
   *
   * <p>Desktop and Android report it. The web cannot, and returns {@code 0}. A desktop Java runtime started with
   * no limit also returns {@code 0}.
   *
   * @return The heap limit in bytes, or {@code 0} when there is no limit or the platform cannot tell.
   */
  default long getMaxJavaHeap() {
    return 0L;
  }

  /**
   * Returns how much memory the managed (Java) heap has claimed from the system so far, in bytes.
   *
   * <p>This sits between {@link #getJavaHeap()} (what is in use) and {@link #getMaxJavaHeap()} (the limit). The
   * runtime claims memory ahead of time so that new objects have room, and the space it has claimed but not
   * filled yet is still taken from the system. Desktop and Android report it; the web returns {@code 0}.
   *
   * @return The claimed heap size in bytes, or {@code 0} when the platform cannot tell.
   */
  default long getCommittedJavaHeap() {
    return 0L;
  }

  /**
   * Returns how many times the garbage collector has run since the game started.
   *
   * <p>The garbage collector frees objects the game no longer uses. Each run takes time, and a run in the middle
   * of a frame can cause a visible stutter. If this number climbs quickly while the game is running, something is
   * creating many short-lived objects every frame. Desktop and Android report it.
   *
   * @return The number of collections, or {@code -1} when the platform cannot tell.
   */
  default long getGcCount() {
    return -1L;
  }

  /**
   * Returns the total time the garbage collector has spent working since the game started, in milliseconds.
   *
   * <p>Pair it with {@link #getGcCount()} to see how long collections take on average. Desktop and Android report
   * it. The value may be approximate, because some collectors do part of their work alongside the game.
   *
   * @return The total collection time in milliseconds, or {@code -1} when the platform cannot tell.
   */
  default long getGcTimeMillis() {
    return -1L;
  }

  /**
   * Returns how long the most recent garbage collection took, in milliseconds.
   *
   * <p>Unlike {@link #getGcTimeMillis()}, which keeps adding up, this is the time of the latest collection alone,
   * so it is the number to watch when looking for stutters. It is worked out from the two running totals once per
   * frame. If several collections finish before the next check, this is their average: on the desktop a check
   * happens every frame, while Android refreshes its totals about once per second. Like the total, it includes work
   * some collectors do alongside the game, so it can be longer than the pause the player actually sees.
   *
   * <p>Example:
   *
   * <pre>{@code
   * if (Flixel.runtime.getLastGcTimeMillis() > 16) {
   *   Flixel.log.warn("A garbage collection took longer than a frame.");
   * }
   * }</pre>
   *
   * @return The time of the latest collection in milliseconds, {@code 0} before any collection has been seen, or
   *     {@code -1} when the platform cannot tell.
   */
  default long getLastGcTimeMillis() {
    return -1L;
  }

  /**
   * Signal dispatched once when the Java heap fills past the {@linkplain #getHeapWarningThreshold() warning
   * threshold} of its limit.
   *
   * <p>When the heap is full and the garbage collector cannot free enough space, the game crashes with an
   * {@code OutOfMemoryError}. This signal is an early warning, so the game can drop caches (such as textures for
   * levels the player already left) before that happens. It fires once, and fires again only after the heap has
   * dropped {@value FlixelHeapWatcher#REARM_MARGIN} percentage points below the threshold, so a heap that hovers at
   * the edge does not fire it every second. It carries no data and always fires on the main thread.
   *
   * <p>This watches the game's own heap limit. For the whole machine running low on memory, see
   * the host's {@code Flixel.host.onLowMemory()}. Desktop and Android watch the heap;
   * the web cannot see its heap, so the signal never fires there.
   *
   * <p>Example:
   *
   * <pre>{@code
   * Flixel.runtime.onHeapNearlyFull().add(data -> levelCache.clear());
   * }</pre>
   *
   * <p>The default returns the signal of {@link FlixelNoopRuntimeDevice}, which never fires. Backends that watch
   * their heap override this with a {@link FlixelHeapWatcher}.
   *
   * @return The signal; never {@code null}.
   */
  @NotNull
  default FlixelSignal<Void> onHeapNearlyFull() {
    return FlixelNoopRuntimeDevice.INSTANCE.onHeapNearlyFull();
  }

  /**
   * Returns how full the Java heap must be, in percent of its limit, before {@link #onHeapNearlyFull()} fires.
   *
   * @return The threshold, from {@code 1} to {@code 100}. Defaults to
   *     {@value FlixelHeapWatcher#DEFAULT_THRESHOLD}.
   */
  default int getHeapWarningThreshold() {
    return FlixelHeapWatcher.DEFAULT_THRESHOLD;
  }

  /**
   * Sets how full the Java heap must be, in percent of its limit, before {@link #onHeapNearlyFull()} fires.
   *
   * <p>Platforms that cannot watch their heap check the value and then ignore it.
   *
   * @param percent The threshold, from {@code 1} to {@code 100}.
   * @throws IllegalArgumentException If {@code percent} is below {@code 1} or above {@code 100}.
   */
  default void setHeapWarningThreshold(int percent) {
    if (percent < 1 || percent > 100) {
      throw new IllegalArgumentException("The heap warning threshold must be from 1 to 100, but was " + percent + ".");
    }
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
   * Classifies how the game's code is being loaded on this platform.
   *
   * <p>Compare against the {@link FlixelRuntimeEnvironment} constants with {@code ==}, for example
   * {@code Flixel.runtime.getEnvironment() == FlixelRuntimeEnvironment.BUNDLED}. The answer does not
   * change while the game runs. Defaults to {@link FlixelRuntimeEnvironment#UNKNOWN} until a backend is
   * installed, and on platforms that cannot classify their layout.
   *
   * @return The detected environment; never {@code null}.
   */
  @NotNull
  default FlixelRuntimeEnvironment getEnvironment() {
    return FlixelRuntimeEnvironment.UNKNOWN;
  }

  /**
   * Returns {@code true} when the game is running from a packaged distribution JAR, with or without a
   * bundled Java runtime.
   *
   * <p>This is {@code true} when {@link #getEnvironment()} is {@link FlixelRuntimeEnvironment#JAR} or
   * {@link FlixelRuntimeEnvironment#BUNDLED}.
   *
   * @return {@code true} if the game is running from a packaged JAR, {@code false} otherwise.
   */
  default boolean isRunningFromJar() {
    FlixelRuntimeEnvironment env = getEnvironment();
    return env == FlixelRuntimeEnvironment.JAR || env == FlixelRuntimeEnvironment.BUNDLED;
  }

  /**
   * Returns {@code true} when the game is running inside an IDE (IntelliJ, Eclipse, and similar).
   *
   * <p>This is {@code true} when {@link #getEnvironment()} is {@link FlixelRuntimeEnvironment#IDE}.
   *
   * @return {@code true} if the game is running inside an IDE, {@code false} otherwise.
   */
  default boolean isRunningInIDE() {
    return getEnvironment() == FlixelRuntimeEnvironment.IDE;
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
