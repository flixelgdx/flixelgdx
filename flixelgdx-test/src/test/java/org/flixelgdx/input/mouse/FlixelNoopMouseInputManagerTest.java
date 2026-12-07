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
package org.flixelgdx.input.mouse;

import org.flixelgdx.FlixelCamera;
import org.flixelgdx.FlixelObject;
import org.flixelgdx.manager.FlixelManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class FlixelNoopMouseInputManagerTest {

  private final FlixelMouseInputManager mouse = FlixelNoopMouseInputManager.INSTANCE;

  @Test
  void everyButtonReadsAsReleasedEvenAfterInput() {
    mouse.injectButton(FlixelMouseButton.LEFT, true);
    mouse.mouseDown(FlixelMouseButton.LEFT, 5, 5);
    mouse.update();
    mouse.endFrame();
    assertFalse(mouse.pressed(FlixelMouseButton.LEFT));
    assertFalse(mouse.justPressed(FlixelMouseButton.LEFT));
    assertFalse(mouse.justReleased(FlixelMouseButton.LEFT));
    assertFalse(mouse.rawPressed(FlixelMouseButton.LEFT));
    assertFalse(mouse.rawJustPressed(FlixelMouseButton.LEFT));
    assertFalse(mouse.rawJustReleased(FlixelMouseButton.LEFT));
    assertFalse(mouse.isInjected(FlixelMouseButton.LEFT));
  }

  @Test
  void thePointerStaysAtTheOriginAndCannotBeMoved() {
    FlixelCamera cam = new FlixelCamera(100, 100);
    mouse.injectPosition(30, 40);
    mouse.setScreenPosition(10f, 20f);
    mouse.setScreenX(1);
    mouse.setScreenY(2);
    mouse.setWorldX(3f);
    mouse.setWorldX(3f, cam);
    mouse.setWorldY(4f);
    mouse.setWorldY(4f, cam);
    mouse.setWorldPosition(5f, 6f);
    mouse.setWorldPosition(5f, 6f, cam);
    assertFalse(mouse.supportsSetPosition());
    assertEquals(0, mouse.getScreenX());
    assertEquals(0, mouse.getScreenY());
    assertEquals(0f, mouse.getWorldX());
    assertEquals(0f, mouse.getWorldY());
    assertEquals(0f, mouse.getWorldX(cam));
    assertEquals(0f, mouse.getWorldY(cam));
  }

  @Test
  void theWheelNeverScrolls() {
    mouse.scrolled(1f, 2f);
    mouse.injectScroll(1f, 2f);
    assertEquals(0f, mouse.getScrollDeltaX());
    assertEquals(0f, mouse.getScrollDeltaY());
    assertEquals(0f, mouse.getRawScrollDeltaY());
  }

  @Test
  void blockingAndConsumingAreIgnored() {
    mouse.setBlocked(FlixelMouseButton.RIGHT, true);
    mouse.setScrollBlocked(true);
    mouse.consume(FlixelMouseButton.LEFT);
    mouse.releaseInjected();
    assertFalse(mouse.isBlocked(FlixelMouseButton.RIGHT));
    assertFalse(mouse.isScrollBlocked());
  }

  @Test
  void itNeverOverlapsAnything() {
    FlixelObject obj = new FlixelObject(-10f, -10f, 20f, 20f);
    assertFalse(mouse.overlap(obj));
  }

  @Test
  void theCursorAndCameraStayAtTheirDefaults() {
    mouse.setMouseIconManager(new FlixelMouseIconManager() {
      @Override
      public void setCursor(FlixelMouseCursor cursor) {}

      @Override
      public void resetCursor() {}

      @Override
      public boolean supportsCursors() {
        return true;
      }
    });
    mouse.setWorldCamera(new FlixelCamera(10, 10));
    assertSame(FlixelNoopMouseIconManager.INSTANCE, mouse.getIcons());
    assertNull(mouse.getWorldCamera());
  }

  @Test
  void itStaysDisabledAndKeepsTheMouseSlot() {
    mouse.setEnabled(true);
    assertFalse(mouse.isEnabled());
    assertEquals(FlixelManager.ORDER_MOUSE, mouse.getOrder());
    assertEquals("flixel.mouse", mouse.getName());
  }
}
