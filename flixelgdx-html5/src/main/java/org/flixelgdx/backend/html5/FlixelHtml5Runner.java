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
import org.flixelgdx.FlixelGame;
import org.flixelgdx.backend.gpu.FlixelGpuGraphics;
import org.flixelgdx.backend.html5.asset.FlixelHtml5AssetPreloader;
import org.flixelgdx.backend.html5.file.FlixelHtml5Files;
import org.flixelgdx.backend.html5.graphics.FlixelHtml5Gpu;
import org.flixelgdx.backend.html5.input.FlixelHtml5Inputs;
import org.flixelgdx.backend.html5.input.FlixelHtml5MouseIconManager;
import org.flixelgdx.boot.FlixelBootStage;
import org.flixelgdx.boot.FlixelGameRunner;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.runtime.FlixelCrashHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.teavm.jso.JSBody;
import org.teavm.jso.browser.Window;
import org.teavm.jso.dom.html.HTMLCanvasElement;
import org.teavm.jso.dom.html.HTMLDocument;
import org.teavm.jso.dom.html.HTMLElement;

/**
 * The web platform's game loop, driven by the browser's {@code requestAnimationFrame} callback.
 *
 * <p>A desktop runner owns a tight {@code while} loop it spins until the window closes. A browser
 * gives up no such loop: the page's single thread belongs to the browser, and code that blocked it
 * would freeze the tab. Instead, the browser hands time back one frame at a time through
 * {@code requestAnimationFrame}, which calls a supplied function right before the next repaint.
 * This runner schedules itself that way, so each callback advances the game by exactly one frame
 * and then asks for the next one. That is why {@link #run(FlixelGame)} returns immediately after
 * kicking off the first frame, unlike the blocking desktop runner.
 *
 * <p>The runner also owns the pieces of browser lifecycle the game needs to react to: it resizes
 * the canvas when the page changes size and forwards tab visibility changes to the game's focus
 * hooks so audio and updates can pause when the tab is hidden.
 *
 * <h2>Start-up order</h2>
 *
 * <p>The order of the first few steps matters, because a canvas locks to the first kind of context
 * it is asked for. The runner therefore does this, one step per browser turn where the browser
 * needs one:
 *
 * <ol>
 *   <li>Find or create the canvas and size it. Nothing asks it for a context yet.</li>
 *   <li>Check that the browser has WebGPU. When it does not, show the player a message and stop.</li>
 *   <li>Turn the canvas into a WebGPU surface and ask for an adapter and a device
 *       ({@link FlixelHtml5Gpu}). Both answers arrive asynchronously, so the runner waits for a
 *       callback instead of blocking.</li>
 *   <li>Download the bundled assets ({@link FlixelHtml5AssetPreloader}).</li>
 *   <li>Create the game and start the {@code requestAnimationFrame} loop.</li>
 * </ol>
 */
public class FlixelHtml5Runner implements FlixelGameRunner {

  /**
   * ID used for the wrapper div that the runner creates around the canvas when no existing canvas
   * was found on the page. Debug overlays and other overlay elements are appended inside this
   * container so they remain inside the fullscreen element's subtree during fullscreen transitions.
   */
  static final String CONTAINER_ID = "flixel-game-container";

  private static final FlixelLogger LOG = Flixel.log.tagged("Html5");

  private double lastTimestamp = -1.0;

  @NotNull
  private final FlixelGpuGraphics graphics;

  @NotNull
  private final FlixelHtml5Gpu gpu;

  @NotNull
  private final FlixelHtml5Window window;

  @NotNull
  private final FlixelHtml5Inputs input;

  @NotNull
  private final FlixelHtml5HostIntegration host;

  /** CSS cursor manager, bound to the canvas once it exists. */
  private final FlixelHtml5MouseIconManager iconManager;

  @NotNull
  private final String canvasId;

  private final int width;
  private final int height;

  @Nullable
  private HTMLElement container;
  private HTMLCanvasElement canvas;
  private FlixelGame game;
  private FlixelCrashHandler crashHandler;

  private boolean running;
  private boolean stopped;

  /**
   * Creates an HTML5 runner for the given canvas and platform components.
   *
   * @param canvasId The HTML canvas element id.
   * @param width Fallback canvas width, used only when the page has no layout yet at startup.
   * @param height Fallback canvas height, used only when the page has no layout yet at startup.
   * @param graphics The shared WebGPU renderer. It is initialized by the runner once the browser has a device.
   * @param window The HTML5 window implementation.
   * @param host The HTML5 host integration.
   * @param input The HTML5 input device.
   * @param iconManager The CSS cursor manager to bind to the canvas.
   */
  public FlixelHtml5Runner(@NotNull String canvasId, int width, int height, @NotNull FlixelGpuGraphics graphics,
      @NotNull FlixelHtml5Window window, @NotNull FlixelHtml5HostIntegration host,
      @NotNull FlixelHtml5Inputs input, @NotNull FlixelHtml5MouseIconManager iconManager) {
    this.canvasId = canvasId;
    this.width = width;
    this.height = height;
    this.graphics = graphics;
    this.gpu = new FlixelHtml5Gpu(graphics);
    this.window = window;
    this.host = host;
    this.input = input;
    this.iconManager = iconManager;
  }

