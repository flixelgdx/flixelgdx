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

import com.sun.management.OperatingSystemMXBean;

import org.flixelgdx.Flixel;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelList;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFilePickListener;
import org.flixelgdx.file.FlixelFilePickerHelpers;
import org.flixelgdx.file.FlixelFileSaveListener;
import org.flixelgdx.host.FlixelBatteryState;
import org.flixelgdx.host.FlixelCpuArchitecture;
import org.flixelgdx.host.FlixelHostIntegration;
import org.flixelgdx.host.FlixelMonitor;
import org.flixelgdx.host.FlixelNoopMonitor;
import org.flixelgdx.host.FlixelPlatform;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.sdl.SDLCPUInfo;
import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLHints;
import org.lwjgl.sdl.SDLLocale;
import org.lwjgl.sdl.SDLPower;
import org.lwjgl.sdl.SDLStdinc;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.sdl.SDL_Locale;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.Objects;

/**
 * The desktop host integration.
 *
 * <p>Reports the {@link FlixelPlatform#DESKTOP Desktop} platform and provides SDL-backed clipboard
 * access and taskbar attention. Notifications are shown on macOS and Linux, but not on Windows yet.
 */
public class FlixelDesktopHostIntegration implements FlixelHostIntegration {

  /**
   * The maximum amount of characters allowed for a notification body.
   *
   * <p>Most operating systems cap it around 6000 characters, so we use the same value to follow
   * that convention, assuring no unexpected crashes happen.
   */
  public static final int MAX_NOTIFY_ARG_LEN = 6000;

  /** How long an available-memory reading stays fresh. */
  private static final long MEMORY_REFRESH_NANOS = 1_000_000_000L;

  /** How long a battery reading stays fresh, because SDL's power query is slow on some systems. */
  private static final long POWER_REFRESH_NANOS = 5_000_000_000L;

  private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
  private static final FlixelCpuArchitecture ARCH = FlixelCpuArchitecture.parse(System.getProperty("os.arch"));

  /** The line in Linux's {@code /proc/meminfo} that holds the memory programs can still use. */
  private static final byte[] MEM_AVAILABLE_KEY = "MemAvailable:".getBytes(StandardCharsets.US_ASCII);

  private long memoryCheckedAt;
  private long totalMemory = -1L;
  private long availableMemory;
  private long powerCheckedAt;

  /** The SDL window handle, or {@code 0} before the runner creates one. */
  private long windowHandle;

  final FlixelArray<FlixelMonitor> monitors = new FlixelArray<>(FlixelMonitor[]::new);

  private final FlixelLogger log = Flixel.log.tagged("Host/Desktop");
  private final FlixelSignal<String> onTextPasted = new FlixelSignal<>();
  private final FlixelSignal<Void> onLowMemory = new FlixelSignal<>();
  private final FlixelSignal<Void> onLocaleChanged = new FlixelSignal<>();
  private final FlixelArray<String> languages = new FlixelArray<>(String[]::new);
  private OperatingSystemMXBean osBean;
  private FileChannel memInfo;
  private ByteBuffer memInfoBuffer;
  private FlixelBatteryState batteryState = FlixelBatteryState.UNKNOWN;
  private int batteryLevel = -1;
  private int cpuCores;

  private boolean memoryChecked;
  private boolean osBeanChecked;
  private boolean memInfoFailed;
  private boolean powerChecked;
  private boolean localesLoaded;
  private boolean clock24;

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
      // SDL returns an empty string when the clipboard is empty or holds no text.
      if (text != null && !text.isEmpty()) {
        onTextPasted.dispatch(text);
      }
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
  public void pickFolder(@NotNull FlixelFilePickListener listener) {
    showFolderDialog(listener);
  }

