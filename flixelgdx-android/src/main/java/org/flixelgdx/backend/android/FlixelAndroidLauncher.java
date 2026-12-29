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
import org.flixelgdx.FlixelCamera;
import org.flixelgdx.FlixelConfig;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.backend.android.file.FlixelAndroidFiles;
import org.flixelgdx.backend.android.graphics.FlixelAndroidBasisTranscoder;
import org.flixelgdx.backend.android.graphics.FlixelAndroidGraphics;
import org.flixelgdx.backend.android.input.FlixelAndroidGamepadProvider;
import org.flixelgdx.backend.android.logging.FlixelAndroidLogFileSink;
import org.flixelgdx.backend.android.logging.FlixelAndroidLogSiteResolver;
import org.flixelgdx.backend.android.logging.FlixelLogcatSink;
import org.flixelgdx.backend.android.runtime.FlixelAndroidRuntimeDevice;
import org.flixelgdx.backend.android.save.FlixelAndroidSaveHandler;
import org.flixelgdx.backend.android.text.FlixelAndroidFontRasterizer;
import org.flixelgdx.backend.gpu.FlixelGpuKtx2Loader;
import org.flixelgdx.backend.jvm.FlixelJvmDebugger;
import org.flixelgdx.backend.jvm.asset.FlixelJvmAssetManager;
import org.flixelgdx.backend.miniaudio.FlixelMiniAudioFactory;
import org.flixelgdx.backend.miniaudio.FlixelMiniAudioJni;
import org.flixelgdx.graphics.FlixelViewport;
import org.flixelgdx.runtime.FlixelLaunchArgs;
import org.flixelgdx.runtime.FlixelRuntimeMode;
import org.flixelgdx.save.FlixelSave;
import org.flixelgdx.text.FlixelFontRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import io.github.stringdotjar.jwebgpu.jni.JWebGpuJni;

import java.lang.ref.WeakReference;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.view.Window;

/**
 * The one-line entry point for an Android FlixelGDX game.
 *
 * <p>Call {@link #launch(Activity, FlixelGame)} from your {@code Activity.onCreate} and nothing
 * else is required. The launcher installs every Android backend piece (files, audio, haptics,
 * logging, window, input, gamepads), loads the WebGPU native library, and starts the game loop on a
 * {@link FlixelAndroidSurfaceView} that the shared WebGPU renderer draws into. Game developers never install the
 * WebGPU backend themselves.
 *
 * <p>The device needs Android 8.0 (API 26) and Vulkan 1.1, and the app must be built for a 64-bit ABI
 * (arm64-v8a or x86_64).
 *
 * <p>Example:
 *
 * <pre>{@code
 * public final class GameActivity extends Activity {
 *   @Override
 *   protected void onCreate(Bundle savedInstanceState) {
 *     super.onCreate(savedInstanceState);
 *     FlixelAndroidLauncher.launch(this, new MyGame());
 *   }
 * }
 * }</pre>
 *
 * @see FlixelRuntimeMode
 */
public final class FlixelAndroidLauncher {

  /** The runner of the game this process started, or {@code null} before the first launch. */
  @Nullable
  private static FlixelAndroidRunner launchedRunner;

  /** Whether a game was already launched in this process, even if it failed to start. */
  private static boolean launched;

  private FlixelAndroidLauncher() {}

  /**
   * Launches the game, choosing the runtime mode from the launch intent and the build type.
   *
   * <p>This is the call almost every game uses. The mode is resolved as follows:
   *
   * <ul>
   *   <li>A {@code flixel.mode} string extra on the activity's intent wins when present. Accepted
   *       values are {@code debug}, {@code test} and {@code release}. For example:
   *       {@code adb shell am start -n <package>/<activity> -e flixel.mode debug}.</li>
   *   <li>Otherwise the config's default mode is used when it has one (see {@link FlixelConfig#getMode()}), which a
   *       {@code project.toml} profile sets with {@code app.mode}.</li>
   *   <li>Otherwise a debuggable app (a normal debug build) starts in
   *       {@link FlixelRuntimeMode#DEBUG DEBUG}.</li>
   *   <li>Otherwise the app starts in {@link FlixelRuntimeMode#RELEASE RELEASE}.</li>
   * </ul>
   *
   * <p>In debug mode the game also connects to the remote debugger app on {@code 127.0.0.1:6510}; run
   * {@code adb reverse tcp:6510 tcp:6510} so a USB device reaches the PC, or pass
   * {@code -e flixel.debugHost <host[:port]>} to name another computer.
   *
   * <p>Because the choice follows the build type, a release build that you publish lands in release
   * mode without any code change. To force a specific mode, call
   * {@link #launch(Activity, FlixelGame, FlixelRuntimeMode)} directly.
   *
   * @param activity The host activity.
   * @param game The game instance to run.
   */
  public static void launch(@NotNull Activity activity, @NotNull FlixelGame game) {
    launch(activity, game, resolveRuntimeMode(activity));
  }

