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
import org.flixelgdx.FlixelConfig;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.backend.desktop.audio.FlixelMiniAudioFfm;
import org.flixelgdx.backend.desktop.file.FlixelDesktopFiles;
import org.flixelgdx.backend.desktop.graphics.FlixelStbImage;
import org.flixelgdx.backend.desktop.input.FlixelDesktopInputs;
import org.flixelgdx.backend.desktop.input.FlixelSdlGamepadProvider;
import org.flixelgdx.backend.desktop.input.FlixelSdlMouseIconManager;
import org.flixelgdx.backend.desktop.logging.FlixelAnsiConsoleSink;
import org.flixelgdx.backend.desktop.logging.FlixelDesktopLogFileSink;
import org.flixelgdx.backend.desktop.logging.FlixelDesktopLogSiteResolver;
import org.flixelgdx.backend.desktop.runtime.FlixelDesktopRuntimeDevice;
import org.flixelgdx.backend.desktop.save.FlixelDesktopSaveHandler;
import org.flixelgdx.backend.desktop.text.FlixelStbFontRasterizer;
import org.flixelgdx.backend.gpu.FlixelGpuGraphics;
import org.flixelgdx.backend.jvm.FlixelJvmDebugger;
import org.flixelgdx.backend.jvm.asset.FlixelJvmAssetManager;
import org.flixelgdx.backend.miniaudio.FlixelMiniAudioFactory;
import org.flixelgdx.boot.FlixelGameRunner;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.runtime.FlixelLaunchArgs;
import org.flixelgdx.runtime.FlixelRuntimeDevice;
import org.flixelgdx.runtime.FlixelRuntimeMode;
import org.flixelgdx.save.FlixelSave;
import org.flixelgdx.text.FlixelFontRegistry;
import org.fusesource.jansi.AnsiConsole;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import io.github.stringdotjar.jwebgpu.ffm.JWebGpuFfm;

/**
 * The one-line entry point for a desktop FlixelGDX game.
 *
 * <p>Call {@link #launch(FlixelGame)} from your {@code main} method and nothing else is required:
 * the launcher installs every desktop backend piece (window, input, graphics, audio, files,
 * logging) and then starts the game. Developers do not need to call {@link Flixel#start(FlixelGame, FlixelGameRunner)}
 * themselves; it is the internal step this launcher performs once the backend is wired.
 *
 * <p>To set a custom window icon (shown in the taskbar and title bar), pass the icon resource paths
 * to {@link #launch(FlixelGame, String...)}. Icons are resolved from the Java resources folder, not
 * the game's assets folder, and should be listed from smallest to largest so the OS can pick the
 * best fit. An exception is thrown immediately if any path cannot be found, so missing icons are
 * caught at startup rather than silently ignored at runtime.
 *
 * <p>To make the command-line arguments readable through {@code Flixel.runtime.getLaunchArgs()}, pass them as
 * the first argument of {@code launch(...)}.
 *
 * <pre>{@code
 * public final class DesktopLauncher {
 *   public static void main(String[] args) {
 *     FlixelDesktopLauncher.launch(args, new MyGame(),
 *         "icons/icon16.png", "icons/icon32.png", "icons/icon256.png");
 *   }
 *   private DesktopLauncher() {}
 * }
 * }</pre>
 */
public final class FlixelDesktopLauncher {

  private static final String LWJGL_MEMORY_BACKEND = "org.lwjgl.system.memoryBackend";
  private static final FlixelLogger LOG = Flixel.log.tagged("Desktop");

  private static boolean loggingInstalled;

  private FlixelDesktopLauncher() {}

