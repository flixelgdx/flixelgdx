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
package org.flixelgdx.input.mouse;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelCamera;
import org.flixelgdx.functional.FlixelPositional;
import org.flixelgdx.input.FlixelBaseInputDevice;
import org.flixelgdx.input.keyboard.FlixelKeyInputManager;
import org.flixelgdx.math.FlixelVector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The standard {@link FlixelMouseInputManager}, installed as {@code Flixel.mouse} when the game starts.
 *
 * <p>It listens to the mouse of {@link Flixel#input}, accumulates scroll wheel deltas until
 * {@link #endFrame()}, and converts the pointer into world coordinates through the world camera.
 */
public class FlixelDefaultMouseInputManager implements FlixelMouseInputManager {

  private static final int MAX_BUTTON = 4;

  @NotNull
  private FlixelMouseIconManager icons = FlixelNoopMouseIconManager.INSTANCE;

  private int injectedX;
  private int injectedY;
  private int realX;
  private int realY;
  private int screenX;
  private int screenY;

  private float worldX;
  private float worldY;

  private float injectedScrollX;
  private float injectedScrollY;

  private float scrollDeltaX;
  private float scrollDeltaY;

  private final boolean[] justPressed = new boolean[MAX_BUTTON + 1];
  private final boolean[] justReleased = new boolean[MAX_BUTTON + 1];
  private final boolean[] prevPressed = new boolean[MAX_BUTTON + 1];

  /** Buttons whose current press was taken by a tool; cleared when the button is released. */
  private final boolean[] consumed = new boolean[MAX_BUTTON + 1];

  /** Buttons a tool keeps from the game until it unblocks them. */
  private final boolean[] blocked = new boolean[MAX_BUTTON + 1];

  private final boolean[] injected = new boolean[MAX_BUTTON + 1];

  @Nullable
  private FlixelCamera worldCamera;

  private final FlixelVector tmpUnproject = new FlixelVector();
  private final FlixelVector tmpProject = new FlixelVector();

  private boolean enabled = true;

  private boolean scrollBlocked;

  private boolean injectedPointer;

  private boolean forwarding;

  /** Creates a new mouse input manager with all buttons in the released state. */
  public FlixelDefaultMouseInputManager() {}

  @Override
  public void setMouseIconManager(@Nullable FlixelMouseIconManager iconManager) {
    icons = iconManager != null ? iconManager : FlixelNoopMouseIconManager.INSTANCE;
  }

  @Override
  public void scrolled(float amountX, float amountY) {
    if (forwarding) {
      // This is an injected scroll coming back through the device. It was already counted in injectScroll(...).
      return;
    }
    scrollDeltaX += amountX;
    scrollDeltaY += amountY;
  }

  /** Starts listening to the mouse of {@link Flixel#input}. */
  @Override
  public void create() {
    Flixel.input.addMouseListener(this);
  }

  /** Call once per frame at the start of the game update (with {@link Flixel#keys}). */
  @Override
  public void update() {
    if (!enabled) {
      return;
    }
    if (injectedPointer && (Flixel.input.getX() != realX || Flixel.input.getY() != realY)) {
      // The real mouse moved, so the person at the keyboard takes the pointer back.
      injectedPointer = false;
    }
    screenX = injectedPointer ? injectedX : Flixel.input.getX();
    screenY = injectedPointer ? injectedY : Flixel.input.getY();
    for (int i = 0; i <= MAX_BUTTON; i++) {
      boolean cur = isDown(i);
      justPressed[i] = cur && !prevPressed[i];
      justReleased[i] = !cur && prevPressed[i];
      if (consumed[i] && !cur) {
        // The tool that took this press is done with it; the release belongs to that press, so the game
        // does not see it either.
        consumed[i] = false;
        justReleased[i] = false;
      }
    }
    recomputeWorld();
  }

  private void recomputeWorld() {
    FlixelCamera cam = resolveCamera();
    if (cam == null) {
      worldX = screenX;
      worldY = screenY;
      return;
    }
    tmpUnproject.set(screenX, screenY);
    cam.unproject(tmpUnproject);
    worldX = tmpUnproject.x;
    worldY = tmpUnproject.y;
  }

  @Nullable
  private FlixelCamera resolveCamera() {
    return worldCamera != null ? worldCamera : safeGetDefaultCamera();
  }

  @Nullable
  private static FlixelCamera safeGetDefaultCamera() {
    try {
      return Flixel.cameras.first();
    } catch (Exception e) {
      return null;
    }
  }

  @Override
  public void setWorldCamera(@Nullable FlixelCamera worldCamera) {
    this.worldCamera = worldCamera;
  }

  @Override
  @Nullable
  public FlixelCamera getWorldCamera() {
    return worldCamera;
  }

  /**
   * Call at end of frame after game logic (with
   * {@link FlixelKeyInputManager#endFrame()}). Resets
   * {@link #getScrollDeltaX()} and {@link #getScrollDeltaY()} to zero for the next frame.
   */
  @Override
  public void endFrame() {
    for (int i = 0; i <= MAX_BUTTON; i++) {
      prevPressed[i] = isDown(i);
    }
    scrollDeltaX = 0f;
    scrollDeltaY = 0f;
    injectedScrollX = 0f;
    injectedScrollY = 0f;
  }

  @Override
  public int getScreenX() {
    return screenX;
  }

  @Override
  public int getScreenY() {
    return screenY;
  }

  @Override
  public float getWorldX() {
    return worldX;
  }

  @Override
  public float getWorldX(@NotNull FlixelCamera cam) {
    tmpUnproject.set(screenX, screenY);
    cam.unproject(tmpUnproject);
    return tmpUnproject.x;
  }

  @Override
  public float getWorldY() {
    return worldY;
  }

  @Override
  public float getWorldY(@NotNull FlixelCamera cam) {
    tmpUnproject.set(screenX, screenY);
    cam.unproject(tmpUnproject);
    return tmpUnproject.y;
  }

  @Override
  public boolean supportsSetPosition() {
    return Flixel.input.supportsPointerWarp();
  }

  @Override
  public void setScreenX(int x) {
    setScreenPosition(x, screenY);
  }

  @Override
  public void setScreenY(int y) {
    setScreenPosition(screenX, y);
  }

  @Override
  public void setScreenPosition(float x, float y) {
    if (!enabled || !Flixel.input.supportsPointerWarp()) {
      return;
    }
    Flixel.input.warpPointer(Math.round(x), Math.round(y));
    screenX = Flixel.input.getX();
    screenY = Flixel.input.getY();
    recomputeWorld();
  }

  @Override
  public void setWorldX(float x) {
    setWorldX(x, resolveCamera());
  }

  @Override
  public void setWorldX(float x, @Nullable FlixelCamera cam) {
    if (cam == null) {
      setScreenX((int) x);
      return;
    }
    tmpProject.set(x, getWorldY(cam));
    cam.project(tmpProject);
    setScreenPosition(tmpProject.x, screenY);
  }

  @Override
  public void setWorldY(float y) {
    setWorldY(y, resolveCamera());
  }

  @Override
  public void setWorldY(float y, @Nullable FlixelCamera cam) {
    if (cam == null) {
      setScreenY((int) y);
      return;
    }
    tmpProject.set(getWorldX(cam), y);
    cam.project(tmpProject);
    setScreenPosition(screenX, tmpProject.y);
  }

  @Override
  public void setWorldPosition(float x, float y) {
    setWorldPosition(x, y, resolveCamera());
  }

  @Override
  public void setWorldPosition(float x, float y, @Nullable FlixelCamera cam) {
    if (cam == null) {
      setScreenPosition(x, y);
      return;
    }
    tmpProject.set(x, y);
    cam.project(tmpProject);
    setScreenPosition(tmpProject.x, tmpProject.y);
  }

  @Override
  public float getScrollDeltaX() {
    return (scrollBlocked ? 0f : scrollDeltaX) + injectedScrollX;
  }

  @Override
  public float getScrollDeltaY() {
    return (scrollBlocked ? 0f : scrollDeltaY) + injectedScrollY;
  }

  @Override
  public float getRawScrollDeltaY() {
    return scrollDeltaY;
  }

  @Override
  public boolean pressed(int button) {
    return rawPressed(button) && !hidden(button);
  }

  @Override
  public boolean justPressed(int button) {
    return rawJustPressed(button) && !hidden(button);
  }

  @Override
  public boolean justReleased(int button) {
    return rawJustReleased(button) && !hidden(button);
  }

  @Override
  public boolean rawPressed(int button) {
    return enabled && button >= 0 && button <= MAX_BUTTON && isDown(button);
  }

  @Override
  public boolean rawJustPressed(int button) {
    return enabled && button >= 0 && button <= MAX_BUTTON && justPressed[button];
  }

  @Override
  public boolean rawJustReleased(int button) {
    return enabled && button >= 0 && button <= MAX_BUTTON && justReleased[button];
  }

  @Override
  public void consume(int button) {
    if (button >= 0 && button <= MAX_BUTTON && isDown(button)) {
      consumed[button] = true;
    }
  }

  @Override
  public void setBlocked(int button, boolean blocked) {
    if (button >= 0 && button <= MAX_BUTTON) {
      this.blocked[button] = blocked;
    }
  }

  @Override
  public boolean isBlocked(int button) {
    return button >= 0 && button <= MAX_BUTTON && blocked[button];
  }

  @Override
  public void setScrollBlocked(boolean scrollBlocked) {
    this.scrollBlocked = scrollBlocked;
  }

  @Override
  public boolean isScrollBlocked() {
    return scrollBlocked;
  }

  private boolean hidden(int button) {
    return !injected[button] && (consumed[button] || blocked[button]);
  }

  private boolean isDown(int button) {
    return injected[button] || Flixel.input.isButtonPressed(button);
  }

  @Override
  public void injectPosition(int x, int y) {
    if (!injectedPointer) {
      realX = Flixel.input.getX();
      realY = Flixel.input.getY();
    }
    injectedPointer = true;
    injectedX = x;
    injectedY = y;
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      if (anyInjected()) {
        device.injectMouseDragged(x, y);
      } else {
        device.injectMouseMoved(x, y);
      }
    }
  }

  @Override
  public void injectButton(int button, boolean down) {
    if (button < 0 || button > MAX_BUTTON || injected[button] == down) {
      return;
    }
    injected[button] = down;
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      int x = injectedPointer ? injectedX : Flixel.input.getX();
      int y = injectedPointer ? injectedY : Flixel.input.getY();
      if (down) {
        device.injectMouseDown(button, x, y);
      } else {
        device.injectMouseUp(button, x, y);
      }
    }
  }

  @Override
  public void injectScroll(float amountX, float amountY) {
    injectedScrollX += amountX;
    injectedScrollY += amountY;
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      forwarding = true;
      try {
        device.injectScrolled(amountX, amountY);
      } finally {
        forwarding = false;
      }
    }
  }

  @Override
  public void releaseInjected() {
    for (int i = 0; i <= MAX_BUTTON; i++) {
      injectButton(i, false);
    }
    injectedPointer = false;
  }

  @Override
  public boolean isInjected(int button) {
    return button >= 0 && button <= MAX_BUTTON && injected[button];
  }

  private boolean anyInjected() {
    for (int i = 0; i <= MAX_BUTTON; i++) {
      if (injected[i]) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean overlap(@NotNull FlixelPositional obj) {
    float x = getWorldX();
    float y = getWorldY();
    return x >= obj.getX()
        && x <= obj.getX() + obj.getWidth()
        && y >= obj.getY()
        && y <= obj.getY() + obj.getHeight();
  }

  @NotNull
  @Override
  public FlixelMouseIconManager getIcons() {
    return icons;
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
