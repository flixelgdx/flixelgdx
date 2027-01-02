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
package org.flixelgdx.host;

import org.flixelgdx.Flixel;
import org.flixelgdx.collections.FlixelList;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFilePickListener;
import org.flixelgdx.file.FlixelFilePickerHelpers;
import org.flixelgdx.file.FlixelFileSaveListener;
import org.flixelgdx.runtime.FlixelRuntimeDevice;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;

/**
 * Host platform integration for notifications, display management, and clipboard access.
 *
 * <h2>Web notification permission</h2>
 *
 * <p>Browsers require explicit user permission before showing notifications. On the web backend,
 * {@link #supportsNotifications()} returns {@code false} until permission has been granted.
 * Call {@link #requestNotificationPermission()} early, ideally during a loading screen or in
 * response to a user gesture before sending any notifications. On desktop, permission is implicit
 * and {@link #requestNotificationPermission()} is a no-op.
 *
 * <h2>Clipboard paste callbacks</h2>
 *
 * <p>Paste operations are asynchronous. Register a handler on {@link #onTextPasted()} before
 * calling {@link #pasteFromClipboard()}. The signal fires once the platform has retrieved the
 * data. Handlers may not be called on the game's main thread; because of this, wrap any calls
 * with {@link FlixelRuntimeDevice#queueMainThread(Runnable) Flixel.runtime.queueMainThread(...)}.
 *
 * <h2>File picker</h2>
 *
 * <p>{@link #pickFile(FlixelFilePickListener, String...)} and
 * {@link #pickFiles(FlixelFilePickListener, String...)} open the system file dialog without freezing
 * the game. They return right away and call your {@link FlixelFilePickListener} later, on the main
 * thread, with a possibly empty array of files. On the web, the browser only allows the dialog to
 * open from a user gesture, so call these from a click or key handler.
 *
 * <p>{@link #pickFolder(FlixelFilePickListener)} works the same way but asks for a whole folder, which
 * suits mod folders and song libraries. Fewer platforms have a folder dialog, so it has its own check,
 * {@link #supportsFolderPicker()}.
 *
 * <p>{@link #saveFile(byte[], String, FlixelFileSaveListener, String...)} is the other direction:
 * the game hands over bytes, the user chooses where to save them, and a
 * {@link FlixelFileSaveListener} hears whether the file was written.
 *
 * <p>Example:
 *
 * <pre>{@code
 * // Send a notification and flash the game's icon in the task bar.
 * Flixel.host.sendNotification("Ready", "Your level finished loading.");
 * Flixel.host.requestAttention();
 *
 * // Clipboard (copy).
 * Flixel.host.copyToClipboard(saveCode);
 *
 * // Clipboard (paste).
 * Flixel.host.onTextPasted().add(text -> {
 *   if (text != null) {
 *     Flixel.runtime.queueMainThread(() -> saveCodeField.setText(text));
 *   }
 * });
 * Flixel.host.pasteFromClipboard();
 *
 * // File picker (one PNG or JPG).
 * Flixel.host.pickFile(files -> {
 *   if (files.length > 0) {
 *     byte[] data = files[0].readBytes();
 *   }
 * }, "png", "jpg");
 *
 * // Folder picker (every OGG directly inside the chosen folder).
 * Flixel.host.pickFolder(folders -> {
 *   if (folders.length > 0) {
 *     FlixelFile[] songs = folders[0].list(".ogg");
 *   }
 * });
 *
 * // Save dialog (export a level).
 * Flixel.host.saveFile(levelBytes, "level.json", saved -> {}, "json");
 * }</pre>
 *
 * @see Flixel#host
 */
public interface FlixelHostIntegration {

  /**
   * Prompts the user to grant notification permission for this origin.
   *
   * <p>On the web backend this triggers the browser permission dialog. It must be called in
   * response to a user gesture (button press, key press, etc.) or the browser will silently
   * ignore it. Once granted, {@link #supportsNotifications()} returns {@code true} and
   * subsequent {@link #sendNotification(String, String)} calls will display toasts.
   *
   * <p>On desktop, permission is implicit and this method does nothing.
   */
  default void requestNotificationPermission() {}