  /**
   * Launches the game, choosing the runtime mode from the {@code flixel.mode} system property so the
   * same code path serves development and release without a code change.
   *
   * <p>This is the call almost every game uses. The mode is resolved as follows:
   *
   * <ul>
   *   <li>{@code -Dflixel.mode=debug} starts in {@link FlixelRuntimeMode#DEBUG DEBUG}, which enables the remote
   *       debugger panels and diagnostics.</li>
   *   <li>{@code -Dflixel.mode=test} starts in {@link FlixelRuntimeMode#TEST TEST}.</li>
   *   <li>Without the property, the config's default mode is used (see {@link FlixelConfig#getMode()}), which a
   *       {@code project.toml} profile sets with {@code app.mode}.</li>
   *   <li>Without either (the default, and how packaged/published builds run), the game starts in
   *       {@link FlixelRuntimeMode#RELEASE RELEASE}.</li>
   * </ul>
   *
   * <p>In debug mode the game also connects to the remote debugger app on {@code 127.0.0.1:6510}. Add
   * {@code -Dflixel.debugHost=host[:port]} to connect to another computer.
   *
   * <p>Because the flag lives in the launch command (for example a Gradle {@code debug} run task) and
   * not in code, there is nothing to remember to remove before publishing: a shipped build simply runs
   * without the property and lands in release mode. To force a specific mode regardless of the
   * property, call {@link #launch(FlixelGame, FlixelRuntimeMode)} directly.
   *
   * @param game The game instance to run.
   */
  public static void launch(@NotNull FlixelGame game) {
    launch(null, game, resolveRuntimeMode(), (String[]) null);
  }

  /**
   * Launches the game with a set of window icons, using the runtime mode from the
   * {@code flixel.mode} system property.
   *
   * <p>Icons are loaded from the Java resources folder (not the game's assets folder). Provide
   * them in order from smallest to largest so the OS can pick the best fit for each context (for
   * example the taskbar may use 16x16 and the alt-tab switcher may use 48x48). A
   * {@link RuntimeException} is thrown immediately if any icon path cannot be found in the
   * classpath, so missing icons are caught at startup rather than silently ignored.
   *
   * <p>Example:
   *
   * <pre>{@code
   * FlixelDesktopLauncher.launch(new MyGame(),
   *     "icons/icon16.png",
   *     "icons/icon32.png",
   *     "icons/icon256.png");
   * }</pre>
   *
   * @param game The game instance to run.
   * @param icons Resource paths for the window icons, ordered from smallest to largest. Each path
   *              is resolved from the classpath root (for example {@code "icons/icon16.png"} loads
   *              {@code /icons/icon16.png}). May be empty to set no icon.
   * @throws RuntimeException if any icon path cannot be found in the classpath.
   */
  public static void launch(@NotNull FlixelGame game, @NotNull String... icons) {
    launch(null, game, resolveRuntimeMode(), icons);
  }

  /**
   * Launches the game with its command-line arguments, using the runtime mode from the {@code flixel.mode} system
   * property.
   *
   * <p>The arguments can be read later through
   * {@link FlixelRuntimeDevice#getLaunchArgs() Flixel.runtime.getLaunchArgs()}. Pass the ones your {@code main}
   * method received; see {@link FlixelLaunchArgs#parse(String...)} for how they are read. The arguments come first,
   * so they are never mistaken for the window icons of {@link #launch(FlixelGame, String...)}.
   *
   * <p>Example:
   *
   * <pre>{@code
   * public static void main(String[] args) {
   *   FlixelDesktopLauncher.launch(args, new MyGame());
   * }
   * }</pre>
   *
   * @param args The command-line arguments; may be {@code null}.
   * @param game The game instance to run.
   */
  public static void launch(@Nullable String[] args, @NotNull FlixelGame game) {
    launch(args, game, resolveRuntimeMode(), (String[]) null);
  }

  /**
   * Launches the game with its command-line arguments and a set of window icons, using the runtime mode from the
   * {@code flixel.mode} system property.
   *
   * <p>This combines {@link #launch(String[], FlixelGame)} with {@link #launch(FlixelGame, String...)}.
   *
   * @param args The command-line arguments; may be {@code null}.
   * @param game The game instance to run.
   * @param icons Resource paths for the window icons, ordered from smallest to largest. May be empty to set no
   *              icon.
   * @throws RuntimeException if any icon path cannot be found in the classpath.
   */
  public static void launch(@Nullable String[] args, @NotNull FlixelGame game, @NotNull String... icons) {
    launch(args, game, resolveRuntimeMode(), icons);
  }

