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
import org.flixelgdx.input.FlixelInputManager;
import org.flixelgdx.input.FlixelKeyboardListener;
import org.jetbrains.annotations.NotNull;

/**
 * Keyboard input manager, reached through {@code Flixel.keys} after the framework is initialized.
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
public class FlixelKeyInputManager implements FlixelInputManager, FlixelKeyboardListener {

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

  /** Whether keyboard input is currently enabled. When false, all key checks return false. */
  public boolean enabled = true;

  /** Creates a new key input manager with all keys in the released state. */
  public FlixelKeyInputManager() {}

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
  public int getOrder() {
    return ORDER_KEYS;
  }

  @NotNull
  @Override
  public String getName() {
    return "flixel.keys";
  }

  /** Starts listening to the keyboard of {@link Flixel#input}. */
  @Override
  public void create() {
    Flixel.input.addKeyboardListener(this);
  }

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

  /**
   * Returns whether the given key is currently held down.
   *
   * @param key The key to check if it is pressed (for example {@link FlixelKey#A}).
   * @return {@code true} if the key is pressed and input is enabled.
   */
  public boolean pressed(int key) {
    return !isBlocked(key) && rawPressed(key);
  }

  /**
   * Returns whether the given key is currently held down, even when the key is {@linkplain #block(int) blocked}.
   *
   * <p>This is for tools that take keys away from the game (the debugger's free camera, for example) and
   * still need to read them. Game code should use {@link #pressed(int)}.
   *
   * @param key The key to check.
   * @return {@code true} if the key is pressed and input is enabled.
   */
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

  /**
   * Returns whether the given key was just pressed this frame. Uses the
   * same {@code current} vs {@code previous} key sets as {@link #justReleased(int)} and
   * {@link #firstJustPressed()} so "just" transitions stay reliable on all backends (for
   * example, the web backend where a raw "just pressed" poll is not dependable).
   *
   * @param key key code
   * @return {@code true} if the key was just pressed and input is enabled.
   */
  public boolean justPressed(int key) {
    return !isBlocked(key) && rawJustPressed(key);
  }

  /**
   * Returns whether the given key was just pressed this frame, even when the key is
   * {@linkplain #block(int) blocked}.
   *
   * @param key The key to check.
   * @return {@code true} if the key was just pressed and input is enabled.
   * @see #rawPressed(int)
   */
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

  /**
   * Returns whether the given key was just released this frame.
   *
   * @param key key code
   * @return {@code true} if the key was pressed last frame and is not pressed now, and input is
   *   enabled.
   */
  public boolean justReleased(int key) {
    return !isBlocked(key) && rawJustReleased(key);
  }

  /**
   * Returns whether the given key was just released this frame, even when the key is
   * {@linkplain #block(int) blocked}.
   *
   * @param key The key to check.
   * @return {@code true} if the key was pressed last frame and is not pressed now, and input is enabled.
   * @see #rawPressed(int)
   */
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

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param k1 The first key code to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  public boolean anyPressed(int k1) {
    return enabled && pressed(k1);
  }

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param keys The keys to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  public boolean anyPressed(int... keys) {
    if (!enabled || keys == null) {
      return false;
    }
    for (int key : keys) {
      if (pressed(key)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  public boolean anyPressed(int k1, int k2) {
    return enabled && (pressed(k1) || pressed(k2));
  }

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  public boolean anyPressed(int k1, int k2, int k3) {
    return enabled && (pressed(k1) || pressed(k2) || pressed(k3));
  }

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  public boolean anyPressed(int k1, int k2, int k3, int k4) {
    return enabled && (pressed(k1) || pressed(k2) || pressed(k3) || pressed(k4));
  }

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @param k5 The fifth key code to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  public boolean anyPressed(int k1, int k2, int k3, int k4, int k5) {
    return enabled && (pressed(k1) || pressed(k2) || pressed(k3) || pressed(k4) || pressed(k5));
  }

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @param k5 The fifth key code to check.
   * @param k6 The sixth key code to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  public boolean anyPressed(int k1, int k2, int k3, int k4, int k5, int k6) {
    return enabled && (pressed(k1) || pressed(k2) || pressed(k3) || pressed(k4) || pressed(k5) || pressed(k6));
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param k1 The first key code to check.
   * @return true if any key in the array was just pressed and input is enabled
   */
  public boolean anyJustPressed(int k1) {
    return enabled && justPressed(k1);
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param keys The keys to check.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  public boolean anyJustPressed(int... keys) {
    if (!enabled || keys == null) {
      return false;
    }
    for (int key : keys) {
      if (justPressed(key)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  public boolean anyJustPressed(int k1, int k2) {
    return enabled && (justPressed(k1) || justPressed(k2));
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  public boolean anyJustPressed(int k1, int k2, int k3) {
    return enabled && (justPressed(k1) || justPressed(k2) || justPressed(k3));
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  public boolean anyJustPressed(int k1, int k2, int k3, int k4) {
    return enabled
        && (justPressed(k1) || justPressed(k2) || justPressed(k3) || justPressed(k4));
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @param k5 The fifth key code to check.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  public boolean anyJustPressed(int k1, int k2, int k3, int k4, int k5) {
    return enabled
        && (justPressed(k1)
            || justPressed(k2)
            || justPressed(k3)
            || justPressed(k4)
            || justPressed(k5));
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @param k5 The fifth key code to check.
   * @param k6 The sixth key code to check.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  public boolean anyJustPressed(int k1, int k2, int k3, int k4, int k5, int k6) {
    return enabled
        && (justPressed(k1)
            || justPressed(k2)
            || justPressed(k3)
            || justPressed(k4)
            || justPressed(k5)
            || justPressed(k6));
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param k1 The first key code to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  public boolean anyJustReleased(int k1) {
    return enabled && justReleased(k1);
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param keys The keys to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  public boolean anyJustReleased(int... keys) {
    if (!enabled || keys == null) {
      return false;
    }
    for (int key : keys) {
      if (justReleased(key)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  public boolean anyJustReleased(int k1, int k2) {
    return enabled && (justReleased(k1) || justReleased(k2));
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  public boolean anyJustReleased(int k1, int k2, int k3) {
    return enabled && (justReleased(k1) || justReleased(k2) || justReleased(k3));
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  public boolean anyJustReleased(int k1, int k2, int k3, int k4) {
    return enabled && (justReleased(k1) || justReleased(k2) || justReleased(k3) || justReleased(k4));
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @param k5 The fifth key code to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  public boolean anyJustReleased(int k1, int k2, int k3, int k4, int k5) {
    return enabled
        && (justReleased(k1) || justReleased(k2) || justReleased(k3) || justReleased(k4) || justReleased(k5));
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @param k4 The fourth key code to check.
   * @param k5 The fifth key code to check.
   * @param k6 The sixth key code to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  public boolean anyJustReleased(int k1, int k2, int k3, int k4, int k5, int k6) {
    return enabled
        && (justReleased(k1) || justReleased(k2) || justReleased(k3) || justReleased(k4) || justReleased(k5)
            || justReleased(k6));
  }

  /**
   * Returns the key code that was pressed first (chronologically) among those currently held,
   * or {@link FlixelKey#NONE} if none.
   *
   * @return First pressed key code, or {@link FlixelKey#NONE} if none.
   */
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

  /**
   * Returns the first key code that was just pressed this frame, or {@link FlixelKey#NONE} if none.
   *
   * @return First just-pressed key code, or {@link FlixelKey#NONE} if none.
   */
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

  /**
   * Returns the first key code that was just released this frame, or {@link FlixelKey#NONE} if none.
   *
   * @return First just-released key code, or {@link FlixelKey#NONE} if none.
   */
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

  /**
   * Hides a key from the game until {@link #unblock(int)} is called.
   *
   * <p>A blocked key reads as released from {@link #pressed(int)}, {@link #justPressed(int)},
   * {@link #justReleased(int)}, and the {@code any...} and {@code first...} helpers. The {@code raw...}
   * methods still see it. Blocking is meant for tools, so a tool that blocks a key must unblock it again.
   *
   * @param key The key to hide. Invalid codes are ignored.
   */
  public void block(int key) {
    if (isValidKeycode(key)) {
      blockedKeys.add(key);
    }
  }

  /**
   * Shows a key to the game again.
   *
   * @param key The key to show.
   */
  public void unblock(int key) {
    blockedKeys.remove(key);
  }

  /** Shows every blocked key to the game again. */
  public void unblockAll() {
    blockedKeys.clear();
  }

  /**
   * Returns whether a key is hidden from the game.
   *
   * @param key The key to check.
   * @return {@code true} if the key was blocked with {@link #block(int)}.
   */
  public boolean isBlocked(int key) {
    return blockedKeys.getSize() > 0 && blockedKeys.contains(key) && !isInjected(key);
  }

  /**
   * Presses or releases a key on behalf of a tool, so the game sees it exactly like a real key.
   *
   * <p>The key shows up in every read: {@link #pressed(int)}, {@link #rawPressed(int)}, {@link #justPressed(int)},
   * {@link #justReleased(int)}, the {@code any...} and {@code first...} helpers, and every
   * {@link FlixelKeyboardListener} registered with {@link Flixel#input}. An injected key is never hidden by
   * {@link #block(int)}, so a tool that hides keys from the game (the debugger's free camera) does not swallow the
   * keys another tool presses. Calling it again for a key in the same state does nothing.
   *
   * <p>"Just" detection works like it does for a real key: the press is "just pressed" until the frame ends, so a
   * tool must release the key in a later frame than it pressed it. The debugger's input panel takes care of that.
   *
   * @param key The key to press or release (for example {@link FlixelKey#SPACE}). Invalid codes are ignored.
   * @param down {@code true} to press, {@code false} to release.
   */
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

  /**
   * Delivers a typed character to every keyboard listener, the way text typed on a keyboard arrives.
   *
   * <p>Text boxes receive characters through {@link FlixelKeyboardListener#keyTyped(char)}, not through key
   * presses, so this is how a tool "types" into them.
   *
   * @param character The character to type.
   */
  public void injectTyped(char character) {
    if (Flixel.input instanceof FlixelBaseInputDevice device) {
      device.injectKeyTyped(character);
    }
  }

  /**
   * Releases every key that was pressed with {@link #injectKey(int, boolean)}.
   *
   * <p>A tool calls this when it goes away, so a key it held down does not stay stuck.
   */
  public void releaseInjected() {
    releasing.clear();
    for (FlixelIntSet.IntSetIterator it = injectedKeys.iterator(); it.hasNext;) {
      releasing.add(it.next());
    }
    for (int i = 0, n = releasing.getSize(); i < n; i++) {
      injectKey(releasing.get(i), false);
    }
  }

  /**
   * Returns whether a tool is holding a key down through {@link #injectKey(int, boolean)}.
   *
   * @param key The key to check.
   * @return {@code true} while the injected press has not been released.
   */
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

  /**
   * Resets internal state (e.g. clears pressed key tracking).
   * Does not change {@link #enabled}.
   */
  public void reset() {
    injectedKeys.clear();
    currentPressedKeys.clear();
    previousPressedKeys.clear();
    pressedOrder.clear();
  }

  /**
   * Verifies if the provided {@link FlixelKey} code is valid.
   *
   * @param key {@link FlixelKey} to check.
   * @return If the keycode is valid.
   */
  public boolean isValidKeycode(int key) {
    return key >= 0 && key <= FlixelKey.MAX_KEYCODE;
  }
}
