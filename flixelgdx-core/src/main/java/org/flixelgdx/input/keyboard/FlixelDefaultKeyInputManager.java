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
import org.flixelgdx.input.FlixelBaseDeviceInputManager;
import org.flixelgdx.input.FlixelBaseInputDevice;
import org.flixelgdx.input.FlixelButtonStates;
import org.flixelgdx.input.FlixelInputDevice;
import org.flixelgdx.input.FlixelKeyboardListener;

/**
 * The standard {@link FlixelKeyInputManager}, installed as {@code Flixel.keys} when the game starts.
 *
 * <p>The keyboard is an input device like any other: one button per {@link FlixelKey} code. This
 * class builds on {@link FlixelBaseDeviceInputManager}, so its frame edges, blocking, injection, and
 * {@linkplain FlixelBaseDeviceInputManager#addButtonListener button listeners} work exactly like
 * every other device's. A key pressed and released inside one frame counts as both just pressed and
 * just released, so a quick tap is never lost.
 *
 * <p>It tracks keys by implementing {@link FlixelKeyboardListener}, which is the authoritative
 * source of "is key X pressed" on every backend. Some backends (notably the web one) do not report
 * every key through polling, so the manager never rebuilds its state from {@link Flixel#input}; it
 * only uses polling as an extra hint in {@link #rawPressed(int)}.
 *
 * <p>This manager is registered with the active {@link FlixelInputDevice} in {@link #create()}.
 */
public class FlixelDefaultKeyInputManager extends FlixelBaseDeviceInputManager implements FlixelKeyInputManager {

  /** Creates a new key input manager with all keys in the released state. */
  public FlixelDefaultKeyInputManager() {
    super("flixel.keys", FlixelKey.MAX_KEYCODE + 1);
  }

  @Override
  public void keyDown(int keycode) {
    setButton(keycode, true);
  }

  @Override
  public void keyUp(int keycode) {
    setButton(keycode, false);
  }

  /** Starts listening to the keyboard of {@link Flixel#input}. */
  @Override
  public void create() {
    Flixel.input.addKeyboardListener(this);
  }

  @Override
  public boolean pressed(int key) {
    return !isBlocked(key) && rawPressed(key);
  }

  @Override
  public boolean rawPressed(int key) {
    if (!isEnabled()) {
      return false;
    }
    if (key == FlixelKey.ANY) {
      return buttons.anyPressed();
    }
    if (!isValidKeycode(key)) {
      return false;
    }
    return buttons.rawPressed(key) || Flixel.input.isKeyPressed(key);
  }

  @Override
  public boolean justPressed(int key) {
    return !isBlocked(key) && rawJustPressed(key);
  }

  @Override
  public boolean rawJustPressed(int key) {
    if (!isEnabled()) {
      return false;
    }
    if (key == FlixelKey.ANY) {
      return buttons.anyJustPressed();
    }
    return buttons.rawJustPressed(key);
  }

  @Override
  public boolean justReleased(int key) {
    return !isBlocked(key) && rawJustReleased(key);
  }

  @Override
  public boolean rawJustReleased(int key) {
    if (!isEnabled()) {
      return false;
    }
    if (key == FlixelKey.ANY) {
      return buttons.anyJustReleased();
    }
    return buttons.rawJustReleased(key);
  }

  @Override
  public int firstPressed() {
    return isEnabled() ? toKey(buttons.firstPressed()) : FlixelKey.NONE;
  }

  @Override
  public int firstJustPressed() {
    return isEnabled() ? toKey(buttons.firstJustPressed()) : FlixelKey.NONE;
  }

  @Override
  public int firstJustReleased() {
    return isEnabled() ? toKey(buttons.firstJustReleased()) : FlixelKey.NONE;
  }

  @Override
  public void block(int key) {
    buttons.block(key);
  }

  @Override
  public void unblock(int key) {
    buttons.unblock(key);
  }

  @Override
  public void unblockAll() {
    buttons.unblockAll();
  }

  @Override
  public boolean isBlocked(int key) {
    return buttons.isHidden(key);
  }

  @Override
  public void injectKey(int key, boolean down) {
    injectButton(key, down);
  }

  /**
   * Presses or releases a key on the player's behalf, then tells every keyboard listener of
   * {@link Flixel#input}, so text boxes and other listeners see the injected key too.
   *
   * @param key The key code. Invalid codes are ignored.
   * @param down {@code true} to press, {@code false} to release.
   */
  @Override
  public void injectButton(int key, boolean down) {
    if (!isValidKeycode(key) || (!down && !isInjected(key))) {
      return;
    }
    super.injectButton(key, down);
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      if (down) {
        device.injectKeyDown(key);
      } else {
        device.injectKeyUp(key);
      }
    }
  }

  @Override
  public void injectTyped(char character) {
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      device.injectKeyTyped(character);
    }
  }

  @Override
  public int getOrder() {
    return ORDER_KEYS;
  }

  private static int toKey(int code) {
    return code == FlixelButtonStates.NONE ? FlixelKey.NONE : code;
  }
}