  /**
   * Stops the game loop at the end of the current frame, preventing any further
   * {@code requestAnimationFrame} callbacks from being scheduled.
   *
   * <p>Called by {@link FlixelHtml5Window#close()} so the loop halts cleanly before
   * the browser is asked to close the tab.
   */
  void stop() {
    stopped = true;
  }

  @Override
  public void run(@NotNull FlixelGame game) {
    this.game = game;
    // Fetched first, so that every callback below can report an exception through the crash overlay.
    if (Flixel.runtime instanceof FlixelHtml5RuntimeDevice device) {
      crashHandler = device.getCrashHandler();
    }

    HTMLDocument document = HTMLDocument.current();
    HTMLCanvasElement element = resolveCanvas(document);
    // Start the drawing buffer at the window size, the same size every later resize uses, so the
    // first frames are not drawn at the design size and then stretched. The design size is only a
    // fallback for when the page has no layout yet.
    int innerWidth = browserInnerWidth();
    int innerHeight = browserInnerHeight();
    int startWidth = innerWidth > 0 && innerHeight > 0 ? innerWidth : width;
    int startHeight = innerWidth > 0 && innerHeight > 0 ? innerHeight : height;
    element.setWidth(startWidth);
    element.setHeight(startHeight);
    this.canvas = element;

    window.bind(element, startWidth, startHeight);
    input.attach(element);
    iconManager.bind(element);

    registerLifecycleListeners(document);

    // Fill in the monitor list at startup if the user granted permission before.
    if (FlixelHtml5MonitorHelper.isWindowManagementSupported()) {
      FlixelHtml5MonitorHelper.requestScreenDetails(host::updateMonitors);
    }

    Flixel.boot.enter(FlixelBootStage.GPU);
    // The canvas locks to the first kind of context it is given, so WebGPU has to be set up before anything else
    // touches it. The adapter and the device arrive asynchronously, so the assets are only downloaded from the
    // callback below, and the game starts after that.
    if (!FlixelHtml5Gpu.isSupported()) {
      onGpuFailed("This browser does not provide navigator.gpu.");
      return;
    }
    gpu.start(element, startWidth, startHeight, Flixel.config.isTransparentFramebuffer(), new GpuListener());
  }

  /**
   * Runs once the renderer can draw: downloads every bundled asset, then starts the game.
   *
   * <p>The browser cannot read files synchronously, so every bundled asset is downloaded first and
   * the game only starts once the cache is warm. See {@link FlixelHtml5AssetPreloader}. After the
   * regular preload, framework-owned images (the packaged bitmap font atlas) are decoded and
   * stored so the runtime can read them synchronously at startup.
   */
  private void onGpuReady() {
    Flixel.boot.enter(FlixelBootStage.PRELOAD);
    FlixelHtml5AssetPreloader.preload(FlixelHtml5Files.ASSET_MANIFEST, FlixelHtml5Files.ASSET_ROOT,
        this::onPreloadProgress,
        () -> FlixelHtml5AssetPreloader.preloadFrameworkImages(FlixelHtml5Files.ASSET_ROOT, this::startGame),
        FlixelHtml5Runner::onPreloadFailed);
  }

  /**
   * Passes the download progress on to the game. An exception is caught here, because letting it reach the browser
   * would make it look like a failed download.
   */
  private void onPreloadProgress(int loaded, int total) {
    if (Flixel.boot.isFailed()) {
      return;
    }
    try {
      Flixel.boot.reportPreloadProgress(loaded, total);
    } catch (Throwable t) {
      hideLoadingOverlay();
      if (crashHandler != null) {
        crashHandler.onCrash(null, t);
      }
    }
  }

  /**
   * Runs when WebGPU cannot be used. The game is not started; the player sees a message that names
   * the cause and the browsers that have WebGPU, and the technical reason is written to the log. A game that shows
   * its own message replaces the built-in one.
   *
   * @param reason What went wrong, in a technical sentence.
   */
  private void onGpuFailed(String reason) {
    LOG.error("WebGPU is required but could not be used: {}", reason);
    if (Flixel.boot.fail(reason, null)) {
      hideLoadingOverlay();
    } else {
      FlixelHtml5WebGpuNotice.show(reason);
    }
  }

