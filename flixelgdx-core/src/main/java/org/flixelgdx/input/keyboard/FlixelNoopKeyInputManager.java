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
package org.flixelgdx.input.keyboard;

import org.flixelgdx.Flixel;
import org.flixelgdx.input.FlixelAxisListener;
import org.flixelgdx.input.FlixelButtonListener;
import org.jetbrains.annotations.NotNull;

/**
 * Safe default {@link FlixelKeyInputManager} that {@link Flixel#keys Flixel.keys} holds before the game starts.
 *
 * <p>It never sees a keyboard: every key reads as released, every {@code first...} helper returns
 * {@link FlixelKey#NONE}, and every call that would change state is ignored. That way code that reads the
 * keyboard before {@link Flixel#start} (a static initializer, a unit test, or a boot callback) never crashes.
 */
public enum FlixelNoopKeyInputManager implements FlixelKeyInputManager {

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
  public boolean pressed(int key) {
    return false;
  }

  @Override
  public boolean rawPressed(int key) {
    return false;
  }

  @Override
  public boolean justPressed(int key) {
    return false;
  }

  @Override
  public boolean rawJustPressed(int key) {
    return false;
  }

  @Override
  public boolean justReleased(int key) {
    return false;
  }

  @Override
  public boolean rawJustReleased(int key) {
    return false;
  }

  @Override
  public int firstPressed() {
    return FlixelKey.NONE;
  }

  @Override
  public int firstJustPressed() {
    return FlixelKey.NONE;
  }

  @Override
  public int firstJustReleased() {
    return FlixelKey.NONE;
  }

  @Override
  public void block(int key) {}

  @Override
  public void unblock(int key) {}

  @Override
  public void unblockAll() {}

  @Override
  public boolean isBlocked(int key) {
    return false;
  }

  @Override
  public void injectKey(int key, boolean down) {}

  @Override
  public void injectTyped(char character) {}

  @Override
  public void releaseInjected() {}

  @Override
  public boolean isInjected(int key) {
    return false;
  }

  @Override
  public void reset() {}

  /**
   * Returns {@code false}, since this manager never reads a keyboard.
   *
   * @return Always {@code false}.
   */
  @Override
  public boolean isEnabled() {
    return false;
  }

  /**
   * Does nothing, since this manager never reads a keyboard.
   *
   * @param enabled Ignored.
   */
  @Override
  public void setEnabled(boolean enabled) {}
}
