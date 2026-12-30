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
package org.flixelgdx.backend.android;

import org.flixelgdx.Flixel;
import org.flixelgdx.backend.android.file.FlixelAndroidFolder;
import org.flixelgdx.backend.android.file.FlixelAndroidUriFile;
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
import org.flixelgdx.host.FlixelPlatform;
import org.flixelgdx.host.FlixelThermalState;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.signal.FlixelSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.OutputStream;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.database.Cursor;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.LocaleList;
import android.os.PowerManager;
import android.provider.OpenableColumns;
import android.text.format.DateFormat;
import android.webkit.MimeTypeMap;

/**
 * Android host integration that reports {@link FlixelPlatform#ANDROID}.
 *
 * <p>The file picker uses the Storage Access Framework ({@code ACTION_OPEN_DOCUMENT}) through an
 * invisible helper activity, {@link FlixelAndroidPickerActivity}, that the library manifest
 * registers automatically. Extensions are converted to MIME types with {@link MimeTypeMap}; if any
 * extension has no known MIME type, the dialog shows every file and the result is filtered by name
 * afterward. Chosen files are {@link FlixelAndroidUriFile} instances that read through the
 * {@link ContentResolver}. A chosen folder ({@code ACTION_OPEN_DOCUMENT_TREE}) is a
 * {@link FlixelAndroidFolder}. Saving uses {@code ACTION_CREATE_DOCUMENT} through the same helper
 * activity and writes the data through the {@link ContentResolver}. Only one picker or save dialog
 * can be open at a time; a second request while one is open receives an empty array (or
 * {@code false} for a save).
 */
public class FlixelAndroidHostIntegration implements FlixelHostIntegration {

  /** How long an available-memory reading stays fresh. */
  private static final long MEMORY_REFRESH_NANOS = 1_000_000_000L;

  /** How long power readings stay fresh before the system is asked again. */
  private static final long POWER_REFRESH_NANOS = 5_000_000_000L;

  private static final FlixelCpuArchitecture ARCH =
      FlixelCpuArchitecture.parse(Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : null);

  private long memoryCheckedAt;
  private long powerCheckedAt;

  private final FlixelLogger log = Flixel.log.tagged("Host/Android");
  private final FlixelSignal<String> onTextPasted = new FlixelSignal<>();
  private final FlixelSignal<Void> onLowMemory = new FlixelSignal<>();
  private final Runnable dispatchLowMemory = onLowMemory::dispatch;
  private final FlixelSignal<Void> onLocaleChanged = new FlixelSignal<>();
  private final FlixelArray<String> languages = new FlixelArray<>(String[]::new);
  private final Runnable localeChanged = this::handleLocaleChanged;
  private final ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
  private final FlixelArray<FlixelMonitor> monitors = new FlixelArray<>(FlixelMonitor[]::new);
  private final Activity activity;
  private final ActivityManager activityManager;
  private FlixelBatteryState batteryState = FlixelBatteryState.UNKNOWN;
  private FlixelThermalState thermalState = FlixelThermalState.UNKNOWN;
  private int batteryLevel = -1;

  private boolean memoryChecked;
  private boolean powerChecked;
  private boolean powerSaveMode;
  private boolean localesLoaded;
  private boolean clock24;