  /**
   * Launches the game with the specified runtime mode.
   *
   * <p>An exception during the startup is logged, reported to the {@code Flixel.boot.onFailure(...)} listeners, and
   * shown to the player, but not thrown from here. Letting it reach Android would end the UI thread, which has to
   * stay alive to show the message.
   *
   * <p>A process runs one game, once. Android can create the activity again while the process of the closed game is
   * still around, or replace a running one. The launcher then ends that process and opens the activity in a new one
   * with the same intent, so the game starts clean. Other activities of the same app are closed by this too.
   *
   * @param activity The host activity.
   * @param game The game instance to run.
   * @param runtimeMode The {@link FlixelRuntimeMode} for this session.
   */
  public static void launch(@NotNull Activity activity, @NotNull FlixelGame game,
      @NotNull FlixelRuntimeMode runtimeMode) {
    if (launched) {
      restart(activity);
      return;
    }
    launched = true;
    activity.getApplication()
        .registerActivityLifecycleCallbacks(new RelaunchHandler(activity.getClass(), new WeakReference<>(activity)));
    FlixelAndroidRunner runner;
    try {
      runner = install(activity, runtimeMode);
      launchedRunner = runner;
    } catch (RuntimeException | Error e) {
      // The crash handler is only installed by Flixel.start(...), so report the failure from here.
      Flixel.error("The game could not start.", e);
      if (!Flixel.boot.fail(e)) {
        Flixel.alert.error("The game could not start", e.toString());
      }
      return;
    }
    try {
      Flixel.start(game, runner);
    } catch (RuntimeException | Error e) {
      if (Flixel.runtime instanceof FlixelAndroidRuntimeDevice device && device.getCrashHandler() != null) {
        device.getCrashHandler().onCrash(Thread.currentThread(), e);
        return;
      }
      throw e;
    }
    if (Flixel.runtime instanceof FlixelAndroidRuntimeDevice device) {
      runner.setCrashHandler(device.getCrashHandler());
    }
  }

  /** Lets the old game clean up, then opens the activity again in a new process. Never returns. */
  private static void restart(@NotNull Activity activity) {
    FlixelAndroidRunner runner = launchedRunner;
    if (runner != null) {
      runner.destroy();
      runner.awaitEnd();
    }
    FlixelAndroidRestartActivity.restart(activity);
  }

