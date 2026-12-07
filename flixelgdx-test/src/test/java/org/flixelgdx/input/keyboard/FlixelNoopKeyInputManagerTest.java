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

import org.flixelgdx.manager.FlixelManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelNoopKeyInputManagerTest {

  private final FlixelKeyInputManager keys = FlixelNoopKeyInputManager.INSTANCE;

  @Test
  void everyKeyReadsAsReleasedEvenAfterInput() {
    keys.keyDown(FlixelKey.A);
    keys.injectKey(FlixelKey.B, true);
    keys.update();
    keys.endFrame();
    assertFalse(keys.pressed(FlixelKey.A));
    assertFalse(keys.pressed(FlixelKey.ANY));
    assertFalse(keys.rawPressed(FlixelKey.B));
    assertFalse(keys.justPressed(FlixelKey.A));
    assertFalse(keys.rawJustPressed(FlixelKey.A));
    assertFalse(keys.justReleased(FlixelKey.A));
    assertFalse(keys.rawJustReleased(FlixelKey.A));
    assertFalse(keys.anyPressed(FlixelKey.A, FlixelKey.B));
    assertFalse(keys.anyJustPressed(FlixelKey.A, FlixelKey.B));
    assertFalse(keys.anyJustReleased(FlixelKey.A, FlixelKey.B));
    assertFalse(keys.isInjected(FlixelKey.B));
  }

  @Test
  void firstHelpersReturnNone() {
    assertEquals(FlixelKey.NONE, keys.firstPressed());
    assertEquals(FlixelKey.NONE, keys.firstJustPressed());
    assertEquals(FlixelKey.NONE, keys.firstJustReleased());
  }

  @Test
  void blockingIsIgnored() {
    keys.block(FlixelKey.A);
    assertFalse(keys.isBlocked(FlixelKey.A));
    keys.unblock(FlixelKey.A);
    keys.unblockAll();
    keys.injectTyped('x');
    keys.releaseInjected();
    keys.reset();
    assertFalse(keys.isBlocked(FlixelKey.A));
  }

  @Test
  void itStaysDisabled() {
    assertFalse(keys.isEnabled());
    keys.setEnabled(true);
    assertFalse(keys.isEnabled());
  }

  @Test
  void itKeepsTheKeyboardSlotAndStillValidatesKeycodes() {
    assertEquals(FlixelManager.ORDER_KEYS, keys.getOrder());
    assertEquals("flixel.keys", keys.getName());
    assertTrue(keys.isValidKeycode(FlixelKey.A));
    assertFalse(keys.isValidKeycode(-5));
    assertFalse(keys.isValidKeycode(FlixelKey.MAX_KEYCODE + 1));
  }
}