  /**
   * Makes LWJGL use Java's foreign memory API instead of {@code sun.misc.Unsafe}.
   *
   * <p>LWJGL picks how it reads and writes native memory once, the first time it is used. Its default is
   * {@code sun.misc.Unsafe}, which Java 25 warns about on every start and is removing. Its foreign memory backend
   * does the same job through the supported API, so the launcher selects it before anything touches LWJGL. A game
   * that sets {@code org.lwjgl.system.memoryBackend} itself keeps its choice, and a GraalVM native image keeps
   * LWJGL's default.
   */
  private static void useForeignMemoryForLwjgl() {
    if (System.getProperty(LWJGL_MEMORY_BACKEND) == null
        && System.getProperty("org.graalvm.nativeimage.imagecode") == null) {
      System.setProperty(LWJGL_MEMORY_BACKEND, "ffm");
    }
  }

  /**
   * Launches the game with full control over the runtime mode.
   *
   * @param game The game instance to run.
   * @param runtimeMode The {@link FlixelRuntimeMode} for this session (TEST, DEBUG, or RELEASE).
   */
  public static void launch(@NotNull FlixelGame game, @NotNull FlixelRuntimeMode runtimeMode) {
    launch(null, game, runtimeMode, (String[]) null);
  }

  /**
   * Launches the game with full control over the runtime mode and a set of window icons.
   *
   * <p>Icons are loaded from the Java resources folder (not the game's assets folder). Provide
   * them in order from smallest to largest so the OS can pick the best fit for each context. A
   * {@link RuntimeException} is thrown immediately if any icon path cannot be found in the
   * classpath.
   *
   * @param game The game instance to run.
   * @param runtimeMode The {@link FlixelRuntimeMode} for this session (TEST, DEBUG, or RELEASE).
   * @param icons Resource paths for the window icons, ordered from smallest to largest. Each path
   *              is resolved from the classpath root (for example {@code "icons/icon16.png"} loads
   *              {@code /icons/icon16.png}). May be {@code null} or empty to set no icon.
   * @throws RuntimeException if any icon path cannot be found in the classpath.
   */
  public static void launch(@NotNull FlixelGame game, @NotNull FlixelRuntimeMode runtimeMode,
      @Nullable String... icons) {
    launch(null, game, runtimeMode, icons);
  }

  /**
   * Launches the game with its command-line arguments and full control over the runtime mode.
   *
   * @param args The command-line arguments; may be {@code null}. See {@link #launch(String[], FlixelGame)}.
   * @param game The game instance to run.
   * @param runtimeMode The {@link FlixelRuntimeMode} for this session (TEST, DEBUG, or RELEASE).
   */
  public static void launch(@Nullable String[] args, @NotNull FlixelGame game,
      @NotNull FlixelRuntimeMode runtimeMode) {
    launch(args, game, runtimeMode, (String[]) null);
  }

  /**
   * Launches the game with its command-line arguments, full control over the runtime mode, and a set of window
   * icons.
   *
   * <p>Every other {@code launch(...)} method ends up here.
   *
   * @param args The command-line arguments; may be {@code null}. See {@link #launch(String[], FlixelGame)}.
   * @param game The game instance to run.
   * @param runtimeMode The {@link FlixelRuntimeMode} for this session (TEST, DEBUG, or RELEASE).
   * @param icons Resource paths for the window icons, ordered from smallest to largest. Each path
   *              is resolved from the classpath root (for example {@code "icons/icon16.png"} loads
   *              {@code /icons/icon16.png}). May be {@code null} or empty to set no icon.
   * @throws RuntimeException if any icon path cannot be found in the classpath.
   */
  public static void launch(@Nullable String[] args, @NotNull FlixelGame game,
      @NotNull FlixelRuntimeMode runtimeMode, @Nullable String... icons) {
    useForeignMemoryForLwjgl();
    if (loggingInstalled) {
      return;
    }
    loggingInstalled = true;
    FlixelGameRunner runner;
    try {
      runner = install(args, runtimeMode, icons);
    } catch (RuntimeException | Error e) {
      // The crash handler is only installed by Flixel.start(...), so report the failure from here.
      if (!Flixel.boot.fail(e)) {
        Flixel.alert.error("The game could not start", e.toString());
      }
      throw e;
    }
    Flixel.start(game, runner);
    if (AnsiConsole.isInstalled()) {
      AnsiConsole.systemUninstall();
    }
  }

