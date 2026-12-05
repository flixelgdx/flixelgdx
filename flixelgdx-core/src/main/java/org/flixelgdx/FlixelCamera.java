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
package org.flixelgdx;

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelList;
import org.flixelgdx.functional.FlixelColorable;
import org.flixelgdx.functional.FlixelPositional;
import org.flixelgdx.functional.FlixelShaderable;
import org.flixelgdx.graphics.FlixelBatch;
import org.flixelgdx.graphics.FlixelFrame;
import org.flixelgdx.graphics.FlixelRenderTarget;
import org.flixelgdx.graphics.FlixelShader;
import org.flixelgdx.graphics.FlixelViewport;
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.math.FlixelMath;
import org.flixelgdx.math.FlixelMatrix;
import org.flixelgdx.math.FlixelRandom;
import org.flixelgdx.math.FlixelRect;
import org.flixelgdx.math.FlixelVector;
import org.flixelgdx.signal.FlixelSignalData.StateSwitchSignalData;
import org.flixelgdx.text.FlixelText;
import org.flixelgdx.util.FlixelAxes;
import org.flixelgdx.util.FlixelBlendMode;
import org.flixelgdx.util.FlixelColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Objects;

/**
 * A powerful camera class that controls world-to-screen projection, parallax scrolling, zoom,
 * and screen effects such as flash, fade, and shake.
 *
 * <p>In a full FlixelGDX game, cameras are usually managed by {@link Manager}, reached through {@link Flixel#cameras}.
 * You can also use {@code FlixelCamera} without a full game setup. When
 * {@link Flixel#game} is {@code null}, window size and follow frame rate fall back to
 * {@link Flixel#graphics} (call {@link #update(int, int, boolean)} from your resize hook as usual).
 *
 * <p>Every camera wraps a {@link FlixelViewport} internally. By default, a letterboxing
 * ({@link FlixelViewport.Scaling#FIT}) viewport is used. The viewport type is controlled by
 * the static {@link #viewportFactory}; platform launchers override it to supply a different
 * viewport (for example, the Android launcher installs an extend-style viewport so the game fills
 * the screen without letterboxing). Custom types can also be provided directly via the constructor
 * overloads.
 *
 * <p>{@link FlixelViewport.Scaling#FIT} scales the game world to the window, so the world-to-screen
 * factor is often not a whole number when the window is larger than the camera's internal size
 * (e.g. fullscreen). Integer-snapped glyph quads can look blocky under that scaling; prefer smooth text
 * filtering you draw through this pipeline (FlixelGDX does this for {@link FlixelText} and registry
 * fonts automatically).
 */
public class FlixelCamera extends FlixelBasic implements FlixelColorable, FlixelShaderable {

  /**
   * Any {@code FlixelCamera} with a zoom of {@code <= 0} (the default constructor value) will
   * receive this zoom level instead.
   */
  public static float defaultZoom = 1.0f;

  /**
   * Factory used to create the default {@link FlixelViewport} whenever a new {@link FlixelCamera}
   * is constructed without an explicit viewport.
   *
   * <p>The built-in default creates a letterboxing (FIT) viewport, which scales the game world
   * to fit the window. Platform launchers may replace this before any camera is built; for
   * example, a mobile launcher can assign an EXTEND viewport so the game fills the device
   * screen without black bars.
   *
   * <p>To use a custom viewport for every camera created after the assignment:
   *
   * <pre>{@code
   * FlixelCamera.viewportFactory = (w, h) -> new FlixelViewport(w, h, FlixelViewport.Scaling.EXTEND);
   * }</pre>
   *
   * <p>Passing a custom {@link FlixelViewport} to the constructor always takes priority over this field.
   */
  public static ViewportFactory viewportFactory = FlixelViewport::new;

  /** Zoom captured at construction time; useful for resetting to the original scale. */
  public final float initialZoom;

  /** The alpha value of this camera's display, from {@code 0.0} (invisible) to {@code 1.0} (fully opaque). */
  public float alpha = 1.0f;

  /** The rotation angle of the camera display in degrees. */
  public float angle = 0f;

  /**
   * Horizontal look-ahead offset applied to the follow target's world position.
   * Positive values shift the visible region ahead of the target along the X axis.
   */
  public float followLeadX;

  /**
   * Vertical look-ahead offset applied to the follow target's world position.
   * Positive values shift the visible region ahead of the target along the Y axis.
   */
  public float followLeadY;

  /**
   * The ratio of the distance to the follow target the camera moves per 1/60 sec.
   * {@code 1.0} snaps to the target each frame. {@code 0.0} stops all movement. Lower values
   * produce smoother, lagging motion.
   */
  public float followLerp = 1.0f;

  /**
   * Upper bound of the camera's scroll on the X axis. {@code Float.NaN} means unbounded.
   *
   * @see #setScrollBounds(float, float, float, float)
   */
  public float maxScrollX = Float.NaN;

  /**
   * Upper bound of the camera's scroll on the Y axis. {@code Float.NaN} means unbounded.
   *
   * @see #setScrollBounds(float, float, float, float)
   */
  public float maxScrollY = Float.NaN;

  /**
   * Lower bound of the camera's scroll on the X axis. {@code Float.NaN} means unbounded.
   *
   * @see #setScrollBounds(float, float, float, float)
   */
  public float minScrollX = Float.NaN;

  /**
   * Lower bound of the camera's scroll on the Y axis. {@code Float.NaN} means unbounded.
   *
   * @see #setScrollBounds(float, float, float, float)
   */
  public float minScrollY = Float.NaN;

  /**
   * The camera's X scroll position in world coordinates. This is the left edge of the visible
   * world region. Use {@link #focusOn(float, float)} to center on a specific world point.
   */
  public float scrollX;

  /**
   * The camera's Y scroll position in world coordinates. This is the top edge of the visible
   * world region. Use {@link #focusOn(float, float)} to center on a specific world point.
   */
  public float scrollY;

  /**
   * Horizontal offset applied to the follow target's world position before follow math runs.
   * Use this to track a point offset from the target's center (e.g. track ahead of a character).
   */
  public float targetOffsetX;

  /**
   * Vertical offset applied to the follow target's world position before follow math runs.
   * Use this to track a point offset from the target's center.
   */
  public float targetOffsetY;

  /**
   * The X position of this camera's display in native screen pixels.
   *
   * <p>Note that {@link #getZoom()} does NOT affect this value.
   */
  public float x;

  /**
   * The Y position of this camera's display in native screen pixels.
   *
   * <p>Note that{@link #getZoom()} does NOT affect this value.
   */
  public float y;

  /** How wide the camera display is, in game pixels. */
  public int width;

  /** How tall the camera display is, in game pixels. */
  public int height;

  /** The natural background color of the camera. Defaults to black. */
  public FlixelColor bgColor = new FlixelColor(FlixelColor.BLACK);

  /** The color tint of the camera display. */
  public FlixelColor color = new FlixelColor(FlixelColor.WHITE);

  /**
   * The dead zone rectangle, measured from the camera's top-left corner in game pixels.
   *
   * <p>The camera always keeps the follow target inside this zone, unless bumping against scroll
   * bounds. For rapid prototyping, use the preset styles via
   * {@link #follow(FlixelPositional, FollowStyle, float)}.
   */
  public FlixelRect deadzone;

  /** The current follow style used when a {@link #target} is set. */
  public FollowStyle style = FollowStyle.LOCKON;

  /**
   * The {@link FlixelPositional} this camera follows.
   *
   * <p>You can set this value via {@link #follow(FlixelPositional)}.
   */
  public FlixelPositional target;

  private float fadeAlpha = 0f;
  private float fadeDuration = 1f;
  private float fadeElapsed = 0f;
  private float flashAlpha = 0f;
  private float flashDuration = 1f;
  private float flashElapsed = 0f;
  private float normalizedRegionHeight = 1f;
  private float normalizedRegionWidth = 1f;
  private float normalizedRegionX = 0f;
  private float normalizedRegionY = 0f;
  private float regionX = 0f;
  private float regionY = 0f;
  private float shakeElapsed = 0f;
  private float shakeIntensity = 0.05f;
  private float shakeDuration = 0.5f;
  private float shakeOffsetX = 0f;
  private float shakeOffsetY = 0f;

  /**
   * Internal zoom storage.
   *
   * <p>Use {@link #getZoom()} / {@link #setZoom(float)} to access.
   * A value of {@code 1} = 1:1, {@code 2} = 2x magnification (world appears larger).
   */
  private float zoom;

  private int regionHeight = 0;
  private int regionWidth = 0;

  private final FlixelColor fadeColor = new FlixelColor(FlixelColor.BLACK);
  private final FlixelColor flashColor = new FlixelColor(FlixelColor.WHITE);
  private final FlixelRect tmpRect = new FlixelRect();
  private final FlixelViewport viewport;
  private Runnable fadeOnComplete;
  private Runnable flashOnComplete;
  private Runnable shakeOnComplete;
  private FlixelAxes shakeAxes = FlixelAxes.XY;
  private FlixelShader shader;
  private FlixelRenderTarget fbo;

  private RegionMode regionMode = RegionMode.PIXEL_TOP_LEFT;

  /**
   * Whether the viewport should re-center the camera when the game window is resized.
   *
   * <p>Split-screen setups often want this enabled (default) to match existing behavior.
   * Disable it to preserve the scroll position through resizes.
   */
  public boolean centerCameraOnResize = true;

  /**
   * Whether objects that do not list any cameras of their own ({@code cameras == null} or an
   * empty array on the object) draw on {@code this} camera.
   *
   * <p>Every object defaults to having no camera list, so by default it draws on every camera
   * whose {@code defaultDrawTarget} is {@code true}. Set this to {@code false} on a HUD or UI
   * camera so that world objects stay off it; only objects that explicitly list the camera (by
   * assigning it to their {@code cameras} array) will still draw there.
   *
   * <p>Think of {@code defaultDrawTarget} like a projector left running in a room: anything that
   * does not say "skip this projector" gets shown on it automatically. Turning it off for a
   * camera is like unplugging that one projector from the "show everything" feed. It still
   * works, but now it only displays what you point at it directly.
   *
   * <p>Example: a HUD camera that only shows a score counter, leaving world sprites on the main
   * camera only.
   *
   * <pre>{@code
   * FlixelCamera hud = new FlixelCamera(width, height);
   * hud.bgColor.setAlpha(0f);
   * hud.defaultDrawTarget = false;
   * Flixel.cameras.add(hud);
   *
   * // World sprites never set `cameras`, so they stay off the HUD camera automatically.
   * FlixelSprite player = new FlixelSprite();
   *
   * // The score text explicitly opts in to the HUD camera instead.
   * FlixelText score = new FlixelText(0, 0, 100, "0");
   * score.cameras = new FlixelCamera[] { hud };
   * }</pre>
   */
  public boolean defaultDrawTarget = true;