  /**
   * Runs once every asset is cached: dismisses the loading overlay, creates the first state, and
   * starts the loop.
   *
   * <p>Exceptions thrown during the initial state's create phase are routed through the same overlay as
   * runtime exceptions.
   */
  private void startGame() {
    if (Flixel.boot.isFailed()) {
      return;
    }
    hideLoadingOverlay();
    try {
      game.create();
    } catch (Throwable t) {
      if (crashHandler != null) {
        crashHandler.onCrash(null, t);
      }
      return;
    }
    // The window may have been resized while the GPU and the assets were loading, so sync once
    // before the first frame.
    running = true;
    onViewportChanged();
    Window.requestAnimationFrame(this::onAnimationFrame);
  }

  /**
   * Runs when the asset preloader fails. The game is not started, a clear error is logged, and the
   * loading overlay shows the failure so the cause is obvious rather than a silent blank page.
   *
   * <p>Common causes: the manifest ({@code assets/assets.txt}) is missing because the game was
   * built without the {@code org.flixelgdx.html5} plugin, or an individual non-image asset could
   * not be downloaded.
   *
   * @param reason What went wrong, in a technical sentence.
   */
  private static void onPreloadFailed(String reason) {
    LOG.error(
        "Asset preloading failed: {}. Common causes: the 'assets/assets.txt' manifest is missing "
            + "(make sure the org.flixelgdx.html5 plugin is applied), or a non-image asset could not be "
            + "downloaded. The game will not start.",
        reason);
    if (Flixel.boot.fail("The assets could not be downloaded: " + reason, null)) {
      hideLoadingOverlay();
    } else {
      showLoadingError("Failed to load game assets. See the console for details.");
    }
  }

  @JSBody(script = "if (window.__flixelLoading) { window.__flixelLoading.done(); }")
  private static native void hideLoadingOverlay();

  @JSBody(params = "message", script = "if (window.__flixelLoading) { window.__flixelLoading.error(message); }")
  private static native void showLoadingError(String message);

  /**
   * Advances the game by one frame, then schedules the next callback.
   *
   * <p>The browser passes a high-resolution timestamp in milliseconds. The first frame has no
   * previous timestamp to subtract from, so it reports a zero delta and lets {@link FlixelGame}
   * clamp it; every later frame reports the real time elapsed since the previous drawn frame.
   *
   * <p>When a DOM alert overlay is visible (info or warn), {@code window.__flixelAlertPaused} is
   * {@code true}. While that flag is set, the game is not updated or drawn and the timestamp is
   * reset so the first frame after the overlay is dismissed does not report the paused duration as
   * elapsed time.
   *
   * <p>The frame body is wrapped in a try-catch so any unhandled Java exception thrown during an
   * update or draw call is routed through the installed {@link FlixelCrashHandler} rather than
   * propagating silently into the browser as an opaque JavaScript or WebAssembly error. The next
   * frame is only scheduled after a clean frame; a caught exception stops the loop.
   *
   * @param timestamp The browser-supplied frame time in milliseconds.
   */
  private void onAnimationFrame(double timestamp) {
    if (stopped) {
      return;
    }
    if (isAlertPaused()) {
      lastTimestamp = -1.0;
      Window.requestAnimationFrame(this::onAnimationFrame);
      return;
    }
    try {
      float deltaSeconds = lastTimestamp < 0.0 ? 0f : (float) ((timestamp - lastTimestamp) / 1000.0);
      lastTimestamp = timestamp;
      Flixel.runtime.runMainThreadTasks();
      graphics.beginFrame();
      float elapsed = game.advanceTime(deltaSeconds);
      game.beginFrame();
      game.update(elapsed);
      game.draw(graphics.getBatch());
      game.endFrame();
      boolean drawn = graphics.isFrameActive();
      graphics.endFrame();
      if (drawn) {
        Flixel.boot.markFramePresented();
      }
    } catch (Throwable t) {
      if (crashHandler != null) {
        crashHandler.onCrash(null, t);
      }
      return;
    }
    Window.requestAnimationFrame(this::onAnimationFrame);
  }

  @JSBody(script = "return !!window.__flixelAlertPaused;")
  private static native boolean isAlertPaused();

  /**
   * Locates the canvas the game draws into, creating one under {@link #canvasId} if the page did
   * not already supply it. Reusing a page-provided canvas lets developers style and position the
   * canvas from their own HTML instead of taking whatever the framework appends.
   *
   * <p>When the canvas is auto-created, it is wrapped in a container div (id
   * {@value #CONTAINER_ID}). The container is the element passed to the browser Fullscreen API
   * when the game requests fullscreen, so any overlay elements appended inside it (such as the
   * debug panel) remain visible during fullscreen transitions instead of being hidden behind the
   * canvas top layer.
   *
   * <p>When an existing page canvas is reused (developer-provided HTML), no container is created;
   * the caller is responsible for ensuring its own layout works with the Fullscreen API if needed.
   *
   * @param document The current page document.
   * @return The canvas element to render into.
   */
  private HTMLCanvasElement resolveCanvas(HTMLDocument document) {
    HTMLCanvasElement existing = (HTMLCanvasElement) document.getElementById(canvasId);
    if (existing != null) {
      return existing;
    }
    HTMLCanvasElement created = (HTMLCanvasElement) document.createElement("canvas");
    created.setAttribute("id", canvasId);
    HTMLElement wrapper = document.createElement("div");
    wrapper.setAttribute("id", CONTAINER_ID);
    wrapper.appendChild(created);
    document.getBody().appendChild(wrapper);
    container = wrapper;
    return created;
  }

