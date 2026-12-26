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
import org.flixelgdx.input.FlixelAxisListener;
import org.flixelgdx.input.FlixelButtonListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Safe default {@link FlixelMouseInputManager} that {@link Flixel#mouse Flixel.mouse} holds before the game starts.
 *
 * <p>It never sees a mouse: every button reads as released, the pointer stays at {@code (0, 0)} in both screen and
 * world coordinates, the wheel never scrolls, and every call that would change state is ignored. That way code that
 * reads the mouse before {@link Flixel#start} never crashes.
 */
public enum FlixelNoopMouseInputManager implements FlixelMouseInputManager {

  /** Shared no-op instance. */
  INSTANCE;

  @Override
  public void update() {}

  @Override
  public void endFrame() {}

  @Override
  public void addButtonListener(@NotNull FlixelButtonListener listener) {}

  @Override
  public void removeButtonListener(@NotNull FlixelButtonListener listener) {}

  @Override
  public void addAxisListener(@NotNull FlixelAxisListener listener) {}

  @Override
  public void removeAxisListener(@NotNull FlixelAxisListener listener) {}

  @Override
  public boolean supportsSetPosition() {
    return false;
  }

  @Override
  public void setScreenX(int x) {}

  @Override
  public void setScreenY(int y) {}

  @Override
  public void setScreenPosition(float x, float y) {}

  @Override
  public void setWorldX(float x) {}

  @Override
  public void setWorldX(float x, @Nullable FlixelCamera cam) {}

  @Override
  public void setWorldY(float y) {}

  @Override
  public void setWorldY(float y, @Nullable FlixelCamera cam) {}

  @Override
  public void setWorldPosition(float x, float y) {}

  @Override
  public void setWorldPosition(float x, float y, @Nullable FlixelCamera cam) {}

  @Override
  public boolean pressed(int button) {
    return false;
  }

  @Override
  public boolean justPressed(int button) {
    return false;
  }

  @Override
  public boolean justReleased(int button) {
    return false;
  }

  @Override
  public boolean rawPressed(int button) {
    return false;
  }

  @Override
  public boolean rawJustPressed(int button) {
    return false;
  }

  @Override
  public boolean rawJustReleased(int button) {
    return false;
  }

  @Override
  public void consume(int button) {}

  @Override
  public void injectPosition(int x, int y) {}

  @Override
  public void injectButton(int button, boolean down) {}

  @Override
  public void injectScroll(float amountX, float amountY) {}

  @Override
  public void releaseInjected() {}

  @Override
  public boolean overlap(@NotNull FlixelPositional obj) {
    return false;
  }

  /**
   * Returns the shared no-op cursor manager, since there is no window to change the cursor of.
   *
   * @return {@link FlixelNoopMouseIconManager#INSTANCE}.
   */
  @NotNull
  @Override
  public FlixelMouseIconManager getIcons() {
    return FlixelNoopMouseIconManager.INSTANCE;
  }

  @Override
  public void setMouseIconManager(@Nullable FlixelMouseIconManager iconManager) {}

  @Override
  public void setWorldCamera(@Nullable FlixelCamera worldCamera) {}

  @Nullable
  @Override
  public FlixelCamera getWorldCamera() {
    return null;
  }

  @Override
  public int getScreenX() {
    return 0;
  }

  @Override
  public int getScreenY() {
    return 0;
  }

  @Override
  public float getWorldX() {
    return 0f;
  }

  @Override
  public float getWorldX(@NotNull FlixelCamera cam) {
    return 0f;
  }

  @Override
  public float getWorldY() {
    return 0f;
  }

  @Override
  public float getWorldY(@NotNull FlixelCamera cam) {
    return 0f;
  }

  @Override
  public float getScrollDeltaX() {
    return 0f;
  }

  @Override
  public float getScrollDeltaY() {
    return 0f;
  }

  @Override
  public float getRawScrollDeltaY() {
    return 0f;
  }

  @Override
  public void setBlocked(int button, boolean blocked) {}

  @Override
  public boolean isBlocked(int button) {
    return false;
  }

  @Override
  public void setScrollBlocked(boolean scrollBlocked) {}

  @Override
  public boolean isScrollBlocked() {
    return false;
  }

  @Override
  public boolean isInjected(int button) {
    return false;
  }

  /**
   * Returns {@code false}, since this manager never reads a mouse.
   *
   * @return Always {@code false}.
   */
  @Override
  public boolean isEnabled() {
    return false;
  }

  /**
   * Does nothing, since this manager never reads a mouse.
   *
   * @param enabled Ignored.
   */
  @Override
  public void setEnabled(boolean enabled) {}
}