  /** Whether positions of rendered objects are rounded to whole pixels. */
  public boolean pixelPerfectRender = false;

  /**
   * If {@code true}, screen shake offsets are rounded to whole pixels.
   * Falls back to {@link #pixelPerfectRender} when {@code false}.
   */
  public boolean pixelPerfectShake = false;

  /** Whether to use alpha blending for the camera's background fill. */
  public boolean useBgAlphaBlending = false;

  /**
   * When {@code true}, {@link #update(int, int, boolean)} fits this camera into the screen
   * rectangle defined by {@code (x, y, width, height)} instead of the full window.
   *
   * <p>Set this to {@code true} for split-screen, picture-in-picture, or any camera that
   * occupies only part of the window. A camera positioned at a non-zero {@link #x} or
   * {@link #y} is also automatically treated as a sub-screen viewport without needing this flag.
   *
   * <p>A camera whose design dimensions are smaller than the current window but that sits at
   * the window origin (x = 0, y = 0) is still treated as a full-window camera; this flag
   * must be set explicitly if sub-screen behavior is desired for such a camera.
   */
  public boolean useSubScreenViewport = false;

  private boolean fadeActive = false;
  private boolean fadeIn = false;
  private boolean flashActive = false;

  /**
   * Whether pixel-based region placement should use the explicit region fields instead of
   * {@link #x}/{@link #y}/{@link #width}/{@link #height}.
   */
  private boolean hasCustomPixelRegion = false;

  private boolean shakeActive = false;

  /**
   * Creates a camera sized to the current window using the default {@link #viewportFactory}.
   */
  public FlixelCamera() {
    this(0f, 0f, resolveWindowWidth(), resolveWindowHeight(), 0f);
  }

  /**
   * Creates a camera with the given dimensions using the default camera and viewport types.
   *
   * @param width The width of the camera display in game pixels.
   * @param height The height of the camera display in game pixels.
   */
  public FlixelCamera(int width, int height) {
    this(0f, 0f, width, height, 0f);
  }

  /**
   * Creates a camera with a custom {@link FlixelViewport}.
   *
   * @param width The width of the camera display in game pixels.
   * @param height The height of the camera display in game pixels.
   * @param viewport A custom viewport (for example, one with the EXTEND scaling policy).
   */
  public FlixelCamera(int width, int height, FlixelViewport viewport) {
    this(0f, 0f, width, height, 0f, viewport);
  }

  /**
   * Creates a camera at the given display position, size, and zoom level using default types.
   *
   * @param x X location of the camera's display in native screen pixels.
   * @param y Y location of the camera's display in native screen pixels.
   * @param width The width of the camera display in game pixels. {@code 0} = window width.
   * @param height The height of the camera display in game pixels. {@code 0} = window height.
   * @param zoom The initial zoom level. {@code 0} = {@link #defaultZoom}.
   */
  public FlixelCamera(float x, float y, int width, int height, float zoom) {
    this(x, y, width, height, zoom, null);
  }

  /**
   * Full constructor allowing a fully custom {@link FlixelViewport}.
   *
   * <p>When {@code viewport} is {@code null}, the viewport is created by {@link #viewportFactory}.
   * Platform launchers set this factory before any camera is built, so the right viewport type
   * is used automatically.
   *
   * @param x X location of the camera's display in native screen pixels.
   * @param y Y location of the camera's display in native screen pixels.
   * @param width The width of the camera display in game pixels. {@code 0} = window width.
   * @param height The height of the camera display in game pixels. {@code 0} = window height.
   * @param zoom The initial zoom level. {@code 0} = {@link #defaultZoom}. {@code 2} = 2x magnification.
   * @param viewport Custom viewport, or {@code null} to use {@link #viewportFactory}.
   */
  public FlixelCamera(float x, float y, int width, int height, float zoom, FlixelViewport viewport) {
    super();
    this.x = x;
    this.y = y;
    this.width = (width <= 0) ? resolveWindowWidth() : width;
    this.height = (height <= 0) ? resolveWindowHeight() : height;
    this.viewport = viewport != null ? viewport : viewportFactory.create(this.width, this.height);

    this.zoom = (zoom == 0f) ? defaultZoom : zoom;
    this.initialZoom = this.zoom;
    applyZoom();

    update(resolveActualScreenWidth(), resolveActualScreenHeight(), centerCameraOnResize);
  }

  /**
   * Activates this camera's viewport rectangle on the graphics backend.
   *
   * <p>Call before rendering through {@code this} camera.</p>
   */
  public void applyViewport() {
    viewport.apply();
  }

  /**
   * Updates the viewport in response to a window resize event.
   *
   * @param screenWidth The new screen width in pixels.
   * @param screenHeight The new screen height in pixels.
   * @param centerCamera Whether to re-center the camera in the viewport.
   */
  public void update(int screenWidth, int screenHeight, boolean centerCamera) {
    if (shouldUseSubScreenViewport(screenWidth, screenHeight)) {
      updateSubScreenViewport(screenWidth, screenHeight, centerCamera);
    } else {
      viewport.update(screenWidth, screenHeight, centerCamera);
    }
    // The viewport update recenters the camera when centerCamera is true; Flixel owns the
    // visible region via scrollX/scrollY, so re-apply the transform to stay correct.
    applyCameraTransform();
  }

  /**
   * Updates the camera scroll, follow logic, and active effects. Called once per frame.
   *
   * @param elapsed Seconds that have elapsed since the last frame.
   */
  @Override
  public void update(float elapsed) {
    if (!active || !exists) {
      return;
    }

    if (shader != null) {
      shader.update(elapsed);
    }

    updateFollow(elapsed);
    updateScroll();
    updateFlash(elapsed);
    updateFade(elapsed);
    updateShake(elapsed);
    applyCameraTransform();
  }

  /**
   * Pushes {@link #scrollX}/{@link #scrollY}, zoom, angle, and shake offsets into the viewport's
   * projection.
   *
   * <p>Call this after mutating scroll outside {@link #update(float)} (e.g., during a debug pause pan) and before
   * {@link #unproject(FlixelVector)} or any rendering.
   * Safe to call every frame; {@link #update(float)} ends with this automatically.
   *
   * <p>Drawables use view (batch) coordinates from {@link #worldToViewX(float, float)} and
   * {@link #worldToViewY(float, float)} (see {@link FlixelSprite#draw}).
   * The camera is positioned at the center of the full visible world so that view-space (0, 0)
   * lands at the screen's top-left corner. For viewports that extend the world beyond the design
   * dimensions, the camera accounts for the extended area so world (0, 0) still maps to the
   * screen edge and {@link Flixel#getVisibleWidth()} correctly reflects the full visible width.
   */
  public void applyCameraTransform() {
    viewport.setRotation(angle);
    // Divide by zoom to mirror the view scale of 1/zoom applied in applyZoom().
    float camX = viewport.getWorldWidth() / (2f * zoom) + shakeOffsetX;
    float camY = viewport.getWorldHeight() / (2f * zoom) + shakeOffsetY;
    viewport.setCameraPosition(camX, camY);
  }

  /**
   * Tells this camera to follow the given object using {@link FollowStyle#LOCKON} and a lerp of
   * {@code 1.0f} (instant snap).
   *
   * @param target The object to follow. Pass {@code null} to stop following.
   */
  public void follow(FlixelPositional target) {
    follow(target, FollowStyle.LOCKON, 1.0f);
  }

  /**
   * Tells this camera to follow the given object with the specified style and a lerp of {@code 1.0f}.
   *
   * @param target The object to follow. Pass {@code null} to stop following.
   * @param style One of the preset {@link FollowStyle} dead zone presets.
   */
  public void follow(FlixelPositional target, FollowStyle style) {
    follow(target, style, 1.0f);
  }

  /**
   * Tells this camera to follow the given object.
   *
   * @param target The object to follow. Pass {@code null} to stop following.
   * @param style One of the preset {@link FollowStyle} dead zone presets.
   * @param lerp How much lag the camera has. {@code 1.0f} = snap, lower = smoother.
   */
  public void follow(FlixelPositional target, FollowStyle style, float lerp) {
    this.target = target;
    this.style = style != null ? style : FollowStyle.LOCKON;
    this.followLerp = lerp;
    updateDeadzoneForStyle();
  }

  /**
   * Instantly moves the camera so the given world point is centered.
   *
   * @param worldX World-space X to center on.
   * @param worldY World-space Y to center on.
   */
  public void focusOn(float worldX, float worldY) {
    scrollX = worldX - getViewMarginX() - viewport.getWorldWidth() / (2f * zoom);
    scrollY = worldY - getViewMarginY() - viewport.getWorldHeight() / (2f * zoom);
  }

  /**
   * Snaps the camera to the current {@link #target} position with no easing, then clamps scroll to
   * bounds. Useful after teleporting the target.
   */
  public void snapToTarget() {
    if (target == null) {
      return;
    }
    float fsx = followScrollFactorX(target);
    float fsy = followScrollFactorY(target);
    float tx = target.getX() + target.getWidth() / 2f + targetOffsetX + followLeadX;
    float ty = target.getY() + target.getHeight() / 2f + targetOffsetY + followLeadY;
    scrollX = scrollXForFollowCenter(tx, fsx);
    scrollY = scrollYForFollowCenter(ty, fsy);
    updateScroll();
  }

  /**
   * Specifies the scroll bounds for each axis. Pass {@code Float.NaN} for any side to leave it
   * unbounded.
   *
   * @param minX Lower X bound, or {@code Float.NaN}.
   * @param maxX Upper X bound, or {@code Float.NaN}.
   * @param minY Lower Y bound, or {@code Float.NaN}.
   * @param maxY Upper Y bound, or {@code Float.NaN}.
   */
  public void setScrollBounds(float minX, float maxX, float minY, float maxY) {
    this.minScrollX = minX;
    this.maxScrollX = maxX;
    this.minScrollY = minY;
    this.maxScrollY = maxY;
  }

  /**
   * Specifies scroll bounds as a bounding rectangle (typically the level size).
   *
   * @param x Smallest X value (usually {@code 0}).
   * @param y Smallest Y value (usually {@code 0}).
   * @param w Largest X extent (usually level width).
   * @param h Largest Y extent (usually level height).
   */
  public void setScrollBoundsRect(float x, float y, float w, float h) {
    setScrollBoundsRect(x, y, w, h, false);
  }