  /**
   * Wires the browser resize, fullscreen-change, visibility, and page-hide events to the framework so
   * the canvas drawing buffer tracks the page, the game pauses when its tab is hidden, and the game
   * is told to save (through {@link FlixelGame#onSuspended()}) before the browser may discard it.
   *
   * <p>Both the {@code resize} and {@code fullscreenchange} events call {@link #onViewportChanged}
   * because the browser does not guarantee that {@code resize} fires around every fullscreen
   * transition. Handling both events ensures the canvas drawing buffer and the WebGPU surface are
   * always kept in sync with the actual rendered size.
   *
   * @param document The current page document.
   */
  private void registerLifecycleListeners(HTMLDocument document) {
    Window.current().addEventListener("resize", event -> onViewportChanged());
    document.addEventListener("fullscreenchange", event -> onViewportChanged());
    Window.current().addEventListener("pagehide", event -> {
      if (running) {
        game.onSuspended();
      }
    });
    document.addEventListener("visibilitychange", event -> {
      if (!running) {
        return;
      }
      if (isDocumentHidden()) {
        game.onFocusLost();
        // A hidden tab can be closed or discarded without any further events.
        game.onSuspended();
      } else {
        // Reset the delta so the first frame back does not report the whole hidden duration.
        lastTimestamp = -1.0;
        game.onFocusGained();
      }
    });
  }

  /**
   * Synchronizes the canvas drawing buffer, the WebGPU surface, and game cameras to the current
   * browser viewport size.
   *
   * <p>The canvas {@code width} and {@code height} attributes control the size of the drawing
   * buffer. When they do not match the size the renderer configured its surface with, the frame
   * is drawn into a buffer that is a different size than the projection matrix expects, which
   * causes the view to appear zoomed in or out. Updating the attributes here and telling the
   * renderer keeps both in sync whenever the viewport changes, including during fullscreen
   * transitions. Changes that arrive before the game has started are ignored, since the start
   * itself syncs once.
   */
  private void onViewportChanged() {
    if (!running) {
      return;
    }
    int newWidth = browserInnerWidth();
    int newHeight = browserInnerHeight();
    if (newWidth <= 0 || newHeight <= 0) {
      // A hidden or not-yet-laid-out page reports zero; keep the last good size instead.
      return;
    }
    canvas.setWidth(newWidth);
    canvas.setHeight(newHeight);
    window.onResized(newWidth, newHeight);
    graphics.onResize(newWidth, newHeight);
    game.resize(newWidth, newHeight);
  }

  @JSBody(script = "return document.hidden;")
  private static native boolean isDocumentHidden();

  @JSBody(script = "return window.innerWidth;")
  private static native int browserInnerWidth();

  @JSBody(script = "return window.innerHeight;")
  private static native int browserInnerHeight();

  public String getCanvasId() {
    return canvasId;
  }

  public int getFallbackWidth() {
    return width;
  }

  public int getFallbackHeight() {
    return height;
  }

  public FlixelGpuGraphics getGraphics() {
    return graphics;
  }

  public FlixelHtml5Gpu getGpu() {
    return gpu;
  }

  public FlixelHtml5Window getWindow() {
    return window;
  }

  public FlixelHtml5Inputs getInput() {
    return input;
  }

  public FlixelHtml5HostIntegration getHost() {
    return host;
  }

  public FlixelHtml5MouseIconManager getIconManager() {
    return iconManager;
  }

  @Nullable
  public HTMLElement getContainer() {
    return container;
  }

  @Nullable
  public HTMLCanvasElement getCanvas() {
    return canvas;
  }

  @Nullable
  public FlixelGame getGame() {
    return game;
  }

  @Nullable
  public FlixelCrashHandler getCrashHandler() {
    return crashHandler;
  }

  public boolean isStopped() {
    return stopped;
  }

  /** Forwards the outcome of the WebGPU start-up to the runner. */
  private final class GpuListener implements FlixelHtml5Gpu.Listener {

    @Override
    public void onReady() {
      onGpuReady();
    }

    @Override
    public void onFailed(@NotNull String message) {
      onGpuFailed(message);
    }
  }
}