  /**
   * Prompts the user to grant permission for obtaining monitor information for this origin.
   *
   * <p>On the web backend this triggers the browser permission dialog. It must be called in
   * response to a user gesture (button press, key press, etc.) or the browser will silently
   * ignore it. If granted, {@link #getMonitors()} returns a real list of all the monitors that
   * are connected to the user's computer; otherwise, it returns empty.
   *
   * <p>On desktop, permission is implicit and this method does nothing.
   */
  default void requestMonitorPermission() {}

  /**
   * Asks the window manager to highlight this app (taskbar entry flash, dock bounce, and similar).
   *
   * <p>On desktop, the highlight lasts until the player focuses the window, and nothing happens if the
   * window already has focus. On the web backend, this flashes the browser tab title while the tab is
   * in the background. On Android, it does nothing.
   */
  default void requestAttention() {}

  /**
   * Prevents the display from sleeping while the game is running.
   *
   * <p>Pass {@code true} to keep the screen on and {@code false} to let it sleep again. On desktop the
   * screen already stays on while the game runs, so there you only need this method to allow sleeping,
   * for example on a pause screen. On the web backend this uses the Screen Wake Lock API, and the screen
   * may sleep until you ask for it. Has no effect on platforms where {@link #supportsWakeLock()} returns
   * {@code false}.
   *
   * @param awake {@code true} to keep the screen on, {@code false} to release the lock.
   */
  default void keepScreenAwake(boolean awake) {}

  /**
   * Sets a message shown to the user when they attempt to close the game.
   *
   * <p>On the web backend this hooks {@code window.beforeunload}. Pass {@code null} to remove the
   * guard. On desktop this is a no-op.
   *
   * @param message The warning message, or {@code null} to clear the exit guard.
   */
  default void setExitConfirmation(@Nullable String message) {}

  /**
   * Shows a non-blocking notification using the platform provider (Notification Center on macOS,
   * {@code notify-send} or {@code zenity} on Linux, browser toasts on web).
   *
   * <p>Has no effect on platforms where {@link #supportsNotifications()} returns {@code false}, which
   * currently includes Windows and Android.
   *
   * <p>On the web backend, notifications require prior permission. Call
   * {@link #requestNotificationPermission()} first and confirm {@link #supportsNotifications()}
   * returns {@code true} before calling this method.
   *
   * @param title Short title, or {@code null} to use a blank title when the OS allows it.
   * @param message Body text; must not be {@code null}.
   */
  default void sendNotification(@Nullable String title, @NotNull String message) {}

  /**
   * Copies {@code text} to the system clipboard.
   *
   * <p>Has no effect on platforms where {@link #supportsClipboard()} returns {@code false}.
   *
   * @param text The text to copy; must not be {@code null}.
   */
  default void copyToClipboard(@NotNull String text) {}

  /**
   * Requests a text read from the system clipboard.
   *
   * <p>The result is delivered asynchronously via {@link #onTextPasted()}. Register a handler
   * on that signal before calling this method. If the clipboard is empty or does not contain
   * text, the signal is not dispatched.
   *
   * <p>Has no effect on platforms where {@link #supportsClipboard()} returns {@code false}.
   */
  default void pasteFromClipboard() {}

  /**
   * Opens the system file picker so the user can choose any one file.
   *
   * <p>This is a shortcut for {@link #pickFile(FlixelFilePickListener, String...)} with no filter.
   *
   * @param listener Receives the result; see {@link #pickFile(FlixelFilePickListener, String...)}.
   */
  default void pickFile(@NotNull FlixelFilePickListener listener) {
    pickFile(listener, FlixelFilePickerHelpers.NO_FILTER);
  }

  /**
   * Opens the system file picker so the user can choose one file.
   *
   * <p>{@code extensions} restricts what can be chosen. Pass bare extensions without a dot, such as
   * {@code "png"} or {@code "png", "jpg"}; case, a leading dot, and a leading {@code *.} are ignored.
   * Pass none (or {@code "*"}) to allow any file.
   *
   * <p>On the web, browsers only open the picker from a user gesture, so call this from a click or
   * key handler. The returned {@link FlixelFile} is a read-only in-memory copy.
   * Check {@link #supportsFilePicker()} first: on unsupported platforms the listener is called
   * immediately with an empty array.
   *
   * <p>Example:
   *
   * <pre>{@code
   * Flixel.host.pickFile(files -> {
   *   if (files.length > 0) {
   *     String json = files[0].readString();
   *   }
   * }, "json");
   * }</pre>
   *
   * @param listener Receives the chosen file, or an empty array on cancel.
   * @param extensions The allowed extensions; empty allows any file.
   */
  default void pickFile(@NotNull FlixelFilePickListener listener, @NotNull String... extensions) {
    listener.onPick(FlixelFilePickerHelpers.NO_FILES);
  }

