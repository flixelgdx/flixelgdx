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
package org.flixelgdx.backend.android.runtime;

import org.flixelgdx.backend.FlixelCrashHandler;
import org.flixelgdx.backend.FlixelGcTracker;
import org.flixelgdx.backend.FlixelHeapWatcher;
import org.flixelgdx.backend.FlixelLaunchArgs;
import org.flixelgdx.backend.FlixelMainThreadQueue;
import org.flixelgdx.backend.FlixelRuntimeDevice;
import org.flixelgdx.backend.FlixelRuntimeKind;
import org.flixelgdx.backend.FlixelRuntimeEnvironment;
import org.flixelgdx.backend.FlixelRuntimeMode;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.Objects;

import android.content.Context;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;

/**
 * Android implementation of {@link FlixelRuntimeDevice}: native heap via {@link Debug}, JVM heap
 * via {@link Runtime}, and log directory under the app's private files directory.
 */
public class FlixelAndroidRuntimeDevice implements FlixelRuntimeDevice {

  /** How long garbage collector readings stay fresh, because reading them builds new strings. */
  private static final long GC_REFRESH_NANOS = 1_000_000_000L;

  private final long startTimeMillis =
      System.currentTimeMillis() - (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime());

  private long gcCheckedAt;
  private long gcCount = -1L;
  private long gcTime = -1L;

  @NotNull
  private final File logsFolder;

  private final FlixelMainThreadQueue mainThreadQueue = new FlixelMainThreadQueue();
  private final FlixelGcTracker gcTracker = new FlixelGcTracker();
  private final FlixelHeapWatcher heapWatcher = new FlixelHeapWatcher();
  private final FlixelSignal<FlixelLaunchArgs> onSecondLaunch = new FlixelSignal<>();
  @NotNull
  private FlixelLaunchArgs launchArgs = FlixelLaunchArgs.EMPTY;

  @NotNull
  private FlixelRuntimeMode mode = FlixelRuntimeMode.RELEASE;

  /** The crash handler installed by the framework, or {@code null} before startup. */
  @Nullable
  private FlixelCrashHandler crashHandler;

  private boolean runtimeModeSet = false;
  private boolean gcChecked;

  /**
   * Creates a runtime device for the given Android context.
   *
   * @param context The application context used to resolve storage directories.
   */
  public FlixelAndroidRuntimeDevice(@NotNull Context context) {
    logsFolder = new File(context.getFilesDir(), "logs");
  }

  @Override
  public long getJavaHeap() {
    Runtime runtime = Runtime.getRuntime();
    return runtime.totalMemory() - runtime.freeMemory();
  }

  @Override
  public long getNativeHeap() {
    return Debug.getNativeHeapAllocatedSize();
  }

  @NotNull
  @Override
  public FlixelRuntimeKind getKind() {
    return FlixelRuntimeKind.ART;
  }

