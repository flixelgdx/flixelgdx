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
import org.flixelgdx.input.FlixelBaseDeviceInputManager;
import org.flixelgdx.input.FlixelDefaultInputs;
import org.flixelgdx.input.keyboard.FlixelKeyInputManager;
import org.flixelgdx.math.FlixelVector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * The standard {@link FlixelMouseInputManager}, installed as {@code Flixel.mouse} when the game starts.
 *
 * <p>It listens to the mouse of {@link Flixel#inputs}, accumulates scroll wheel deltas until
 * {@link #endFrame()}, and converts the pointer into world coordinates through the world camera.
 *
 * <p>The mouse is an input device like any other: one button per {@link FlixelMouseButton} code.
 * This class builds on {@link FlixelBaseDeviceInputManager}, so its frame edges, blocking,
 * injection, and {@linkplain FlixelBaseDeviceInputManager#addButtonListener button listeners} work
 * exactly like every other device's.
 */
public class FlixelDefaultMouseInputManager extends FlixelBaseDeviceInputManager implements FlixelMouseInputManager {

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

  /** Buttons whose current press was taken by a tool; cleared when the button is released. */
  private final boolean[] consumed = new boolean[MAX_BUTTON + 1];

  /** Buttons whose consumed press was released this frame, so the release stays hidden until the frame ends. */
  private final boolean[] swallowed = new boolean[MAX_BUTTON + 1];

  @Nullable
  private FlixelCamera worldCamera;

  private final FlixelVector tmpUnproject = new FlixelVector();
  private final FlixelVector tmpProject = new FlixelVector();

  private boolean scrollBlocked;

  private boolean injectedPointer;

  private boolean forwarding;

  /** Creates a new mouse input manager with all buttons in the released state. */
  public FlixelDefaultMouseInputManager() {
    super("flixel.mouse", FlixelMouseButton.COUNT);
  }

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

  /** Starts listening to the mouse of {@link Flixel#inputs}. */
  @Override
  public void create() {
    Flixel.inputs.addMouseListener(this);
  }

  /** Reads the pointer and the buttons once per frame, at the start of the game update. */
  @Override
  protected void poll() {
    if (injectedPointer && (Flixel.inputs.getX() != realX || Flixel.inputs.getY() != realY)) {
      // The real mouse moved, so the person at the keyboard takes the pointer back.
      injectedPointer = false;
    }
    screenX = injectedPointer ? injectedX : Flixel.inputs.getX();
    screenY = injectedPointer ? injectedY : Flixel.inputs.getY();
    for (int i = 0; i <= MAX_BUTTON; i++) {
      // An injected button ignores the hardware's release, so this never drops a tool's press.
      setButton(i, Flixel.inputs.isButtonPressed(i));
      if (consumed[i] && !buttons.rawPressed(i)) {
        // The tool that took this press is done with it; the release belongs to that press, so the game
        // does not see it either.
        consumed[i] = false;
        swallowed[i] = true;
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
    super.endFrame();
    Arrays.fill(swallowed, false);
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
    return Flixel.inputs.supportsPointerWarp();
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
    if (!isEnabled() || !Flixel.inputs.supportsPointerWarp()) {
      return;
    }
    Flixel.inputs.warpPointer(Math.round(x), Math.round(y));
    screenX = Flixel.inputs.getX();
    screenY = Flixel.inputs.getY();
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
    return isEnabled() && buttons.rawPressed(button);
  }

  @Override
  public boolean rawJustPressed(int button) {
    return isEnabled() && buttons.rawJustPressed(button);
  }

  @Override
  public boolean rawJustReleased(int button) {
    // The release of a consumed press belongs to the tool that consumed it, so not even raw reads see it.
    return isEnabled() && buttons.rawJustReleased(button) && !(buttons.isValid(button) && swallowed[button]);
  }

  @Override
  public void consume(int button) {
    if (buttons.rawPressed(button)) {
      consumed[button] = true;
    }
  }

  @Override
  public void setBlocked(int button, boolean blocked) {
    if (blocked) {
      buttons.block(button);
    } else {
      buttons.unblock(button);
    }
  }

  @Override
  public boolean isBlocked(int button) {
    return buttons.isBlocked(button);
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
    if (!buttons.isValid(button) || buttons.isInjected(button)) {
      return false;
    }
    return consumed[button] || swallowed[button] || buttons.isBlocked(button);
  }

  @Override
  public void injectPosition(int x, int y) {
    if (!injectedPointer) {
      realX = Flixel.inputs.getX();
      realY = Flixel.inputs.getY();
    }
    injectedPointer = true;
    injectedX = x;
    injectedY = y;
    if (Flixel.inputs instanceof FlixelDefaultInputs device) {
      if (buttons.anyInjected()) {
        device.injectMouseDragged(x, y);
      } else {
        device.injectMouseMoved(x, y);
      }
    }
  }

  @Override
  public void injectButton(int button, boolean down) {
    if (!buttons.isValid(button) || buttons.isInjected(button) == down) {
      return;
    }
    super.injectButton(button, down);
    if (Flixel.inputs instanceof FlixelDefaultInputs device) {
      int x = injectedPointer ? injectedX : Flixel.inputs.getX();
      int y = injectedPointer ? injectedY : Flixel.inputs.getY();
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
    if (Flixel.inputs instanceof FlixelDefaultInputs device) {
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
    super.releaseInjected();
    injectedPointer = false;
  }

  @Override
  public boolean isInjected(int button) {
    return buttons.isInjected(button);
  }

  @Override
  public int getOrder() {
    return ORDER_MOUSE;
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

}
