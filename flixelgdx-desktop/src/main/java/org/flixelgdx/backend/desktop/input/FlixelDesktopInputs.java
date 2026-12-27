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
package org.flixelgdx.backend.desktop.input;

import org.flixelgdx.Flixel;
import org.flixelgdx.backend.desktop.FlixelDesktopRunner;
import org.flixelgdx.input.FlixelInputs;
import org.flixelgdx.input.keyboard.FlixelKey;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.sdl.SDL_Rect;
import org.lwjgl.system.MemoryStack;

/**
 * The desktop input device, driven by SDL3 events pumped from the game loop.
 *
 * <p>The {@link FlixelDesktopRunner runner} translates SDL keyboard and mouse events into the
 * {@code on*} calls here, which report them straight into {@link Flixel#keys} and
 * {@link Flixel#mouse}.
 */
public class FlixelDesktopInputs extends FlixelInputs {

  /** Native SDL_Window pointer, bound by the runner once the window exists. */
  private long windowHandle;

  /**
   * Feeds a key-down event from the runner.
   *
   * @param flixelKey The mapped {@link FlixelKey} code.
   */
  public void onKeyDown(int flixelKey) {
    Flixel.keys.setButton(flixelKey, true);
  }

  /**
   * Feeds a key-up event from the runner.
   *
   * @param flixelKey The mapped {@link FlixelKey} code.
   */
  public void onKeyUp(int flixelKey) {
    Flixel.keys.setButton(flixelKey, false);
  }

  /**
   * Feeds an OS key-repeat event from the runner, fired while a key is held after the initial
   * {@link #onKeyDown(int)}. Unlike {@link #onKeyDown(int)}, this does not touch the pressed-key
   * state array, since the key was already marked down and has not been released.
   *
   * @param flixelKey The mapped {@link FlixelKey} code.
   */
  public void onKeyRepeated(int flixelKey) {
    Flixel.keys.repeatButton(flixelKey);
  }

  /**
   * Feeds a typed-character event from the runner.
   *
   * @param character The typed character.
   */
  public void onKeyTyped(char character) {
    Flixel.keys.typeChar(character);
  }

  /**
   * Feeds a mouse-button-down event from the runner.
   *
   * @param button The mouse button index.
   * @param x The pointer x in pixels.
   * @param y The pointer y in pixels.
   */
  public void onMouseDown(int button, int x, int y) {
    Flixel.mouse.moveTo(x, y);
    Flixel.mouse.setButton(button, true);
  }

  /**
   * Feeds a mouse-button-up event from the runner.
   *
   * @param button The mouse button index.
   * @param x The pointer x in pixels.
   * @param y The pointer y in pixels.
   */
  public void onMouseUp(int button, int x, int y) {
    Flixel.mouse.moveTo(x, y);
    Flixel.mouse.setButton(button, false);
  }

  /**
   * Feeds a mouse-move event from the runner.
   *
   * @param x The pointer x in pixels.
   * @param y The pointer y in pixels.
   */
  public void onMouseMoved(int x, int y) {
    Flixel.mouse.moveTo(x, y);
  }

  /**
   * Feeds a scroll-wheel event from the runner.
   *
   * @param amountX Horizontal scroll amount.
   * @param amountY Vertical scroll amount.
   */
  public void onScrolled(float amountX, float amountY) {
    Flixel.mouse.scroll(amountX, amountY);
  }

  @Override
  protected void onTextInputStarted() {
    if (windowHandle != 0L) {
      SDLKeyboard.SDL_StartTextInput(windowHandle);
    }
  }

  @Override
  protected void onTextInputStopped() {
    if (windowHandle != 0L) {
      SDLKeyboard.SDL_StopTextInput(windowHandle);
    }
  }

  @Override
  protected void onTextInputAreaChanged(int x, int y, int w, int h) {
    if (windowHandle == 0L) {
      return;
    }
    // Not a per-frame call (only fires when a focused text box moves its caret), so a MemoryStack
    // allocation here is cheap enough to avoid keeping a dedicated SDL_Rect field around.
    try (MemoryStack stack = MemoryStack.stackPush()) {
      SDL_Rect.Buffer rect = SDL_Rect.malloc(1, stack);
      rect.get(0).x(x).y(y).w(w).h(h);
      SDLKeyboard.SDL_SetTextInputArea(windowHandle, rect, 0);
    }
  }

  @Override
  public boolean supportsPointerWarp() {
    return true;
  }

  /**
   * Moves the OS cursor with {@code SDL_WarpMouseInWindow}. {@code Flixel.mouse} records the new
   * spot itself, and the motion event SDL queues for the warp carries the same coordinates, so
   * handling it later is harmless.
   *
   * @param x The target X in window pixels from the left edge.
   * @param y The target Y in window pixels from the top edge.
   */
  @Override
  public void warpPointer(int x, int y) {
    if (windowHandle == 0L) {
      return;
    }
    SDLMouse.SDL_WarpMouseInWindow(windowHandle, x, y);
  }

  @Override
  public boolean hasScreenKeyboard() {
    return SDLKeyboard.SDL_HasScreenKeyboardSupport();
  }

  /**
   * Binds the native SDL window handle this device requests text input and IME placement on. The
   * {@link FlixelDesktopRunner runner} calls this once the SDL window exists and before any text
   * input request is made.
   *
   * @param windowHandle The native SDL_Window pointer.
   */
  public void setWindowHandle(long windowHandle) {
    this.windowHandle = windowHandle;
  }
}
