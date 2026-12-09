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
package org.flixelgdx.backend.desktop;

import org.flixelgdx.Flixel;
import org.flixelgdx.backend.FlixelBatteryState;
import org.flixelgdx.backend.FlixelHostIntegration;
import org.flixelgdx.backend.FlixelMonitor;
import org.flixelgdx.backend.FlixelNoopMonitor;
import org.flixelgdx.backend.FlixelPlatform;
import org.flixelgdx.backend.FlixelRuntimeDevice;
import org.flixelgdx.backend.FlixelRuntimeEnvironment;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelList;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFilePickListener;
import org.flixelgdx.file.FlixelFilePickerHelpers;
import org.flixelgdx.file.FlixelFileSaveListener;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLPower;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;

/**
 * The desktop host integration.
 *
 * <p>Reports the {@link FlixelPlatform#DESKTOP Desktop} platform and provides SDL-backed clipboard
 * access. Toast notifications and taskbar attention are platform-specific and left as no-ops for
 * now; they can be layered on per OS later.
 */
public class FlixelDesktopHostIntegration implements FlixelHostIntegration {

  /**
   * The maximum amount of characters allowed for a notification body.
   *
   * <p>Most operating systems cap it around 6000 characters, so we use the same value to follow
   * that convention, assuring no unexpected crashes happen.
   */
  public static final int MAX_NOTIFY_ARG_LEN = 6000;

  /** How long a battery reading stays fresh, because SDL's power query is slow on some systems. */
  private static final long POWER_REFRESH_NANOS = 5_000_000_000L;

  private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

  private long powerCheckedAt;

  final FlixelArray<FlixelMonitor> monitors = new FlixelArray<>(FlixelMonitor[]::new);

  private final FlixelLogger log = Flixel.log.tagged("Host/Desktop");
  private final FlixelSignal<String> onTextPasted = new FlixelSignal<>();
  private FlixelRuntimeEnvironment environment;
  private FlixelBatteryState batteryState = FlixelBatteryState.UNKNOWN;
  private int batteryLevel = -1;

  private boolean powerChecked;

  @Override
  public void sendNotification(@Nullable String title, @NotNull String message) {
    Objects.requireNonNull(message, "message cannot be null.");
    if (isWindows()) {
      // TODO: Figure out how to send a notification on Windows properly, since my poor
      // ass can't afford to get a different computer to test this properly.
    } else if (isMac()) {
      String t = title == null ? "" : truncateArg(title, MAX_NOTIFY_ARG_LEN);
      String m = truncateArg(message, 6000);
      String script = "display notification \"" + escapeOsascript(m) + "\" with title \"" + escapeOsascript(t) + "\"";
      tryStartProcess(new ProcessBuilder("osascript", "-e", script));
    } else if (isLinux()) {
      // I'm not sure if this will work on every distro. It's here because it works, at least for
      // me, although I need to ensure it works reliably. If only I had a community to help me
      // test it... :pensive:
      String summary = truncateArg(title == null || title.isEmpty() ? " " : title, MAX_NOTIFY_ARG_LEN);
      String body = truncateArg(message, MAX_NOTIFY_ARG_LEN);
      if (tryStartProcess(new ProcessBuilder("notify-send", summary, body))) {
        return;
      }
      tryStartProcess(new ProcessBuilder("zenity", "--notification", "--text", summary + ": " + body));
    }
  }

  @Override
  public void copyToClipboard(@NotNull String text) {
    try {
      SDLClipboard.SDL_SetClipboardText(text);
    } catch (Throwable ignored) {
      // Clipboard access is best-effort.
    }
  }

  @Override
  public void pasteFromClipboard() {
    try {
      String text = SDLClipboard.SDL_GetClipboardText();
      onTextPasted.dispatch(text != null ? text : "");
    } catch (Throwable ignored) {
      // Clipboard access is best-effort.
    }
  }

  @Override
  public void pickFile(@NotNull FlixelFilePickListener listener, @NotNull String... extensions) {
    showFileDialog(listener, extensions, false);
  }

  @Override
  public void pickFiles(@NotNull FlixelFilePickListener listener, @NotNull String... extensions) {
    showFileDialog(listener, extensions, true);
  }