  @Override
  public void saveFile(
      byte @NotNull [] data,
      @NotNull String name,
      @NotNull FlixelFileSaveListener listener,
      @NotNull String... extensions) {
    showSaveDialog(data, name, listener, extensions);
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this is {@code true} on macOS and Linux. Windows notifications are not implemented yet.
   */
  @Override
  public boolean supportsNotifications() {
    return isMac() || isLinux();
  }

  @Override
  public boolean supportsWakeLock() {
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

  @Override
  public boolean supportsFolderPicker() {
    return true;
  }

  @Override
  public boolean supportsMonitors() {
    return true;
  }

  @NotNull
  @Override
  public FlixelSignal<String> onTextPasted() {
    return onTextPasted;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this comes from SDL, which reads the operating system's language settings.
   */
  @NotNull
  @Override
  public FlixelList<String> getPreferredLanguages() {
    if (!localesLoaded) {
      refreshLocales();
    }
    return languages;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this is a guess from the usual clock style of {@link #getSystemLocale()}.
   */
  @Override
  public boolean uses24HourClock() {
    if (!localesLoaded) {
      refreshLocales();
    }
    return clock24;
  }

  @NotNull
  @Override
  public FlixelSignal<Void> onLocaleChanged() {
    return onLocaleChanged;
  }

  /**
   * Reads the preferred languages again and fires {@link #onLocaleChanged()}. The runner calls this when SDL
   * reports that the system language changed.
   */
  void handleLocaleChanged() {
    refreshLocales();
    onLocaleChanged.dispatch();
  }

  private void refreshLocales() {
    localesLoaded = true;
    languages.clear();
    try {
      PointerBuffer locales = SDLLocale.SDL_GetPreferredLocales();
      if (locales != null) {
        try {
          for (int i = 0; i < locales.remaining(); i++) {
            long address = locales.get(i);
            if (address == 0L) {
              break;
            }
            SDL_Locale locale = SDL_Locale.create(address);
            languages.add(toLanguageTag(locale.languageString(), locale.countryString()));
          }
        } finally {
          SDLStdinc.SDL_free(locales);
        }
      }
    } catch (Throwable e) {
      // SDL may not be loaded yet; fall back to the Java runtime's default locale.
      languages.clear();
    }
    if (languages.isEmpty()) {
      String tag = Locale.getDefault().toLanguageTag();
      if (!tag.isEmpty() && !tag.equals("und")) {
        languages.add(tag);
      }
    }
    clock24 = false;
    if (!languages.isEmpty()) {
      Locale locale = Locale.forLanguageTag(languages.get(0));
      if (DateFormat.getTimeInstance(DateFormat.SHORT, locale) instanceof SimpleDateFormat format) {
        String pattern = format.toPattern();
        clock24 = pattern.indexOf('H') >= 0 || pattern.indexOf('k') >= 0;
      }
    }
  }

  private static String toLanguageTag(String language, @Nullable String country) {
    return country == null || country.isEmpty() ? language : language + "-" + country;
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

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this goes through SDL and lasts until the player focuses the window. Before the
   * window exists, it does nothing.
   */
  @Override
  public void requestAttention() {
    long handle = windowHandle;
    // Some window managers only clear the request when the window gains focus, so a window that already has
    // it would stay highlighted.
    if (handle == 0L || (SDLVideo.SDL_GetWindowFlags(handle) & SDLVideo.SDL_WINDOW_INPUT_FOCUS) != 0L) {
      return;
    }
    SDLVideo.SDL_FlashWindow(handle, SDLVideo.SDL_FLASH_UNTIL_FOCUSED);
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
   * <p>On the desktop this goes through SDL, which keeps the screen awake from the start.
   */
  @Override
  public void keepScreenAwake(boolean awake) {
    // SDL reads the hint when it starts, so a call made before the window exists still counts. Once SDL is
    // running, only the calls below have an effect.
    SDLHints.SDL_SetHint(SDLHints.SDL_HINT_VIDEO_ALLOW_SCREENSAVER, awake ? "0" : "1");
    if (awake) {
      SDLVideo.SDL_DisableScreenSaver();
    } else {
      SDLVideo.SDL_EnableScreenSaver();
    }
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this comes from SDL and is read once.
   */
  @Override
  public long getTotalMemory() {
    long total = totalMemory;
    if (total < 0L) {
      try {
        total = Math.max(0L, SDLCPUInfo.SDL_GetSystemRAM()) * 1024L * 1024L;
      } catch (Throwable e) {
        // SDL may not be loaded; report unknown.
        total = 0L;
      }
      totalMemory = total;
    }
    return total;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Linux this is the {@code MemAvailable} line of {@code /proc/meminfo}, the same number the
   * {@code free} command shows as "available". It counts the disk cache, which Linux fills unused memory
   * with and hands back to programs as soon as they need it. On other systems, and on Linux kernels too
   * old to have that line, it comes from the Java runtime's operating system bean, which HotSpot and
   * GraalVM native images provide. Other Java runtimes may report {@code 0}.
   */
  @Override
  public long getAvailableMemory() {
    long now = System.nanoTime();
    if (memoryChecked && now - memoryCheckedAt < MEMORY_REFRESH_NANOS) {
      return availableMemory;
    }
    memoryChecked = true;
    memoryCheckedAt = now;
    if (isLinux()) {
      long linuxAvailable = readMemAvailable();
      if (linuxAvailable >= 0L) {
        availableMemory = linuxAvailable;
        return availableMemory;
      }
    }
    if (!osBeanChecked) {
      osBeanChecked = true;
      if (ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean bean) {
        osBean = bean;
      }
    }
    availableMemory = osBean != null ? Math.max(0L, osBean.getFreeMemorySize()) : 0L;
    return availableMemory;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this fires when SDL reports a low-memory event, which desktop systems rarely send.
   */
  @NotNull
  @Override
  public FlixelSignal<Void> onLowMemory() {
    return onLowMemory;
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

  /**
   * Reads the {@code MemAvailable} line of Linux's {@code /proc/meminfo}.
   *
   * <p>The file is opened once and read again from the start on each call into the same buffer, so a
   * reading allocates nothing. If the file cannot be read or has no such line, this gives up for good.
   *
   * @return The available memory in bytes, or {@code -1} when it cannot be read.
   */
  private long readMemAvailable() {
    if (memInfoFailed) {
      return -1L;
    }
    try {
      if (memInfo == null) {
        memInfo = FileChannel.open(Path.of("/proc/meminfo"), StandardOpenOption.READ);
        memInfoBuffer = ByteBuffer.allocate(8192);
      }
      ByteBuffer buffer = memInfoBuffer;
      buffer.clear();
      long position = 0L;
      int read;
      while (buffer.hasRemaining() && (read = memInfo.read(buffer, position)) > 0) {
        position += read;
      }
      long kib = findKib(buffer.array(), buffer.position());
      if (kib >= 0L) {
        return kib * 1024L;
      }
    } catch (IOException | RuntimeException e) {
      log.warn("Could not read /proc/meminfo, falling back to the Java runtime's free memory.");
    }
    memInfoFailed = true;
    return -1L;
  }

  /**
   * Finds the {@code MemAvailable} line in the raw text of {@code /proc/meminfo} and parses its value.
   *
   * @param text The bytes read from the file.
   * @param length How many of those bytes are valid.
   * @return The value in KiB, or {@code -1} if the line is missing or malformed.
   */
  private static long findKib(byte[] text, int length) {
    byte[] key = MEM_AVAILABLE_KEY;
    int lineStart = 0;
    while (lineStart + key.length <= length) {
      boolean match = true;
      for (int i = 0; i < key.length; i++) {
        if (text[lineStart + i] != key[i]) {
          match = false;
          break;
        }
      }
      if (match) {
        int i = lineStart + key.length;
        while (i < length && text[i] == ' ') {
          i++;
        }
        long value = 0L;
        int digits = 0;
        while (i < length && text[i] >= '0' && text[i] <= '9') {
          value = value * 10L + (text[i] - '0');
          digits++;
          i++;
        }
        return digits > 0 ? value : -1L;
      }
      while (lineStart < length && text[lineStart] != '\n') {
        lineStart++;
      }
      lineStart++;
    }
    return -1L;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On the desktop this comes from SDL, falling back to the Java runtime's count when SDL is not loaded.
   */
  @Override
  public int getCpuCores() {
    int cores = cpuCores;
    if (cores <= 0) {
      try {
        cores = SDLCPUInfo.SDL_GetNumLogicalCPUCores();
      } catch (Throwable e) {
        // SDL may not be loaded yet; fall back to the Java runtime's answer.
        cores = 0;
      }
      if (cores <= 0) {
        cores = Runtime.getRuntime().availableProcessors();
      }
      cpuCores = cores;
    }
    return cores;
  }

  @NotNull
  @Override
  public FlixelCpuArchitecture getCpuArchitecture() {
    return ARCH;
  }

  @NotNull
  @Override
  public FlixelPlatform getPlatform() {
    return FlixelPlatform.DESKTOP;
  }

  @Override
  @NotNull
  public String getDeviceDescription() {
    return System.getProperty("os.name", "Unknown OS") + " " + System.getProperty("os.version", "")
        + " (" + System.getProperty("os.arch", "?") + "), Java " + System.getProperty("java.version", "?");
  }

  public FlixelLogger getLogger() {
    return log;
  }

  public long getWindowHandle() {
    return windowHandle;
  }

  /**
   * Binds the native SDL window that {@link #requestAttention()} highlights. The
   * {@link FlixelDesktopRunner runner} calls this once the window exists.
   *
   * @param windowHandle The native SDL_Window pointer, or {@code 0} for none.
   */
  public void setWindowHandle(long windowHandle) {
    this.windowHandle = windowHandle;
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
        FlixelFilePickerHelpers.deliver(listener, readPaths(fileList));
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
   * Shows SDL's asynchronous folder dialog and delivers the result on the main thread.
   *
   * <p>The callback follows the same rules as {@link #showFileDialog}: paths are read inside it, and
   * its native memory is released from a queued task once it has returned.
   */
  private void showFolderDialog(FlixelFilePickListener listener) {
    final SDL_DialogFileCallback[] callback = new SDL_DialogFileCallback[1];
    try {
      callback[0] = SDL_DialogFileCallback.create((userdata, fileList, filter) -> {
        FlixelFilePickerHelpers.deliver(listener, readPaths(fileList));
        Flixel.runtime.queueMainThread(() -> callback[0].free());
      });
      SDLDialog.SDL_ShowOpenFolderDialog(callback[0], 0L, 0L, (CharSequence) null, false);
    } catch (Throwable t) {
      log.error("Failed to open the folder picker.", t);
      FlixelFilePickerHelpers.deliver(listener, FlixelFilePickerHelpers.NO_FILES);
    }
  }

  /**
   * Turns the null-terminated path list SDL passes to a dialog callback into file handles.
   *
   * @param fileList The address of the list, or {@code 0} if the dialog failed.
   * @return The chosen files or folders; empty on cancel or failure.
   */
  @NotNull
  private static FlixelFile[] readPaths(long fileList) {
    if (fileList == 0L) {
      return FlixelFilePickerHelpers.NO_FILES;
    }
    int count = 0;
    while (MemoryUtil.memGetAddress(fileList + (long) count * Long.BYTES) != 0L) {
      count++;
    }
    FlixelFile[] result = new FlixelFile[count];
    for (int i = 0; i < count; i++) {
      String path = MemoryUtil.memUTF8(MemoryUtil.memGetAddress(fileList + (long) i * Long.BYTES));
      result[i] = Flixel.files.absolute(path);
    }
    return result;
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
