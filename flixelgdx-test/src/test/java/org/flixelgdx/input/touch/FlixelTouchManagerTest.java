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

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelCamera;
import org.flixelgdx.input.FlixelInputDevice;
import org.flixelgdx.input.FlixelInputListener;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelTouchManagerTest {

  private FlixelTouchManager touches;

  @BeforeEach
  void setUp() {
    touches = new FlixelTouchManager(4);
    touches.setEnabled(true);
  }

  @Test
  void aTouchGoesThroughPressDragAndRelease() {
    touches.touchDown(0, 10, 20);
    FlixelTouch t = touches.getList()[0];
    assertTrue(t.pressed());
    assertTrue(t.justPressed());
    assertTrue(touches.pressed(0));
    assertTrue(touches.justPressed(0));
    assertTrue(touches.anyPressed());
    assertTrue(touches.anyJustPressed());
    assertEquals(1, touches.count());

    touches.endFrame();
    assertFalse(touches.justPressed(0));
    assertFalse(touches.anyJustPressed());
    touches.touchMoved(0, 15, 25);
    assertTrue(t.dragging());
    assertEquals(15, t.screenX);

    touches.touchUp(0, 16, 26);
    assertFalse(t.pressed());
    assertFalse(t.dragging());
    assertTrue(t.justReleased());
    assertTrue(touches.justReleased(0));
    assertTrue(touches.anyJustReleased());
    touches.endFrame();
    assertFalse(touches.anyJustReleased());
    assertFalse(touches.anyPressed());
  }

  @Test
  void aCancelledTouchCountsAsARelease() {
    touches.touchDown(1, 0, 0);
    touches.touchMoved(1, 1, 1);
    touches.touchCancelled(1, 1, 1);
    FlixelTouch t = touches.getList()[1];
    assertFalse(t.pressed());
    assertTrue(t.justCancelled());
    assertTrue(t.justReleased());
    assertTrue(touches.justReleased(1));
    assertFalse(t.dragging());
    touches.endFrame();
    assertFalse(t.justCancelled());
  }

  @Test
  void pointersPastTheLimitAreIgnored() {
    touches.touchDown(9, 1, 1);
    touches.touchMoved(9, 1, 1);
    touches.touchUp(9, 1, 1);
    touches.touchCancelled(9, 1, 1);
    touches.injectTouched(-1, 0, 0);
    touches.injectTouchDragged(9, 0, 0);
    touches.injectTouchReleased(9, 0, 0);
    assertFalse(touches.pressed(9));
    assertFalse(touches.pressed(-1));
    assertFalse(touches.justPressed(9));
    assertFalse(touches.justReleased(-1));
    assertFalse(touches.isInjected(-1));
    assertFalse(touches.isInjected(9));
  }

  @Test
  void aNewManagerStartsDisabled() {
    FlixelTouchManager fresh = new FlixelTouchManager();
    assertFalse(fresh.isEnabled());
    fresh.setEnabled(true);
    assertTrue(fresh.isEnabled());
  }

  @Test
  void aDisabledManagerReportsNothing() {
    touches.touchDown(0, 5, 5);
    touches.setEnabled(false);
    touches.update(0f);
    assertFalse(touches.pressed(0));
    assertFalse(touches.justPressed(0));
    assertFalse(touches.anyPressed());
    assertFalse(touches.anyJustPressed());
    assertFalse(touches.anyJustReleased());
    assertEquals(0, touches.count());
    assertFalse(touches.touchingScreen(100f, 100f, 10f, 10f));
    assertFalse(touches.touchingWorld(100f, 100f, 10f, 10f));
    assertFalse(touches.justTouchedScreen(100f, 100f, 10f, 10f));
    assertFalse(touches.justTouchedWorld(100f, 100f, 10f, 10f));
  }

  @Test
  void regionsMatchScreenAndWorldPositions() {
    touches.injectTouched(0, 50, 60);
    touches.touchDown(1, 500, 500);
    touches.update(0f);
    FlixelTouch t = touches.getList()[0];
    assertEquals(50f, t.worldX, "without a camera world and screen are the same");
    assertTrue(touches.touchingScreen(40f, 50f, 20f, 20f));
    assertTrue(touches.touchingWorld(40f, 50f, 20f, 20f));
    assertTrue(touches.justTouchedScreen(40f, 50f, 20f, 20f));
    assertTrue(touches.justTouchedWorld(40f, 50f, 20f, 20f));
    assertFalse(touches.touchingScreen(100f, 100f, 10f, 10f));
    assertFalse(touches.touchingWorld(100f, 100f, 10f, 10f));
    assertFalse(touches.justTouchedScreen(100f, 100f, 10f, 10f));
    assertFalse(touches.justTouchedWorld(100f, 100f, 10f, 10f));
    assertFalse(touches.touchingScreen(55f, 0f, 10f, 10f));
    assertFalse(touches.touchingWorld(55f, 70f, 10f, 10f));
    assertEquals(500, touches.getList()[1].screenX, "the platform reports the position with the touch");
  }

  @Test
  void aWorldCameraConvertsTouchPositions() {
    FlixelCamera cam = new FlixelCamera(100, 100);
    touches.setWorldCamera(cam);
    assertSame(cam, touches.getWorldCamera());
    touches.injectTouched(0, 10, 10);
    touches.update(0f);
    FlixelTouch t = touches.getList()[0];
    assertEquals(t.getWorldX(cam), t.worldX, 1e-3f);
    assertEquals(t.getWorldY(cam), t.worldY, 1e-3f);
    touches.setWorldCamera(null);
    assertNull(touches.getWorldCamera());

    Flixel.cameras.add(cam);
    touches.update(0f);
    assertEquals(t.getWorldX(cam), t.worldX, 1e-3f, "the first global camera is used by default");
  }

  @Test
  void injectedTouchesReachListenersAndHoldThroughThePlatform() {
    AtomicInteger events = new AtomicInteger();
    touches.addListener(new FlixelInputListener() {
      @Override
      public void buttonDown(@NotNull FlixelInputDevice device, int code) {
        events.incrementAndGet();
      }

      @Override
      public void axisMoved(@NotNull FlixelInputDevice device, int code, float value) {
        events.addAndGet(10);
      }

      @Override
      public void buttonUp(@NotNull FlixelInputDevice device, int code) {
        events.addAndGet(100);
      }
    });
    touches.injectTouched(2, 1, 1);
    assertTrue(touches.isInjected(2));
    touches.touchUp(2, 1, 1);
    assertTrue(touches.pressed(2), "the platform cannot lift an injected finger");
    touches.injectTouchDragged(2, 2, 2);
    assertEquals(2, touches.getList()[2].screenX);
    assertTrue(touches.getList()[2].dragging());
    touches.injectTouchReleased(2, 3, 3);
    assertFalse(touches.isInjected(2));
    assertEquals(1 + 3 * 20 + 100, events.get());
  }

  @Test
  void fingersAreNamedButtonsWithTwoAxesEach() {
    FlixelTouchManager plain = new FlixelTouchManager();
    assertEquals(FlixelTouchManager.DEFAULT_MAX_POINTERS, plain.getMaxPointers());
    assertEquals(FlixelTouchManager.NAME, plain.getName());
    assertEquals(FlixelTouchManager.DEFAULT_MAX_POINTERS * 2, plain.getAxisCount());
    assertEquals(FlixelTouchManager.ORDER_TOUCHES, plain.getOrder());
    assertEquals(4, touches.getMaxPointers());
    assertEquals(3, touches.getList()[3].pointer);
    assertEquals("Finger1", touches.getButtonName(1));
    assertEquals(null, touches.getButtonName(4));
    assertEquals("Finger1Y", touches.getAxisName(FlixelTouchManager.axisY(1)));
    assertEquals("Finger0X", touches.getAxisName(FlixelTouchManager.axisX(0)));
    assertEquals(null, touches.getAxisName(8));
    touches.touchDown(1, 30, 40);
    assertEquals(30f, touches.getAxis(FlixelTouchManager.axisX(1)));
    assertEquals(40f, touches.getAxis(FlixelTouchManager.axisY(1)));
    assertThrows(IllegalArgumentException.class, () -> new FlixelTouchManager(0));
  }

  @Test
  void aTapWithinOneFrameIsSeen() {
    touches.touchDown(0, 1, 1);
    touches.touchUp(0, 1, 1);
    assertTrue(touches.justPressed(0));
    assertTrue(touches.justReleased(0));
    assertTrue(touches.getList()[0].justPressed());
  }

  @Test
  void resetClearsEveryTouch() {
    touches.injectTouched(0, 5, 5);
    touches.update(0f);
    touches.reset();
    FlixelTouch t = touches.getList()[0];
    assertFalse(t.pressed());
    assertEquals(0, t.screenX);
    assertEquals(0f, t.worldX);
    assertFalse(touches.isInjected(0));
  }
}
