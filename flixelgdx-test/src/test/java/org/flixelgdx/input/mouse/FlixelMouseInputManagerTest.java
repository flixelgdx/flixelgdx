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

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelCamera;
import org.flixelgdx.graphics.FlixelViewport;
import org.flixelgdx.input.FlixelInputs;
import org.flixelgdx.math.FlixelVector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelMouseInputManagerTest {

  @Test
  void scrollAccumulatesUntilEndFrame() {
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.scroll(0f, -2f);
    assertEquals(-2f, m.getScrollDeltaY(), 1e-6f);
    m.endFrame();
    assertEquals(0f, m.getScrollDeltaY(), 1e-6f);
  }

  @Test
  void aNewManagerIsEnabledAndUsesTheNoopCursorUntilOneIsSet() {
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    assertTrue(m.isEnabled());
    m.setEnabled(false);
    assertFalse(m.isEnabled());
    assertSame(FlixelNoopMouseIconManager.INSTANCE, m.getIcons());
    FlixelMouseIconManager icons = new FlixelMouseIconManager() {
      @Override
      public void setCursor(FlixelMouseCursor cursor) {}

      @Override
      public void resetCursor() {}

      @Override
      public boolean supportsCursors() {
        return true;
      }
    };
    m.setMouseIconManager(icons);
    assertSame(icons, m.getIcons());
    m.setMouseIconManager(null);
    assertSame(FlixelNoopMouseIconManager.INSTANCE, m.getIcons());
  }

  @Test
  void buttonIndicesAreBounded() {
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.update(0f);
    assertFalse(m.justPressed(-1));
    assertFalse(m.justPressed(99));
  }

  @Test
  void setPositionIsNoOpWhenPlatformCannotWarp() {
    Flixel.inputs = new FlixelInputs();
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.update(0f);
    assertFalse(m.supportsSetPosition());
    m.setScreenPosition(120f, 80f);
    m.setScreenX(5);
    m.setScreenY(6);
    m.setWorldPosition(10f, 10f, null);
    assertEquals(0, m.getScreenX());
    assertEquals(0, m.getScreenY());
  }

  @Test
  void setScreenPositionMovesPointerAndKeepsOtherAxis() {
    WarpableDevice device = new WarpableDevice();
    Flixel.inputs = device;
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.setWorldCamera(null);
    assertTrue(m.supportsSetPosition());
    m.setScreenPosition(100.4f, 50.6f);
    assertEquals(100, m.getScreenX());
    assertEquals(51, m.getScreenY());
    m.setScreenX(7);
    assertEquals(7, m.getScreenX());
    assertEquals(51, m.getScreenY());
    m.setScreenY(9);
    assertEquals(7, m.getScreenX());
    assertEquals(9, m.getScreenY());
    assertEquals(3, device.warps);
  }

  @Test
  void worldPositionIncludesTheCameraScroll() {
    Flixel.inputs = new WarpableDevice();
    FlixelCamera cam = new FlixelCamera(400, 300);
    cam.getViewport().setScreenBounds(0, 0, 400, 300);
    cam.setZoom(2f);
    cam.scrollX = 500f;
    cam.scrollY = 200f;
    cam.applyCameraTransform();
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.setWorldCamera(cam);

    m.setScreenPosition(120f, 60f);

    FlixelVector view = cam.unprojectToView(new FlixelVector(120f, 60f));
    assertEquals(view.x + cam.scrollX + cam.getViewMarginX(), m.getWorldX(), 1e-3f);
    assertEquals(view.y + cam.scrollY + cam.getViewMarginY(), m.getWorldY(), 1e-3f);
    assertEquals(500f + 100f + 60f, m.getWorldX(), 1e-3f);
    assertEquals(m.getWorldX(), m.getWorldX(cam), 1e-6f);
  }

  @Test
  void setWorldPositionPutsThePointerOverThatWorldPoint() {
    Flixel.inputs = new WarpableDevice();
    FlixelCamera cam = new FlixelCamera(400, 300);
    cam.getViewport().setScreenBounds(0, 0, 400, 300);
    cam.scrollX = 1000f;
    cam.scrollY = 50f;
    cam.applyCameraTransform();
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.setWorldCamera(cam);

    m.setWorldPosition(1123f, 0f, cam);
    assertEquals(123, m.getScreenX());
    assertEquals(1123f, m.getWorldX(), 1e-3f);

    m.setWorldX(1300f);
    assertEquals(300, m.getScreenX());
    assertEquals(1300f, m.getWorldX(), 1e-3f);
  }

  @Test
  void positionAndScrollAreAxes() {
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    assertEquals(FlixelMouseInputManager.NAME, m.getName());
    assertEquals(4, m.getAxisCount());
    assertEquals(FlixelMouseButton.COUNT, m.getButtonCount());
    m.moveTo(30, 40);
    assertEquals(30, m.getScreenX());
    assertEquals(40, m.getScreenY());
    assertEquals(30f, m.getAxis(FlixelMouseInputManager.AXIS_X));
    m.scroll(1f, -2f);
    m.scroll(0f, -1f);
    assertEquals(1f, m.getScrollDeltaX());
    assertEquals(-3f, m.getScrollDeltaY());
    assertEquals(-3f, m.getAxis(FlixelMouseInputManager.AXIS_SCROLL_Y));
    m.endFrame();
    assertEquals(0f, m.getScrollDeltaX());
    assertEquals(0f, m.getAxisDelta(FlixelMouseInputManager.AXIS_SCROLL_Y));
    assertEquals("ScrollY", m.getAxisName(FlixelMouseInputManager.AXIS_SCROLL_Y));
    assertEquals(null, m.getAxisName(4));
    assertEquals("Left", m.getButtonName(FlixelMouseButton.LEFT));
    assertEquals(null, m.getButtonName(FlixelMouseButton.COUNT));
    assertEquals(FlixelMouseButton.RIGHT, m.findButton("right"));
    assertEquals(FlixelMouseInputManager.ORDER_MOUSE, m.getOrder());
  }

  @Test
  void anInjectedPointerStaysUntilTheRealMouseMoves() {
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.moveTo(10, 10);
    m.injectPosition(200, 100);
    assertEquals(200, m.getScreenX());
    m.moveTo(10, 10);
    assertEquals(200, m.getScreenX(), "a click at the old spot does not take the pointer back");
    m.moveTo(12, 10);
    assertEquals(12, m.getScreenX());
    m.injectPosition(50, 60);
    m.releaseInjected();
    assertEquals(12, m.getScreenX());
    assertEquals(10, m.getScreenY());
  }

  @Test
  void injectedScrollShowsThroughBlockingButNotRawReads() {
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.setScrollBlocked(true);
    assertTrue(m.isScrollBlocked());
    m.scroll(0f, 2f);
    m.injectScroll(1f, -1f);
    assertEquals(1f, m.getScrollDeltaX());
    assertEquals(-1f, m.getScrollDeltaY());
    assertEquals(2f, m.getRawScrollDeltaY());
    m.setScrollBlocked(false);
    assertEquals(1f, m.getScrollDeltaY());
    m.reset();
    assertEquals(0f, m.getRawScrollDeltaY());
  }

  @Test
  void aMouseThatRefusesInjectionIgnoresIt() {
    FlixelMouseInputManager m = new FlixelMouseInputManager() {
      @Override
      public boolean canInject() {
        return false;
      }
    };
    m.injectPosition(5, 5);
    m.injectScroll(0f, 1f);
    assertEquals(0, m.getScreenX());
    assertEquals(0f, m.getScrollDeltaY());
  }

  @Test
  void worldCoordinatesFollowTheScreenWithoutACamera() {
    Flixel.cameras.clear();
    FlixelMouseInputManager m = new FlixelMouseInputManager();
    m.moveTo(15, 25);
    m.update(0f);
    assertEquals(15f, m.getWorldX());
    assertEquals(25f, m.getWorldY());
  }

  @Test
  void viewportProjectInvertsUnproject() {
    FlixelViewport viewport = new FlixelViewport(640f, 360f);
    viewport.setScreenBounds(20, 10, 1280, 720);
    viewport.setCameraPosition(320f, 180f);
    FlixelVector v = new FlixelVector(123f, 77f);
    viewport.project(v);
    viewport.unproject(v);
    assertEquals(123f, v.x, 1e-3f);
    assertEquals(77f, v.y, 1e-3f);
  }

  private static final class WarpableDevice extends FlixelInputs {

    int warps;

    @Override
    public boolean supportsPointerWarp() {
      return true;
    }

    @Override
    public void warpPointer(int x, int y) {
      warps++;
    }

  }
}