  /**
   * Opens the system file picker so the user can choose any number of files.
   *
   * <p>This is a shortcut for {@link #pickFiles(FlixelFilePickListener, String...)} with no filter.
   *
   * @param listener Receives the result; see {@link #pickFiles(FlixelFilePickListener, String...)}.
   */
  default void pickFiles(@NotNull FlixelFilePickListener listener) {
    pickFiles(listener, FlixelFilePickerHelpers.NO_FILTER);
  }

  /**
   * Opens the system file picker so the user can choose several files at once.
   *
   * <p>It behaves like {@link #pickFile(FlixelFilePickListener, String...)} (asynchronous, main
   * thread delivery, user gesture required on the web, same extension rules), except the listener
   * receives every file the user selected. The array is empty if the user canceled.
   *
   * <p>Example:
   *
   * <pre>{@code
   * Flixel.host.pickFiles(files -> {
   *   for (int i = 0; i < files.length; i++) {
   *     importSong(files[i]);
   *   }
   * }, "ogg", "mp3");
   * }</pre>
   *
   * @param listener Receives the chosen files, or an empty array on cancel.
   * @param extensions The allowed extensions; empty allows any file.
   */
  default void pickFiles(@NotNull FlixelFilePickListener listener, @NotNull String... extensions) {
    listener.onPick(FlixelFilePickerHelpers.NO_FILES);
  }

  /**
   * Opens the system folder picker so the user can choose one folder to read from.
   *
   * <p>Think of {@link #pickFile(FlixelFilePickListener, String...)} as being handed one sheet of
   * paper, and this as being handed the whole binder: you receive the folder itself and look through
   * it with {@link FlixelFile#list()}. That method only returns direct children, so call it again on
   * any child whose {@link FlixelFile#isDirectory()} is {@code true} to go deeper.
   *
   * <p>Like the other pickers, this returns right away and calls the listener later on the main
   * thread. Check {@link #supportsFolderPicker()} first: on unsupported platforms the listener is
   * called immediately with an empty array.
   *
   * <p>Example:
   *
   * <pre>{@code
   * Flixel.host.pickFolder(folders -> {
   *   if (folders.length == 0) {
   *     return; // The user canceled.
   *   }
   *   FlixelFile[] children = folders[0].list();
   *   for (int i = 0; i < children.length; i++) {
   *     if (children[i].isDirectory()) {
   *       loadMod(children[i]);
   *     }
   *   }
   * });
   * }</pre>
   *
   * @param listener Receives an array holding the chosen folder, or an empty array on cancel.
   */
  default void pickFolder(@NotNull FlixelFilePickListener listener) {
    listener.onPick(FlixelFilePickerHelpers.NO_FILES);
  }

  /**
   * Opens the system save dialog so the user can choose where to save {@code data}.
   *
   * <p>This is a shortcut for {@link #saveFile(byte[], String, FlixelFileSaveListener, String...)}
   * that ignores the result and uses no filter.
   *
   * @param data The bytes to write.
   * @param name The suggested file name, such as {@code "level.json"}.
   */
  default void saveFile(byte @NotNull [] data, @NotNull String name) {
    saveFile(data, name, FlixelFileSaveListener.NONE, FlixelFilePickerHelpers.NO_FILTER);
  }

  /**
   * Opens the system save dialog so the user can choose where to save the text in {@code data}.
   *
   * <p>This is a shortcut for {@link #saveFile(String, String, FlixelFileSaveListener, String...)}
   * that ignores the result and uses no filter.
   *
   * @param data The text to write, saved as UTF-8.
   * @param name The suggested file name, such as {@code "level.json"}.
   */
  default void saveFile(@NotNull String data, @NotNull String name) {
    saveFile(data, name, FlixelFileSaveListener.NONE);
  }