  /**
   * Specifies scroll bounds as a bounding rectangle.
   *
   * @param x Smallest X value (usually {@code 0}).
   * @param y Smallest Y value (usually {@code 0}).
   * @param w Largest X extent (usually level width).
   * @param h Largest Y extent (usually level height).
   * @param updateWorld Reserved for future use (quad-tree bounds).
   */
  public void setScrollBoundsRect(float x, float y, float w, float h, boolean updateWorld) {
    minScrollX = x;
    maxScrollX = x + w;
    minScrollY = y;
    maxScrollY = y + h;
  }

  /**
   * Clamps {@link #scrollX} and {@link #scrollY} to the configured scroll bounds.
   *
   * <p>The bounds describe the part of the world the camera is allowed to show, so the clamp keeps
   * the visible area (which starts at {@code scrollX + getViewMarginX()} when zoomed) inside them.
   * Called automatically each frame by {@link #update(float)}.
   */
  public void updateScroll() {
    // Use the viewport's actual visible world size so that EXTEND viewports (whose worldWidth
    // grows beyond the design width when the window is wider) clamp scroll bounds correctly.
    float vw = viewport.getWorldWidth() / zoom;
    float vh = viewport.getWorldHeight() / zoom;

    // The bounds limit what the camera shows, and when zoomed the visible area starts at
    // scrollX + getViewMarginX() rather than at scrollX, so the margins are part of the clamp.
    float mx = getViewMarginX();
    float my = getViewMarginY();

    // Max is applied before min so that when the level is smaller than the view, the min
    // (left/top) edge wins and the camera stays pinned to the start of the level instead
    // of oscillating between minScroll and maxScroll minus vw.
    if (!Float.isNaN(maxScrollX) && scrollX + mx + vw > maxScrollX) {
      scrollX = maxScrollX - vw - mx;
    }
    if (!Float.isNaN(minScrollX) && scrollX + mx < minScrollX) {
      scrollX = minScrollX - mx;
    }
    if (!Float.isNaN(maxScrollY) && scrollY + my + vh > maxScrollY) {
      scrollY = maxScrollY - vh - my;
    }
    if (!Float.isNaN(minScrollY) && scrollY + my < minScrollY) {
      scrollY = minScrollY - my;
    }
  }

  /** Flashes white for 1 second. */
  public void flash() {
    flash(FlixelColor.WHITE, 1f, null, false);
  }

  /**
   * Flashes the given color for 1 second.
   *
   * @param color The color to flash.
   */
  public void flash(@NotNull FlixelColor color) {
    flash(color, 1f, null, false);
  }

  /**
   * Flashes the given color for the specified duration.
   *
   * @param color The color to flash.
   * @param duration How long the flash takes to fade out, in seconds.
   */
  public void flash(@NotNull FlixelColor color, float duration) {
    flash(color, duration, null, false);
  }

  /**
   * Fills the screen with the given color and gradually fades it back to normal.
   *
   * @param color The color to flash.
   * @param duration How long the flash takes to fade out, in seconds.
   * @param onComplete Callback invoked when the flash finishes, or {@code null}.
   * @param force If {@code true}, resets any currently running flash.
   */
  public void flash(FlixelColor color, float duration, Runnable onComplete, boolean force) {
    if (flashActive && !force) {
      return;
    }
    flashActive = true;
    flashColor.set(color);
    flashDuration = Math.max(duration, 0.001f);
    flashElapsed = 0f;
    flashAlpha = 1f;
    flashOnComplete = onComplete;
  }

  /** Fades to black over 1 second. */
  public void fade() {
    fade(FlixelColor.BLACK, 1f, false, null, false);
  }

  /**
   * Fades to the given color over 1 second.
   *
   * @param color The color to fade to.
   */
  public void fade(@NotNull FlixelColor color) {
    fade(color, 1f, false, null, false);
  }

  /**
   * Fades to the given color over the specified duration.
   *
   * @param color The color to fade to.
   * @param duration How long the fade takes, in seconds.
   */
  public void fade(@NotNull FlixelColor color, float duration) {
    fade(color, duration, false, null, false);
  }

  /**
   * Fades to or from the given color.
   *
   * @param color The color to fade to or from.
   * @param duration How long the fade takes, in seconds.
   * @param fadeIn {@code true} = fade FROM the color to clear. {@code false} = fade TO the color.
   */
  public void fade(@NotNull FlixelColor color, float duration, boolean fadeIn) {
    fade(color, duration, fadeIn, null, false);
  }

  /**
   * Gradually fills the screen with or clears it of the given color.
   *
   * @param color The color to fade to or from.
   * @param duration How long the fade takes, in seconds.
   * @param fadeIn {@code true} = fade FROM the color to clear. {@code false} = fade TO the color.
   * @param onComplete Callback invoked when the fade finishes, or {@code null}.
   * @param force If {@code true}, resets any currently running fade.
   */
  public void fade(FlixelColor color, float duration, boolean fadeIn, Runnable onComplete, boolean force) {
    if (fadeActive && !force) {
      return;
    }
    fadeActive = true;
    fadeColor.set(color);
    fadeDuration = Math.max(duration, 0.001f);
    fadeElapsed = 0f;
    this.fadeIn = fadeIn;
    fadeAlpha = fadeIn ? 1f : 0f;
    fadeOnComplete = onComplete;
  }

  /** Shakes with default intensity ({@code 0.05}) for {@code 0.5} seconds on both axes. */
  public void shake() {
    shake(0.05f, 0.5f, null, true, FlixelAxes.XY);
  }

  /**
   * Shakes with the given intensity for {@code 0.5} seconds on both axes.
   *
   * @param intensity The intensity of the shake. Typically a very small number like {@code 0.05f}.
   */
  public void shake(float intensity) {
    shake(intensity, 0.5f, null, true, FlixelAxes.XY);
  }

  /**
   * Shakes with the given intensity and duration on both axes.
   *
   * @param intensity The intensity of the shake. Typically a very small number like {@code 0.05f}.
   * @param duration How long the shake lasts, in seconds.
   */
  public void shake(float intensity, float duration) {
    shake(intensity, duration, null, true, FlixelAxes.XY);
  }

  /**
   * Applies a screen-shake effect.
   *
   * @param intensity Fraction of the camera size used as the max shake offset distance.
   *   Typically a very small number like {@code 0.05f} or {@code 0.01f}.
   * @param duration How long the shake lasts, in seconds.
   * @param onComplete Callback invoked when the shake finishes, or {@code null}.
   * @param force If {@code true}, resets any currently running shake (default behavior unlike flash/fade).
   * @param axes Which axes to shake on.
   */
  public void shake(float intensity, float duration, Runnable onComplete, boolean force, FlixelAxes axes) {
    if (shakeActive && !force) {
      return;
    }
    shakeActive = true;
    shakeIntensity = intensity;
    shakeDuration = Math.max(duration, 0.001f);
    shakeElapsed = 0f;
    shakeAxes = (axes != null) ? axes : FlixelAxes.XY;
    shakeOnComplete = onComplete;
    shakeOffsetX = 0f;
    shakeOffsetY = 0f;
  }

  /** Stops all screen effects (flash, fade, and shake) on this camera. */
  public void stopFX() {
    stopFlash();
    stopFade();
    stopShake();
  }

  /** Stops the flash effect on this camera. */
  public void stopFlash() {
    flashActive = false;
    flashAlpha = 0f;
  }

  /** Stops the fade effect on this camera. */
  public void stopFade() {
    fadeActive = false;
    fadeAlpha = 0f;
  }

  /** Stops the shake effect on this camera. */
  public void stopShake() {
    shakeActive = false;
    shakeOffsetX = 0f;
    shakeOffsetY = 0f;
  }

  /**
   * Fills the camera display with the specified color using the given batch and the shared
   * 1x1 white pixel.
   *
   * @param fillColor The color to fill with (alpha channel is respected).
   * @param blendAlpha Whether to blend the alpha or overwrite previous contents.
   * @param fxAlpha Additional alpha multiplier, from {@code 0.0} to {@code 1.0}.
   * @param batch An active {@link FlixelBatch} (must be between {@code begin()} and {@code end()}).
   * @param whitePixel The shared 1x1 white pixel frame used for color drawing.
   */
  public void fill(FlixelColor fillColor, boolean blendAlpha, float fxAlpha, FlixelBatch batch,
      FlixelFrame whitePixel) {
    float r = fillColor.getRed();
    float g = fillColor.getGreen();
    float b = fillColor.getBlue();
    float a = fillColor.getAlpha() * fxAlpha;
    // Use the viewport's actual world dimensions rather than the design dimensions so that
    // viewports like ExtendViewport which extend the visible area beyond the design size
    // are fully covered. camera.position is in view space (getVisibleWidth/2 + shake offset),
    // so the fill rect is derived from it to stay correctly anchored.
    float fw = viewport.getWorldWidth() / zoom;
    float fh = viewport.getWorldHeight() / zoom;
    float fx = viewport.getCameraX() - fw / 2f;
    float fy = viewport.getCameraY() - fh / 2f;
    if (blendAlpha) {
      if (a <= 0f) {
        return;
      }
      batch.setColor(r, g, b, a);
      batch.draw(whitePixel, fx, fy, fw, fh);
    } else if (!Flixel.graphics.fillViewOpaque(r, g, b, a)) {
      // The backend could not fill this camera's whole surface with a cheap clear (for example a
      // split-screen or sub-region camera), so overwrite just this camera's area with a quad.
      FlixelBlendMode wasBlending = batch.getBlendMode();
      batch.setBlendMode(FlixelBlendMode.NONE);
      batch.setColor(r, g, b, a);
      batch.draw(whitePixel, fx, fy, fw, fh);
      batch.setBlendMode(wasBlending);
    }
    batch.setColor(FlixelColor.WHITE);
  }

