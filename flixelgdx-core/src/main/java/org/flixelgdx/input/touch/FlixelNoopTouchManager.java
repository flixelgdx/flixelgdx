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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Safe default {@link FlixelTouchManager} that {@link Flixel#touches Flixel.touches} holds before the game starts.
 *
 * <p>It never sees a finger: every query reports no touch, {@link #count()} is {@code 0}, and every call that would
 * change state is ignored. {@link #getList()} still returns {@link #DEFAULT_MAX_POINTERS} idle slots, so code that
 * reads {@code Flixel.touches.getList()[0]} before {@link Flixel#start} never crashes.
 */
public enum FlixelNoopTouchManager implements FlixelTouchManager {

  /** Shared no-op instance. */
  INSTANCE;

  private final FlixelTouch[] list = createList();

  @Override
  public void update() {}

  @Override
  public void endFrame() {}

  @Override
  public void injectTouched(int pointer, int x, int y) {}

  @Override
  public void injectTouchDragged(int pointer, int x, int y) {}

  @Override
  public void injectTouchReleased(int pointer, int x, int y) {}

  @Override
  public boolean pressed(int pointer) {
    return false;
  }

  @Override
  public boolean justPressed(int pointer) {
    return false;
  }

  @Override
  public boolean justReleased(int pointer) {
    return false;
  }

  @Override
  public boolean anyPressed() {
    return false;
  }

  @Override
  public boolean anyJustPressed() {
    return false;
  }

  @Override
  public boolean anyJustReleased() {
    return false;
  }

  @Override
  public int count() {
    return 0;
  }

  @Override
  public boolean touchingWorld(float x, float y, float width, float height) {
    return false;
  }

  @Override
  public boolean touchingScreen(float x, float y, float width, float height) {
    return false;
  }

  @Override
  public boolean justTouchedWorld(float x, float y, float width, float height) {
    return false;
  }

  @Override
  public boolean justTouchedScreen(float x, float y, float width, float height) {
    return false;
  }

  private static FlixelTouch[] createList() {
    FlixelTouch[] slots = new FlixelTouch[DEFAULT_MAX_POINTERS];
    for (int i = 0; i < slots.length; i++) {
      FlixelTouch t = new FlixelTouch();
      t.pointer = i;
      slots[i] = t;
    }
    return slots;
  }

  /**
   * Returns {@link #DEFAULT_MAX_POINTERS} idle slots that never report a touch.
   *
   * @return The shared idle slots.
   */
  @NotNull
  @Override
  public FlixelTouch[] getList() {
    return list;
  }

  @Override
  public boolean isInjected(int pointer) {
    return false;
  }

  /**
   * Does nothing, since this manager never tracks a finger.
   *
   * @param n Ignored.
   */
  @Override
  public void setMaxPointers(int n) {}

  @Override
  public int getMaxPointers() {
    return DEFAULT_MAX_POINTERS;
  }

  @Override
  public void setWorldCamera(@Nullable FlixelCamera camera) {}

  @Nullable
  @Override
  public FlixelCamera getWorldCamera() {
    return null;
  }

  /**
   * Returns {@code false}, since this manager never reads touches.
   *
   * @return Always {@code false}.
   */
  @Override
  public boolean isEnabled() {
    return false;
  }

  /**
   * Does nothing, since this manager never reads touches.
   *
   * @param enabled Ignored.
   */
  @Override
  public void setEnabled(boolean enabled) {}
}