  /**
   * Opens the system save dialog so the user can choose where to save {@code data}.
   *
   * <p>This is a shortcut for {@link #saveFile(byte[], String, FlixelFileSaveListener, String...)}
   * with no filter.
   *
   * @param data The bytes to write.
   * @param name The suggested file name, such as {@code "level.json"}.
   * @param listener Receives whether the data was saved.
   */
  default void saveFile(byte @NotNull [] data, @NotNull String name, @NotNull FlixelFileSaveListener listener) {
    saveFile(data, name, listener, FlixelFilePickerHelpers.NO_FILTER);
  }

  /**
   * Opens the system save dialog so the user can choose where to save the text in {@code data}.
   *
   * <p>This is a shortcut for {@link #saveFile(String, String, FlixelFileSaveListener, String...)}
   * with no filter.
   *
   * @param data The text to write, saved as UTF-8.
   * @param name The suggested file name, such as {@code "level.json"}.
   * @param listener Receives whether the data was saved.
   */
  default void saveFile(@NotNull String data, @NotNull String name, @NotNull FlixelFileSaveListener listener) {
    saveFile(data, name, listener, FlixelFilePickerHelpers.NO_FILTER);
  }

  /**
   * Opens the system save dialog so the user can choose where to save {@code data}.
   *
   * <p>This is the opposite of {@link #pickFile(FlixelFilePickListener, String...)}: instead of
   * reading a file the user chose, the game hands over bytes and the user chooses where they go.
   * The framework writes the file for you, so it works the same way everywhere, including the web
   * and Android where games cannot write to arbitrary paths themselves. Like the picker, this
   * returns right away and calls {@code listener} later on the main thread.
   *
   * <p>{@code name} is the suggested file name shown in the dialog. {@code extensions} follows the
   * same rules as the picker; if the user types a name without an extension, the first one is added.
   *
   * <p>Platform notes:
   *
   * <ul>
   *   <li>On the web, call this from a click or key handler. Browsers with the File System Access
   *       API show a real save dialog; others download the file straight to the user's downloads
   *       folder, and the listener then reports {@code true} as soon as the download starts.</li>
   *   <li>On Android, the system document picker is shown and the file is written through the
   *       chosen document provider.</li>
   *   <li>On unsupported platforms (see {@link #supportsFilePicker()}) the listener is called
   *       immediately with {@code false}.</li>
   * </ul>
   *
   * <p>Example:
   *
   * <pre>{@code
   * byte[] data = levelJson.getBytes(StandardCharsets.UTF_8);
   * Flixel.host.saveFile(data, "my-level.json", saved -> {
   *   if (saved) {
   *     showToast("Level exported!");
   *   }
   * }, "json");
   * }</pre>
   *
   * @param data The bytes to write. The array is not copied, so do not change it until the
   *     listener is called.
   * @param name The suggested file name, such as {@code "level.json"}.
   * @param listener Receives {@code true} if the data was saved, or {@code false} on cancel or failure.
   * @param extensions The allowed extensions; empty allows any file.
   */
  default void saveFile(
      byte @NotNull [] data,
      @NotNull String name,
      @NotNull FlixelFileSaveListener listener,
      @NotNull String... extensions) {
    listener.onSave(false);
  }

  /**
   * Opens the system save dialog so the user can choose where to save the text in {@code data}.
   *
   * <p>The text is encoded as UTF-8 and passed to
   * {@link #saveFile(byte[], String, FlixelFileSaveListener, String...)}, so everything said there
   * (platform notes, extension rules, main thread delivery) applies here too.
   *
   * <p>Example:
   *
   * <pre>{@code
   * Flixel.host.saveFile(levelJson, "my-level.json", saved -> {
   *   if (saved) {
   *     showToast("Level exported!");
   *   }
   * }, "json");
   * }</pre>
   *
   * @param data The text to write, saved as UTF-8.
   * @param name The suggested file name, such as {@code "level.json"}.
   * @param listener Receives {@code true} if the data was saved, or {@code false} on cancel or failure.
   * @param extensions The allowed extensions; empty allows any file.
   */
  default void saveFile(
      @NotNull String data,
      @NotNull String name,
      @NotNull FlixelFileSaveListener listener,
      @NotNull String... extensions) {
    saveFile(data.getBytes(StandardCharsets.UTF_8), name, listener, extensions);
  }

  /**
   * Returns {@code true} if {@link #sendNotification(String, String)} is expected to do useful
   * work on this platform session. On the web backend, returns {@code true} only after
   * {@link #requestNotificationPermission()} has been granted by the user.
   *
   * @return {@code true} if notifications are supported and permitted on this platform.
   */
  default boolean supportsNotifications() {
    return false;
  }

