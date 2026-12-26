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
import org.flixelgdx.input.FlixelInputDevice;
import org.flixelgdx.input.FlixelInputListener;
import org.flixelgdx.math.FlixelVector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * The touch screen, reached through {@link Flixel#touches Flixel.touches}, as one
 * {@link FlixelInputDevice} with one button per finger and two axes per finger for its position.
 *
 * <p>Finger {@code p} is button {@code p}, and its screen position is axes {@code 2 * p} (X) and
 * {@code 2 * p + 1} (Y), in pixels from the top-left corner; see {@link #axisX(int)} and
 * {@link #axisY(int)}. A {@link FlixelInputListener} hears a finger going down or up as
 * {@code buttonDown}/{@code buttonUp} and a finger moving as {@code axisMoved}. The platform reports
 * each finger through {@link #touchDown(int, int, int)}, {@link #touchMoved(int, int, int)},
 * {@link #touchUp(int, int, int)}, and {@link #touchCancelled(int, int, int)}.
 *
 * <p>Touch input is <b>off by default</b>; the Android platform turns it on. While it is off, every
 * query reports no touch. Each finger also has a reused {@link FlixelTouch} in the array that
 * {@link #getList()} returns, with its screen and world position.
 *
 * <pre>{@code
 * // Check the first finger each frame.
 * FlixelTouch first = Flixel.touches.getList()[0];
 * if (first.justPressed()) {
 *   spawnEffect(first.worldX, first.worldY);
 * }
 *
 * // Detect a tap on a sprite using world coordinates.
 * if (Flixel.touches.justTouchedWorld(mySprite.getX(), mySprite.getY(), mySprite.getWidth(), mySprite.getHeight())) {
 *   onButtonTapped();
 * }
 * }</pre>
 *
 * <h2>Coordinate systems</h2>
 *
 * <p>Each {@link FlixelTouch} carries both screen and world coordinates. Screen coordinates use the
 * top-left origin (Y increases downward). World coordinates are worked out once per frame through
 * the manager's camera and use the same top-left origin. Set a camera with
 * {@link #setWorldCamera(FlixelCamera)}; otherwise the first camera in {@link Flixel#cameras} is
 * used.
 */
public class FlixelTouchManager extends FlixelInputDevice {

  /** The name of the touch screen device. */
  public static final String NAME = "flixel.touches";

  /** How many fingers a touch manager tracks unless told otherwise, enough for virtually any phone. */
  public static final int DEFAULT_MAX_POINTERS = 10;

  /** One reused snapshot per finger. */
  @NotNull
  protected final FlixelTouch[] list;

  /** The camera world coordinates use, or {@code null} for the first camera. */
  @Nullable
  protected FlixelCamera worldCamera;

  private final FlixelVector tmp = new FlixelVector();

  /** Creates a touch screen that tracks {@link #DEFAULT_MAX_POINTERS} fingers, turned off. */
  public FlixelTouchManager() {
    this(DEFAULT_MAX_POINTERS);
  }

  /**
   * Creates a touch screen that tracks the given number of fingers, turned off.
   *
   * @param maxPointers How many fingers to track at once.
   * @throws IllegalArgumentException If {@code maxPointers} is not at least {@code 1}.
   */
  public FlixelTouchManager(int maxPointers) {
    super(NAME, requirePositive(maxPointers), maxPointers * 2);
    list = new FlixelTouch[maxPointers];
    Arrays.setAll(list, FlixelTouch::new);
    enabled = false;
  }

  /**
   * Returns the axis of a finger's X position.
   *
   * @param pointer The finger index.
   * @return The axis code.
   */
  public static int axisX(int pointer) {
    return pointer * 2;
  }

  /**
   * Returns the axis of a finger's Y position.
   *
   * @param pointer The finger index.
   * @return The axis code.
   */
  public static int axisY(int pointer) {
    return pointer * 2 + 1;
  }

  /**
   * Reports that a finger touched the screen. Platforms call this.
   *
   * @param pointer The finger index. Fingers past {@link #getMaxPointers()} are ignored.
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void touchDown(int pointer, int x, int y) {
    if (isValid(pointer) && !isInjected(pointer)) {
      moveTouch(pointer, x, y);
      setButton(pointer, true);
    }
  }

  /**
   * Reports that a finger moved while touching the screen. Platforms call this.
   *
   * @param pointer The finger index.
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void touchMoved(int pointer, int x, int y) {
    if (isValid(pointer) && !isInjected(pointer)) {
      moveTouch(pointer, x, y);
    }
  }

  /**
   * Reports that a finger left the screen. Platforms call this.
   *
   * @param pointer The finger index.
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void touchUp(int pointer, int x, int y) {
    if (isValid(pointer) && !isInjected(pointer)) {
      moveTouch(pointer, x, y);
      setButton(pointer, false);
    }
  }

  /**
   * Reports that the system took a finger away, for example when a gesture or a dialog takes over
   * the screen. It counts as a release, and {@link FlixelTouch#justCancelled()} is also set.
   *
   * @param pointer The finger index.
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void touchCancelled(int pointer, int x, int y) {
    if (isValid(pointer) && !isInjected(pointer)) {
      list[pointer].justCancelled = true;
      moveTouch(pointer, x, y);
      setButton(pointer, false);
    }
  }

  /**
   * Puts a finger down on behalf of a tool, such as the remote debugger. The finger stays down
   * until {@link #injectTouchReleased(int, int, int)}.
   *
   * @param pointer The finger index.
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void injectTouched(int pointer, int x, int y) {
    if (isValid(pointer) && canInject()) {
      moveTouch(pointer, x, y);
      injectButton(pointer, true);
    }
  }

  /**
   * Moves a finger a tool put down. Does nothing for a finger that is not injected.
   *
   * @param pointer The finger index.
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void injectTouchDragged(int pointer, int x, int y) {
    if (isInjected(pointer)) {
      moveTouch(pointer, x, y);
    }
  }

  /**
   * Lifts a finger a tool put down. Does nothing for a finger that is not injected.
   *
   * @param pointer The finger index.
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void injectTouchReleased(int pointer, int x, int y) {
    if (isInjected(pointer)) {
      moveTouch(pointer, x, y);
      injectButton(pointer, false);
    }
  }

  /**
   * Sets a finger, and keeps its {@link FlixelTouch} in step.
   *
   * @param code The finger index.
   * @param down {@code true} for touching, {@code false} for lifted.
   * @return {@code true} if the finger changed.
   */
  @Override
  public boolean setButton(int code, boolean down) {
    if (!super.setButton(code, down)) {
      return false;
    }
    FlixelTouch t = list[code];
    t.pressed = down;
    if (down) {
      t.justPressed = true;
    } else {
      t.justReleased = true;
      t.dragging = false;
    }
    return true;
  }

  /** Works out the world position of every finger that is down. */
  @Override
  protected void poll() {
    FlixelCamera cam = resolveCamera();
    for (FlixelTouch t : list) {
      if (!t.pressed) {
        continue;
      }
      if (cam != null) {
        tmp.set(t.screenX, t.screenY);
        cam.unproject(tmp);
        t.worldX = tmp.x;
        t.worldY = tmp.y;
      } else {
        t.worldX = t.screenX;
        t.worldY = t.screenY;
      }
    }
  }

  /** Advances the frame and clears each finger's one-frame flags. */
  @Override
  public void endFrame() {
    super.endFrame();
    for (FlixelTouch t : list) {
      t.justPressed = false;
      t.justReleased = false;
      t.justCancelled = false;
    }
  }

  /** Lifts every finger without telling the listeners. */
  @Override
  public void reset() {
    super.reset();
    for (FlixelTouch t : list) {
      t.pressed = false;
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
   * Returns how many fingers are touching the screen.
   *
   * @return The number of fingers down, or {@code 0} while touch input is off.
   */
  public int count() {
    int c = 0;
    for (int p = 0; p < list.length; p++) {
      if (pressed(p)) {
        c++;
      }
    }
    return c;
  }

  /**
   * Returns whether any finger is touching a rectangle in world coordinates.
   *
   * @param x The left edge.
   * @param y The top edge.
   * @param width The width.
   * @param height The height.
   * @return {@code true} if a finger that is down is inside the rectangle.
   */
  public boolean touchingWorld(float x, float y, float width, float height) {
    for (int p = 0; p < list.length; p++) {
      FlixelTouch t = list[p];
      if (pressed(p) && inside(t.worldX, t.worldY, x, y, width, height)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns whether any finger is touching a rectangle in screen pixels.
   *
   * @param x The left edge.
   * @param y The top edge.
   * @param width The width.
   * @param height The height.
   * @return {@code true} if a finger that is down is inside the rectangle.
   */
  public boolean touchingScreen(float x, float y, float width, float height) {
    for (int p = 0; p < list.length; p++) {
      FlixelTouch t = list[p];
      if (pressed(p) && inside(t.screenX, t.screenY, x, y, width, height)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns whether a finger touched down inside a rectangle in world coordinates this frame.
   *
   * @param x The left edge.
   * @param y The top edge.
   * @param width The width.
   * @param height The height.
   * @return {@code true} if a finger that just went down is inside the rectangle.
   */
  public boolean justTouchedWorld(float x, float y, float width, float height) {
    for (int p = 0; p < list.length; p++) {
      FlixelTouch t = list[p];
      if (justPressed(p) && inside(t.worldX, t.worldY, x, y, width, height)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns whether a finger touched down inside a rectangle in screen pixels this frame.
   *
   * @param x The left edge.
   * @param y The top edge.
   * @param width The width.
   * @param height The height.
   * @return {@code true} if a finger that just went down is inside the rectangle.
   */
  public boolean justTouchedScreen(float x, float y, float width, float height) {
    for (int p = 0; p < list.length; p++) {
      FlixelTouch t = list[p];
      if (justPressed(p) && inside(t.screenX, t.screenY, x, y, width, height)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns the name of a finger, such as {@code "Finger0"}.
   *
   * @param code The finger index.
   * @return The name, or {@code null} for an index past {@link #getMaxPointers()}.
   */
  @Nullable
  @Override
  public String getButtonName(int code) {
    return isValid(code) ? "Finger" + code : null;
  }

  /**
   * Returns the name of a position axis, such as {@code "Finger0X"}.
   *
   * @param code The axis code.
   * @return The name, or {@code null} for a code past the last finger.
   */
  @Nullable
  @Override
  public String getAxisName(int code) {
    return isValidAxis(code) ? "Finger" + (code / 2) + ((code & 1) == 0 ? "X" : "Y") : null;
  }

  private void moveTouch(int pointer, int x, int y) {
    FlixelTouch t = list[pointer];
    if (t.pressed && (t.screenX != x || t.screenY != y)) {
      t.dragging = true;
    }
    t.screenX = x;
    t.screenY = y;
    setAxis(axisX(pointer), x);
    setAxis(axisY(pointer), y);
  }

  @Nullable
  private FlixelCamera resolveCamera() {
    if (worldCamera != null) {
      return worldCamera;
    }
    return Flixel.cameras.isEmpty() ? null : Flixel.cameras.first();
  }

  private static boolean inside(float px, float py, float x, float y, float width, float height) {
    return px >= x && px <= x + width && py >= y && py <= y + height;
  }

  private static int requirePositive(int maxPointers) {
    if (maxPointers < 1) {
      throw new IllegalArgumentException("Max pointers must be greater than zero, but it was " + maxPointers + ".");
    }
    return maxPointers;
  }

  /**
   * The touch screen updates after the keyboard and the mouse.
   *
   * @return {@link #ORDER_TOUCHES}.
   */
  @Override
  public int getOrder() {
    return ORDER_TOUCHES;
  }

  /**
   * Returns how many fingers this touch screen tracks.
   *
   * @return The finger count given to the constructor.
   */
  public int getMaxPointers() {
    return list.length;
  }

  /**
   * Returns the reused snapshot of every finger, indexed by finger.
   *
   * @return The finger array; do not change it.
   */
  @NotNull
  public FlixelTouch[] getList() {
    return list;
  }

  @Nullable
  public FlixelCamera getWorldCamera() {
    return worldCamera;
  }

  /**
   * Sets the camera world coordinates use.
   *
   * @param camera The camera, or {@code null} for the first camera in {@link Flixel#cameras}.
   */
  public void setWorldCamera(@Nullable FlixelCamera camera) {
    this.worldCamera = camera;
  }
}
