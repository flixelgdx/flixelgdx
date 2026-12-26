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

import org.flixelgdx.FlixelCamera;
import org.flixelgdx.math.FlixelVector;
import org.jetbrains.annotations.NotNull;

/**
 * State snapshot for a single touch pointer (one finger).
 *
 * <p>Instances are pre-allocated by {@link FlixelTouchManager} and reused across frames; do not
 * create them yourself. Access the array via {@link FlixelTouchManager#getList()}:
 *
 * <pre>{@code
 * FlixelTouch first = Flixel.touches.getList()[0];
 * if (first.justPressed()) {
 *   spawnEffect(first.worldX, first.worldY);
 * }
 * }</pre>
 *
 * <p>Screen coordinates use a top-left origin (Y increases downward). World coordinates are
 * unprojected via the touch manager's active camera and use the standard top-left origin
 * (Y increases downward), matching the rest of the scene. To convert the same touch into the space
 * of a different camera (for example a HUD camera that does not scroll with the world), use
 * {@link #getWorldX(FlixelCamera)} and {@link #getWorldY(FlixelCamera)}.
 *
 * <p>State fields ({@link #screenX}, {@link #screenY}, {@link #worldX}, {@link #worldY},
 * {@link #pointer}) are public for zero-overhead reads. The boolean state is exposed through
 * getters to prevent accidental modification by game code; the manager is the only writer.
 *
 * @see FlixelTouchManager
 */
public final class FlixelTouch {

  private static final FlixelVector TMP = new FlixelVector();

  /** World X coordinate of this pointer, unprojected from screen space via the active camera. */
  public float worldX;

  /** World Y coordinate of this pointer, unprojected from screen space via the active camera. */
  public float worldY;

  /** Screen X coordinate in pixels, top-left origin (Y increases downward). */
  public int screenX;

  /** Screen Y coordinate in pixels, top-left origin (Y increases downward). */
  public int screenY;

  /** Zero-based pointer index identifying this finger (0 = first touch, 1 = second, etc.). */
  public int pointer;

  boolean pressed;
  boolean injected;
  boolean justPressed;
  boolean justReleased;
  boolean dragging;
  boolean justCancelled;

  FlixelTouch(int pointer) {
    this.pointer = pointer;
  }

  /**
   * Returns {@code true} while this pointer is currently in contact with the screen.
   *
   * @return {@code true} if this pointer is currently pressed.
   */
  public boolean pressed() {
    return pressed;
  }

  /**
   * Returns {@code true} on the single frame this pointer first touched the screen. Clears to
   * {@code false} after {@link FlixelTouchManager#endFrame()} is called.
   *
   * @return {@code true} on the first frame this pointer made contact with the screen.
   */
  public boolean justPressed() {
    return justPressed;
  }

  /**
   * Returns {@code true} on the single frame this pointer lifted off the screen. Clears to
   * {@code false} after {@link FlixelTouchManager#endFrame()} is called.
   *
   * @return {@code true} on the first frame this pointer was lifted from the screen.
   */
  public boolean justReleased() {
    return justReleased;
  }

  /**
   * Returns {@code true} once this pointer has moved after being pressed, and stays {@code true}
   * until the pointer is released. Use this to distinguish a tap from a drag gesture.
   *
   * @return {@code true} if this pointer has moved since it was first pressed.
   */
  public boolean dragging() {
    return dragging;
  }

  /**
   * Returns {@code true} on the single frame this pointer was canceled by the system (for
   * example, an incoming phone call interrupting the touch session). Clears to {@code false} after
   * {@link FlixelTouchManager#endFrame()} is called.
   *
   * @return {@code true} on the frame this pointer was canceled by the system.
   */
  public boolean justCancelled() {
    return justCancelled;
  }

  /**
   * Returns this pointer's X position in the world coordinates of the given camera.
   *
   * <p>This uses the same math as {@link #worldX} but against {@code cam} instead of the touch
   * manager's world camera, so {@code getWorldX(worldCamera)} equals {@link #worldX} for the
   * current frame. Use it to hit-test objects that live on another camera, such as a UI camera.
   * It does not allocate.
   *
   * @param cam The camera used to unproject the screen position.
   * @return The unprojected world X coordinate.
   */
  public float getWorldX(@NotNull FlixelCamera cam) {
    TMP.set(screenX, screenY);
    cam.unproject(TMP);
    return TMP.x;
  }

  /**
   * Returns this pointer's Y position in the world coordinates of the given camera.
   *
   * <p>This uses the same math as {@link #worldY} but against {@code cam} instead of the touch
   * manager's world camera, so {@code getWorldY(worldCamera)} equals {@link #worldY} for the
   * current frame. It does not allocate.
   *
   * @param cam The camera used to unproject the screen position.
   * @return The unprojected world Y coordinate.
   */
  public float getWorldY(@NotNull FlixelCamera cam) {
    TMP.set(screenX, screenY);
    cam.unproject(TMP);
    return TMP.y;
  }
}