  /** Fills every service in {@link Flixel} with its desktop implementation and builds the main loop. */
  private static FlixelGameRunner install(@Nullable String[] args, @NotNull FlixelRuntimeMode runtimeMode,
      @Nullable String... icons) {
    // Install logging before anything else, then the alerts, so any later problem can be reported.
    Flixel.log.setSiteResolver(new FlixelDesktopLogSiteResolver());
    Flixel.log.setConsoleSink(new FlixelAnsiConsoleSink());
    Flixel.log.setFileSink(new FlixelDesktopLogFileSink());
    Flixel.alert = new FlixelDesktopAlerter();
    if (!FlixelDesktopLauncher.class.getModule().isNativeAccessEnabled()) {
      LOG.warn("Native access is not enabled, so Java warns about the restricted methods WebGPU and SDL use, and"
          + " a future Java release will block them. Start the game with --enable-native-access=ALL-UNNAMED (the"
          + " game jar's manifest and packaged builds already do).");
    }
    if (icons != null) {
      for (String path : icons) {
        if (FlixelDesktopLauncher.class.getResource("/" + path) == null) {
          throw new RuntimeException("Icon not found in resources: " + path);
        }
      }
    }

    JWebGpuFfm.install();

    FlixelConfig config = Flixel.config;
    FlixelDesktopRuntimeDevice runtime = new FlixelDesktopRuntimeDevice();
    runtime.setLaunchArgs(FlixelLaunchArgs.parse(args));
    Flixel.runtime = runtime;
    if (Flixel.runtime.isRunningFromJar() && !AnsiConsole.isInstalled()) {
      AnsiConsole.systemInstall();
    }

    FlixelSdlWindow window = new FlixelSdlWindow();
    FlixelDesktopHostIntegration host = new FlixelDesktopHostIntegration();
    FlixelDesktopInputs input = new FlixelDesktopInputs();
    FlixelGpuGraphics graphics = new FlixelGpuGraphics();
    // Decoding is needed before the GPU exists (the window icons are decoded first).
    graphics.setImageDecoder(FlixelStbImage::decode);
    FlixelSdlGamepadProvider gamepads = new FlixelSdlGamepadProvider();
    FlixelSdlMouseIconManager iconManager = new FlixelSdlMouseIconManager();
    // A windowed game opens at its render resolution, which is the design size unless configured.
    int width = config.isRenderResolutionEnabled() ? config.getRenderWidth() : config.getWidth();
    int height = config.isRenderResolutionEnabled() ? config.getRenderHeight() : config.getHeight();

    Flixel.window = window;
    Flixel.host = host;
    Flixel.files = new FlixelDesktopFiles();
    Flixel.inputs = input;
    Flixel.graphics = graphics;
    FlixelSave.defaultHandler = new FlixelDesktopSaveHandler();
    FlixelDefaultSoundManager.defaultFactory = FlixelMiniAudioFactory.create(new FlixelMiniAudioFfm());
    final FlixelGameRunner runner = new FlixelDesktopRunner(window, input, graphics, gamepads,
        iconManager, host, width, height, icons);

    Flixel.assets = new FlixelJvmAssetManager();

    FlixelFontRegistry.setRasterizer(new FlixelStbFontRasterizer());

    Flixel.boot.afterStart(() -> {
      Flixel.gamepads.setGamepadProvider(gamepads);
      Flixel.gamepads.addMappingResolver(gamepads);
      Flixel.mouse.setMouseIconManager(iconManager);
    });

    Flixel.runtime.setMode(runtimeMode);

    if (runtimeMode == FlixelRuntimeMode.DEBUG) {
      // The remote debugger app. -Dflixel.debugHost=host[:port] points the game somewhere other than this computer.
      FlixelJvmDebugger.install(System.getProperty(FlixelJvmDebugger.HOST_KEY));
    }

    return runner;
  }

  /**
   * Resolves the runtime mode from the {@code flixel.mode} system property, then the config's default mode (see
   * {@link FlixelConfig#getMode()}), then {@link FlixelRuntimeMode#RELEASE RELEASE}.
   *
   * @return The runtime mode requested on the command line, else the config's default, else {@code RELEASE}.
   */
  private static FlixelRuntimeMode resolveRuntimeMode() {
    FlixelRuntimeMode configured = Flixel.config == null ? null : Flixel.config.getMode();
    FlixelRuntimeMode fallback = configured != null ? configured : FlixelRuntimeMode.RELEASE;
    return FlixelRuntimeMode.parse(System.getProperty("flixel.mode"), fallback);
  }
}