  @Override
  public void saveFile(
      byte @NotNull [] data,
      @NotNull String name,
      @NotNull FlixelFileSaveListener listener,
      @NotNull String... extensions) {
    showSaveDialog(data, name, listener, extensions);
  }

  @Override
  public boolean supportsNotifications() {
    return true;
  }

  @Override
  public boolean supportsClipboard() {
    return true;
  }

  @Override
  public boolean supportsFilePicker() {
    return true;
  }

  @NotNull
  @Override
  public FlixelSignal<String> onTextPasted() {
    return onTextPasted;
  }

  @NotNull
  @Override
  public FlixelList<FlixelMonitor> getMonitors() {
    return monitors;
  }

  @Override
  public @NotNull FlixelMonitor getPrimaryMonitor() {
    for (FlixelMonitor monitor : monitors) {
      if (monitor.isPrimary()) {
        return monitor;
      }
    }
    if (!monitors.isEmpty()) {
      return monitors.get(0);
    }
    return FlixelNoopMonitor.INSTANCE;
  }

  @Override
  public void openUrl(@NotNull String url) {
    try {
      ProcessBuilder pb = new ProcessBuilder();
      if (isWindows()) {
        // TODO: Find a way that doesn't open the Windows CMD window.
        pb.command("cmd.exe", "/c", "start", "", url);
      } else if (isMac()) {
        pb.command("open", url);
      } else if (isLinux()) {
        pb.command("xdg-open", url); // I'm hungry for distros.
      } else {
        log.warn("Current OS \"{}\" is not supported for opening URLs, aborting.", OS);
      }
      pb.start();
    } catch (Exception e) {
      log.error("Failed to open URL.", e);
    }
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this comes from SDL, which asks the operating system at most once every five seconds.
   */
  @Override
  public int getBatteryLevel() {
    refreshPower();
    return batteryLevel;
  }

  @NotNull
  @Override
  public FlixelBatteryState getBatteryState() {
    refreshPower();
    return batteryState;
  }

  private void refreshPower() {
    long now = System.nanoTime();
    if (powerChecked && now - powerCheckedAt < POWER_REFRESH_NANOS) {
      return;
    }
    powerChecked = true;
    powerCheckedAt = now;
    try (MemoryStack stack = MemoryStack.stackPush()) {
      IntBuffer percent = stack.mallocInt(1);
      int state = SDLPower.SDL_GetPowerInfo(null, percent);
      batteryState = switch (state) {
        case SDLPower.SDL_POWERSTATE_ON_BATTERY -> FlixelBatteryState.DISCHARGING;
        case SDLPower.SDL_POWERSTATE_NO_BATTERY -> FlixelBatteryState.NO_BATTERY;
        case SDLPower.SDL_POWERSTATE_CHARGING -> FlixelBatteryState.CHARGING;
        case SDLPower.SDL_POWERSTATE_CHARGED -> FlixelBatteryState.CHARGED;
        default -> FlixelBatteryState.UNKNOWN;
      };
      int level = percent.get(0);
      boolean hasBattery = batteryState != FlixelBatteryState.NO_BATTERY && batteryState != FlixelBatteryState.UNKNOWN;
      batteryLevel = hasBattery && level >= 0 ? Math.min(level, 100) : -1;
    } catch (Throwable e) {
      // Power information is best-effort; SDL may not be loaded yet.
      batteryState = FlixelBatteryState.UNKNOWN;
      batteryLevel = -1;
    }
  }

  @NotNull
  @Override
  public FlixelPlatform getPlatform() {
    return FlixelPlatform.DESKTOP;
  }

  /**
   * Describes how the game's code is being loaded on the desktop.
   *
   * <p>The checks run in this order, and the first match wins:
   *
   * <ol>
   *   <li>{@link FlixelRuntimeEnvironment#NATIVE_IMAGE} when the game is a GraalVM native executable.</li>
   *   <li>{@link FlixelRuntimeEnvironment#IDE} when {@link FlixelRuntimeDevice#isRunningInIDE()} says so.</li>
   *   <li>{@link FlixelRuntimeEnvironment#BUNDLED} when the game runs from a JAR on a Java runtime shipped
   *       with it: a {@code jre} folder next to the JAR (the {@code packagr} plugin's layout) or a {@code runtime}
   *       folder next to the JAR's folder (the {@code jpackage} layout).</li>
   *   <li>{@link FlixelRuntimeEnvironment#JAR} for any other runnable JAR.</li>
   *   <li>{@link FlixelRuntimeEnvironment#CLASSPATH} otherwise.</li>
   * </ol>
   *
   * <p>The result is worked out on the first call and remembered, so later calls are free.
   *
   * @return The current environment; never {@code null}.
   */
  @Override
  @NotNull
  public FlixelRuntimeEnvironment getEnvironment() {
    FlixelRuntimeEnvironment env = environment;
    if (env == null) {
      env = detectEnvironment();
      environment = env;
    }
    return env;
  }

  @Override
  @NotNull
  public String getDeviceDescription() {
    return System.getProperty("os.name", "Unknown OS") + " " + System.getProperty("os.version", "")
        + " (" + System.getProperty("os.arch", "?") + "), Java " + System.getProperty("java.version", "?");
  }

  private static FlixelRuntimeEnvironment detectEnvironment() {
    // GraalVM sets this property to "runtime" inside a native executable.
    if ("runtime".equals(System.getProperty("org.graalvm.nativeimage.imagecode"))) {
      return FlixelRuntimeEnvironment.NATIVE_IMAGE;
    }
    FlixelRuntimeDevice runtime = Flixel.runtime;
    if (runtime.isRunningInIDE()) {
      return FlixelRuntimeEnvironment.IDE;
    }
    if (!runtime.isRunningFromJar()) {
      return FlixelRuntimeEnvironment.CLASSPATH;
    }
    if (usesBundledRuntime(runtime.getWorkingDirectory(), System.getProperty("java.home"))) {
      return FlixelRuntimeEnvironment.BUNDLED;
    }
    return FlixelRuntimeEnvironment.JAR;
  }

  private static boolean usesBundledRuntime(@Nullable String jarPath, @Nullable String javaHome) {
    if (jarPath == null || javaHome == null) {
      return false;
    }
    try {
      Path jarDir = Path.of(jarPath).toAbsolutePath().normalize().getParent();
      if (jarDir == null) {
        return false;
      }
      Path home = Path.of(javaHome).toAbsolutePath().normalize();
      if (home.equals(jarDir.resolve("jre"))) {
        return true;
      }
      Path parent = jarDir.getParent();
      if (parent == null) {
        return false;
      }
      // On macOS, the Java packaging tool nests the runtime's home inside a bundle at runtime/Contents/Home.
      Path runtime = parent.resolve("runtime");
      return home.equals(runtime) || home.equals(runtime.resolve("Contents").resolve("Home"));
    } catch (InvalidPathException e) {
      return false;
    }
  }

  public FlixelLogger getLogger() {
    return log;
  }

  private static boolean tryStartProcess(ProcessBuilder pb) {
    try {
      pb.redirectError(ProcessBuilder.Redirect.DISCARD);
      pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
      pb.start();
      return true;
    } catch (IOException e) {
      return false;
    }
  }

  private static String truncateArg(String s, int maxLen) {
    if (s.length() <= maxLen) {
      return s;
    }
    return s.substring(0, maxLen);
  }

  private static String escapeOsascript(String s) {
    return s.replace("\\", "\\\\").replace("\"", "\\\"");
  }

  /**
   * Shows SDL's asynchronous open dialog and delivers the result on the main thread.
   *
   * <p>SDL may call back from another thread, so the paths are read inside the callback and the
   * listener is notified through {@link FlixelFilePickerHelpers#deliver}. The native callback and filter
   * memory are released from a queued task after the callback has returned.
   */
  private void showFileDialog(FlixelFilePickListener listener, String[] extensions, boolean many) {
    final String[] exts = FlixelFilePickerHelpers.normalize(extensions);
    final SDL_DialogFileCallback[] callback = new SDL_DialogFileCallback[1];
    final ByteBuffer[] strings = new ByteBuffer[2];
    try {
      final SDL_DialogFileFilter.Buffer filters = createFilters(exts, strings);
      callback[0] = SDL_DialogFileCallback.create((userdata, fileList, filter) -> {
        FlixelFile[] result = FlixelFilePickerHelpers.NO_FILES;
        if (fileList != 0L) {
          int count = 0;
          while (MemoryUtil.memGetAddress(fileList + (long) count * Long.BYTES) != 0L) {
            count++;
          }
          result = new FlixelFile[count];
          for (int i = 0; i < count; i++) {
            String path = MemoryUtil.memUTF8(MemoryUtil.memGetAddress(fileList + (long) i * Long.BYTES));
            result[i] = Flixel.files.absolute(path);
          }
        }
        FlixelFilePickerHelpers.deliver(listener, result);
        Flixel.runtime.queueMainThread(() -> {
          callback[0].free();
          if (filters != null) {
            filters.free();
          }
          MemoryUtil.memFree(strings[0]);
          MemoryUtil.memFree(strings[1]);
        });
      });
      SDLDialog.SDL_ShowOpenFileDialog(callback[0], 0L, 0L, filters, (CharSequence) null, many);
    } catch (Throwable t) {
      log.error("Failed to open the file picker.", t);
      FlixelFilePickerHelpers.deliver(listener, FlixelFilePickerHelpers.NO_FILES);
    }
  }

  /**
   * Shows SDL's asynchronous save dialog, writes {@code data} to the chosen path, and reports the
   * result on the main thread.
   *
   * <p>The write happens inside the SDL callback, which may run on another thread, so large files
   * do not stall the game loop. Native memory is released the same way as in
   * {@link #showFileDialog(FlixelFilePickListener, String[], boolean)}.
   */
  private void showSaveDialog(byte[] data, String name, FlixelFileSaveListener listener, String[] extensions) {
    final String[] exts = FlixelFilePickerHelpers.normalize(extensions);
    final SDL_DialogFileCallback[] callback = new SDL_DialogFileCallback[1];
    final ByteBuffer[] strings = new ByteBuffer[2];
    try {
      final SDL_DialogFileFilter.Buffer filters = createFilters(exts, strings);
      callback[0] = SDL_DialogFileCallback.create((userdata, fileList, filter) -> {
        boolean saved = false;
        long first = fileList != 0L ? MemoryUtil.memGetAddress(fileList) : 0L;
        if (first != 0L) {
          String path = FlixelFilePickerHelpers.withExtension(MemoryUtil.memUTF8(first), exts);
          saved = Flixel.files.absolute(path).writeBytes(data);
          if (!saved) {
            log.error("Failed to save the file to \"{}\".", path);
          }
        }
        FlixelFilePickerHelpers.deliver(listener, saved);
        Flixel.runtime.queueMainThread(() -> {
          callback[0].free();
          if (filters != null) {
            filters.free();
          }
          MemoryUtil.memFree(strings[0]);
          MemoryUtil.memFree(strings[1]);
        });
      });
      SDLDialog.SDL_ShowSaveFileDialog(callback[0], 0L, 0L, filters, name);
    } catch (Throwable t) {
      log.error("Failed to open the save dialog.", t);
      FlixelFilePickerHelpers.deliver(listener, false);
    }
  }

  /**
   * Builds SDL's native filter list for the given extensions.
   *
   * @param exts Extensions from {@link FlixelFilePickerHelpers#normalize(String[])}.
   * @param strings Receives the two native strings the filter points at, so the caller can free
   *     them later. Both stay {@code null} when there is no filter.
   * @return The native filter buffer, or {@code null} when every file is allowed.
   */
  @Nullable
  private static SDL_DialogFileFilter.Buffer createFilters(String[] exts, ByteBuffer[] strings) {
    if (exts.length == 0) {
      return null;
    }
    StringBuilder pattern = new StringBuilder();
    for (int i = 0; i < exts.length; i++) {
      if (i > 0) {
        pattern.append(';');
      }
      pattern.append(exts[i]);
    }
    strings[0] = MemoryUtil.memUTF8("Files");
    strings[1] = MemoryUtil.memUTF8(pattern);
    SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1);
    filters.get(0).set(strings[0], strings[1]);
    return filters;
  }

  private boolean isWindows() {
    return OS.contains("windows");
  }

  private boolean isMac() {
    return OS.contains("mac");
  }

  private boolean isLinux() {
    return OS.contains("linux");
  }
}
