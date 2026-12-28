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
package org.flixelgdx.backend.html5;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelConfig;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.backend.gpu.FlixelGpuGraphics;
import org.flixelgdx.backend.html5.asset.FlixelHtml5AssetManager;
import org.flixelgdx.backend.html5.audio.FlixelWebAudioFactory;
import org.flixelgdx.backend.html5.file.FlixelHtml5Files;
import org.flixelgdx.backend.html5.graphics.FlixelHtml5ImageDecoder;
import org.flixelgdx.backend.html5.input.FlixelHtml5GamepadProvider;
import org.flixelgdx.backend.html5.input.FlixelHtml5Inputs;
import org.flixelgdx.backend.html5.input.FlixelHtml5MouseIconManager;
import org.flixelgdx.backend.html5.logging.FlixelHtml5ConsoleSink;
import org.flixelgdx.backend.html5.save.FlixelHtml5SaveHandler;
import org.flixelgdx.backend.html5.text.FlixelHtml5FontRasterizer;
import org.flixelgdx.debug.FlixelDebugManager;
import org.flixelgdx.debug.remote.FlixelDebugEndpoint;
import org.flixelgdx.logging.FlixelLogSiteMarker;
import org.flixelgdx.runtime.FlixelLaunchArgs;
import org.flixelgdx.runtime.FlixelRuntimeMode;
import org.flixelgdx.save.FlixelSave;
import org.flixelgdx.text.FlixelFontRegistry;
import org.teavm.jso.JSBody;
import org.teavm.jso.core.JSArray;
import org.teavm.jso.core.JSString;

/**
 * The one-line entry point for a FlixelGDX game running in the browser through TeaVM.
 *
 * <p>Like the desktop launcher, this installs every web backend piece (canvas window, DOM input,
 * WebGPU graphics, Web Audio, browser files and host integration) and then starts the game, so a
 * game's TeaVM entry point is a single call:
 *
 * <pre>{@code
 * public final class WebLauncher {
 *   public static void main(String[] args) {
 *     FlixelHtml5Launcher.launch(new MyGame());
 *   }
 *   private WebLauncher() {}
 * }
 * }</pre>
 *
 * <p>Everything is drawn with WebGPU, which the game developer never sets up: the launcher's runner registers jwebgpu's
 * browser backend, turns the canvas into a WebGPU surface and starts the game once the browser has handed out a GPU
 * device. There is no WebGL fallback. When the browser lacks WebGPU, the page shows a message
 * (see {@link FlixelHtml5WebGpuNotice}) and the game does not start.
 *
 * <p>The runtime mode is chosen from the page URL rather than a command-line flag, since a browser
 * has no launch arguments. Adding {@code ?flixel.mode=debug} (or the shorthand {@code ?debug}) to
 * the address starts the game in {@link FlixelRuntimeMode#DEBUG DEBUG} without a rebuild, and
 * {@code ?flixel.mode=test} selects {@link FlixelRuntimeMode#TEST TEST}. The web build plugin can bake a default
 * into the generated page, which the URL parameter then overrides. With neither, the game starts in the config's
 * default mode (see {@link FlixelConfig#getMode()}, set per profile with {@code app.mode} in {@code project.toml}),
 * and in {@link FlixelRuntimeMode#RELEASE RELEASE} when that is not set either.
 *
 * <p>In debug mode the game also connects to the remote debugger app on {@code 127.0.0.1:6510}. Add
 * {@code ?flixel.debugHost=host[:port]} to the address to connect to another computer.
 */
public final class FlixelHtml5Launcher {

  /** The canvas element id the runner looks for, matching the build plugin's generated page. */
  private static final String CANVAS_ID = "flixelgdx-canvas";

  private FlixelHtml5Launcher() {}

  /**
   * Launches the game, choosing the runtime mode from the page URL.
   *
   * @param game The game instance to run.
   */
  public static void launch(FlixelGame game) {
    launch(game, resolveRuntimeMode());
  }