  /**
   * Returns {@code true} if {@link #keepScreenAwake(boolean)} is supported on this platform.
   *
   * @return {@code true} if the wake lock feature is available on this platform.
   */
  default boolean supportsWakeLock() {
    return false;
  }

  /**
   * Returns {@code true} if text clipboard operations ({@link #copyToClipboard(String)} and
   * {@link #pasteFromClipboard()}) are supported on this platform.
   *
   * @return {@code true} if clipboard read and write operations are available on this platform.
   */
  default boolean supportsClipboard() {
    return false;
  }

  /**
   * Returns {@code true} if the file picker and save dialog methods are supported on this platform.
   *
   * @return {@code true} if {@link #pickFile(FlixelFilePickListener, String...)},
   *     {@link #pickFiles(FlixelFilePickListener, String...)}, and
   *     {@link #saveFile(byte[], String, FlixelFileSaveListener, String...)} can show a dialog.
   */
  default boolean supportsFilePicker() {
    return false;
  }

  /**
   * Returns {@code true} if the folder picker is supported on this platform.
   *
   * <p>This is separate from {@link #supportsFilePicker()} because some platforms can show a file
   * dialog but have no way to choose a folder.
   *
   * @return {@code true} if {@link #pickFolder(FlixelFilePickListener)} can show a dialog.
   */
  default boolean supportsFolderPicker() {
    return false;
  }

  /**
   * Returns {@code true} if monitor information is supported or allowed on this platform.
   *
   * @return {@code true} if monitor enumeration is available on this platform.
   */
  default boolean supportsMonitors() {
    return false;
  }

  /**
   * Signal dispatched when {@link #pasteFromClipboard()} resolves with text content.
   *
   * <p>The dispatched value is the pasted text. Handlers may be called off the game thread.
   * Synchronize access or post to the main thread via
   * {@link FlixelRuntimeDevice#queueMainThread(Runnable) Flixel.runtime.queueMainThread(() -> {...})}
   * before modifying shared game state.
   *
   * @return The signal; never {@code null}.
   */
  @NotNull
  FlixelSignal<String> onTextPasted();

  /**
   * Lists the physical monitors attached to the machine.
   *
   * <p>This is mainly a desktop feature: use it to build a "which screen" setting or to place a
   * fullscreen window on a chosen display. Each returned {@link FlixelMonitor} also reports its own
   * size and position, so this is where you obtain monitor dimensions too. On platforms without a
   * real monitor list, return an empty array.
   *
   * <p>Implementations should return a cached array rather than building a new one per call, so
   * reading this every frame does not allocate.
   *
   * @return The attached monitors, possibly empty; never {@code null}.
   */
  @NotNull
  FlixelList<FlixelMonitor> getMonitors();

  /**
   * Returns the primary monitor, where the OS usually places new windows and system UI.
   *
   * <p>Platforms that cannot report a monitor return {@link FlixelNoopMonitor#INSTANCE} rather than
   * {@code null}, so callers never have to null-check.
   *
   * @return The primary monitor; never {@code null}.
   */
  @NotNull
  default FlixelMonitor getPrimaryMonitor() {
    return FlixelNoopMonitor.INSTANCE;
  }

  /**
   * Opens a website URL in an external browser.
   *
   * @param url The URL to open.
   */
  default void openUrl(@NotNull String url) {}

  /**
   * Returns the platform this game is running on.
   *
   * <p>Compare against the {@link FlixelPlatform} constants with {@code ==}, for example
   * {@code Flixel.host.getPlatform() == FlixelPlatform.DESKTOP}. Defaults to
   * {@link FlixelPlatform#UNKNOWN} until a host integration is installed.
   *
   * @return The current platform; never {@code null}.
   */
  @NotNull
  default FlixelPlatform getPlatform() {
    return FlixelPlatform.UNKNOWN;
  }

  /**
   * Describes the machine the game runs on in one line, for example the operating system and its version on a
   * desktop, the phone model and Android version on a phone, or the browser on the web.
   *
   * <p>The remote debugger shows this text next to the connected game so you can tell devices apart.
   *
   * @return A short human-readable description; {@code "Unknown"} when the platform cannot tell.
   */
  @NotNull
  default String getDeviceDescription() {
    return "Unknown";
  }

