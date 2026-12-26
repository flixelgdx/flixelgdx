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
package org.flixelgdx.input;

import org.flixelgdx.collections.FlixelIntArray;

import java.util.Arrays;

/**
 * Tracks which buttons of one input device are held, were just pressed, or were just released.
 *
 * <p>Every input device with buttons needs the same bookkeeping: what is held this frame, what was
 * held last frame, which buttons the game must not see, and which ones a tool pressed on the
 * player's behalf. This class does that bookkeeping once, so the keyboard, the mouse, gamepads, and
 * your own devices all behave the same way. Think of it as a scoreboard with one light per button:
 * the device flips lights on and off as the hardware reports changes, and the game reads the board.
 *
 * <p>Buttons are numbered from {@code 0} to {@link #getCount()} minus one. A code outside that range
 * is never pressed, and changing it does nothing, so a device can pass hardware codes through
 * without checking them first.
 *
 * <h2>Frames</h2>
 *
 * <p>Call {@link #set(int, boolean)} whenever a button changes, as often as the hardware reports it,
 * and call {@link #endFrame()} once at the end of every frame. "Just pressed" means the button is
 * held now but was not at the end of the last frame, and "just released" is the opposite.
 *
 * <p>A button that goes down and back up inside one frame is a <em>tap</em>. Without special care
 * the game would never see it, because the button is up both before and after the frame. A tap makes
 * both {@link #justPressed(int)} and {@link #justReleased(int)} return {@code true} for that frame,
 * while {@link #pressed(int)} stays {@code false}, so a quick press of a button is never lost.
 *
 * <h2>Blocking and injecting</h2>
 *
 * <p>A {@linkplain #block(int) blocked} button is hidden from {@link #pressed(int)},
 * {@link #justPressed(int)}, {@link #justReleased(int)}, and the {@code any} and {@code first}
 * helpers. Tools such as the debugger's free camera use this to take a key away from the game while
 * still reading it through the {@code raw} methods. A button marked as
 * {@linkplain #setInjected(int, boolean) injected} was pressed by a tool on the player's behalf, and
 * it is never hidden, so the tool's own presses still reach the game.
 *
 * <p>Example of a device that reads four buttons from its hardware once per frame:
 *
 * <pre>{@code
 * FlixelButtonStates buttons = new FlixelButtonStates(4);
 *
 * // Each frame, before the game updates:
 * for (int i = 0; i < 4; i++) {
 *   buttons.set(i, hardware.isDown(i));
 * }
 *
 * // In game code:
 * if (buttons.justPressed(0)) {
 *   jump();
 * }
 *
 * // At the end of the frame:
 * buttons.endFrame();
 * }</pre>
 *
 * <p>No method allocates, so this is safe to use every frame. It is not thread-safe: use it from the
 * game's main thread only.
 */
public class FlixelButtonStates {

  /** Returned by the {@code first} helpers when no button matches. */
  public static final int NONE = -1;

  private final boolean[] current;
  private final boolean[] previous;
  private final boolean[] tapped;
  private final boolean[] blocked;
  private final boolean[] injected;
  private final FlixelIntArray order = new FlixelIntArray();

  private int blockedCount;
  private int injectedCount;

  /**
   * Creates the states for a device with the given number of buttons, all released.
   *
   * @param count How many buttons the device has. Must be at least {@code 1}.
   * @throws IllegalArgumentException If {@code count} is less than {@code 1}.
   */
  public FlixelButtonStates(int count) {
    if (count < 1) {
      throw new IllegalArgumentException("A device needs at least one button, but count was " + count + ".");
    }
    current = new boolean[count];
    previous = new boolean[count];
    tapped = new boolean[count];
    blocked = new boolean[count];
    injected = new boolean[count];
  }

  /**
   * Records that a button went down or came up.
   *
   * <p>Calling this with the state the button already has does nothing, so a polled device can call
   * it for every button every frame. A release that follows a press in the same frame records a tap
   * (see the class comment).
   *
   * @param code The button.
   * @param down {@code true} when the button is now held, {@code false} when it is now released.
   * @return {@code true} when the button changed, {@code false} when it already had that state or
   *     the code is out of range.
   */
  public boolean set(int code, boolean down) {
    if (!isValid(code) || current[code] == down) {
      return false;
    }
    current[code] = down;
    if (down) {
      order.add(code);
    } else {
      order.removeValue(code);
      if (!previous[code]) {
        tapped[code] = true;
      }
    }
    return true;
  }

  /**
   * Returns whether a button is held and not {@linkplain #isHidden(int) hidden}.
   *
   * @param code The button.
   * @return {@code true} when the button is held and the game may see it.
   */
  public boolean pressed(int code) {
    return rawPressed(code) && !isHidden(code);
  }

  /**
   * Returns whether a button went down this frame, or was tapped, and is not
   * {@linkplain #isHidden(int) hidden}.
   *
   * @param code The button.
   * @return {@code true} when the button was just pressed and the game may see it.
   */
  public boolean justPressed(int code) {
    return rawJustPressed(code) && !isHidden(code);
  }

  /**
   * Returns whether a button came up this frame, or was tapped, and is not
   * {@linkplain #isHidden(int) hidden}.
   *
   * @param code The button.
   * @return {@code true} when the button was just released and the game may see it.
   */
  public boolean justReleased(int code) {
    return rawJustReleased(code) && !isHidden(code);
  }

  /**
   * Returns whether a button is held, even when it is blocked.
   *
   * @param code The button.
   * @return {@code true} when the button is held.
   */
  public boolean rawPressed(int code) {
    return isValid(code) && current[code];
  }