  /**
   * Launches the game with an explicit runtime mode, ignoring the URL parameter.
   *
   * <p>An exception during the startup is logged, reported to the {@code Flixel.boot.onFailure(...)} listeners, and
   * shown to the player, but not thrown from here. The page would take it for a broken WebAssembly build and start
   * the game a second time with the JavaScript one.
   *
   * @param game The game instance to run.
   * @param runtimeMode The runtime mode for this session.
   */
  public static void launch(FlixelGame game, FlixelRuntimeMode runtimeMode) {
    FlixelHtml5Runner runner;
    try {
      runner = install(runtimeMode);
    } catch (RuntimeException | Error e) {
      // The crash handler is only installed by Flixel.start(...), so report the failure from here. The alert
      // overlay is installed there too, so the message goes on the loading screen instead.
      Flixel.error("The game could not start.", e);
      if (Flixel.boot.fail(e)) {
        FlixelHtml5Runner.hideLoadingOverlay();
      } else {
        FlixelHtml5Runner.showLoadingError("The game could not start. See the console for details.");
      }
      return;
    }
    try {
      Flixel.start(game, runner);
    } catch (RuntimeException | Error e) {
      if (Flixel.runtime instanceof FlixelHtml5RuntimeDevice device && device.getCrashHandler() != null) {
        FlixelHtml5Runner.hideLoadingOverlay();
        device.getCrashHandler().onCrash(null, e);
        return;
      }
      throw e;
    }
  }

  /** Fills every service in {@link Flixel} with its web implementation and builds the main loop. */
  private static FlixelHtml5Runner install(FlixelRuntimeMode runtimeMode) {
    // Alerts come first, so any later problem can be shown to the player.
    Flixel.alert = new FlixelHtml5Alerter();
    FlixelConfig config = Flixel.config;
    // The renderer is the same one the desktop uses. It cannot draw until the browser has handed out a GPU device,
    // which is asynchronous, so the runner finishes setting it up before the assets are downloaded. Decoding is
    // set here already because the web decoder needs no GPU.
    FlixelGpuGraphics graphics = new FlixelGpuGraphics();
    graphics.setImageDecoder(FlixelHtml5ImageDecoder.INSTANCE);
    // The page sizes the canvas, not the game, so a render resolution is always drawn at that size and stretched.
    graphics.setWindowedRenderResolution(true);
    FlixelHtml5Window window = new FlixelHtml5Window();
    FlixelHtml5HostIntegration host = new FlixelHtml5HostIntegration();
    FlixelHtml5Inputs input = new FlixelHtml5Inputs();
    FlixelHtml5GamepadProvider gamepads = new FlixelHtml5GamepadProvider();
    FlixelHtml5MouseIconManager iconManager = new FlixelHtml5MouseIconManager();

    // The browser cannot walk the stack, so the TeaVM plugin marks each log call's source location
    // before the call and the marker resolver reads it back. There is no file sink on the web.
    Flixel.log.setSiteResolver(FlixelLogSiteMarker.INSTANCE);
    Flixel.log.setConsoleSink(new FlixelHtml5ConsoleSink());

    Flixel.window = window;
    Flixel.host = host;
    FlixelHtml5RuntimeDevice runtime = new FlixelHtml5RuntimeDevice();
    runtime.setLaunchArgs(readLaunchArgs());
    Flixel.runtime = runtime;
    Flixel.files = new FlixelHtml5Files();
    Flixel.inputs = input;
    Flixel.graphics = graphics;
    Flixel.assets = new FlixelHtml5AssetManager();
    FlixelSave.defaultHandler = new FlixelHtml5SaveHandler();
    FlixelDefaultSoundManager.defaultFactory = FlixelWebAudioFactory.create();
    FlixelFontRegistry.setRasterizer(new FlixelHtml5FontRasterizer());

    gamepads.attach();

    Flixel.boot.afterStart(() -> {
      Flixel.gamepads.setGamepadProvider(gamepads);
      Flixel.gamepads.addMappingResolver(gamepads);
      Flixel.mouse.setMouseIconManager(iconManager);
    });

    Flixel.runtime.setMode(runtimeMode);

    if (runtimeMode == FlixelRuntimeMode.DEBUG) {
      installDebugger();
    }

    FlixelHtml5Runner runner = new FlixelHtml5Runner(CANVAS_ID, config.getWidth(), config.getHeight(),
        graphics, window, host, input, iconManager);
    window.setRunner(runner);
    return runner;
  }