  /**
   * Creates a new host integration for Android.
   *
   * @param activity The Android {@link Activity} used for some specific features,
   *     such as opening URLs through an {@link Intent}.
   */
  public FlixelAndroidHostIntegration(Activity activity) {
    this.activity = activity;
    this.activityManager = activity.getSystemService(ActivityManager.class);
    activity.getApplicationContext().registerComponentCallbacks(new ComponentCallbacks2() {
      @Override
      public void onTrimMemory(int level) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
          Flixel.runtime.queueMainThread(dispatchLowMemory);
        }
      }

      @Override
      public void onConfigurationChanged(@NotNull Configuration newConfig) {}

      // Required by the interface, but Android now sends onTrimMemory(...) for the same event instead.
      @Override
      @Deprecated
      public void onLowMemory() {}
    });
    IntentFilter filter = new IntentFilter();
    filter.addAction(Intent.ACTION_LOCALE_CHANGED);
    filter.addAction(Intent.ACTION_TIME_CHANGED);
    BroadcastReceiver receiver = new BroadcastReceiver() {
      @Override
      public void onReceive(Context context, Intent intent) {
        Flixel.runtime.queueMainThread(localeChanged);
      }
    };
    Context app = activity.getApplicationContext();
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
    } else {
      app.registerReceiver(receiver, filter);
    }
  }

  @Override
  @NotNull
  public FlixelPlatform getPlatform() {
    return FlixelPlatform.ANDROID;
  }

  @Override
  @NotNull
  public String getDeviceDescription() {
    return Build.MANUFACTURER + " " + Build.MODEL + " (Android " + Build.VERSION.RELEASE + ", API "
        + Build.VERSION.SDK_INT + ")";
  }

  @Override
  public int getCpuCores() {
    return Runtime.getRuntime().availableProcessors();
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Android this is the device's preferred ABI (the first entry of {@link Build#SUPPORTED_ABIS}).
   */
  @NotNull
  @Override
  public FlixelCpuArchitecture getCpuArchitecture() {
    return ARCH;
  }

  @Override
  public long getTotalMemory() {
    refreshMemory();
    return memoryInfo.totalMem;
  }

  @Override
  public long getAvailableMemory() {
    refreshMemory();
    return memoryInfo.availMem;
  }

  @Override
  public int getBatteryLevel() {
    refreshPower();
    return batteryLevel;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Android this fires when the system asks the app to trim its memory because the app went to the
   * background or the device is short on memory.
   */
  @NotNull
  @Override
  public FlixelSignal<Void> onLowMemory() {
    return onLowMemory;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Android, a battery that is plugged in but not charging (for example because it reached a charge
   * limit) reports {@link FlixelBatteryState#CHARGED}.
   */
  @NotNull
  @Override
  public FlixelBatteryState getBatteryState() {
    refreshPower();
    return batteryState;
  }

  @Override
  public boolean isPowerSaveMode() {
    refreshPower();
    return powerSaveMode;
  }

  @NotNull
  @Override
  public FlixelThermalState getThermalState() {
    refreshPower();
    return thermalState;
  }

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
   * <p>On Android this reads the player's own 24-hour setting from the system settings.
   */
  @Override
  public boolean uses24HourClock() {
    if (!localesLoaded) {
      refreshLocales();
    }
    return clock24;
  }

  /**
   * {@inheritDoc}
   *
   * <p>On Android this fires when the system language changes, and when the time settings change (which is
   * where the 24-hour setting lives).
   *
   * <p>The language part only works when the activity's manifest entry lists {@code locale} and
   * {@code layoutDirection} in {@code android:configChanges}, for example:
   *
   * <pre>{@code
   * android:configChanges="keyboard|keyboardHidden|orientation|screenSize|locale|layoutDirection"
   * }</pre>
   *
   * <p>Without them, Android closes the activity and starts a new one when the language changes. A language
   * picked for this app alone (Android 13 and newer) does not fire this signal either, because the system
   * language did not change.
   */
  @NotNull
  @Override
  public FlixelSignal<Void> onLocaleChanged() {
    return onLocaleChanged;
  }

  @Override
  public void pickFile(@NotNull FlixelFilePickListener listener, @NotNull String... extensions) {
    showPicker(listener, extensions, false);
  }

  @Override
  public void pickFiles(@NotNull FlixelFilePickListener listener, @NotNull String... extensions) {
    showPicker(listener, extensions, true);
  }

  /**
   * {@inheritDoc}
   *
   * <p>Android does not let apps open some folders, such as the root of the internal storage or the
   * Download folder. The system dialog tells the user to choose another one.
   */
  @Override
  public void pickFolder(@NotNull FlixelFilePickListener listener) {
    if (FlixelAndroidPickerActivity.isPending()) {
      FlixelFilePickerHelpers.deliver(listener, FlixelFilePickerHelpers.NO_FILES);
      return;
    }
    FlixelAndroidPickerActivity.setPending(uris -> {
      FlixelFile[] result = FlixelFilePickerHelpers.NO_FILES;
      if (uris.length > 0) {
        try {
          result = new FlixelFile[] { new FlixelAndroidFolder(activity.getContentResolver(), uris[0]) };
        } catch (RuntimeException e) {
          log.error("Failed to open the chosen folder.", e);
        }
      }
      FlixelFilePickerHelpers.deliver(listener, result);
    });
    try {
      Intent intent = new Intent(activity, FlixelAndroidPickerActivity.class);
      intent.putExtra(FlixelAndroidPickerActivity.EXTRA_FOLDER, true);
      activity.startActivity(intent);
    } catch (RuntimeException e) {
      log.error("Failed to open the folder picker.", e);
      FlixelAndroidPickerActivity.setPending(null);
      FlixelFilePickerHelpers.deliver(listener, FlixelFilePickerHelpers.NO_FILES);
    }
  }

  @Override
  public void saveFile(
      byte @NotNull [] data,
      @NotNull String name,
      @NotNull FlixelFileSaveListener listener,
      @NotNull String... extensions) {
    if (FlixelAndroidPickerActivity.isPending()) {
      FlixelFilePickerHelpers.deliver(listener, false);
      return;
    }
    final String[] exts = FlixelFilePickerHelpers.normalize(extensions);
    String type = exts.length > 0 ? MimeTypeMap.getSingleton().getMimeTypeFromExtension(exts[0]) : null;
    FlixelAndroidPickerActivity.setPending(uris -> {
      boolean saved = false;
      if (uris.length > 0) {
        try (OutputStream out = activity.getContentResolver().openOutputStream(uris[0], "w")) {
          if (out != null) {
            out.write(data);
            saved = true;
          }
        } catch (IOException | RuntimeException e) {
          log.error("Failed to save the file.", e);
        }
      }
      FlixelFilePickerHelpers.deliver(listener, saved);
    });
    try {
      Intent intent = new Intent(activity, FlixelAndroidPickerActivity.class);
      intent.putExtra(FlixelAndroidPickerActivity.EXTRA_SAVE_NAME, FlixelFilePickerHelpers.withExtension(name, exts));
      intent.putExtra(FlixelAndroidPickerActivity.EXTRA_SAVE_TYPE,
          type != null ? type : FlixelAndroidPickerActivity.BINARY_TYPE);
      activity.startActivity(intent);
    } catch (RuntimeException e) {
      log.error("Failed to open the save dialog.", e);
      FlixelAndroidPickerActivity.setPending(null);
      FlixelFilePickerHelpers.deliver(listener, false);
    }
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
  @NotNull
  public FlixelSignal<String> onTextPasted() {
    return onTextPasted;
  }

  @Override
  public void sendNotification(@Nullable String title, @NotNull String message) {
    // Not implemented in this release.
  }

  @Override
  public void openUrl(@NotNull String url) {
    try {
      activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    } catch (Exception e) {
      log.error("Failed to open url.", e);
    }
  }

  @Override
  @NotNull
  public FlixelList<FlixelMonitor> getMonitors() {
    return monitors;
  }

  private void refreshMemory() {
    long now = System.nanoTime();
    if (activityManager == null || (memoryChecked && now - memoryCheckedAt < MEMORY_REFRESH_NANOS)) {
      return;
    }
    memoryChecked = true;
    memoryCheckedAt = now;
    activityManager.getMemoryInfo(memoryInfo);
  }

  private void refreshPower() {
    long now = System.nanoTime();
    if (powerChecked && now - powerCheckedAt < POWER_REFRESH_NANOS) {
      return;
    }
    powerChecked = true;
    powerCheckedAt = now;
    BatteryManager battery = activity.getSystemService(BatteryManager.class);
    if (battery != null) {
      int level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
      batteryLevel = level >= 0 && level <= 100 ? level : -1;
      batteryState = switch (battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)) {
        case BatteryManager.BATTERY_STATUS_CHARGING -> FlixelBatteryState.CHARGING;
        case BatteryManager.BATTERY_STATUS_DISCHARGING -> FlixelBatteryState.DISCHARGING;
        case BatteryManager.BATTERY_STATUS_FULL, BatteryManager.BATTERY_STATUS_NOT_CHARGING ->
          FlixelBatteryState.CHARGED;
        default -> FlixelBatteryState.UNKNOWN;
      };
    }
    PowerManager power = activity.getSystemService(PowerManager.class);
    if (power != null) {
      powerSaveMode = power.isPowerSaveMode();
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        thermalState = switch (power.getCurrentThermalStatus()) {
          case PowerManager.THERMAL_STATUS_NONE -> FlixelThermalState.NOMINAL;
          case PowerManager.THERMAL_STATUS_LIGHT -> FlixelThermalState.FAIR;
          case PowerManager.THERMAL_STATUS_MODERATE -> FlixelThermalState.SERIOUS;
          case PowerManager.THERMAL_STATUS_SEVERE, PowerManager.THERMAL_STATUS_CRITICAL,
              PowerManager.THERMAL_STATUS_EMERGENCY, PowerManager.THERMAL_STATUS_SHUTDOWN ->
            FlixelThermalState.CRITICAL;
          default -> FlixelThermalState.UNKNOWN;
        };
      }
    }
  }

  private void handleLocaleChanged() {
    refreshLocales();
    onLocaleChanged.dispatch();
  }

  private void refreshLocales() {
    localesLoaded = true;
    languages.clear();
    LocaleList list = LocaleList.getDefault();
    for (int i = 0; i < list.size(); i++) {
      String tag = list.get(i).toLanguageTag();
      if (!tag.isEmpty() && !tag.equals("und")) {
        languages.add(tag);
      }
    }
    clock24 = DateFormat.is24HourFormat(activity);
  }

  private void showPicker(FlixelFilePickListener listener, String[] extensions, boolean many) {
    if (FlixelAndroidPickerActivity.isPending()) {
      FlixelFilePickerHelpers.deliver(listener, FlixelFilePickerHelpers.NO_FILES);
      return;
    }
    final String[] exts = FlixelFilePickerHelpers.normalize(extensions);
    String[] types = new String[exts.length];
    boolean allKnown = true;
    MimeTypeMap map = MimeTypeMap.getSingleton();
    for (int i = 0; i < exts.length; i++) {
      types[i] = map.getMimeTypeFromExtension(exts[i]);
      if (types[i] == null) {
        allKnown = false;
        break;
      }
    }
    final boolean filterByName = exts.length > 0 && !allKnown;
    FlixelAndroidPickerActivity.setPending(uris -> {
      ContentResolver resolver = activity.getContentResolver();
      FlixelFile[] files = new FlixelFile[uris.length];
      int count = 0;
      for (int i = 0; i < uris.length; i++) {
        String name = null;
        long size = -1L;
        try (Cursor cursor = resolver.query(uris[i], null, null, null, null)) {
          if (cursor != null && cursor.moveToFirst()) {
            int nameCol = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
            int sizeCol = cursor.getColumnIndex(OpenableColumns.SIZE);
            if (nameCol >= 0 && !cursor.isNull(nameCol)) {
              name = cursor.getString(nameCol);
            }
            if (sizeCol >= 0 && !cursor.isNull(sizeCol)) {
              size = cursor.getLong(sizeCol);
            }
          }
        } catch (RuntimeException e) {
          log.warn("Could not read the picked file's details.", e);
        }
        if (name == null) {
          String last = uris[i].getLastPathSegment();
          name = last != null ? last : "file";
        }
        if (filterByName && !FlixelFilePickerHelpers.matches(name, exts)) {
          continue;
        }
        files[count++] = new FlixelAndroidUriFile(resolver, uris[i], name, size);
      }
      if (count < files.length) {
        FlixelFile[] trimmed = new FlixelFile[count];
        System.arraycopy(files, 0, trimmed, 0, count);
        files = trimmed;
      }
      FlixelFilePickerHelpers.deliver(listener, files);
    });
    try {
      Intent intent = new Intent(activity, FlixelAndroidPickerActivity.class);
      if (!filterByName) {
        intent.putExtra(FlixelAndroidPickerActivity.EXTRA_TYPES, types);
      }
      intent.putExtra(FlixelAndroidPickerActivity.EXTRA_MANY, many);
      activity.startActivity(intent);
    } catch (RuntimeException e) {
      log.error("Failed to open the file picker.", e);
      FlixelAndroidPickerActivity.setPending(null);
      FlixelFilePickerHelpers.deliver(listener, FlixelFilePickerHelpers.NO_FILES);
    }
  }
}