  /**
   * Returns whether a button went down this frame, or was tapped, even when it is blocked.
   *
   * @param code The button.
   * @return {@code true} when the button was just pressed.
   */
  public boolean rawJustPressed(int code) {
    return isValid(code) && ((current[code] && !previous[code]) || tapped[code]);
  }

  /**
   * Returns whether a button came up this frame, or was tapped, even when it is blocked.
   *
   * @param code The button.
   * @return {@code true} when the button was just released.
   */
  public boolean rawJustReleased(int code) {
    return isValid(code) && ((!current[code] && previous[code]) || tapped[code]);
  }

  /**
   * Returns whether any button the game may see is held.
   *
   * @return {@code true} when at least one visible button is held.
   */
  public boolean anyPressed() {
    return firstPressed() != NONE;
  }

  /**
   * Returns whether any button the game may see was just pressed.
   *
   * @return {@code true} when at least one visible button was just pressed.
   */
  public boolean anyJustPressed() {
    return firstJustPressed() != NONE;
  }

  /**
   * Returns whether any button the game may see was just released.
   *
   * @return {@code true} when at least one visible button was just released.
   */
  public boolean anyJustReleased() {
    return firstJustReleased() != NONE;
  }

  /**
   * Returns the visible button that has been held the longest.
   *
   * @return The button that went down first among those still held, or {@link #NONE}.
   */
  public int firstPressed() {
    for (int i = 0, n = order.getSize(); i < n; i++) {
      int code = order.get(i);
      if (!isHidden(code)) {
        return code;
      }
    }
    return NONE;
  }

  /**
   * Returns the lowest visible button that was just pressed.
   *
   * @return The lowest such button, or {@link #NONE}.
   */
  public int firstJustPressed() {
    for (int i = 0; i < current.length; i++) {
      if (justPressed(i)) {
        return i;
      }
    }
    return NONE;
  }

  /**
   * Returns the lowest visible button that was just released.
   *
   * @return The lowest such button, or {@link #NONE}.
   */
  public int firstJustReleased() {
    for (int i = 0; i < current.length; i++) {
      if (justReleased(i)) {
        return i;
      }
    }
    return NONE;
  }

  /**
   * Hides a button from the game until it is {@linkplain #unblock(int) unblocked}. The
   * {@code raw} methods still see it.
   *
   * @param code The button. A code out of range is ignored.
   */
  public void block(int code) {
    if (isValid(code) && !blocked[code]) {
      blocked[code] = true;
      blockedCount++;
    }
  }

  /**
   * Lets the game see a blocked button again.
   *
   * @param code The button. A code out of range is ignored.
   */
  public void unblock(int code) {
    if (isValid(code) && blocked[code]) {
      blocked[code] = false;
      blockedCount--;
    }
  }

  /** Lets the game see every blocked button again. */
  public void unblockAll() {
    Arrays.fill(blocked, false);
    blockedCount = 0;
  }

  /**
   * Returns whether a button is blocked, whether or not it is injected.
   *
   * @param code The button.
   * @return {@code true} when the button is blocked.
   */
  public boolean isBlocked(int code) {
    return blockedCount > 0 && isValid(code) && blocked[code];
  }

  /**
   * Returns whether the game is kept from seeing a button: it is blocked and not injected.
   *
   * @param code The button.
   * @return {@code true} when the button is hidden from the game.
   */
  public boolean isHidden(int code) {
    return isBlocked(code) && !injected[code];
  }

  /**
   * Marks a button as pressed by a tool on the player's behalf, or clears that mark. An injected
   * button is never hidden. This only sets the mark; call {@link #set(int, boolean)} to change
   * whether the button is held.
   *
   * @param code The button. A code out of range is ignored.
   * @param value {@code true} to mark the button as injected, {@code false} to clear the mark.
   */
  public void setInjected(int code, boolean value) {
    if (!isValid(code) || injected[code] == value) {
      return;
    }
    injected[code] = value;
    injectedCount += value ? 1 : -1;
  }

  /**
   * Returns whether a button is marked as injected.
   *
   * @param code The button.
   * @return {@code true} when a tool pressed the button.
   */
  public boolean isInjected(int code) {
    return injectedCount > 0 && isValid(code) && injected[code];
  }

  /**
   * Returns whether any button is marked as injected.
   *
   * @return {@code true} when at least one button is injected.
   */
  public boolean anyInjected() {
    return injectedCount > 0;
  }

  /**
   * Returns whether a code names one of this device's buttons.
   *
   * @param code The code to check.
   * @return {@code true} when {@code code} is between {@code 0} and {@link #getCount()} minus one.
   */
  public boolean isValid(int code) {
    return code >= 0 && code < current.length;
  }

  /**
   * Remembers this frame's buttons for the next frame's "just" checks and forgets this frame's taps.
   * Call it once at the end of every frame.
   */
  public void endFrame() {
    System.arraycopy(current, 0, previous, 0, current.length);
    Arrays.fill(tapped, false);
  }

  /**
   * Releases every button and clears the injected marks, without any "just released" edge. Blocked
   * buttons stay blocked.
   */
  public void clear() {
    Arrays.fill(current, false);
    Arrays.fill(previous, false);
    Arrays.fill(tapped, false);
    Arrays.fill(injected, false);
    injectedCount = 0;
    order.clear();
  }

  /**
   * Returns how many buttons the device has.
   *
   * @return The button count given to the constructor.
   */
  public int getCount() {
    return current.length;
  }
}