  /** Fills every service in {@link Flixel} with its Android implementation and builds the main loop. */
  private static FlixelAndroidRunner install(@NotNull Activity activity, @NotNull FlixelRuntimeMode runtimeMode) {
    // Alerts come first, so any later problem can be shown to the player.
    Flixel.alert = new FlixelAndroidAlerter(activity);
    JWebGpuJni.install();

    FlixelAndroidRuntimeDevice runtime = new FlixelAndroidRuntimeDevice(activity);
    runtime.setLaunchArgs(readLaunchArgs(activity.getIntent()));
    Flixel.runtime = runtime;
    Flixel.files = new FlixelAndroidFiles(activity);
    Flixel.assets = new FlixelJvmAssetManager();
    Flixel.host = new FlixelAndroidHostIntegration(activity);
    Flixel.profiler = new FlixelAndroidProfiler();

    FlixelSave.defaultHandler = new FlixelAndroidSaveHandler(activity);

    Flixel.log.setSiteResolver(new FlixelAndroidLogSiteResolver());
    Flixel.log.setConsoleSink(new FlixelLogcatSink());
    Flixel.log.setFileSink(new FlixelAndroidLogFileSink());

    FlixelAndroidWindow window = new FlixelAndroidWindow(activity);
    Flixel.window = window;

    FlixelAndroidGraphics graphics = new FlixelAndroidGraphics(activity);
    Flixel.graphics = graphics;

    // Supercompressed .ktx2 textures (from the Basis Universal Gradle plugin) replace their PNGs automatically:
    // the loader transcodes them to ASTC or ETC2 on a loading thread, so they stay compressed in GPU memory.
    graphics.setBasisTranscoder(new FlixelAndroidBasisTranscoder());
    Flixel.assets.registerLoader(".ktx2", new FlixelGpuKtx2Loader());

    Flixel.haptics = new FlixelAndroidHaptics(activity);

    FlixelFontRegistry.setRasterizer(new FlixelAndroidFontRasterizer(activity));

    // Use an EXTEND viewport so the game fills the device screen without letterboxing.
    FlixelCamera.viewportFactory = (w, h) -> new FlixelViewport(w, h, FlixelViewport.Scaling.EXTEND);

    FlixelDefaultSoundManager.defaultFactory = FlixelMiniAudioFactory.create(new FlixelMiniAudioJni());

    FlixelAndroidInputs input = new FlixelAndroidInputs();
    Flixel.inputs = input;

    FlixelAndroidRunner runner = new FlixelAndroidRunner(window, input, graphics);

    // The view is a plain SurfaceView. The runner turns its surface into a WebGPU surface on the render thread and
    // keeps the GPU device alive when Android destroys and recreates the surface (the app going to the background).
    FlixelAndroidSurfaceView view = new FlixelAndroidSurfaceView(activity, input);
    view.getHolder().addCallback(runner);

    // Wire all input listeners.
    view.setOnTouchListener(input.createTouchListener());
    view.setOnKeyListener(input.createKeyListener());
    view.setOnGenericMotionListener(input.createGenericMotionListener());
    view.setFocusable(true);
    view.setFocusableInTouchMode(true);

    input.setSurfaceAndActivity(view, activity);

    FlixelAndroidGamepadProvider gamepadProvider = new FlixelAndroidGamepadProvider(activity);
    input.setGamepadProvider(gamepadProvider);

    // Drop the title bar before any content is added; requesting a window feature afterwards
    // throws. Some activity themes (for example AppCompat ones) reject this, in which case
    // install() below hides the bar instead.
    try {
      activity.requestWindowFeature(Window.FEATURE_NO_TITLE);
    } catch (RuntimeException ignored) {
      // The theme already decided; install() handles the action bar.
    }
    activity.setContentView(view);
    window.install(view);

    // Key and joystick events only reach the focused view, and Android gives no view focus on its
    // own while the screen is in touch mode. Without this, gamepads and hardware keyboards do nothing.
    view.requestFocus();

    activity.getApplication().registerActivityLifecycleCallbacks(
        new ActivityLifecycleHandler(activity, runner, gamepadProvider));

    Flixel.runtime.setMode(runtimeMode);

    if (runtimeMode == FlixelRuntimeMode.DEBUG) {
      // The remote debugger app. A flixel.debugHost intent extra (host or host:port) replaces 127.0.0.1:6510, which
      // reaches the PC through "adb reverse tcp:6510 tcp:6510".
      Intent intent = activity.getIntent();
      FlixelJvmDebugger.install(intent == null ? null : intent.getStringExtra(FlixelJvmDebugger.HOST_KEY));
    }

    Flixel.boot.afterStart(() -> {
      Flixel.touches.setEnabled(true);
      Flixel.gamepads.setGamepadProvider(gamepadProvider);
      Flixel.gamepads.addMappingResolver(gamepadProvider);
      gamepadProvider.start();
    });

    return runner;
  }

  /**
   * Hands a new launch of the game to the running copy, so {@code Flixel.runtime.onSecondLaunch()} fires.
   *
   * <p>With {@code android:launchMode="singleTask"} on the game's activity, Android keeps one copy of the game open
   * and delivers each later launch (for example the player opening a file with the game) to the activity's
   * {@code onNewIntent(...)} instead of starting a new copy. Android gives the framework no way to hear that call on
   * its own, so forward it from your activity:
   *
   * <pre>{@code
   * @Override
   * protected void onNewIntent(Intent intent) {
   *   super.onNewIntent(intent);
   *   setIntent(intent);
   *   FlixelAndroidLauncher.handleNewIntent(intent);
   * }
   * }</pre>
   *
   * <p>The options are read the same way as at launch (see {@code Flixel.runtime.getLaunchArgs()}), and the
   * signal fires on the game's main thread.
   *
   * @param intent The new intent; ignored when {@code null}.
   */
  public static void handleNewIntent(@Nullable Intent intent) {
    if (intent == null) {
      return;
    }
    FlixelLaunchArgs args = readLaunchArgs(intent);
    Flixel.runtime.queueMainThread(() -> Flixel.runtime.onSecondLaunch().dispatch(args));
  }

