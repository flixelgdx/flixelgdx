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
import org.flixelgdx.input.FlixelInputDevice;
import org.flixelgdx.input.FlixelInputListener;
import org.flixelgdx.input.FlixelInputs;
import org.jetbrains.annotations.Nullable;

/**
 * The keyboard, reached through {@link Flixel#keys Flixel.keys}, as one {@link FlixelInputDevice}
 * whose buttons are the {@link FlixelKey} codes.
 *
 * <p>Think of it as the game's view of the keyboard: every frame it can tell you which keys are
 * held, which went down this frame, and which came back up. The platform reports each key the
 * moment it changes, through {@link #setButton(int, boolean)}, and the keyboard keeps the rest.
 * Before the game starts, {@code Flixel.keys} already holds a keyboard that nothing has pressed, so
 * reading it early never crashes.
 *
 * <p>Pass {@link FlixelKey#ANY} to {@link #pressed(int)}, {@link #justPressed(int)}, or
 * {@link #justReleased(int)} to ask about every key at once. {@link FlixelKey#NONE} is what the
 * {@code first} methods return when no key matches.
 *
 * <p>To read typed text instead of keys, add a {@link FlixelInputListener} and implement
 * {@link FlixelInputListener#textTyped(FlixelInputDevice, char)}; call
 * {@link FlixelInputs#startTextInput()} while a text box has focus so platforms that need it send
 * text at all. A held key also calls
 * {@link FlixelInputListener#buttonRepeated(FlixelInputDevice, int)} at the system's repeat rate.
 *
 * <p>Example:
 *
 * <pre>{@code
 * if (Flixel.keys.pressed(FlixelKey.LEFT)) {
 *   player.velocity.x = -200f;
 * }
 * if (Flixel.keys.justPressed(FlixelKey.SPACE)) {
 *   player.jump();
 * }
 * }</pre>
 *
 * <p>Subclass it when you need to change how the keyboard behaves, for example to feed recorded
 * input back into a replay.
 */
public class FlixelKeyInputManager extends FlixelInputDevice {

  /** The name of the keyboard device. */
  public static final String NAME = "flixel.keys";

  /** Creates a keyboard with every key released. */
  public FlixelKeyInputManager() {
    super(NAME, FlixelKey.MAX_KEYCODE + 1);
  }

  /**
   * Returns the readable name of a key, such as {@code "SPACE"}.
   *
   * @param code The {@link FlixelKey} code.
   * @return The key's name, or {@code null} for a code that no key uses.
   */
  @Nullable
  @Override
  public String getButtonName(int code) {
    if (!isValid(code)) {
      return null;
    }
    String name = FlixelKey.toString(code);
    return "UNKNOWN".equals(name) ? null : name;
  }

  /**
   * The keyboard updates first among the input devices.
   *
   * @return {@link #ORDER_KEYS}.
   */
  @Override
  public int getOrder() {
    return ORDER_KEYS;
  }
}
