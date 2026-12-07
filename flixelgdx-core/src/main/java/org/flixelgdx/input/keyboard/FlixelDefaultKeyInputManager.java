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
import org.flixelgdx.collections.FlixelIntArray;
import org.flixelgdx.collections.FlixelIntSet;
import org.flixelgdx.input.FlixelBaseInputDevice;
import org.flixelgdx.input.FlixelInputDevice;
import org.flixelgdx.input.FlixelKeyboardListener;

/**
 * The standard {@link FlixelKeyInputManager}, installed as {@code Flixel.keys} when the game starts.
 *
 * <p>Tracks pressed keys by implementing {@link FlixelKeyboardListener} directly. This is the
 * authoritative source of "is key X currently pressed", which keeps state correct across every
 * platform backend. Some backends (notably the web one) do not reliably report every key through
 * polling, so the framework cannot rebuild its set from {@link Flixel#input}
 * each frame; doing so would erase any state the listener callbacks just wrote and break
 * {@link #justPressed(int)} / {@link #justReleased(int)} there. Instead, {@link #update()} simply
 * records this frame's snapshot for "just" detection without ever touching {@link #currentPressedKeys}.
 *
 * <p>This manager is registered with the active {@link FlixelInputDevice}
 * automatically in {@code FlixelGame.create()}.
 */
public class FlixelDefaultKeyInputManager implements FlixelKeyInputManager {

  /** Keys currently pressed (updated only by {@link #keyDown(int)} and {@link #keyUp(int)}). */
  private final FlixelIntSet currentPressedKeys = new FlixelIntSet();

  /** Keys that were pressed last frame, used to compute {@link #justPressed(int)} and {@link #justReleased(int)}. */
  private final FlixelIntSet previousPressedKeys = new FlixelIntSet();

  /** Order keys were pressed (chronological), so {@link #firstPressed()} returns the first key held. */
  private final FlixelIntArray pressedOrder = new FlixelIntArray();

  /** Keys the game must not see, which is used by tools such as the debugger's free camera. */
  private final FlixelIntSet blockedKeys = new FlixelIntSet();

  /** Keys that a tool pressed through {@link #injectKey(int, boolean)} and has not released yet. */
  private final FlixelIntSet injectedKeys = new FlixelIntSet();

  /** Scratch list for {@link #releaseInjected()}, so releasing does not change the set it walks. */
  private final FlixelIntArray releasing = new FlixelIntArray();

  private boolean enabled = true;

  /** Creates a new key input manager with all keys in the released state. */
  public FlixelDefaultKeyInputManager() {}

  @Override
  public void keyDown(int keycode) {
    if (keycode < 0) {
      return;
    }
    if (currentPressedKeys.add(keycode) && pressedOrder.indexOf(keycode) < 0) {
      pressedOrder.add(keycode);
    }
  }

  @Override
  public void keyUp(int keycode) {
    if (keycode < 0) {
      return;
    }
    currentPressedKeys.remove(keycode);
    pressedOrder.removeValue(keycode);
  }

  /** Starts listening to the keyboard of {@link Flixel#input}. */
  @Override
  public void create() {
    Flixel.input.addKeyboardListener(this);
  }

  /**
   * Called once per frame from the game loop. Reserved for future polling-based fallbacks; today
   * {@link #keyDown(int)} and {@link #keyUp(int)} keep {@link #currentPressedKeys} up to date in
   * real time, so this method intentionally does nothing.
   *
   * <p>Earlier versions rebuilt {@link #currentPressedKeys} from
   * {@link Flixel#input Flixel.input.isKeyPressed} every frame, which clobbered any
   * state the listener callbacks had just written and silently broke {@link #justPressed(int)},
   * {@link #justReleased(int)}, and the "first" helpers on the web backend (where not every key is
   * exposed through polling). The listener is now the only writer.
   *
   * <p>Call {@link #endFrame()} at the end of the frame so "just pressed/released" detection works
   * next frame.
   */
  @Override
  public void update() {
    // Intentionally empty: state is maintained by keyDown() and keyUp() callbacks.
  }

  /**
   * Captures current key state as "previous" for the next frame. Must be called once per frame
   * at the <i>end</i> of the update cycle (after all state updates) so that
   * {@link #firstJustPressed()} and {@link #firstJustReleased()} work correctly next frame.
   */
  @Override
  public void endFrame() {
    previousPressedKeys.clear();
    previousPressedKeys.addAll(currentPressedKeys);
  }

  @Override
  public boolean pressed(int key) {
    return !isBlocked(key) && rawPressed(key);
  }