  /**
   * Reads the launch options from the intent that opened the game.
   *
   * <p>Every string extra becomes an option, and the intent's data URI (when it has one, such as a file the game
   * was asked to open) becomes the first positional argument. Extras of other types are skipped, because Android
   * no longer offers a way to read an extra without knowing its type.
   */
  private static FlixelLaunchArgs readLaunchArgs(@Nullable Intent intent) {
    if (intent == null) {
      return FlixelLaunchArgs.EMPTY;
    }
    FlixelLaunchArgs.Builder builder = new FlixelLaunchArgs.Builder();
    Bundle extras = intent.getExtras();
    if (extras != null) {
      for (String key : extras.keySet()) {
        String value = extras.getString(key);
        if (key != null && value != null) {
          builder.put(key, value);
        }
      }
    }
    String data = intent.getDataString();
    if (data != null) {
      builder.addPositional(data);
    }
    return builder.build();
  }

  /**
   * Resolves the runtime mode from the {@code flixel.mode} intent extra, then the config's default mode (see
   * {@link FlixelConfig#getMode()}), falling back to {@code DEBUG} for debuggable apps and {@code RELEASE}
   * otherwise.
   *
   * @param activity The host activity.
   * @return The runtime mode to start with.
   */
  @NotNull
  private static FlixelRuntimeMode resolveRuntimeMode(@NotNull Activity activity) {
    boolean debuggable = (activity.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    FlixelRuntimeMode configured = Flixel.config == null ? null : Flixel.config.getMode();
    FlixelRuntimeMode fallback = configured != null ? configured
        : debuggable ? FlixelRuntimeMode.DEBUG : FlixelRuntimeMode.RELEASE;
    Intent intent = activity.getIntent();
    String extra = intent == null ? null : intent.getStringExtra("flixel.mode");
    return FlixelRuntimeMode.parse(extra, fallback);
  }

  /**
   * Restarts the process when Android creates the game's activity a second time.
   *
   * <p>Android calls this from {@code super.onCreate(...)}, which is before the activity can construct its game. That
   * matters because the constructor usually registers boot callbacks, which throws once the old game has started.
   */
  private record RelaunchHandler(@NotNull Class<? extends Activity> type, @NotNull WeakReference<Activity> first)
      implements Application.ActivityLifecycleCallbacks {

    @Override
    public void onActivityCreated(@NotNull Activity a, Bundle savedInstanceState) {
      // A game that launches before super.onCreate(...) gets this call for its own first activity too.
      if (a.getClass() == type && a != first.get()) {
        restart(a);
      }
    }

    @Override
    public void onActivityStarted(@NotNull Activity a) {}

    @Override
    public void onActivityResumed(@NotNull Activity a) {}

    @Override
    public void onActivityPaused(@NotNull Activity a) {}

    @Override
    public void onActivityStopped(@NotNull Activity a) {}

    @Override
    public void onActivitySaveInstanceState(@NotNull Activity a, @NotNull Bundle outState) {}

    @Override
    public void onActivityDestroyed(@NotNull Activity a) {}
  }

  /**
   * Lifecycle callbacks that route Android activity events to the runner.
   *
   * <p>Only events for the specific activity that launched the game are handled; all others are
   * ignored. Window focus changes cannot be intercepted here; they are handled by overriding
   * {@code onWindowFocusChanged} in the activity itself. Game code that needs focus notifications
   * should override the activity method or use {@link Flixel#autoPause}.
   *
   * <p>The runner moves the work onto the render thread, so none of these callbacks touch the game or the GPU
   * directly.
   */
  private record ActivityLifecycleHandler(@NotNull Activity activity, @NotNull FlixelAndroidRunner runner,
      @NotNull FlixelAndroidGamepadProvider gamepadProvider)
      implements Application.ActivityLifecycleCallbacks {

    @Override
    public void onActivityPaused(@NotNull Activity a) {
      if (a == activity) {
        runner.pause();
      }
    }

    @Override
    public void onActivityResumed(@NotNull Activity a) {
      if (a == activity) {
        runner.resume();
      }
    }

    @Override
    public void onActivityDestroyed(@NotNull Activity a) {
      if (a != activity) {
        return;
      }
      gamepadProvider.stop();
      runner.destroy();
      try {
        activity.getApplication().unregisterActivityLifecycleCallbacks(this);
      } catch (Throwable ignored) {
        // Unregister is best-effort.
      }
    }

    @Override
    public void onActivityCreated(@NotNull Activity a, Bundle savedInstanceState) {}

    @Override
    public void onActivityStarted(@NotNull Activity a) {}

    @Override
    public void onActivityStopped(@NotNull Activity a) {}

    @Override
    public void onActivitySaveInstanceState(@NotNull Activity a, @NotNull Bundle outState) {}
  }
}
