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
import org.flixelgdx.input.FlixelDeviceInputManager;
import org.flixelgdx.input.FlixelKeyboardListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Keyboard input manager, reached through {@link Flixel#keys Flixel.keys}.
 *
 * <p>Think of it as the game's view of the keyboard: every frame it can tell you which keys are
 * held, which went down this frame, and which came back up. Until the game starts,
 * {@code Flixel.keys} holds {@link FlixelNoopKeyInputManager}, which reports every key as released,
 * so reading it early never crashes. When the game starts, it is replaced with a
 * {@link FlixelDefaultKeyInputManager}.
 *
 * <p>Example:
 * <pre>{@code
 * if (Flixel.keys.pressed(FlixelKey.LEFT)) {
 *   player.velocity.x = -200f;
 * }
 * if (Flixel.keys.justPressed(FlixelKey.SPACE)) {
 *   player.jump();
 * }
 * }</pre>
 *
 * <p>Write your own implementation only when you need to replace how the keyboard is read, for
 * example to feed recorded input back into a replay.
 */
public interface FlixelKeyInputManager extends FlixelDeviceInputManager, FlixelKeyboardListener {

  @Override
  default int getOrder() {
    return ORDER_KEYS;
  }

  @NotNull
  @Override
  default String getName() {
    return "flixel.keys";
  }

  /**
   * Returns whether the given key is currently held down.
   *
   * @param key The key to check if it is pressed (for example {@link FlixelKey#A}).
   * @return {@code true} if the key is pressed and input is enabled.
   */
  boolean pressed(int key);

  /**
   * Returns whether the given key is currently held down, even when the key is {@linkplain #block(int) blocked}.
   *
   * <p>This is for tools that take keys away from the game (the debugger's free camera, for example) and
   * still need to read them. Game code should use {@link #pressed(int)}.
   *
   * @param key The key to check.
   * @return {@code true} if the key is pressed and input is enabled.
   */
  boolean rawPressed(int key);

  /**
   * Returns whether the given key was just pressed this frame.
   *
   * @param key The key to check.
   * @return {@code true} if the key was just pressed and input is enabled.
   */
  boolean justPressed(int key);

  /**
   * Returns whether the given key was just pressed this frame, even when the key is
   * {@linkplain #block(int) blocked}.
   *
   * @param key The key to check.
   * @return {@code true} if the key was just pressed and input is enabled.
   * @see #rawPressed(int)
   */
  boolean rawJustPressed(int key);

  /**
   * Returns whether the given key was just released this frame.
   *
   * @param key The key to check.
   * @return {@code true} if the key was pressed last frame and is not pressed now, and input is
   *     enabled.
   */
  boolean justReleased(int key);

  /**
   * Returns whether the given key was just released this frame, even when the key is
   * {@linkplain #block(int) blocked}.
   *
   * @param key The key to check.
   * @return {@code true} if the key was pressed last frame and is not pressed now, and input is enabled.
   * @see #rawPressed(int)
   */
  boolean rawJustReleased(int key);

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param k1 The first key code to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  default boolean anyPressed(int k1) {
    return isEnabled() && pressed(k1);
  }

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param keys The keys to check. {@code null} counts as no keys.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  default boolean anyPressed(int... keys) {
    if (!isEnabled() || keys == null) {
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
  default boolean anyPressed(int k1, int k2) {
    return isEnabled() && (pressed(k1) || pressed(k2));
  }

  /**
   * Returns whether at least one of the given keys is currently pressed.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @return {@code true} if any key in the given list is pressed and input is enabled.
   */
  default boolean anyPressed(int k1, int k2, int k3) {
    return isEnabled() && (pressed(k1) || pressed(k2) || pressed(k3));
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
  default boolean anyPressed(int k1, int k2, int k3, int k4) {
    return isEnabled() && (pressed(k1) || pressed(k2) || pressed(k3) || pressed(k4));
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
  default boolean anyPressed(int k1, int k2, int k3, int k4, int k5) {
    return isEnabled() && (pressed(k1) || pressed(k2) || pressed(k3) || pressed(k4) || pressed(k5));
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
  default boolean anyPressed(int k1, int k2, int k3, int k4, int k5, int k6) {
    return isEnabled() && (pressed(k1) || pressed(k2) || pressed(k3) || pressed(k4) || pressed(k5) || pressed(k6));
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param k1 The first key code to check.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  default boolean anyJustPressed(int k1) {
    return isEnabled() && justPressed(k1);
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param keys The keys to check. {@code null} counts as no keys.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  default boolean anyJustPressed(int... keys) {
    if (!isEnabled() || keys == null) {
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
  default boolean anyJustPressed(int k1, int k2) {
    return isEnabled() && (justPressed(k1) || justPressed(k2));
  }

  /**
   * Returns whether at least one of the given keys was just pressed this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @return {@code true} if any key in the given list was just pressed and input is enabled.
   */
  default boolean anyJustPressed(int k1, int k2, int k3) {
    return isEnabled() && (justPressed(k1) || justPressed(k2) || justPressed(k3));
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
  default boolean anyJustPressed(int k1, int k2, int k3, int k4) {
    return isEnabled() && (justPressed(k1) || justPressed(k2) || justPressed(k3) || justPressed(k4));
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
  default boolean anyJustPressed(int k1, int k2, int k3, int k4, int k5) {
    return isEnabled() && (justPressed(k1) || justPressed(k2) || justPressed(k3) || justPressed(k4) || justPressed(k5));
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
  default boolean anyJustPressed(int k1, int k2, int k3, int k4, int k5, int k6) {
    return isEnabled() && (justPressed(k1) || justPressed(k2) || justPressed(k3) || justPressed(k4) || justPressed(k5)
        || justPressed(k6));
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param k1 The first key code to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  default boolean anyJustReleased(int k1) {
    return isEnabled() && justReleased(k1);
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param keys The keys to check. {@code null} counts as no keys.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  default boolean anyJustReleased(int... keys) {
    if (!isEnabled() || keys == null) {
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
  default boolean anyJustReleased(int k1, int k2) {
    return isEnabled() && (justReleased(k1) || justReleased(k2));
  }

  /**
   * Returns whether at least one of the given keys was just released this frame.
   *
   * @param k1 The first key code to check.
   * @param k2 The second key code to check.
   * @param k3 The third key code to check.
   * @return {@code true} if any key in the given list was just released and input is enabled.
   */
  default boolean anyJustReleased(int k1, int k2, int k3) {
    return isEnabled() && (justReleased(k1) || justReleased(k2) || justReleased(k3));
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
  default boolean anyJustReleased(int k1, int k2, int k3, int k4) {
    return isEnabled() && (justReleased(k1) || justReleased(k2) || justReleased(k3) || justReleased(k4));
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
  default boolean anyJustReleased(int k1, int k2, int k3, int k4, int k5) {
    return isEnabled()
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
  default boolean anyJustReleased(int k1, int k2, int k3, int k4, int k5, int k6) {
    return isEnabled() && (justReleased(k1) || justReleased(k2) || justReleased(k3) || justReleased(k4)
        || justReleased(k5) || justReleased(k6));
  }

  /**
   * Returns the key that was pressed first (chronologically) among those currently held.
   *
   * @return The first pressed key code, or {@link FlixelKey#NONE} if none is held.
   */
  int firstPressed();

  /**
   * Returns the first key that was just pressed this frame.
   *
   * @return The first just-pressed key code, or {@link FlixelKey#NONE} if none.
   */
  int firstJustPressed();

  /**
   * Returns the first key that was just released this frame.
   *
   * @return The first just-released key code, or {@link FlixelKey#NONE} if none.
   */
  int firstJustReleased();

  /**
   * Hides a key from the game until {@link #unblock(int)} is called.
   *
   * <p>A blocked key reads as released from {@link #pressed(int)}, {@link #justPressed(int)},
   * {@link #justReleased(int)}, and the {@code any...} and {@code first...} helpers. The {@code raw...}
   * methods still see it. Blocking is meant for tools, so a tool that blocks a key must unblock it again.
   *
   * @param key The key to hide. Invalid codes are ignored.
   */
  void block(int key);

  /**
   * Shows a key to the game again.
   *
   * @param key The key to show.
   */
  void unblock(int key);

  /** Shows every blocked key to the game again. */
  void unblockAll();

  /**
   * Returns whether a key is hidden from the game.
   *
   * @param key The key to check.
   * @return {@code true} if the key was blocked with {@link #block(int)} and is not being injected.
   */
  boolean isBlocked(int key);

  /**
   * Presses or releases a key on behalf of a tool, so the game sees it exactly like a real key.
   *
   * <p>The key shows up in every read: {@link #pressed(int)}, {@link #rawPressed(int)}, {@link #justPressed(int)},
   * {@link #justReleased(int)}, the {@code any...} and {@code first...} helpers, and every
   * {@link FlixelKeyboardListener} registered with {@link Flixel#inputs}. An injected key is never hidden by
   * {@link #block(int)}, so a tool that hides keys from the game (the debugger's free camera) does not swallow the
   * keys another tool presses. Calling it again for a key in the same state does nothing.
   *
   * <p>"Just" detection works like it does for a real key: the press is "just pressed" until the frame ends, so a
   * tool must release the key in a later frame than it pressed it. The debugger's input panel takes care of that.
   *
   * @param key The key to press or release (for example {@link FlixelKey#SPACE}). Invalid codes are ignored.
   * @param down {@code true} to press, {@code false} to release.
   */
  void injectKey(int key, boolean down);

  /**
   * Delivers a typed character to every keyboard listener, the way text typed on a keyboard arrives.
   *
   * <p>Text boxes receive characters through {@link FlixelKeyboardListener#keyTyped(char)}, not through key
   * presses, so this is how a tool "types" into them. It reaches the listeners of {@link Flixel#inputs} when that
   * device supports injection.
   *
   * @param character The character to type.
   */
  void injectTyped(char character);

  /**
   * Releases every key that was pressed with {@link #injectKey(int, boolean)}.
   *
   * <p>A tool calls this when it goes away, so a key it held down does not stay stuck.
   */
  void releaseInjected();

  /**
   * Returns whether a tool is holding a key down through {@link #injectKey(int, boolean)}.
   *
   * @param key The key to check.
   * @return {@code true} while the injected press has not been released.
   */
  boolean isInjected(int key);

  /**
   * Clears all pressed and injected key tracking.
   *
   * <p>It does not change whether input is {@linkplain #isEnabled() enabled}, and blocked keys stay blocked.
   */
  @Override
  void reset();

  /**
   * Returns whether the given key code is one this manager understands.
   *
   * @param key The key code to check.
   * @return {@code true} if {@code key} is between {@code 0} and {@link FlixelKey#MAX_KEYCODE}, inclusive.
   */
  default boolean isValidKeycode(int key) {
    return key >= 0 && key <= FlixelKey.MAX_KEYCODE;
  }

  /**
   * Returns how many key codes the keyboard has, as a device: one per code from {@code 0} to
   * {@link FlixelKey#MAX_KEYCODE}.
   *
   * @return {@link FlixelKey#MAX_KEYCODE} plus one.
   */
  @Override
  default int getButtonCount() {
    return FlixelKey.MAX_KEYCODE + 1;
  }

  /**
   * Returns a key's name, as {@link FlixelKey#toString(int)} gives it.
   *
   * @param code The key code.
   * @return The name, for example {@code "SPACE"}, or {@code null} for a code with no name.
   */
  @Nullable
  @Override
  default String getButtonName(int code) {
    if (!isValidKeycode(code)) {
      return null;
    }
    String name = FlixelKey.toString(code);
    return "UNKNOWN".equals(name) ? null : name;
  }

  /**
   * Presses or releases a key on the player's behalf. This is the same as {@link #injectKey(int, boolean)}.
   *
   * @param code The key code.
   * @param down {@code true} to press, {@code false} to release.
   */
  @Override
  default void injectButton(int code, boolean down) {
    injectKey(code, down);
  }

  /**
   * Returns whether keyboard input is read at all.
   *
   * @return {@code true} if key checks can report pressed keys; when {@code false}, every check reports released.
   */
  boolean isEnabled();

  /**
   * Turns keyboard input on or off.
   *
   * <p>While it is off, every key check reports the key as released, which is handy for cutscenes or a
   * text box that should not move the player.
   *
   * @param enabled {@code true} to read keys, {@code false} to ignore them.
   */
  void setEnabled(boolean enabled);
}