  /**
   * Returns the total amount of memory (RAM) installed in the machine, in bytes.
   *
   * <p>This is the whole machine's memory, not the game's own Java heap (for that, see
   * {@link FlixelRuntimeDevice#getJavaHeap()}). Use it to pick sensible defaults, such as a smaller texture
   * cache on a phone with little memory.
   *
   * <p>Desktop and Android report the exact amount. On the web, only Chromium-based browsers report it,
   * and only roughly: the browser rounds it to a few fixed sizes (such as 4 or 8 GiB) on purpose, so sites
   * cannot use it to identify a device.
   *
   * @return The total memory in bytes, or {@code 0} when the platform cannot tell.
   */
  default long getTotalMemory() {
    return 0L;
  }

  /**
   * Returns how much of the machine's memory (RAM) is free for programs to use right now, in bytes.
   *
   * <p>The value is refreshed about once per second, so it is cheap to read every frame. Desktop and
   * Android report it. The web cannot, and returns {@code 0}.
   *
   * @return The available memory in bytes, or {@code 0} when the platform cannot tell.
   */
  default long getAvailableMemory() {
    return 0L;
  }

  /**
   * Signal dispatched when the operating system warns that the machine is running low on memory.
   *
   * <p>When this fires, free anything you can rebuild later, such as cached textures or sounds that are
   * not on screen. If the game ignores the warning, the system may close it to get memory back. The signal
   * carries no data, and it always fires on the game's main thread, so handlers can touch game objects
   * directly.
   *
   * <p>Mobile systems send this warning. Desktop systems rarely do, and browsers never do.
   *
   * <p>Example:
   *
   * <pre>{@code
   * Flixel.host.onLowMemory().add(data -> levelCache.clear());
   * }</pre>
   *
   * @return The signal; never {@code null}.
   */
  @NotNull
  FlixelSignal<Void> onLowMemory();

  /**
   * Returns how full the device's battery is, as a whole number from {@code 0} (empty) to {@code 100}
   * (full).
   *
   * <p>Every platform reports the same 0 to 100 scale, so the same check works everywhere. The value is
   * refreshed every few seconds rather than on every call, so it is cheap enough to read each frame.
   *
   * <p>Desktop and Android report it. On the web, only Chromium-based browsers have the Battery API; other
   * browsers report {@code -1}. A browser with no battery to read pretends there is a full battery on the
   * charger, which looks exactly like a laptop that is plugged in and fully charged, so the web reports
   * {@code -1} for both.
   *
   * <p>Example:
   *
   * <pre>{@code
   * int battery = Flixel.host.getBatteryLevel();
   * if (battery >= 0 && battery < 15 && Flixel.host.getBatteryState() == FlixelBatteryState.DISCHARGING) {
   *   lowBatteryIcon.visible = true;
   * }
   * }</pre>
   *
   * @return The battery level from {@code 0} to {@code 100}, or {@code -1} when the device has no
   *     battery or the platform cannot tell.
   */
  default int getBatteryLevel() {
    return -1;
  }

  /**
   * Returns whether the device runs on battery, is charging, or has no battery at all.
   *
   * <p>Like {@link #getBatteryLevel()}, the value is refreshed every few seconds and is cheap to read.
   * Desktop and Android report it, and so do Chromium-based browsers. A browser with no battery to read
   * pretends there is a full battery on the charger, and the Battery API cannot tell that apart from a
   * laptop that is plugged in and fully charged, so the web reports {@link FlixelBatteryState#UNKNOWN}
   * for both.
   *
   * @return The current battery state; never {@code null}. Defaults to {@link FlixelBatteryState#UNKNOWN}.
   */
  @NotNull
  default FlixelBatteryState getBatteryState() {
    return FlixelBatteryState.UNKNOWN;
  }

  /**
   * Returns {@code true} when the player has turned on the system's power-saving mode.
   *
   * <p>When power saving is on, the player is asking apps to use less energy, so a game may want to cap
   * its frame rate or skip optional effects. Only Android reports this today. Every other platform
   * returns {@code false}.
   *
   * @return {@code true} if power-saving mode is on, {@code false} if it is off or the platform cannot
   *     tell.
   */
  default boolean isPowerSaveMode() {
    return false;
  }

