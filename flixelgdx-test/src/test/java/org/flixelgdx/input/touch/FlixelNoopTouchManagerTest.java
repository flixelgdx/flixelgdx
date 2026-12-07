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
package org.flixelgdx.input.touch;

import org.flixelgdx.FlixelCamera;
import org.flixelgdx.manager.FlixelManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class FlixelNoopTouchManagerTest {

  private final FlixelTouchManager touches = FlixelNoopTouchManager.INSTANCE;

  @Test
  void noTouchIsEverReported() {
    touches.touched(0, 5, 5);
    touches.injectTouched(1, 5, 5);
    touches.injectTouchDragged(1, 6, 6);
    touches.update();
    touches.endFrame();
    assertFalse(touches.pressed(0));
    assertFalse(touches.justPressed(0));
    assertFalse(touches.justReleased(0));
    assertFalse(touches.anyPressed());
    assertFalse(touches.anyJustPressed());
    assertFalse(touches.anyJustReleased());
    assertEquals(0, touches.count());
    assertFalse(touches.isInjected(1));
    touches.injectTouchReleased(1, 6, 6);
  }

  @Test
  void regionChecksAreAlwaysFalse() {
    assertFalse(touches.touchingWorld(-100f, -100f, 200f, 200f));
    assertFalse(touches.touchingScreen(-100f, -100f, 200f, 200f));
    assertFalse(touches.justTouchedWorld(-100f, -100f, 200f, 200f));
    assertFalse(touches.justTouchedScreen(-100f, -100f, 200f, 200f));
  }

  @Test
  void theListHasIdleSlotsForEveryDefaultPointer() {
    touches.setMaxPointers(2);
    FlixelTouch[] list = touches.getList();
    assertEquals(FlixelTouchManager.DEFAULT_MAX_POINTERS, touches.getMaxPointers());
    assertEquals(FlixelTouchManager.DEFAULT_MAX_POINTERS, list.length);
    assertSame(list, touches.getList());
    for (int i = 0; i < list.length; i++) {
      assertNotNull(list[i]);
      assertEquals(i, list[i].pointer);
      assertFalse(list[i].pressed());
    }
  }

  @Test
  void itStaysDisabledWithTheDefaultCamera() {
    touches.setEnabled(true);
    touches.setWorldCamera(new FlixelCamera(10, 10));
    assertFalse(touches.isEnabled());
    assertNull(touches.getWorldCamera());
    assertEquals(FlixelManager.ORDER_TOUCHES, touches.getOrder());
    assertEquals("flixel.touches", touches.getName());
  }
}
