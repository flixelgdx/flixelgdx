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
package org.flixelgdx.input.touch;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelCamera;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.input.FlixelBaseInputDevice;
import org.flixelgdx.input.FlixelInputManager;
import org.flixelgdx.input.FlixelTouchListener;
import org.flixelgdx.math.FlixelVector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Multitouch input manager whose state is driven by {@link FlixelTouchListener} callbacks.
 *
 * <p>Access via {@link Flixel#touches} after the framework is
 * initialized. The manager tracks up to {@link #getMaxPointers()} simultaneous fingers in the
 * {@link #list} array. Each slot is a reused {@link FlixelTouch} instance; slot {@code 0} always
 * corresponds to pointer index {@code 0} (the first finger), slot {@code 1} to index {@code 1},
 * and so on.
 *
 * <pre>{@code
 * // Check the first finger each frame.
 * if (Flixel.touches.list[0].justPressed()) {
 *   spawnEffect(Flixel.touches.list[0].worldX, Flixel.touches.list[0].worldY);
 * }
 *
 * // React to any active touch.
 * if (Flixel.touches.anyPressed()) {
 *   player.move(Flixel.touches.list[0].worldX, Flixel.touches.list[0].worldY);
 * }
 *
 * // Detect a tap on a sprite using world coordinates.
 * if (Flixel.touches.justTouchedWorld(
 *         mySprite.getX(), mySprite.getY(),
 *         mySprite.getWidth(), mySprite.getHeight())) {
 *   onButtonTapped();
 * }
 *
 * // Track whether a finger is currently held inside a screen region.
 * if (Flixel.touches.touchingScreen(0, 0, halfWidth, screenHeight)) {
 *   moveLeft();
 * }
 * }</pre>
 *
 * <h2>Coordinate systems</h2>
 *
 * <p>Each {@link FlixelTouch} carries both screen and world coordinates. Screen coordinates use the
 * top-left origin (Y increases downward). World coordinates are unprojected via the
 * manager's active camera and use the standard top-left origin (Y increases downward), matching
 * the rest of the scene. Set a custom camera with {@link #setWorldCamera(FlixelCamera)};
 * otherwise the first camera in {@link Flixel#cameras} is used.
 *
 * <h2>Frame contract</h2>
 *
 * <p>The {@link FlixelTouchListener} callbacks are the authoritative source for {@code justPressed},
 * {@code justReleased}, and {@code justCancelled} flags; they are set inside the callbacks and
 * cleared by {@link #endFrame()}. {@link #update()} refreshes screen and world coordinates each
 * frame for all active pointers.
 *
 * <h2>Max pointer count</h2>
 *
 * <p>The default limit is {@code 10}, which covers the maximum simultaneous touches supported by
 * virtually all Android hardware. Call {@link #setMaxPointers(int)} to raise or lower the limit;
 * existing live touch state is preserved for pointers that fall within the new size.
 */
public class FlixelTouchManager implements FlixelInputManager, FlixelTouchListener {

  /** Default maximum number of simultaneous touch pointers tracked. */
  public static final int DEFAULT_MAX_POINTERS = 10;

  /**
   * Per-pointer state array. Read {@link FlixelTouch} instances directly for zero-overhead access.
   * Do not reassign this field from outside the manager; use {@link #setMaxPointers(int)} instead.
   *
   * <p>Every slot is always a non-null {@link FlixelTouch}. Check {@link FlixelTouch#pressed()}
   * to determine whether a slot represents an active finger.
   */
  public FlixelTouch[] list;

  @Nullable
  private FlixelCamera worldCamera;

  private final FlixelVector tmpUnproject = new FlixelVector();

  private int maxPointers;

  /**
   * When {@code false}, all queries return inactive state.
   *
   * <p>Note that this is typically {@code false} by default, although mobile backends will
   * automatically enable the touch manager when a game is compiled for mobile platforms.
   */
  public boolean enabled = false;

  /** Creates a new touch manager supporting {@link #DEFAULT_MAX_POINTERS} simultaneous pointers. */
  public FlixelTouchManager() {
    this(DEFAULT_MAX_POINTERS);
  }

  /**
   * Creates a new touch manager supporting up to {@code maxPointers} simultaneous pointers.
   *
   * @param maxPointers The maximum number of simultaneous touch pointers to track.
   */
  public FlixelTouchManager(int maxPointers) {
    this.maxPointers = maxPointers;
    list = new FlixelTouch[maxPointers];
    for (int i = 0; i < maxPointers; i++) {
      // jlint:ignore hot-path-allocation -- the touches are created once with the manager
      FlixelTouch t = new FlixelTouch();
      t.pointer = i;
      list[i] = t;
    }
  }

  @Override
  public void touched(int pointer, int x, int y) {
    if (pointer >= list.length) {
      return;
    }
    FlixelTouch t = list[pointer];
    t.screenX = x;
    t.screenY = y;
    t.pressed = true;
    t.justPressed = true;
  }

  @Override
  public void touchReleased(int pointer, int x, int y) {
    if (pointer >= list.length) {
      return;
    }
    FlixelTouch t = list[pointer];
    t.screenX = x;
    t.screenY = y;
    t.pressed = false;
    t.justReleased = true;
    t.dragging = false;
  }

  @Override
  public void touchDragged(int pointer, int x, int y) {
    if (pointer >= list.length) {
      return;
    }
    FlixelTouch t = list[pointer];
    t.screenX = x;
    t.screenY = y;
    t.dragging = true;
  }

  @Override
  public void touchCancelled(int pointer, int x, int y) {
    if (pointer >= list.length) {
      return;
    }
    FlixelTouch t = list[pointer];
    t.pressed = false;
    t.justCancelled = true;
    t.dragging = false;
  }

  /**
   * Starts a touch on behalf of a tool, so the game sees a real finger go down.
   *
   * <p>Works like {@link #touched(int, int, int)} and also tells every {@link FlixelTouchListener}. The position
   * stays at the injected spot (it is not polled from the platform) until {@link #injectTouchReleased(int, int, int)}.
   *
   * @param pointer The finger index. Out of range indices are ignored.
   * @param x The horizontal position in window pixels.
   * @param y The vertical position in window pixels.
   */
  public void injectTouched(int pointer, int x, int y) {
    if (pointer < 0 || pointer >= list.length) {
      return;
    }
    list[pointer].injected = true;
    touched(pointer, x, y);
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      device.injectTouched(pointer, x, y);
    }
  }

  /**
   * Moves an injected touch.
   *
   * @param pointer The finger index. Out of range indices are ignored.
   * @param x The horizontal position in window pixels.
   * @param y The vertical position in window pixels.
   * @see #injectTouched(int, int, int)
   */
  public void injectTouchDragged(int pointer, int x, int y) {
    if (pointer < 0 || pointer >= list.length) {
      return;
    }
    touchDragged(pointer, x, y);
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      device.injectTouchDragged(pointer, x, y);
    }
  }

  /**
   * Ends an injected touch, so the game sees the finger lift.
   *
   * @param pointer The finger index. Out of range indices are ignored.
   * @param x The horizontal position in window pixels.
   * @param y The vertical position in window pixels.
   * @see #injectTouched(int, int, int)
   */
  public void injectTouchReleased(int pointer, int x, int y) {
    if (pointer < 0 || pointer >= list.length) {
      return;
    }
    list[pointer].injected = false;
    touchReleased(pointer, x, y);
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      device.injectTouchReleased(pointer, x, y);
    }
  }

  /**
   * Returns whether a tool holds a touch down through {@link #injectTouched(int, int, int)}.
   *
   * @param pointer The finger index.
   * @return {@code true} while the injected touch has not been released.
   */
  public boolean isInjected(int pointer) {
    return pointer >= 0 && pointer < list.length && list[pointer].injected;
  }

  /**
   * Resizes the pointer limit and reallocates {@link #list}. Existing {@link FlixelTouch} objects
   * are preserved for indices that fall within the new size; new slots beyond the old size receive
   * fresh instances. Reducing the limit discards state for pointers above the new ceiling.
   *
   * @param n New maximum pointer count (must be positive).
   */
  public void setMaxPointers(int n) {
    if (n <= 0) {
      throw new IllegalArgumentException("Max pointers must be greater than zero.");
    }
    if (n == maxPointers) {
      return;
    }
    FlixelTouch[] newList = new FlixelTouch[n];
    int keep = Math.min(maxPointers, n);
    System.arraycopy(list, 0, newList, 0, keep);
    for (int i = keep; i < n; i++) {
      // jlint:ignore hot-path-allocation -- new touches are only created when the pointer limit grows
      FlixelTouch t = new FlixelTouch();
      t.pointer = i;
      newList[i] = t;
    }
    list = newList;
    maxPointers = n;
  }

  /**
   * Refreshes screen and world coordinates for all active pointers. Called once per frame by
   * {@code FlixelGame.update()} before game logic runs.
   */
  @Override
  public int getOrder() {
    return ORDER_TOUCHES;
  }

  @NotNull
  @Override
  public String getName() {
    return "flixel.touches";
  }

  /** Starts listening to the touch screen of {@link Flixel#input}. */
  @Override
  public void create() {
    Flixel.input.addTouchListener(this);
  }

  @Override
  public void update() {
    if (!enabled) {
      return;
    }
    FlixelCamera cam = worldCamera != null ? worldCamera : safeGetDefaultCamera();
    for (int p = 0; p < maxPointers; p++) {
      FlixelTouch t = list[p];
      if (!t.pressed) {
        continue;
      }
      if (!t.injected) {
        t.screenX = Flixel.input.getX(p);
        t.screenY = Flixel.input.getY(p);
      }
      if (cam != null) {
        tmpUnproject.set(t.screenX, t.screenY);
        cam.unproject(tmpUnproject);
        t.worldX = tmpUnproject.x;
        t.worldY = tmpUnproject.y;
      } else {
        t.worldX = t.screenX;
        t.worldY = t.screenY;
      }
    }
  }

  /**
   * Clears per-frame edge flags ({@link FlixelTouch#justPressed()},
   * {@link FlixelTouch#justReleased()}, {@link FlixelTouch#justCancelled()}) for all pointers.
   * Called once per frame by {@link FlixelGame#endFrame()} after game logic and drawing finish.
   */
  @Override
  public void endFrame() {
    for (int p = 0; p < maxPointers; p++) {
      FlixelTouch t = list[p];
      t.justPressed = false;
      t.justReleased = false;
      t.justCancelled = false;
    }
  }

  /** Resets all pointer state to inactive without changing the pointer limit or camera. */
  @Override
  public void reset() {
    for (int p = 0; p < maxPointers; p++) {
      FlixelTouch t = list[p];
      t.pressed = false;
      t.injected = false;
      t.justPressed = false;
      t.justReleased = false;
      t.dragging = false;
      t.justCancelled = false;
      t.screenX = 0;
      t.screenY = 0;
      t.worldX = 0f;
      t.worldY = 0f;
    }
  }

  /**
   * Returns {@code true} while the given pointer index is currently in contact with the screen.
   *
   * @param pointer Zero-based pointer index.
   * @return {@code true} if the pointer is pressed and input is enabled.
   */
  public boolean pressed(int pointer) {
    return enabled && pointer >= 0 && pointer < maxPointers && list[pointer].pressed;
  }

  /**
   * Returns {@code true} on the single frame the given pointer first touched the screen.
   *
   * @param pointer Zero-based pointer index.
   * @return {@code true} if the pointer was just pressed and input is enabled.
   */
  public boolean justPressed(int pointer) {
    return enabled && pointer >= 0 && pointer < maxPointers && list[pointer].justPressed;
  }

  /**
   * Returns {@code true} on the single frame the given pointer lifted off the screen.
   *
   * @param pointer Zero-based pointer index.
   * @return {@code true} if the pointer was just released and input is enabled.
   */
  public boolean justReleased(int pointer) {
    return enabled && pointer >= 0 && pointer < maxPointers && list[pointer].justReleased;
  }

  /**
   * Returns {@code true} if any tracked pointer is currently in contact with the screen.
   *
   * @return {@code true} if at least one pointer is pressed and input is enabled.
   */
  public boolean anyPressed() {
    if (!enabled) {
      return false;
    }
    for (int p = 0; p < maxPointers; p++) {
      if (list[p].pressed) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns {@code true} on the single frame any pointer first touched the screen.
   *
   * <p>Equivalent to checking {@link FlixelTouch#justPressed()} across every slot. Useful when you
   * do not need to know which finger triggered the press.
   *
   * <pre>{@code
   * if (Flixel.touches.anyJustPressed()) {
   *   Flixel.haptics.vibrate(30);
   * }
   * }</pre>
   *
   * @return {@code true} if at least one pointer was just pressed this frame and input is enabled.
   */
  public boolean anyJustPressed() {
    if (!enabled) {
      return false;
    }
    for (int p = 0; p < maxPointers; p++) {
      if (list[p].justPressed) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns {@code true} on the single frame any pointer lifted off the screen.
   *
   * <p>Equivalent to checking {@link FlixelTouch#justReleased()} across every slot. Useful when
   * you only care that some finger was released, not which one.
   *
   * <pre>{@code
   * if (Flixel.touches.anyJustReleased()) {
   *   releaseButtonHighlight();
   * }
   * }</pre>
   *
   * @return {@code true} if at least one pointer was just released this frame and input is enabled.
   */
  public boolean anyJustReleased() {
    if (!enabled) {
      return false;
    }
    for (int p = 0; p < maxPointers; p++) {
      if (list[p].justReleased) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns the number of pointers currently in contact with the screen.
   *
   * @return Active pointer count, or {@code 0} when input is disabled.
   */
  public int count() {
    if (!enabled) {
      return 0;
    }
    int c = 0;
    for (int p = 0; p < maxPointers; p++) {
      if (list[p].pressed) {
        c++;
      }
    }
    return c;
  }

  /**
   * Returns {@code true} while any active pointer is inside the given world-space rectangle.
   *
   * <p>Coordinates use the top-left origin (Y increases downward), matching the game world.
   * Use this to track a finger held inside an area. For detecting the moment a finger lands,
   * use {@link #justTouchedWorld(float, float, float, float)} instead.
   *
   * <pre>{@code
   * if (Flixel.touches.touchingWorld(button.getX(), button.getY(),
   *         button.getWidth(), button.getHeight())) {
   *   button.setHighlighted(true);
   * }
   * }</pre>
   *
   * @param x Left edge of the rectangle in world units.
   * @param y Bottom edge of the rectangle in world units.
   * @param width Width of the rectangle in world units.
   * @param height Height of the rectangle in world units.
   * @return {@code true} if at least one pressed pointer is inside the rectangle.
   */
  public boolean touchingWorld(float x, float y, float width, float height) {
    if (!enabled) {
      return false;
    }
    for (int p = 0; p < maxPointers; p++) {
      FlixelTouch t = list[p];
      if (t.pressed
          && t.worldX >= x && t.worldX <= x + width
          && t.worldY >= y && t.worldY <= y + height) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns {@code true} while any active pointer is inside the given screen-space rectangle.
   *
   * <p>Coordinates use the top-left origin (Y increases downward).
   * Use this to track a finger held inside an area. For detecting the moment a finger lands,
   * use {@link #justTouchedScreen(float, float, float, float)} instead.
   *
   * <pre>{@code
   * float half = Flixel.graphics.getBackBufferWidth() / 2f;
   * if (Flixel.touches.touchingScreen(half, 0, half, Flixel.graphics.getBackBufferHeight())) {
   *   moveRight();
   * }
   * }</pre>
   *
   * @param x Left edge of the rectangle in screen pixels.
   * @param y Top edge of the rectangle in screen pixels.
   * @param width Width of the rectangle in screen pixels.
   * @param height Height of the rectangle in screen pixels.
   * @return {@code true} if at least one pressed pointer is inside the rectangle.
   */
  public boolean touchingScreen(float x, float y, float width, float height) {
    if (!enabled) {
      return false;
    }
    for (int p = 0; p < maxPointers; p++) {
      FlixelTouch t = list[p];
      if (t.pressed
          && t.screenX >= x && t.screenX <= x + width
          && t.screenY >= y && t.screenY <= y + height) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns {@code true} on the single frame any pointer first touches the given world-space rectangle.
   *
   * <p>Coordinates use the top-left origin (Y increases downward), matching the game world.
   * Clears to {@code false} after the frame ends, matching the timing of
   * {@link FlixelTouch#justPressed()}.
   *
   * <pre>{@code
   * if (Flixel.touches.justTouchedWorld(button.getX(), button.getY(),
   *         button.getWidth(), button.getHeight())) {
   *   onButtonTapped();
   * }
   * }</pre>
   *
   * @param x Left edge of the rectangle in world units.
   * @param y Bottom edge of the rectangle in world units.
   * @param width Width of the rectangle in world units.
   * @param height Height of the rectangle in world units.
   * @return {@code true} if any pointer was just pressed inside the rectangle this frame.
   */
  public boolean justTouchedWorld(float x, float y, float width, float height) {
    if (!enabled) {
      return false;
    }
    for (int p = 0; p < maxPointers; p++) {
      FlixelTouch t = list[p];
      if (t.justPressed
          && t.worldX >= x && t.worldX <= x + width
          && t.worldY >= y && t.worldY <= y + height) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns {@code true} on the single frame any pointer first touches the given screen-space rectangle.
   *
   * <p>Coordinates use the top-left origin (Y increases downward).
   * Clears to {@code false} after the frame ends, matching the timing of
   * {@link FlixelTouch#justPressed()}.
   *
   * <pre>{@code
   * if (Flixel.touches.justTouchedScreen(0, 0, Flixel.graphics.getBackBufferWidth() / 2f,
   *         Flixel.graphics.getBackBufferHeight())) {
   *   onLeftSideTapped();
   * }
   * }</pre>
   *
   * @param x Left edge of the rectangle in screen pixels.
   * @param y Top edge of the rectangle in screen pixels.
   * @param width Width of the rectangle in screen pixels.
   * @param height Height of the rectangle in screen pixels.
   * @return {@code true} if any pointer was just pressed inside the rectangle this frame.
   */
  public boolean justTouchedScreen(float x, float y, float width, float height) {
    if (!enabled) {
      return false;
    }
    for (int p = 0; p < maxPointers; p++) {
      FlixelTouch t = list[p];
      if (t.justPressed
          && t.screenX >= x && t.screenX <= x + width
          && t.screenY >= y && t.screenY <= y + height) {
        return true;
      }
    }
    return false;
  }

  @Nullable
  private static FlixelCamera safeGetDefaultCamera() {
    try {
      return Flixel.cameras.first();
    } catch (Exception e) {
      return null;
    }
  }

  /**
   * Returns the current maximum number of tracked pointers.
   *
   * @return The maximum number of simultaneous touch pointers tracked.
   */
  public int getMaxPointers() {
    return maxPointers;
  }

  /**
   * Sets the camera used to unproject screen coordinates to world coordinates in {@link #update()}.
   * Pass {@code null} to fall back to the first camera in {@link Flixel#cameras}.
   *
   * @param camera Camera to use for unprojection, or {@code null} for the default.
   */
  public void setWorldCamera(@Nullable FlixelCamera camera) {
    this.worldCamera = camera;
  }

  /**
   * Returns the camera used for world coordinate unprojection, or {@code null} if using default.
   *
   * @return The camera used for world coordinate unprojection, or {@code null} for the default.
   */
  @Nullable
  public FlixelCamera getWorldCamera() {
    return worldCamera;
  }
}