  @Override
  public boolean rawPressed(int key) {
    if (!enabled) {
      return false;
    }
    if (key == FlixelKey.ANY) {
      return anyUnblocked(currentPressedKeys);
    }
    if (!isValidKeycode(key)) {
      return false;
    }
    return currentPressedKeys.contains(key) || Flixel.input.isKeyPressed(key);
  }

  @Override
  public boolean justPressed(int key) {
    return !isBlocked(key) && rawJustPressed(key);
  }

  @Override
  public boolean rawJustPressed(int key) {
    if (!enabled) {
      return false;
    }
    if (key == FlixelKey.ANY) {
      for (FlixelIntSet.IntSetIterator it = currentPressedKeys.iterator(); it.hasNext;) {
        int pressedKey = it.next();
        if (!previousPressedKeys.contains(pressedKey) && !isBlocked(pressedKey)) {
          return true;
        }
      }
      return false;
    }
    if (!isValidKeycode(key)) {
      return false;
    }
    return currentPressedKeys.contains(key) && !previousPressedKeys.contains(key);
  }

  @Override
  public boolean justReleased(int key) {
    return !isBlocked(key) && rawJustReleased(key);
  }

  @Override
  public boolean rawJustReleased(int key) {
    if (!enabled) {
      return false;
    }
    if (key == FlixelKey.ANY) {
      for (FlixelIntSet.IntSetIterator it = previousPressedKeys.iterator(); it.hasNext;) {
        int pressedKey = it.next();
        if (!currentPressedKeys.contains(pressedKey) && !isBlocked(pressedKey)) {
          return true;
        }
      }
      return false;
    }
    if (!isValidKeycode(key)) {
      return false;
    }
    return previousPressedKeys.contains(key) && !currentPressedKeys.contains(key);
  }

  @Override
  public int firstPressed() {
    if (!enabled) {
      return FlixelKey.NONE;
    }
    for (int i = 0, n = pressedOrder.getSize(); i < n; i++) {
      int key = pressedOrder.get(i);
      if (!isBlocked(key)) {
        return key;
      }
    }
    return FlixelKey.NONE;
  }

  @Override
  public int firstJustPressed() {
    if (!enabled) {
      return FlixelKey.NONE;
    }
    for (FlixelIntSet.IntSetIterator it = currentPressedKeys.iterator(); it.hasNext;) {
      int key = it.next();
      if (!previousPressedKeys.contains(key) && !isBlocked(key)) {
        return key;
      }
    }
    return FlixelKey.NONE;
  }

  @Override
  public int firstJustReleased() {
    if (!enabled) {
      return FlixelKey.NONE;
    }
    for (FlixelIntSet.IntSetIterator it = previousPressedKeys.iterator(); it.hasNext;) {
      int key = it.next();
      if (!currentPressedKeys.contains(key) && !isBlocked(key)) {
        return key;
      }
    }
    return FlixelKey.NONE;
  }

  @Override
  public void block(int key) {
    if (isValidKeycode(key)) {
      blockedKeys.add(key);
    }
  }

  @Override
  public void unblock(int key) {
    blockedKeys.remove(key);
  }

  @Override
  public void unblockAll() {
    blockedKeys.clear();
  }

  @Override
  public boolean isBlocked(int key) {
    return blockedKeys.getSize() > 0 && blockedKeys.contains(key) && !isInjected(key);
  }

  @Override
  public void injectKey(int key, boolean down) {
    if (!isValidKeycode(key)) {
      return;
    }
    if (down) {
      injectedKeys.add(key);
      keyDown(key);
    } else {
      injectedKeys.remove(key);
      keyUp(key);
    }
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
  public void releaseInjected() {
    releasing.clear();
    for (FlixelIntSet.IntSetIterator it = injectedKeys.iterator(); it.hasNext;) {
      releasing.add(it.next());
    }
    for (int i = 0, n = releasing.getSize(); i < n; i++) {
      injectKey(releasing.get(i), false);
    }
  }

  @Override
  public boolean isInjected(int key) {
    return injectedKeys.getSize() > 0 && injectedKeys.contains(key);
  }

  private boolean anyUnblocked(FlixelIntSet keys) {
    if (blockedKeys.getSize() == 0) {
      return keys.getSize() > 0;
    }
    for (FlixelIntSet.IntSetIterator it = keys.iterator(); it.hasNext;) {
      int key = it.next();
      if (!blockedKeys.contains(key) || isInjected(key)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public void reset() {
    injectedKeys.clear();
    currentPressedKeys.clear();
    previousPressedKeys.clear();
    pressedOrder.clear();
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