  /**
   * Returns how hot the device is running, as reported by the operating system.
   *
   * <p>See {@link FlixelThermalState} for what each state means. Android reports this on Android 10 (API
   * 29) and newer. Every other platform returns {@link FlixelThermalState#UNKNOWN}.
   *
   * @return The current thermal state; never {@code null}.
   */
  @NotNull
  default FlixelThermalState getThermalState() {
    return FlixelThermalState.UNKNOWN;
  }

  /**
   * Returns how many processor cores (logical CPUs) the machine has.
   *
   * <p>Logical cores count each hardware thread, so a 4-core processor with hyper-threading reports
   * {@code 8}. Use this to decide how many worker threads are worth starting for background work such as
   * loading or path finding. Desktop, Android, and the web all report it.
   *
   * @return The number of logical cores, or {@code -1} when the platform cannot tell.
   */
  default int getCpuCores() {
    return -1;
  }

  /**
   * Returns the kind of processor the machine has.
   *
   * <p>See {@link FlixelCpuArchitecture} for the common values. Desktop and Android report it. Browsers do not
   * say which processor they run on, so the web reports {@link FlixelCpuArchitecture#UNKNOWN}.
   *
   * @return The processor architecture; never {@code null}.
   */
  @NotNull
  default FlixelCpuArchitecture getCpuArchitecture() {
    return FlixelCpuArchitecture.UNKNOWN;
  }

  /**
   * Lists the languages the player prefers, most preferred first, as BCP 47 language tags.
   *
   * <p>A language tag is a short code such as {@code "en-US"} (English as spoken in the United States),
   * {@code "pt-BR"} (Brazilian Portuguese), or just {@code "fr"} (French). Players can list several languages in
   * their system settings, so this is a list: if your game has no translation for the first one, try the
   * next.
   *
   * <p>The list is kept by the host and refreshed when {@link #onLocaleChanged()} fires, so reading it does not
   * allocate. Do not keep a copy of it across a locale change. Desktop, Android, and the web all report it.
   *
   * @return The preferred language tags, possibly empty when the platform cannot tell; never {@code null}.
   */
  @NotNull
  FlixelList<String> getPreferredLanguages();

  /**
   * Returns the player's most preferred language as a BCP 47 language tag, such as {@code "en-US"}.
   *
   * <p>This is the language the player's system is set to, which is not necessarily the language your game
   * shows. The game's own language lives on {@link Flixel#locale}. A common pattern is to start the game in
   * the player's language:
   *
   * <pre>{@code
   * Flixel.locale.setLocale(Flixel.host.getSystemLocale());
   * }</pre>
   *
   * @return The first entry of {@link #getPreferredLanguages()}, or {@code "und"} (the standard tag for an
   *     undetermined language) when the list is empty.
   */
  @NotNull
  default String getSystemLocale() {
    FlixelList<String> languages = getPreferredLanguages();
    return languages.isEmpty() ? "und" : languages.get(0);
  }

  /**
   * Returns {@code true} when the player's clock shows 24-hour time (such as {@code 17:30}) rather than 12-hour
   * time with AM and PM (such as {@code 5:30 PM}).
   *
   * <p>Use this when the game shows a clock time, so it matches the rest of the player's device. Android reads
   * the player's own setting. The web asks the browser for the language's usual style. The desktop also
   * guesses from the language, so it does not see a player who changed the clock style by hand.
   *
   * @return {@code true} for a 24-hour clock, {@code false} for a 12-hour clock or when the platform cannot
   *     tell.
   */
  default boolean uses24HourClock() {
    return false;
  }

  /**
   * Signal dispatched when the player changes their system language or clock style while the game runs.
   *
   * <p>By the time it fires, {@link #getPreferredLanguages()}, {@link #getSystemLocale()}, and
   * {@link #uses24HourClock()} already return the new values. The signal carries no data, and it always fires on
   * the game's main thread.
   *
   * <p>On Android, the game's activity must list {@code locale} and {@code layoutDirection} in its manifest's
   * {@code android:configChanges}. Without them, Android closes the activity and starts a new one when the
   * language changes, so the game restarts instead of receiving this signal.
   *
   * <p>Example:
   *
   * <pre>{@code
   * Flixel.host.onLocaleChanged().add(data -> Flixel.locale.setLocale(Flixel.host.getSystemLocale()));
   * }</pre>
   *
   * @return The signal; never {@code null}.
   */
  @NotNull
  FlixelSignal<Void> onLocaleChanged();
}