  /**
   * Installs the browser WebSocket transport and the debugger app's address, which the
   * {@code flixel.debugHost} URL parameter may override.
   */
  private static void installDebugger() {
    String spec = urlDebugHost();
    FlixelDebugEndpoint endpoint = FlixelDebugEndpoint.tryParse(spec);
    if (endpoint == null) {
      if (spec != null && !spec.trim().isEmpty()) {
        Flixel.warn("Could not read flixel.debugHost '{}'. Use host or host:port. Falling back to {}.", spec,
            FlixelDebugEndpoint.DEFAULT);
      }
      endpoint = FlixelDebugEndpoint.DEFAULT;
    }
    FlixelDebugManager.defaultTransport = new FlixelHtml5DebugTransport();
    FlixelDebugManager.defaultEndpoint = endpoint;
  }

  /**
   * Resolves the runtime mode from the page URL, then the config's default mode, defaulting to
   * {@link FlixelRuntimeMode#RELEASE}.
   *
   * @return The runtime mode requested in the URL, else the config's default, else {@code RELEASE}.
   */
  private static FlixelRuntimeMode resolveRuntimeMode() {
    FlixelRuntimeMode configured = Flixel.config == null ? null : Flixel.config.getMode();
    return FlixelRuntimeMode.parse(urlMode(), configured != null ? configured : FlixelRuntimeMode.RELEASE);
  }

  /**
   * Reads the launch options from the page URL's query string.
   *
   * <p>Each parameter becomes an option. A parameter with no value, such as {@code ?fullscreen}, has the value
   * {@code "true"}, matching a bare {@code --fullscreen} on a desktop command line. The web has no positional
   * arguments.
   */
  private static FlixelLaunchArgs readLaunchArgs() {
    FlixelLaunchArgs.Builder builder = new FlixelLaunchArgs.Builder();
    JSArray<JSString> pairs = urlParams();
    for (int i = 0; i + 1 < pairs.getLength(); i += 2) {
      String value = pairs.get(i + 1).stringValue();
      builder.put(pairs.get(i).stringValue(), value == null || value.isEmpty() ? "true" : value);
    }
    return builder.build();
  }

  @JSBody(script = """
      var out = [];
      new URLSearchParams(window.location.search).forEach(function(value, key) { out.push(key, value); });
      return out;
      """)
  private static native JSArray<JSString> urlParams();

  /**
   * Reads the requested mode from the page URL query string.
   *
   * <p>Prefers the explicit {@code flixel.mode} parameter, then falls back to the {@code debug}
   * shorthand flag, then a {@code window.flixelMode} default the build plugin may have injected.
   *
   * @return The requested mode string, or {@code null} when none is present.
   */
  @JSBody(script = """
      var params = new URLSearchParams(window.location.search);
      if (params.has('flixel.mode')) { return params.get('flixel.mode'); }
      if (params.has('debug')) { return 'debug'; }
      return window.flixelMode || null;
      """)
  private static native String urlMode();

  /**
   * Reads the debugger app's address from the page URL query string.
   *
   * @return The {@code flixel.debugHost} parameter, or {@code null} when it is not present.
   */
  @JSBody(script = """
      return new URLSearchParams(window.location.search).get('flixel.debugHost');
      """)
  private static native String urlDebugHost();
}