  /**
   * Draws active screen effects (flash and fade overlays) using the given batch. Call this after
   * drawing all game objects but before {@code batch.end()}.
   *
   * @param batch An active {@link FlixelBatch} (must be between begin/end).
   * @param whitePixel The shared 1x1 white pixel frame used for color drawing.
   */
  public void drawFX(FlixelBatch batch, FlixelFrame whitePixel) {
    if ((!flashActive || flashAlpha <= 0f) && !fadeActive && fadeAlpha <= 0f) {
      return;
    }
    float fw = viewport.getWorldWidth() / zoom;
    float fh = viewport.getWorldHeight() / zoom;
    float fx = viewport.getCameraX() - fw / 2f;
    float fy = viewport.getCameraY() - fh / 2f;
    if (flashActive && flashAlpha > 0f) {
      batch.setColor(flashColor.getRed(), flashColor.getGreen(), flashColor.getBlue(), flashAlpha * alpha);
      batch.draw(whitePixel, fx, fy, fw, fh);
    }
    if (fadeActive || fadeAlpha > 0f) {
      batch.setColor(fadeColor.getRed(), fadeColor.getGreen(), fadeColor.getBlue(), fadeAlpha * alpha);
      batch.draw(whitePixel, fx, fy, fw, fh);
    }
    batch.setColor(FlixelColor.WHITE);
  }

  /**
   * Checks whether this camera's display area contains the given point in screen coordinates.
   *
   * @param px Screen-space X to test.
   * @param py Screen-space Y to test.
   * @return {@code true} if the point is inside the camera display.
   */
  public boolean containsPoint(float px, float py) {
    return containsPoint(px, py, 0, 0);
  }

  /**
   * Checks whether this camera's display area overlaps a rectangle at the given screen position.
   *
   * @param px Bottom-left X of the rectangle in screen coordinates.
   * @param py Bottom-left Y of the rectangle in screen coordinates.
   * @param w Width of the rectangle.
   * @param h Height of the rectangle.
   * @return {@code true} if any part of the rectangle overlaps the camera display.
   */
  public boolean containsPoint(float px, float py, float w, float h) {
    return px + w > x
        && px < x + this.width
        && py + h > y
        && py < y + this.height;
  }

  /**
   * Checks whether this camera's display area overlaps the given rectangle in screen coordinates.
   *
   * @param rect The rectangle to test.
   * @return {@code true} if the rectangle overlaps the camera display.
   */
  public boolean containsRect(FlixelRect rect) {
    return containsPoint(rect.x, rect.y, rect.width, rect.height);
  }

  /**
   * Converts a world X coordinate into this camera's view (batch) X coordinate. Parallax uses the
   * object's scroll factor on {@link #scrollX} only; zoom is handled by {@link #getViewMarginX()}.
   *
   * @param worldX World-space X.
   * @param scrollFactor Parallax factor ({@code 1} = moves fully with the camera).
   * @return View-space X (the same space used by {@link FlixelSprite#draw} before projection).
   */
  public float worldToViewX(float worldX, float scrollFactor) {
    return worldX - scrollX * scrollFactor - getViewMarginX();
  }

  /**
   * Converts a world Y coordinate into this camera's view (batch) Y coordinate.
   *
   * @param worldY World-space Y.
   * @param scrollFactor Parallax factor ({@code 1} = moves fully with the camera).
   * @return View-space Y.
   * @see #worldToViewX(float, float)
   */
  public float worldToViewY(float worldY, float scrollFactor) {
    return worldY - scrollY * scrollFactor - getViewMarginY();
  }

  /**
   * Sets the zoom level. {@code 1} = 1:1, {@code 2} = 2x magnification (world appears larger).
   * Cameras always zoom toward their center. {@link #getViewWidth()} and margins update with zoom;
   * {@link #worldToViewX(float, float)} and {@link #worldToViewY(float, float)} keep parallax
   * and foreground objects aligned. Scroll is not auto-adjusted here (same idea as HaxeFlixel's
   * {@code set_zoom}).
   *
   * @param zoom The new zoom level. Non-positive values fall back to {@link #defaultZoom}.
   */
  public void setZoom(float zoom) {
    this.zoom = (zoom <= 0f) ? defaultZoom : zoom;
    applyZoom();
    if (target != null && style != null && style != FollowStyle.NO_DEAD_ZONE) {
      updateDeadzoneForStyle();
    }
  }

  /**
   * Changes the zoom level by the given delta.
   *
   * @param amount The amount to add to the current zoom level.
   */
  public void changeZoom(float amount) {
    setZoom(getZoom() + amount);
  }

  /**
   * Restores scroll and zoom together without re-running follow or deadzone setup. Used when
   * leaving debug pause so inspect-tool mutations can be reverted exactly as they were before.
   *
   * @param scrollX World scroll X to restore.
   * @param scrollY World scroll Y to restore.
   * @param zoomLevel Zoom to restore. Non-positive values fall back to {@link #defaultZoom}.
   */
  public void restoreScrollAndZoom(float scrollX, float scrollY, float zoomLevel) {
    if (zoomLevel <= 0f) {
      zoomLevel = defaultZoom;
    }
    this.zoom = zoomLevel;
    this.scrollX = scrollX;
    this.scrollY = scrollY;
    applyZoom();
    if (target != null && style != null && style != FollowStyle.NO_DEAD_ZONE) {
      updateDeadzoneForStyle();
    }
  }

  /**
   * Sets the zoom-based scale of this camera. Because cameras use a single uniform zoom value,
   * this assigns zoom to the average of {@code scaleX} and {@code scaleY}.
   *
   * @param scaleX The desired horizontal scale.
   * @param scaleY The desired vertical scale.
   */
  public void setScale(float scaleX, float scaleY) {
    setZoom((scaleX + scaleY) / 2f);
  }

  /**
   * Copies the bounds, follow target, deadzone info, and scroll from another camera.
   *
   * @param other The camera to copy from.
   * @return This camera for chaining.
   */
  public FlixelCamera copyFrom(FlixelCamera other) {
    x = other.x;
    y = other.y;
    width = other.width;
    height = other.height;
    useSubScreenViewport = other.useSubScreenViewport;
    centerCameraOnResize = other.centerCameraOnResize;
    regionMode = other.regionMode;
    hasCustomPixelRegion = other.hasCustomPixelRegion;
    regionX = other.regionX;
    regionY = other.regionY;
    regionWidth = other.regionWidth;
    regionHeight = other.regionHeight;
    normalizedRegionX = other.normalizedRegionX;
    normalizedRegionY = other.normalizedRegionY;
    normalizedRegionWidth = other.normalizedRegionWidth;
    normalizedRegionHeight = other.normalizedRegionHeight;
    scrollX = other.scrollX;
    scrollY = other.scrollY;

    target = other.target;
    targetOffsetX = other.targetOffsetX;
    targetOffsetY = other.targetOffsetY;
    followLeadX = other.followLeadX;
    followLeadY = other.followLeadY;
    followLerp = other.followLerp;
    style = other.style;
    deadzone = (other.deadzone != null) ? new FlixelRect(other.deadzone) : null;

    minScrollX = other.minScrollX;
    maxScrollX = other.maxScrollX;
    minScrollY = other.minScrollY;
    maxScrollY = other.maxScrollY;

    setZoom(other.zoom);
    return this;
  }

  /**
   * Called by the game's front-end on window resize. Repositions and resizes the internal viewport.
   */
  public void onResize() {
    update(resolveActualScreenWidth(), resolveActualScreenHeight(), centerCameraOnResize);
  }

  /**
   * Cleans up this camera's state, stopping all effects and clearing the follow target.
   */
  @Override
  public void destroy() {
    super.destroy();
    stopFX();
    disposeFbo();
    target = null;
    deadzone = null;
    shader = null;
    flashOnComplete = null;
    fadeOnComplete = null;
    shakeOnComplete = null;
  }

  private void initFbo() {
    disposeFbo();
    fbo = Flixel.graphics.createRenderTarget(width, height);
  }

  private void disposeFbo() {
    if (fbo != null) {
      fbo.destroy();
      fbo = null;
    }
  }

  private void updateFlash(float elapsed) {
    if (!flashActive) {
      return;
    }
    flashElapsed += elapsed;
    flashAlpha = 1f - (flashElapsed / flashDuration);
    if (flashAlpha <= 0f) {
      flashAlpha = 0f;
      flashActive = false;
      if (flashOnComplete != null) {
        flashOnComplete.run();
      }
    }
  }

  private void updateFade(float elapsed) {
    if (!fadeActive) {
      return;
    }
    fadeElapsed += elapsed;
    float progress = fadeElapsed / fadeDuration;
    fadeAlpha = fadeIn ? (1f - progress) : progress;
    if (progress >= 1f) {
      fadeAlpha = fadeIn ? 0f : 1f;
      fadeActive = false;
      if (fadeOnComplete != null) {
        fadeOnComplete.run();
      }
    }
  }

  private void updateShake(float elapsed) {
    if (!shakeActive) {
      return;
    }
    shakeElapsed += elapsed;
    if (shakeElapsed >= shakeDuration) {
      shakeActive = false;
      shakeOffsetX = 0f;
      shakeOffsetY = 0f;
      if (shakeOnComplete != null) {
        shakeOnComplete.run();
      }
      return;
    }

    float sx = (shakeAxes == FlixelAxes.Y) ? 0 : (Flixel.random.nextFloat(-1f, 1f) * shakeIntensity * width);
    float sy = (shakeAxes == FlixelAxes.X) ? 0 : (Flixel.random.nextFloat(-1f, 1f) * shakeIntensity * height);

    if (pixelPerfectShake || pixelPerfectRender) {
      sx = Math.round(sx);
      sy = Math.round(sy);
    }

    shakeOffsetX = sx;
    shakeOffsetY = sy;
  }

  private void applyZoom() {
    viewport.setViewScale(1f / zoom);
  }

  private float followScrollFactorX(FlixelPositional t) {
    float s = t.getScrollX();
    return (s > 0f && !Float.isNaN(s)) ? s : 1f;
  }

  private float followScrollFactorY(FlixelPositional t) {
    float s = t.getScrollY();
    return (s > 0f && !Float.isNaN(s)) ? s : 1f;
  }

  private float scrollXForFollowCenter(float tx, float sx) {
    return (tx - getViewMarginX() - viewport.getWorldWidth() / (2f * zoom)) / sx;
  }

  private float scrollYForFollowCenter(float ty, float sy) {
    return (ty - getViewMarginY() - viewport.getWorldHeight() / (2f * zoom)) / sy;
  }

  private float scrollXForFollowEdge(float numerator, float sx) {
    return (numerator - getViewMarginX()) / sx;
  }

  private float scrollYForFollowEdge(float numerator, float sy) {
    return (numerator - getViewMarginY()) / sy;
  }

