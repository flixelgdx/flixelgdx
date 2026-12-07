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
package org.flixelgdx.input.action;

import org.flixelgdx.Flixel;
import org.flixelgdx.collections.FlixelList;
import org.flixelgdx.graphics.FlixelDisplayMode;
import org.flixelgdx.graphics.FlixelGraphicsManager;
import org.flixelgdx.input.gamepad.FlixelDefaultGamepadInputManager;
import org.flixelgdx.input.gamepad.FlixelGamepadButton;
import org.flixelgdx.input.gamepad.FlixelNoopGamepadInputManager;
import org.flixelgdx.input.keyboard.FlixelDefaultKeyInputManager;
import org.flixelgdx.input.keyboard.FlixelKey;
import org.flixelgdx.input.keyboard.FlixelNoopKeyInputManager;
import org.flixelgdx.input.mouse.FlixelDefaultMouseInputManager;
import org.flixelgdx.input.mouse.FlixelMouseButton;
import org.flixelgdx.input.mouse.FlixelNoopMouseInputManager;
import org.flixelgdx.input.touch.FlixelDefaultTouchManager;
import org.flixelgdx.input.touch.FlixelNoopTouchManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelDigitalBindingTest {

  @Test
  void bindingsAreFalseWithoutTheirInputManager() {
    Flixel.keys = FlixelNoopKeyInputManager.INSTANCE;
    Flixel.mouse = FlixelNoopMouseInputManager.INSTANCE;
    Flixel.gamepads = FlixelNoopGamepadInputManager.INSTANCE;
    Flixel.touches = FlixelNoopTouchManager.INSTANCE;
    assertFalse(FlixelDigitalBinding.key(FlixelKey.A).evaluate());
    assertFalse(FlixelDigitalBinding.mouseButton(FlixelMouseButton.LEFT).evaluate());
    assertFalse(FlixelDigitalBinding.gamepadButton(0, FlixelGamepadButton.A).evaluate());
    assertFalse(FlixelDigitalBinding.touch(0).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegion(0f, 0f, 1f, 1f).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegionWorld(0f, 0f, 1f, 1f).evaluate());
  }

  @Test
  void disabledManagersAreFalse() {
    Flixel.keys = new FlixelDefaultKeyInputManager();
    Flixel.keys.keyDown(FlixelKey.A);
    Flixel.keys.setEnabled(false);
    Flixel.mouse = new FlixelDefaultMouseInputManager();
    Flixel.mouse.setEnabled(false);
    Flixel.gamepads = new FlixelDefaultGamepadInputManager();
    Flixel.gamepads.setEnabled(false);
    Flixel.touches = new FlixelDefaultTouchManager();
    assertFalse(FlixelDigitalBinding.key(FlixelKey.A).evaluate());
    assertFalse(FlixelDigitalBinding.mouseButton(FlixelMouseButton.LEFT).evaluate());
    assertFalse(FlixelDigitalBinding.gamepadButton(FlixelDigitalBinding.GAMEPAD_SLOT_ANY, FlixelGamepadButton.A)
        .evaluate());
    assertFalse(FlixelDigitalBinding.touch(0).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegion(0f, 0f, 1f, 1f).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegionWorld(0f, 0f, 1f, 1f).evaluate());
  }

  @Test
  void keyMouseAndGamepadBindingsReadTheirManagers() {
    Flixel.keys = new FlixelDefaultKeyInputManager();
    Flixel.keys.keyDown(FlixelKey.A);
    assertTrue(FlixelDigitalBinding.key(FlixelKey.A).evaluate());
    assertFalse(FlixelDigitalBinding.key(FlixelKey.B).evaluate());

    Flixel.mouse = new FlixelDefaultMouseInputManager();
    Flixel.mouse.injectButton(FlixelMouseButton.LEFT, true);
    Flixel.mouse.update();
    assertTrue(FlixelDigitalBinding.mouseButton(FlixelMouseButton.LEFT).evaluate());

    Flixel.gamepads = new FlixelDefaultGamepadInputManager();
    assertFalse(FlixelDigitalBinding.gamepadButton(FlixelDigitalBinding.GAMEPAD_SLOT_ANY, FlixelGamepadButton.A)
        .evaluate());
    assertFalse(FlixelDigitalBinding.gamepadButton(0, FlixelGamepadButton.A).evaluate());
  }

  @Test
  void touchBindingsCheckPointersAndRegions() {
    Flixel.touches = new FlixelDefaultTouchManager(3);
    Flixel.touches.setEnabled(true);
    Flixel.graphics = new Screen(0, 0);
    Flixel.touches.injectTouched(1, 30, 40);
    Flixel.touches.update();
    assertTrue(FlixelDigitalBinding.touch(1).evaluate());
    assertFalse(FlixelDigitalBinding.touch(0).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegion(0f, 0f, 1f, 1f).evaluate(), "no back buffer means no region");

    Flixel.graphics = new Screen(100, 100);
    assertTrue(FlixelDigitalBinding.touchRegion(0.2f, 0.3f, 0.2f, 0.2f).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegion(0.5f, 0.3f, 0.2f, 0.2f).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegion(0.2f, 0.5f, 0.2f, 0.2f).evaluate());
    assertTrue(FlixelDigitalBinding.touchRegionWorld(25f, 35f, 10f, 10f).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegionWorld(35f, 35f, 10f, 10f).evaluate());
    assertFalse(FlixelDigitalBinding.touchRegionWorld(25f, 45f, 10f, 10f).evaluate());
  }

  private record Screen(int w, int h) implements FlixelGraphicsManager {

    @Override
    public FlixelList<FlixelDisplayMode> getDisplayModes() {
      return null;
    }

    @Override
    public int getBackBufferWidth() {
      return w;
    }

    @Override
    public int getBackBufferHeight() {
      return h;
    }
  }
}
