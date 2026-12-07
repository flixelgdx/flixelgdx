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
import org.flixelgdx.input.FlixelTouchListener;
import org.flixelgdx.math.FlixelVector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The standard {@link FlixelTouchManager}, installed as {@code Flixel.touches} when the game starts.
 *
 * <p>Its state is driven by {@link FlixelTouchListener} callbacks: they set the {@code just...} flags,
 * {@link #endFrame()} clears them, and {@link #update()} refreshes screen and world coordinates for every
 * active pointer.
 */
public class FlixelDefaultTouchManager implements FlixelTouchManager {

  private FlixelTouch[] list;

  @Nullable
  private FlixelCamera worldCamera;

  private final FlixelVector tmpUnproject = new FlixelVector();

  private int maxPointers;

  private boolean enabled = false;

  /** Creates a new touch manager supporting {@link #DEFAULT_MAX_POINTERS} simultaneous pointers. */
  public FlixelDefaultTouchManager() {
    this(DEFAULT_MAX_POINTERS);
  }

  /**
   * Creates a new touch manager supporting up to {@code maxPointers} simultaneous pointers.
   *
   * @param maxPointers The maximum number of simultaneous touch pointers to track.
   */
  public FlixelDefaultTouchManager(int maxPointers) {
    this.maxPointers = maxPointers;
    list = new FlixelTouch[maxPointers];
    for (int i = 0; i < maxPointers; i++) {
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

  @Override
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

  @Override
  public void injectTouchDragged(int pointer, int x, int y) {
    if (pointer < 0 || pointer >= list.length) {
      return;
    }
    touchDragged(pointer, x, y);
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      device.injectTouchDragged(pointer, x, y);
    }
  }

  @Override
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

  @Override
  public boolean isInjected(int pointer) {
    return pointer >= 0 && pointer < list.length && list[pointer].injected;
  }

  @Override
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
      FlixelTouch t = new FlixelTouch();
      t.pointer = i;
      newList[i] = t;
    }
    list = newList;
    maxPointers = n;
  }

  @Override
  public int getMaxPointers() {
    return maxPointers;
  }

  /**
   * Refreshes screen and world coordinates for all active pointers. Called once per frame by
   * {@code FlixelGame.update()} before game logic runs.
   */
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

  @Override
  public void setWorldCamera(@Nullable FlixelCamera camera) {
    this.worldCamera = camera;
  }

  @Override
  @Nullable
  public FlixelCamera getWorldCamera() {
    return worldCamera;
  }

  @Override
  public boolean pressed(int pointer) {
    return enabled && pointer >= 0 && pointer < maxPointers && list[pointer].pressed;
  }

  @Override
  public boolean justPressed(int pointer) {
    return enabled && pointer >= 0 && pointer < maxPointers && list[pointer].justPressed;
  }

  @Override
  public boolean justReleased(int pointer) {
    return enabled && pointer >= 0 && pointer < maxPointers && list[pointer].justReleased;
  }

  @Override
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

  @Override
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

  @Override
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

  @Override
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

  @Override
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

  @Override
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

  @Override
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

  @Override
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

  @NotNull
  @Override
  public FlixelTouch[] getList() {
    return list;
  }

  @Override
  public boolean isEnabled() {
    return enabled;
  }

  @Override
  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }
}
