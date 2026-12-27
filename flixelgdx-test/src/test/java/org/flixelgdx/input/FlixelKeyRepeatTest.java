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
import org.flixelgdx.input.keyboard.FlixelKey;
import org.flixelgdx.input.keyboard.FlixelKeyInputManager;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelKeyRepeatTest {

  @Test
  void repeatedKeysReachOnlyButtonRepeatedInOrder() {
    FlixelKeyInputManager keys = new FlixelKeyInputManager();
    RecordingListener listener = new RecordingListener();
    keys.addListener(listener);

    keys.setButton(FlixelKey.BACKSPACE, true);
    keys.repeatButton(FlixelKey.BACKSPACE);
    keys.repeatButton(FlixelKey.BACKSPACE);
    keys.setButton(FlixelKey.BACKSPACE, false);

    assertEquals(4, listener.events.getSize());
    assertEquals(1, listener.events.get(0));
    assertEquals(2, listener.events.get(1));
    assertEquals(2, listener.events.get(2));
    assertEquals(3, listener.events.get(3));
    assertEquals(FlixelKey.BACKSPACE, listener.lastCode);
  }

  @Test
  void aReleasedKeyDoesNotRepeat() {
    FlixelKeyInputManager keys = new FlixelKeyInputManager();
    RecordingListener listener = new RecordingListener();
    keys.addListener(listener);
    keys.repeatButton(FlixelKey.BACKSPACE);
    assertEquals(0, listener.events.getSize());
  }

  @Test
  void repeatingDoesNotAffectJustPressed() {
    FlixelKeyInputManager keys = new FlixelKeyInputManager();
    keys.setButton(FlixelKey.BACKSPACE, true);
    assertTrue(keys.justPressed(FlixelKey.BACKSPACE));
    keys.endFrame();
    assertFalse(keys.justPressed(FlixelKey.BACKSPACE));

    keys.repeatButton(FlixelKey.BACKSPACE);
    assertFalse(keys.justPressed(FlixelKey.BACKSPACE));
    assertTrue(keys.pressed(FlixelKey.BACKSPACE));

    keys.setButton(FlixelKey.BACKSPACE, false);
    assertFalse(keys.pressed(FlixelKey.BACKSPACE));
  }

  private static final class RecordingListener implements FlixelInputListener {

    private final FlixelIntArray events = new FlixelIntArray();
    private int lastCode;

    @Override
    public void buttonDown(@NotNull FlixelInputDevice device, int code) {
      events.add(1);
      lastCode = code;
    }

    @Override
    public void buttonRepeated(@NotNull FlixelInputDevice device, int code) {
      events.add(2);
      lastCode = code;
    }

    @Override
    public void buttonUp(@NotNull FlixelInputDevice device, int code) {
      events.add(3);
      lastCode = code;
    }
  }
}