  /**
   * Runs camera follow math using the same view-space contract as {@link #worldToViewX(float, float)}
   * and {@link FlixelSprite#draw}.
   *
   * @param elapsed Seconds that have elapsed since the last frame.
   */
  private void updateFollow(float elapsed) {
    if (target == null) {
      return;
    }

    float fsx = followScrollFactorX(target);
    float fsy = followScrollFactorY(target);
    float tx = target.getX() + target.getWidth() / 2f + targetOffsetX + followLeadX;
    float ty = target.getY() + target.getHeight() / 2f + targetOffsetY + followLeadY;

    if (style == FollowStyle.SCREEN_BY_SCREEN) {
      float vw = viewport.getWorldWidth() / zoom;
      float vh = viewport.getWorldHeight() / zoom;
      float viewLeft = scrollX + getViewMarginX();
      float viewTop = scrollY + getViewMarginY();
      if (tx < viewLeft) {
        scrollX -= vw;
      } else if (tx >= viewLeft + vw) {
        scrollX += vw;
      }
      if (ty < viewTop) {
        scrollY -= vh;
      } else if (ty >= viewTop + vh) {
        scrollY += vh;
      }
      return;
    }

    float desiredX;
    float desiredY;

    if (deadzone != null) {
      // The deadzone is measured from the visible area's top-left corner, which sits one view
      // margin past the scroll position when the camera is zoomed.
      float dzLeft = scrollX + getViewMarginX() + deadzone.x;
      float dzRight = dzLeft + deadzone.width;
      float dzTop = scrollY + getViewMarginY() + deadzone.y;
      float dzBottom = dzTop + deadzone.height;

      if (tx < dzLeft) {
        desiredX = scrollXForFollowEdge(tx - deadzone.x, fsx);
      } else if (tx > dzRight) {
        desiredX = scrollXForFollowEdge(tx - deadzone.x - deadzone.width, fsx);
      } else {
        desiredX = scrollX;
      }

      if (ty < dzTop) {
        desiredY = scrollYForFollowEdge(ty - deadzone.y, fsy);
      } else if (ty > dzBottom) {
        desiredY = scrollYForFollowEdge(ty - deadzone.y - deadzone.height, fsy);
      } else {
        desiredY = scrollY;
      }
    } else {
      desiredX = scrollXForFollowCenter(tx, fsx);
      desiredY = scrollYForFollowCenter(ty, fsy);
    }

    if (followLerp >= 1.0f) {
      scrollX = desiredX;
      scrollY = desiredY;
    } else {
      float lerpFactor = 1f - (float) Math.pow(1f - followLerp, elapsed * 60f);
      scrollX = FlixelMath.lerp(scrollX, desiredX, lerpFactor);
      scrollY = FlixelMath.lerp(scrollY, desiredY, lerpFactor);
    }
  }

  private void updateDeadzoneForStyle() {
    if (style == null) {
      return;
    }

    float vw = viewport.getWorldWidth() / zoom;
    float vh = viewport.getWorldHeight() / zoom;
    float w;
    float h;
    switch (style) {
      case LOCKON -> {
        w = 1;
        h = 1;
      }
      case PLATFORMER -> {
        w = vw / 8f;
        h = vh / 3f;
      }
      case TOPDOWN -> {
        w = vw / 3f;
        h = vh / 3f;
      }
      case TOPDOWN_TIGHT -> {
        w = vw / 8f;
        h = vh / 8f;
      }
      case SCREEN_BY_SCREEN -> {
        w = vw;
        h = vh;
      }
      default -> {
        deadzone = null;
        return;
      }
    }
    deadzone = new FlixelRect((vw - w) / 2f, (vh - h) / 2f, w, h);
  }

  private static int resolveWindowWidth() {
    if (Flixel.game != null) {
      return Flixel.getVisibleWidth();
    }
    int backBufferWidth = Flixel.graphics.getBackBufferWidth();
    return backBufferWidth > 0 ? backBufferWidth : 1;
  }

  /**
   * Window height for defaults: {@link Flixel#getVisibleHeight()} when a game exists, otherwise the
   * back buffer height.
   */
  private static int resolveWindowHeight() {
    if (Flixel.game != null) {
      return Flixel.getVisibleHeight();
    }
    int backBufferHeight = Flixel.graphics.getBackBufferHeight();
    return backBufferHeight > 0 ? backBufferHeight : 1;
  }

  /**
   * Returns the actual screen width in pixels from the graphics backend, falling back to
   * {@link #resolveWindowWidth()} when no backend exists (e.g. unit tests).
   *
   * <p>This differs from {@link #resolveWindowWidth()}, which returns the game's design width.
   * Use this method wherever a viewport needs the real screen dimensions, not the design resolution.
   */
  private static int resolveActualScreenWidth() {
    int backBufferWidth = Flixel.graphics.getBackBufferWidth();
    return backBufferWidth > 0 ? backBufferWidth : resolveWindowWidth();
  }

  /**
   * Returns the actual screen height in pixels from the graphics backend, falling back to
   * {@link #resolveWindowHeight()} when no backend exists (e.g. unit tests).
   *
   * @see #resolveActualScreenWidth()
   */
  private static int resolveActualScreenHeight() {
    int backBufferHeight = Flixel.graphics.getBackBufferHeight();
    return backBufferHeight > 0 ? backBufferHeight : resolveWindowHeight();
  }

  /**
   * Fits the world into {@link #width}x{@link #height} pixels, then places that rectangle at
   * {@link #x},{@link #y} (top-left origin, Y down, converted to bottom-left for
   * {@code glViewport}).
   */
  private void updateSubScreenViewport(int screenWidth, int screenHeight, boolean centerCamera) {
    resolveScreenRegionTopLeft(screenWidth, screenHeight, tmpRect);
    int rx = Math.round(tmpRect.x);
    int ryTop = Math.round(tmpRect.y);
    int rw = Math.max(1, Math.round(tmpRect.width));
    int rh = Math.max(1, Math.round(tmpRect.height));
    int regionBottomY = screenHeight - ryTop - rh;

    viewport.update(rw, rh, centerCamera);
    int fittedX = viewport.getScreenX();
    int fittedY = viewport.getScreenY();
    int fittedW = viewport.getScreenWidth();
    int fittedH = viewport.getScreenHeight();

    viewport.setScreenBounds(
        rx + fittedX,
        regionBottomY + fittedY,
        fittedW,
        fittedH);
    viewport.apply();
  }

  private boolean shouldUseSubScreenViewport(int screenWidth, int screenHeight) {
    if (useSubScreenViewport || hasCustomPixelRegion || regionMode != RegionMode.PIXEL_TOP_LEFT) {
      return true;
    }
    if (Flixel.cameras.getSize() <= 1) {
      return false;
    }
    // Only treat a camera as a sub-screen viewport when it is explicitly positioned off the
    // window origin. A camera whose design dimensions are smaller than the current window
    // (e.g. because the user widened or maximized the window) is still a full-window camera;
    // it must not be routed through the sub-screen path just because width < screenWidth or
    // height < screenHeight happens to be true after a resize.
    //
    // Cameras that are genuinely sub-screen (split-screen, picture-in-picture) should set
    // useSubScreenViewport = true, a custom pixel/normalized region, or a non-zero x/y position.
    if (x <= 0f && y <= 0f && width >= screenWidth && height >= screenHeight) {
      return false;
    }
    return x != 0f || y != 0f;
  }

  /**
   * Resolves the desired screen region to top-left pixel coordinates.
   *
   * <p>This method is the single source of truth for how {@link RegionMode} interprets region
   * coordinates. The returned rectangle uses top-left screen origin semantics (Y down). Callers
   * should convert to bottom-left coordinates right before
   * {@link FlixelViewport#setScreenBounds(int, int, int, int)}.
   */
  private void resolveScreenRegionTopLeft(int screenWidth, int screenHeight, FlixelRect out) {
    int resolvedRegionWidth = hasCustomPixelRegion
        ? regionWidth
        : ((width > 0) ? width : screenWidth);
    int resolvedRegionHeight = hasCustomPixelRegion
        ? regionHeight
        : ((height > 0) ? height : screenHeight);
    resolvedRegionWidth = Math.max(1, resolvedRegionWidth);
    resolvedRegionHeight = Math.max(1, resolvedRegionHeight);
    float px = hasCustomPixelRegion ? regionX : x;
    float py = hasCustomPixelRegion ? regionY : y;

    float topLeftX;
    float topLeftY;

    switch (regionMode) {
      case PIXEL_BOTTOM_LEFT -> {
        topLeftX = px;
        topLeftY = screenHeight - py - resolvedRegionHeight;
      }
      case PIXEL_CENTERED -> {
        topLeftX = px - (resolvedRegionWidth / 2f);
        topLeftY = py - (resolvedRegionHeight / 2f);
      }
      case NORMALIZED_RECT -> {
        float nx = FlixelMath.clamp(normalizedRegionX, 0f, 1f);
        float ny = FlixelMath.clamp(normalizedRegionY, 0f, 1f);
        float nw = FlixelMath.clamp(normalizedRegionWidth, 0f, 1f);
        float nh = FlixelMath.clamp(normalizedRegionHeight, 0f, 1f);
        float resolvedW = Math.max(1f, nw * screenWidth);
        float resolvedH = Math.max(1f, nh * screenHeight);
        topLeftX = nx * screenWidth;
        topLeftY = ny * screenHeight;
        out.set(topLeftX, topLeftY, resolvedW, resolvedH);
        return;
      }
      default -> {
        topLeftX = px;
        topLeftY = py;
      }
    }

    out.set(topLeftX, topLeftY, resolvedRegionWidth, resolvedRegionHeight);
  }

  /**
   * Assigns a post-processing shader to this camera. When set, the camera renders its scene into
   * an internal {@link FlixelRenderTarget} each frame and then composites the result to screen
   * using the given shader.
   *
   * <p>The shader is NOT owned by the camera. Call {@link FlixelShader#destroy()} yourself
   * when you are done with it. To remove the shader and return to direct rendering, pass
   * {@code null}.
   *
   * <p>Changing the shader recreates the internal framebuffer. Passing the same shader object
   * that is already set is safe but still recreates the framebuffer, so avoid calling this
   * every frame.
   *
   * @param shader The shader to apply as a camera post-processing effect, or {@code null} to
   *   disable post-processing.
   */
  public void setShader(FlixelShader shader) {
    this.shader = shader;
    if (shader != null) {
      initFbo();
    } else {
      disposeFbo();
    }
  }

  /**
   * Returns the shader currently assigned to this camera, or {@code null} if none is set.
   *
   * @return The active {@link FlixelShader}, or {@code null}.
   */
  @Nullable
  public FlixelShader getShader() {
    return shader;
  }