  @Nullable
  @Override
  public String getJavaVendor() {
    return System.getProperty("java.vendor");
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Android this is when the system started the app's process, which can be earlier than when the game's
   * activity opened.
   */
  @Override
  public long getStartTimeMillis() {
    return startTimeMillis;
  }

  @Override
  public long getUptimeMillis() {
    return Math.max(0L, SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime());
  }

  @Override
  @NotNull
  public FlixelRuntimeEnvironment getEnvironment() {
    return FlixelRuntimeEnvironment.APK;
  }

  @Override
  public long getMaxJavaHeap() {
    long max = Runtime.getRuntime().maxMemory();
    return max == Long.MAX_VALUE ? 0L : max;
  }

  @Override
  public long getCommittedJavaHeap() {
    return Runtime.getRuntime().totalMemory();
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Android this comes from the ART runtime's statistics, refreshed at most once per second.
   */
  @Override
  public long getGcCount() {
    refreshGcStats();
    return gcCount;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Android this comes from the ART runtime's statistics, refreshed at most once per second.
   */
  @Override
  public long getGcTimeMillis() {
    refreshGcStats();
    return gcTime;
  }

  @Override
  public long getLastGcTimeMillis() {
    return gcTracker.getLastMillis();
  }

  private void refreshGcStats() {
    long now = System.nanoTime();
    if (gcChecked && now - gcCheckedAt < GC_REFRESH_NANOS) {
      return;
    }
    gcChecked = true;
    gcCheckedAt = now;
    gcCount = parseStat(Debug.getRuntimeStat("art.gc.gc-count"));
    gcTime = parseStat(Debug.getRuntimeStat("art.gc.gc-time"));
  }

  private static long parseStat(String value) {
    if (value == null || value.isEmpty()) {
      return -1L;
    }
    try {
      return Long.parseLong(value.trim());
    } catch (NumberFormatException e) {
      return -1L;
    }
  }

  @Override
  @Nullable
  public String getDefaultLogsFolderPath() {
    return logsFolder.getAbsolutePath();
  }

  @Override
  @NotNull
  public FlixelRuntimeMode getMode() {
    return mode;
  }

  @Override
  public void setMode(@NotNull FlixelRuntimeMode mode) {
    Objects.requireNonNull(mode, "The provided runtime mode cannot be null.");
    if (!runtimeModeSet) {
      this.mode = mode;
      runtimeModeSet = true;
    } else {
      throw new RuntimeException("The runtime mode has already been set, it cannot be changed.");
    }
  }

  @Override
  public void setCrashHandler(@NotNull FlixelCrashHandler handler) {
    this.crashHandler = handler;
    Thread.setDefaultUncaughtExceptionHandler(handler::onCrash);
  }

  @Override
  public void queueMainThread(@NotNull Runnable action) {
    mainThreadQueue.add(action);
  }

  @Override
  public void runMainThreadTasks() {
    mainThreadQueue.run();
    refreshGcStats();
    gcTracker.update(gcCount, gcTime);
    // This runs once per frame on the main thread, so it is also where the heap watcher gets its numbers.
    Runtime runtime = Runtime.getRuntime();
    heapWatcher.update(System.nanoTime(), runtime.totalMemory() - runtime.freeMemory(), runtime.maxMemory());
  }

  @NotNull
  @Override
  public FlixelSignal<Void> onHeapNearlyFull() {
    return heapWatcher.getSignal();
  }

  @Override
  public int getHeapWarningThreshold() {
    return heapWatcher.getThreshold();
  }

  @Override
  public void setHeapWarningThreshold(int percent) {
    heapWatcher.setThreshold(percent);
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Android this fires when {@code FlixelAndroidLauncher.handleNewIntent(...)} is called from the game
   * activity's {@code onNewIntent(...)}.
   */
  @NotNull
  @Override
  public FlixelSignal<FlixelLaunchArgs> onSecondLaunch() {
    return onSecondLaunch;
  }

  @NotNull
  @Override
  public FlixelLaunchArgs getLaunchArgs() {
    return launchArgs;
  }

  /**
   * Sets the launch arguments this device reports. {@code FlixelAndroidLauncher} calls this with the options read
   * from the intent that opened the game.
   *
   * @param launchArgs The launch arguments.
   * @throws NullPointerException If {@code launchArgs} is {@code null}.
   */
  public void setLaunchArgs(@NotNull FlixelLaunchArgs launchArgs) {
    this.launchArgs = Objects.requireNonNull(launchArgs, "The launch arguments cannot be null.");
  }

  /**
   * Returns the crash handler the framework installed, so the game runner can route exceptions
   * thrown on the GL thread through it.
   *
   * @return The installed crash handler, or {@code null} if the framework has not started yet.
   */
  @Nullable
  public FlixelCrashHandler getCrashHandler() {
    return crashHandler;
  }

  public File getLogsFolder() {
    return logsFolder;
  }
}