  /**
   * Returns the internal {@link FlixelRenderTarget} used for post-processing, or {@code null}
   * if no shader has been assigned via {@link #setShader(FlixelShader)}.
   *
   * @return The camera's render target, or {@code null}.
   */
  public FlixelRenderTarget getFbo() {
    return fbo;
  }

  /**
   * Returns the combined view-projection matrix for drawing through this camera.
   *
   * @return The matrix mapping world coordinates to the screen; never {@code null}.
   */
  @NotNull
  public FlixelMatrix getCombinedMatrix() {
    return viewport.getCombined();
  }

  /**
   * Converts window coordinates into world coordinates, writing the result in place.
   *
   * <p>Window coordinates are pixels measured from the window's top-left corner, with y growing
   * downward. The result is the world position that is drawn under that pixel for an object with a
   * scroll factor of {@code 1}, so it already accounts for {@link #scrollX}, {@link #scrollY}, zoom,
   * and the current shake. This is the space objects are positioned in, which makes it the right one
   * for checking whether a pointer is over an object.
   *
   * <pre>{@code
   * // Find the world point under the mouse, even while the camera is scrolled.
   * FlixelVector point = new FlixelVector(Flixel.mouse.getScreenX(), Flixel.mouse.getScreenY());
   * camera.unproject(point);
   * }</pre>
   *
   * @param screenCoords In: window coordinates in pixels; out: world coordinates (scroll factor 1).
   * @return The same vector, for chaining.
   * @see #unprojectToView(FlixelVector)
   */
  @NotNull
  public FlixelVector unproject(@NotNull FlixelVector screenCoords) {
    viewport.unproject(screenCoords);
    screenCoords.x += getViewX();
    screenCoords.y += getViewY();
    return screenCoords;
  }

  /**
   * Converts window coordinates into this camera's view (batch) coordinates, writing the result in
   * place.
   *
   * <p>View space is the space objects are drawn in before the projection: {@code 0, 0} is the top
   * left corner of what the camera shows. It matches {@link #worldToViewX(float, float)} and
   * {@link #worldToViewY(float, float)}. Most code wants {@link #unproject(FlixelVector)} instead.
   *
   * @param screenCoords In: window coordinates in pixels; out: view coordinates.
   * @return The same vector, for chaining.
   */
  @NotNull
  public FlixelVector unprojectToView(@NotNull FlixelVector screenCoords) {
    return viewport.unproject(screenCoords);
  }

  /**
   * Converts world coordinates into window coordinates, writing the result in place.
   *
   * <p>The input is a world position for an object with a scroll factor of {@code 1}, and the
   * output is the window pixel it is drawn at, measured from the window's top-left corner with y
   * growing downward. This is the exact inverse of {@link #unproject(FlixelVector)}.
   *
   * @param worldCoords In: world coordinates (scroll factor 1); out: window coordinates in pixels.
   * @return The same vector, for chaining.
   */
  @NotNull
  public FlixelVector project(@NotNull FlixelVector worldCoords) {
    worldCoords.x -= getViewX();
    worldCoords.y -= getViewY();
    return viewport.project(worldCoords);
  }

  /**
   * Returns the underlying {@link FlixelViewport} used for screen scaling.
   *
   * @return The viewport that manages this camera's screen scaling and world projection.
   */
  public FlixelViewport getViewport() {
    return viewport;
  }

  /**
   * Returns the world width as reported by the viewport. May differ from {@link #width} after
   * zoom or when a {@link FlixelViewport.Scaling#FIT} viewport adds letterbox bars.
   *
   * @return The world width in world units, as reported by the current viewport.
   */
  public float getWorldWidth() {
    return viewport.getWorldWidth();
  }

  /**
   * Returns the world height as reported by the viewport. May differ from {@link #height} after
   * zoom or when a {@link FlixelViewport.Scaling#FIT} viewport adds letterbox bars.
   *
   * @return The world height in world units, as reported by the current viewport.
   */
  public float getWorldHeight() {
    return viewport.getWorldHeight();
  }

  /**
   * Returns the visible width of the camera's view in world units, accounting for the current
   * zoom level ({@code width / zoom}).
   *
   * @return The visible width of the camera's view in world units.
   */
  public float getViewWidth() {
    return width / zoom;
  }

  /**
   * Returns the visible height of the camera's view in world units, accounting for the current
   * zoom level ({@code height / zoom}).
   *
   * @return The visible height of the camera's view in world units.
   */
  public float getViewHeight() {
    return height / zoom;
  }

  /**
   * Returns the left edge of the visible world region in world coordinates.
   * Equivalent to {@link #scrollX} plus the zoom margin.
   *
   * @return The left edge of the visible world region in world coordinates.
   */
  public float getViewX() {
    return scrollX + getViewMarginX();
  }

  /**
   * Returns the top edge of the visible world region in world coordinates.
   * Equivalent to {@link #scrollY} plus the zoom margin.
   *
   * @return The top edge of the visible world region in world coordinates.
   */
  public float getViewY() {
    return scrollY + getViewMarginY();
  }

  /**
   * Returns the left world coordinate of the visible region. Alias for {@link #getViewX()}.
   *
   * @return The left world coordinate of the visible region.
   */
  public float getViewLeft() {
    return getViewX();
  }

  /**
   * Returns the top world coordinate of the visible region. Alias for {@link #getViewY()}.
   *
   * @return The top world coordinate of the visible region.
   */
  public float getViewTop() {
    return getViewY();
  }

  /**
   * Returns the right world coordinate of the visible region.
   *
   * @return The right world coordinate of the visible region.
   */
  public float getViewRight() {
    return getViewX() + getViewWidth();
  }

  /**
   * Returns the bottom world coordinate of the visible region.
   *
   * @return The bottom world coordinate of the visible region.
   */
  public float getViewBottom() {
    return getViewY() + getViewHeight();
  }

  /**
   * Returns {@code true} if an axis-aligned rectangle in view space overlaps this camera's visible
   * region.
   *
   * <p>The coordinates must already be in view space; that is, converted by
   * {@link #worldToViewX(float, float)} and {@link #worldToViewY(float, float)} before being
   * passed here. The check is a simple AABB overlap against the full visible range
   * {@code [0, viewportWidth/zoom] x [0, viewportHeight/zoom]} and does not account for sprite
   * rotation, making it a conservative test that errs on the side of drawing.
   *
   * <p>For viewports that extend the world beyond the design dimensions (e.g. {@link FlixelViewport.Scaling#EXTEND}),
   * the visible range will be larger than the camera's design width and height, so objects placed in that
   * extended area are not incorrectly culled.
   *
   * @param viewX Left edge of the rectangle in view space.
   * @param viewY Top edge of the rectangle in view space (view Y increases downward).
   * @param width Width of the rectangle.
   * @param height Height of the rectangle.
   * @return {@code true} if the rectangle is at least partially visible.
   */
  public boolean isInView(float viewX, float viewY, float width, float height) {
    // Use the viewport's actual visible world size rather than the design size so that viewports
    // wider than the design (e.g. ExtendViewport) do not incorrectly cull objects in the
    // extended region. getWorldWidth() / zoom matches the world range the camera covers.
    return viewX + width > 0f && viewX < viewport.getWorldWidth() / zoom
        && viewY + height > 0f && viewY < viewport.getWorldHeight() / zoom;
  }

  /**
   * Returns the horizontal margin between the camera buffer edge and the visible view area,
   * in world units. This margin grows as zoom increases above {@code 1}.
   *
   * @return The horizontal margin in world units between the buffer edge and the visible area.
   */
  public float getViewMarginX() {
    return (width - getViewWidth()) / 2f;
  }

  /**
   * Returns the vertical margin between the camera buffer edge and the visible view area,
   * in world units.
   *
   * @return The vertical margin in world units between the buffer edge and the visible area.
   */
  public float getViewMarginY() {
    return (height - getViewHeight()) / 2f;
  }

  /**
   * Returns the left view margin in world units. Alias for {@link #getViewMarginX()}.
   *
   * @return The left view margin in world units.
   */
  public float getViewMarginLeft() {
    return getViewMarginX();
  }

  /**
   * Returns the right view margin in world units. Alias for {@link #getViewMarginX()}.
   *
   * @return The right view margin in world units.
   */
  public float getViewMarginRight() {
    return getViewMarginX();
  }

  /**
   * Returns the top view margin in world units. Alias for {@link #getViewMarginY()}.
   *
   * @return The top view margin in world units.
   */
  public float getViewMarginTop() {
    return getViewMarginY();
  }

  /**
   * Returns the bottom view margin in world units. Alias for {@link #getViewMarginY()}.
   *
   * @return The bottom view margin in world units.
   */
  public float getViewMarginBottom() {
    return getViewMarginY();
  }

  /**
   * Returns a rectangle representing the view area within the camera buffer, using view-space
   * coordinates. The returned {@link FlixelRect} is an internal temporary instance shared by this
   * camera; copy the result if you need to hold onto it past the current frame.
   *
   * @return A temporary {@link FlixelRect} describing the visible area within the camera buffer.
   */
  public FlixelRect getViewMarginRect() {
    return tmpRect.set(getViewMarginLeft(), getViewMarginTop(), getViewWidth(), getViewHeight());
  }

  /**
   * Returns the current zoom level. {@code 1} = 1:1, {@code 2} = 2x magnification.
   *
   * @return The current zoom level, where {@code 1} is no zoom.
   */
  public float getZoom() {
    return zoom;
  }

  /**
   * Returns the horizontal scale, which is equal to the zoom level.
   *
   * @return The horizontal scale factor, equal to the current zoom level.
   */
  public float getScaleX() {
    return zoom;
  }

  /**
   * Returns the vertical scale, which is equal to the zoom level.
   *
   * @return The vertical scale factor, equal to the current zoom level.
   */
  public float getScaleY() {
    return zoom;
  }

  /**
   * Returns the total horizontal scale. Equivalent to {@link #getScaleX()}.
   *
   * @return The total horizontal scale factor.
   */
  public float getTotalScaleX() {
    return getScaleX();
  }

  /**
   * Returns the total vertical scale. Equivalent to {@link #getScaleY()}.
   *
   * @return The total vertical scale factor.
   */
  public float getTotalScaleY() {
    return getScaleY();
  }

  /**
   * Sets the screen-space display position of this camera.
   *
   * @param x X position in native screen pixels.
   * @param y Y position in native screen pixels.
   */
  public void setPosition(float x, float y) {
    this.x = x;
    this.y = y;
  }

  /**
   * Sets both {@link #width} and {@link #height} of the camera display.
   *
   * @param width The new width in game pixels.
   * @param height The new height in game pixels.
   */
  public void setSize(int width, int height) {
    this.width = width;
    this.height = height;
    if (shader != null) {
      initFbo();
    }
  }

  /**
   * Sets the screen-region mode for this camera. This changes how {@link #x}/{@link #y} and
   * region sizes are interpreted when placing the viewport rectangle on screen. It does not affect
   * world-space object movement, physics, or camera follow math.
   *
   * @param regionMode The new region mode. Must not be {@code null}.
   */
  public void setRegionMode(@NotNull RegionMode regionMode) {
    if (regionMode == null) {
      return;
    }
    this.regionMode = regionMode;
  }

  /**
   * Returns the current {@link RegionMode} used for screen-space viewport placement.
   *
   * @return The current region mode controlling how the camera's screen rectangle is interpreted.
   */
  public RegionMode getRegionMode() {
    return regionMode;
  }

  /**
   * Sets the camera's screen rectangle in pixels. Interpretation depends on the current
   * {@link #getRegionMode()}: top-left anchored, bottom-left anchored, or center anchored.
   *
   * @param x Region X coordinate in pixels.
   * @param y Region Y coordinate in pixels.
   * @param width Region width in pixels.
   * @param height Region height in pixels.
   */
  public void setScreenRegion(float x, float y, int width, int height) {
    this.regionX = x;
    this.regionY = y;
    this.regionWidth = width;
    this.regionHeight = height;
    this.hasCustomPixelRegion = true;
  }

  /**
   * Sets the camera's screen rectangle in normalized coordinates ({@code 0..1}), relative to the
   * window size. Only used when {@link #getRegionMode()} is {@link RegionMode#NORMALIZED_RECT}.
   * Normalized coordinates use a top-left origin (Y increases downward) for consistency with
   * HaxeFlixel-style layout.
   *
   * @param x Normalized X position ({@code 0..1}).
   * @param y Normalized Y position ({@code 0..1}).
   * @param width Normalized width ({@code 0..1}).
   * @param height Normalized height ({@code 0..1}).
   */
  public void setScreenRegionNormalized(float x, float y, float width, float height) {
    normalizedRegionX = x;
    normalizedRegionY = y;
    normalizedRegionWidth = width;
    normalizedRegionHeight = height;
  }

  /**
   * Clears the custom pixel region set by {@link #setScreenRegion(float, float, int, int)}.
   * After clearing, pixel-based modes fall back to the legacy fields
   * ({@link #x}, {@link #y}, {@link #width}, {@link #height}).
   */
  public void clearScreenRegion() {
    hasCustomPixelRegion = false;
  }

  /**
   * Returns {@code true} if a flash effect is currently active on this camera.
   *
   * @return {@code true} if a flash effect is currently active, {@code false} otherwise.
   */
  public boolean isFlashActive() {
    return flashActive;
  }

  /**
   * Returns {@code true} if a flash effect is currently active on this camera.
   *
   * @return {@code true} if a flash effect is currently active, {@code false} otherwise.
   */
  public boolean getFlashActive() {
    return flashActive;
  }

  /**
   * Returns {@code true} if a fade effect is currently active on this camera.
   *
   * @return {@code true} if a fade effect is currently active, {@code false} otherwise.
   */
  public boolean isFadeActive() {
    return fadeActive;
  }

  /**
   * Returns {@code true} if a fade effect is currently active on this camera.
   *
   * @return {@code true} if a fade effect is currently active, {@code false} otherwise.
   */
  public boolean getFadeActive() {
    return fadeActive;
  }

  /**
   * Returns {@code true} if a shake effect is currently active on this camera.
   *
   * @return {@code true} if a shake effect is currently active, {@code false} otherwise.
   */
  public boolean isShakeActive() {
    return shakeActive;
  }

  /**
   * Returns {@code true} if a shake effect is currently active on this camera.
   *
   * @return {@code true} if a shake effect is currently active, {@code false} otherwise.
   */
  public boolean getShakeActive() {
    return shakeActive;
  }

  /**
   * Returns the current flash overlay color.
   *
   * @return The color used for the flash overlay effect.
   */
  public FlixelColor getFlashColor() {
    return flashColor;
  }

  /**
   * Returns the current flash overlay alpha, from {@code 0.0} to {@code 1.0}.
   *
   * @return The flash overlay alpha, where {@code 0.0} is fully transparent and {@code 1.0} is fully opaque.
   */
  public float getFlashAlpha() {
    return flashAlpha;
  }

  /**
   * Returns the current fade overlay color.
   *
   * @return The color used for the fade overlay effect.
   */
  public FlixelColor getFadeColor() {
    return fadeColor;
  }

  /**
   * Returns the current fade overlay alpha, from {@code 0.0} to {@code 1.0}.
   *
   * @return The fade overlay alpha, where {@code 0.0} is fully transparent and {@code 1.0} is fully opaque.
   */
  public float getFadeAlpha() {
    return fadeAlpha;
  }

  /** {@inheritDoc} */
  @Override
  @NotNull
  public FlixelColor getColor() {
    return color;
  }

  /** {@inheritDoc} */
  @Override
  public void setColor(@NotNull FlixelColor tint) {
    color.set(tint);
  }

  /**
   * Sets the background color of this camera.
   *
   * @param tint The background color to set. Must not be {@code null}.
   */
  public void setBgColor(@NotNull FlixelColor tint) {
    bgColor.set(tint);
  }

  /**
   * The list of active {@link FlixelCamera cameras}, and the manager that keeps them in step with the game.
   *
   * <p>Think of it as the camera crew: it holds every camera, ordered back-to-front, sets up the
   * default camera when the game starts, moves every camera each frame (follow, shake, flash, fade),
   * refits them when the window changes size, and puts a fresh default camera in place on every
   * state switch. It is registered in {@link Flixel#managers} at {@link FlixelManager#ORDER_CAMERAS}
   * and reached through {@link Flixel#cameras}.
   *
   * <p>The first camera, {@code Flixel.cameras.first()}, is the main camera that the framework
   * follows and draws to by default. Add more cameras for split-screen, picture-in-picture, or a
   * separate UI layer. Cameras are drawn in list order, so a camera added later draws on top.
   *
   * <p>It also owns the overlay camera, which draws the global overlay on top of every game camera.
   * The overlay camera is never part of the list and its scroll is always zero, so anything drawn
   * with it lands at the same design-resolution coordinates no matter what the game cameras do.
   *
   * <p>Example:
   * <pre>{@code
   * // The main camera.
   * FlixelCamera main = Flixel.cameras.first();
   * main.follow(player);
   *
   * // A second camera for a UI layer, drawn on top of the main camera.
   * FlixelCamera ui = Flixel.cameras.add(new FlixelCamera(Flixel.getDesignWidth(), Flixel.getDesignHeight()));
   *
   * // Go back to a single default camera, for example after a split-screen section.
   * Flixel.cameras.reset();
   * }</pre>
   */
  public static class Manager implements FlixelManager, FlixelList<FlixelCamera> {

    /** The active cameras, ordered back-to-front. */
    private final FlixelArray<FlixelCamera> list = new FlixelArray<>(FlixelCamera[]::new);

    /** The camera that draws the global overlay. Created in {@link #create()}. */
    @Nullable
    private FlixelCamera overlayCamera;

    /** The scroll of every camera when the game was paused, restored when it resumes. */
    private float @Nullable [][] pauseScroll;

    /** The zoom of every camera when the game was paused, restored when it resumes. */
    private float @Nullable [] pauseZoom;

    /** Creates the default camera and the overlay camera, both sized to the design resolution. */
    @Override
    public void create() {
      list.clear();
      list.add(new FlixelCamera(Flixel.config.getWidth(), Flixel.config.getHeight()));
      overlayCamera = new FlixelCamera(Flixel.config.getWidth(), Flixel.config.getHeight());
    }

    /**
     * Replaces every camera with a single default camera that fits the current window.
     *
     * <p>{@link #onStateSwitch(StateSwitchSignalData)} calls this on every state switch, so each
     * state starts with one fresh camera. The old cameras are only removed, not destroyed.
     */
    public void reset() {
      FlixelCamera camera = new FlixelCamera(Flixel.config.getWidth(), Flixel.config.getHeight());
      camera.update(Flixel.graphics.getBackBufferWidth(), Flixel.graphics.getBackBufferHeight(),
          camera.centerCameraOnResize);
      list.clear();
      list.add(camera);
      // The pause snapshot refers to cameras that no longer exist, so drop it.
      pauseScroll = null;
      pauseZoom = null;
      if (Flixel.window.isTransparencyActive()) {
        Flixel.window.applyTransparencyBackdropOnly();
      }
    }

    /**
     * Adds a camera to the end of the list, so it draws on top of every camera already there.
     *
     * <p>The camera is returned, so it can be created, added, and stored in one line.
     *
     * @param camera The camera to add.
     * @param <T> The type of the camera.
     * @return The same camera.
     * @throws NullPointerException If {@code camera} is {@code null}.
     */
    @NotNull
    public <T extends FlixelCamera> T add(@NotNull T camera) {
      list.add(Objects.requireNonNull(camera, "camera"));
      return camera;
    }

    /**
     * Adds every camera of another list to the end of this one, keeping their order.
     *
     * @param cameras The cameras to add.
     * @throws NullPointerException If {@code cameras} or one of its cameras is {@code null}.
     */
    public void addAll(@NotNull FlixelList<? extends FlixelCamera> cameras) {
      for (int i = 0, n = cameras.getSize(); i < n; i++) {
        add(cameras.get(i));
      }
    }

    /**
     * Inserts a camera at the given index, so it draws above the cameras before it and below the
     * ones after it.
     *
     * @param index The position to insert at, from 0 to {@link #getSize()}.
     * @param camera The camera to insert.
     * @param <T> The type of the camera.
     * @return The same camera.
     * @throws NullPointerException If {@code camera} is {@code null}.
     * @throws IndexOutOfBoundsException If {@code index} is negative or greater than {@link #getSize()}.
     */
    @NotNull
    public <T extends FlixelCamera> T insert(int index, @NotNull T camera) {
      Objects.requireNonNull(camera, "camera");
      if (index < 0) {
        throw new IndexOutOfBoundsException("index " + index + " < 0");
      }
      list.insert(index, camera);
      return camera;
    }

    /**
     * Removes a camera from the list without destroying it.
     *
     * @param camera The camera to remove.
     * @return {@code true} if the camera was in the list.
     */
    public boolean remove(@Nullable FlixelCamera camera) {
      return remove(camera, false);
    }

    /**
     * Removes a camera from the list, and destroys it if asked to.
     *
     * <p>A camera that is not in the list is never destroyed.
     *
     * @param camera The camera to remove.
     * @param destroy Whether to call {@link FlixelCamera#destroy()} on the removed camera.
     * @return {@code true} if the camera was in the list.
     */
    public boolean remove(@Nullable FlixelCamera camera, boolean destroy) {
      if (camera == null || !list.removeValue(camera, true)) {
        return false;
      }
      if (destroy) {
        camera.destroy();
      }
      return true;
    }

    /**
     * Removes every camera from the list without destroying them.
     *
     * <p>Most games should call {@link #reset()} instead, since the framework expects at least one
     * camera to draw to.
     */
    public void clear() {
      list.clear();
    }

    @Override
    public FlixelCamera get(int index) {
      return list.get(index);
    }

    /**
     * Returns the main camera, the first one in the list.
     *
     * @return The main camera.
     * @throws IndexOutOfBoundsException If there are no cameras.
     */
    @Override
    public FlixelCamera first() {
      return list.first();
    }

    /**
     * Returns the last camera in the list, the one drawn on top.
     *
     * @return The last camera.
     * @throws IndexOutOfBoundsException If there are no cameras.
     */
    @Override
    public FlixelCamera last() {
      return list.last();
    }

    @Override
    public FlixelCamera getRandom(@NotNull FlixelRandom rng) {
      return list.getRandom(rng);
    }

    @Override
    public int indexOf(@Nullable FlixelCamera value, boolean identity) {
      return list.indexOf(value, identity);
    }

    @Override
    public boolean contains(@Nullable FlixelCamera value, boolean identity) {
      return list.contains(value, identity);
    }

    @Override
    public boolean isEmpty() {
      return list.isEmpty();
    }

    /**
     * Returns a reusable iterator over the cameras.
     *
     * <p>Do not run two independent {@code for-each} loops over the cameras at the same time. In
     * hot paths prefer an indexed loop with {@link #get(int)} and {@link #getSize()}.
     *
     * @return A reusable iterator.
     */
    @NotNull
    @Override
    public Iterator<FlixelCamera> iterator() {
      return list.iterator();
    }

    /**
     * Moves every camera (follow, shake, flash, fade) right after the state updated.
     *
     * @param elapsed The scaled seconds since the last frame.
     */
    @Override
    public void postUpdate(float elapsed) {
      FlixelCamera[] items = list.getItems();
      for (int i = 0, n = list.getSize(); i < n; i++) {
        items[i].update(elapsed);
      }
      if (overlayCamera != null) {
        overlayCamera.update(elapsed);
      }
    }

    /**
     * Refits every camera and the overlay camera to the new surface size.
     *
     * @param width The new surface width in pixels.
     * @param height The new surface height in pixels.
     */
    @Override
    public void resize(int width, int height) {
      FlixelCamera[] items = list.getItems();
      for (int i = 0, n = list.getSize(); i < n; i++) {
        FlixelCamera camera = items[i];
        camera.update(width, height, camera.centerCameraOnResize);
      }
      if (overlayCamera != null) {
        overlayCamera.update(width, height, overlayCamera.centerCameraOnResize);
      }
    }

    /**
     * Remembers where every camera was when the game pauses, and puts them back when it resumes.
     *
     * <p>While the game is paused the debugger may move the cameras around, so this keeps the game's
     * view unchanged once it resumes. When the debugger's free camera is on, it owns the cameras and
     * restores them itself, so nothing is saved.
     *
     * @param paused {@code true} when the game was just paused, {@code false} when it was resumed.
     */
    @Override
    public void onPaused(boolean paused) {
      if (paused) {
        snapshot();
      } else {
        restore();
      }
    }

    /**
     * Puts a single fresh default camera in place through {@link #reset()}, after the old state was
     * destroyed and before the new one is created.
     *
     * @param data Holds the state that was just destroyed.
     */
    @Override
    public void onStateSwitch(@NotNull StateSwitchSignalData data) {
      reset();
    }

    /** Destroys every camera and the overlay camera when the game closes. */
    @Override
    public void destroy() {
      FlixelCamera[] items = list.getItems();
      for (int i = 0, n = list.getSize(); i < n; i++) {
        items[i].destroy();
      }
      list.clear();
      if (overlayCamera != null) {
        overlayCamera.destroy();
        overlayCamera = null;
      }
      pauseScroll = null;
      pauseZoom = null;
    }

    private void snapshot() {
      int n = list.getSize();
      if (n == 0 || isFreeCamActive()) {
        pauseScroll = null;
        pauseZoom = null;
        return;
      }
      pauseScroll = new float[n][2];
      pauseZoom = new float[n];
      for (int i = 0; i < n; i++) {
        FlixelCamera camera = list.get(i);
        pauseScroll[i][0] = camera.scrollX;
        pauseScroll[i][1] = camera.scrollY;
        pauseZoom[i] = camera.getZoom();
      }
    }

    private void restore() {
      if (pauseScroll == null || pauseZoom == null || isFreeCamActive()) {
        pauseScroll = null;
        pauseZoom = null;
        return;
      }
      int n = Math.min(pauseScroll.length, Math.min(pauseZoom.length, list.getSize()));
      for (int i = 0; i < n; i++) {
        list.get(i).restoreScrollAndZoom(pauseScroll[i][0], pauseScroll[i][1], pauseZoom[i]);
      }
      pauseScroll = null;
      pauseZoom = null;
    }

    private static boolean isFreeCamActive() {
      return Flixel.debug != null && Flixel.debug.controls.isFreeCamActive();
    }

    @Override
    public int getOrder() {
      return ORDER_CAMERAS;
    }

    @NotNull
    @Override
    public String getName() {
      return "flixel.cameras";
    }

    /**
     * Returns the backing array of the cameras. Only the first {@link #getSize()} entries are live.
     *
     * <p>The array may be replaced when cameras are added, so do not keep it across frames.
     *
     * @return The backing array.
     */
    @NotNull
    @Override
    public FlixelCamera[] getItems() {
      return list.getItems();
    }

    @Override
    public int getSize() {
      return list.getSize();
    }

    /**
     * Returns {@code true}, since the cameras always keep their draw order.
     *
     * @return {@code true}.
     */
    @Override
    public boolean isOrdered() {
      return true;
    }

    /**
     * Returns the camera that draws the global overlay. It is never part of the camera list.
     *
     * @return The overlay camera, or {@code null} before the game was created.
     */
    @Nullable
    public FlixelCamera getOverlayCamera() {
      return overlayCamera;
    }
  }

  /**
   * Factory that creates a {@link FlixelViewport} for a new {@link FlixelCamera}.
   *
   * <p>Assign a custom implementation to {@link #viewportFactory} to control the default viewport
   * type for all subsequently created cameras. Platform launchers use this to install the
   * appropriate viewport without touching game code. For one-off cameras, pass a
   * {@link FlixelViewport} directly to the constructor instead.
   */
  @FunctionalInterface
  public interface ViewportFactory {

    /**
     * Creates a new {@link FlixelViewport} for a camera with the given design dimensions.
     *
     * @param width The camera's design width in game pixels.
     * @param height The camera's design height in game pixels.
     * @return A new viewport instance. Must not be {@code null}.
     */
    FlixelViewport create(float width, float height);
  }

  /**
   * Determines how a {@link FlixelCamera} follows a {@link FlixelPositional}.
   */
  public enum FollowStyle {

    /**
     * Camera follows the target and keeps it centered on the screen with no dead zone.
     * The camera snaps to the target's position each frame.
     */
    LOCKON,

    /**
     * A horizontally-biased dead zone placed near the bottom of the camera. Useful for
     * platformers to show more of what is ahead and to prevent the camera from moving up and
     * down too frequently.
     */
    PLATFORMER,

    /**
     * The dead zone is centered, allowing free camera movement in all directions. Commonly
     * used in top-down games.
     */
    TOPDOWN,

    /**
     * Like {@link #TOPDOWN} but with a tighter (smaller) dead zone, so the camera follows
     * the target more closely.
     */
    TOPDOWN_TIGHT,

    /**
     * The camera moves in whole-screen increments, jumping once the target leaves the current
     * screen. Good for classic puzzle or arcade games with discrete screen segments.
     */
    SCREEN_BY_SCREEN,

    /**
     * No dead zone. The camera only moves when explicitly scrolled; it does not track the
     * target automatically.
     */
    NO_DEAD_ZONE
  }

  /**
   * Defines how a {@link FlixelCamera}'s screen region coordinates are interpreted when placing
   * its viewport on the window.
   *
   * <p>These modes affect only screen-space camera placement and clipping. They do not change
   * world coordinates, object movement, physics directions, or camera follow logic.
   */
  public enum RegionMode {

    /**
     * Pixel coordinates with a top-left origin (X right, Y down) for the camera region.
     *
     * <p>Before calling {@link FlixelViewport#setScreenBounds(int, int, int, int)}, FlixelGDX
     * converts this top-left region to bottom-left screen bounds. This is also the
     * default region mode.
     *
     * <p>Recommended for users familiar with HaxeFlixel-style screen layout semantics.
     */
    PIXEL_TOP_LEFT,

    /**
     * Pixel coordinates with a bottom-left origin (X right, Y up) for the camera region.
     *
     * <p>These are already in OpenGL viewport terms, so conversion to
     * {@link FlixelViewport#setScreenBounds(int, int, int, int)} is direct.
     *
     * <p>Recommended for users who prefer native OpenGL viewport coordinate conventions.
     */
    PIXEL_BOTTOM_LEFT,

    /**
     * Pixel coordinates where {@code x/y} represent the region center.
     *
     * <p>FlixelGDX first resolves a top-left rectangle from the center anchor, then converts to
     * bottom-left screen bounds for {@link FlixelViewport#setScreenBounds(int, int, int, int)}.
     *
     * <p>Recommended for stable split-screen or picture-in-picture placement across
     * resize and maximize events.
     */
    PIXEL_CENTERED,

    /**
     * Normalized region values ({@code 0..1}) relative to current window size, using a top-left
     * origin.
     *
     * <p>The normalized rectangle is converted to pixel top-left coordinates, then converted
     * again to bottom-left bounds for
     * {@link FlixelViewport#setScreenBounds(int, int, int, int)}.
     *
     * <p>Recommended for resolution-independent camera layouts that scale with window size.
     */
    NORMALIZED_RECT
  }
}
