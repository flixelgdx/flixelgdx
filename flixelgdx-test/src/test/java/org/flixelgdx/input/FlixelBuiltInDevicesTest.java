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

import org.flixelgdx.Flixel;
import org.flixelgdx.collections.FlixelIntArray;
import org.flixelgdx.input.keyboard.FlixelDefaultKeyInputManager;
import org.flixelgdx.input.keyboard.FlixelKey;
import org.flixelgdx.input.keyboard.FlixelNoopKeyInputManager;
import org.flixelgdx.input.mouse.FlixelDefaultMouseInputManager;
import org.flixelgdx.input.mouse.FlixelMouseButton;
import org.flixelgdx.input.mouse.FlixelNoopMouseInputManager;
import org.flixelgdx.manager.FlixelManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelBuiltInDevicesTest {

  private PolledDevice device;

  @BeforeEach
  void setUp() {
    device = new PolledDevice();
    Flixel.input = device;
  }

  @Test
  void keyboardIsADeviceWithNamedKeys() {
    FlixelDefaultKeyInputManager keys = new FlixelDefaultKeyInputManager();
    assertEquals("flixel.keys", keys.getName());
    assertEquals(FlixelKey.MAX_KEYCODE + 1, keys.getButtonCount());
    assertEquals(FlixelManager.ORDER_KEYS, keys.getOrder());
    assertEquals("SPACE", keys.getButtonName(FlixelKey.SPACE));
    assertEquals(FlixelKey.SPACE, keys.findButton("SPACE"));
    assertNull(keys.getButtonName(-5));
  }

  @Test
  void aKeyTappedInsideOneFrameIsStillSeen() {
    FlixelDefaultKeyInputManager keys = new FlixelDefaultKeyInputManager();
    keys.keyDown(FlixelKey.Z);
    keys.keyUp(FlixelKey.Z);

    assertFalse(keys.pressed(FlixelKey.Z));
    assertTrue(keys.justPressed(FlixelKey.Z));
    assertTrue(keys.justReleased(FlixelKey.Z));
    assertEquals(FlixelKey.Z, keys.firstJustPressed());

    keys.endFrame();
    assertFalse(keys.justPressed(FlixelKey.Z));
    assertEquals(FlixelKey.NONE, keys.firstJustPressed());
  }

  @Test
  void keyboardTellsButtonListeners() {
    FlixelDefaultKeyInputManager keys = new FlixelDefaultKeyInputManager();
    Recorder recorder = new Recorder();
    keys.addButtonListener(recorder);

    keys.keyDown(FlixelKey.A);
    keys.injectButton(FlixelKey.B, true);
    keys.keyUp(FlixelKey.A);

    assertEquals(3, recorder.codes.getSize());
    assertEquals(FlixelKey.A, recorder.codes.get(0));
    assertEquals(FlixelKey.B, recorder.codes.get(1));
    assertEquals(-FlixelKey.A - 1, recorder.codes.get(2));
  }

  @Test
  void injectingAKeyReleaseThatWasNotInjectedDoesNothing() {
    FlixelDefaultKeyInputManager keys = new FlixelDefaultKeyInputManager();
    keys.keyDown(FlixelKey.A);
    keys.injectKey(FlixelKey.A, false);
    assertTrue(keys.pressed(FlixelKey.A));
  }

  @Test
  void mouseIsADeviceWithNamedButtons() {
    FlixelDefaultMouseInputManager mouse = new FlixelDefaultMouseInputManager();
    assertEquals("flixel.mouse", mouse.getName());
    assertEquals(FlixelMouseButton.COUNT, mouse.getButtonCount());
    assertEquals(FlixelManager.ORDER_MOUSE, mouse.getOrder());
    assertEquals("RIGHT", mouse.getButtonName(FlixelMouseButton.RIGHT));
    assertEquals(FlixelMouseButton.FORWARD, mouse.findButton("FORWARD"));
  }

  @Test
  void mouseButtonNamesCoverEveryButton() {
    assertEquals("LEFT", FlixelMouseButton.toString(FlixelMouseButton.LEFT));
    assertEquals("MIDDLE", FlixelMouseButton.toString(FlixelMouseButton.MIDDLE));
    assertEquals("BACK", FlixelMouseButton.toString(FlixelMouseButton.BACK));
    assertNull(FlixelMouseButton.toString(FlixelMouseButton.COUNT));
  }

  @Test
  void mouseTellsButtonListenersWhenItPolls() {
    FlixelDefaultMouseInputManager mouse = new FlixelDefaultMouseInputManager();
    Recorder recorder = new Recorder();
    mouse.addButtonListener(recorder);

    device.buttons[FlixelMouseButton.LEFT] = true;
    mouse.update();
    mouse.update();
    device.buttons[FlixelMouseButton.LEFT] = false;
    mouse.update();

    assertEquals(2, recorder.codes.getSize());
    assertEquals(FlixelMouseButton.LEFT, recorder.codes.get(0));
    assertEquals(-FlixelMouseButton.LEFT - 1, recorder.codes.get(1));
  }

  @Test
  void anInjectedMouseButtonStaysHeldWhileTheHardwareIsUp() {
    FlixelDefaultMouseInputManager mouse = new FlixelDefaultMouseInputManager();
    mouse.injectButton(FlixelMouseButton.RIGHT, true);
    mouse.update();
    assertTrue(mouse.pressed(FlixelMouseButton.RIGHT));
    mouse.releaseInjected();
    mouse.update();
    assertFalse(mouse.pressed(FlixelMouseButton.RIGHT));
  }

  @Test
  void noOpManagersAreEmptyDevices() {
    Recorder recorder = new Recorder();
    FlixelNoopKeyInputManager.INSTANCE.addButtonListener(recorder);
    FlixelNoopKeyInputManager.INSTANCE.removeButtonListener(recorder);
    FlixelNoopKeyInputManager.INSTANCE.addAxisListener(recorder);
    FlixelNoopKeyInputManager.INSTANCE.removeAxisListener(recorder);
    FlixelNoopMouseInputManager.INSTANCE.addButtonListener(recorder);
    FlixelNoopMouseInputManager.INSTANCE.removeButtonListener(recorder);
    FlixelNoopMouseInputManager.INSTANCE.addAxisListener(recorder);
    FlixelNoopMouseInputManager.INSTANCE.removeAxisListener(recorder);
    FlixelNoopKeyInputManager.INSTANCE.injectButton(FlixelKey.A, true);

    assertFalse(FlixelNoopKeyInputManager.INSTANCE.pressed(FlixelKey.A));
    assertEquals(0, FlixelNoopMouseInputManager.INSTANCE.getAxisCount());
    assertEquals(0f, FlixelNoopMouseInputManager.INSTANCE.getAxis(0));
    assertTrue(FlixelNoopMouseInputManager.INSTANCE.isConnected());
    assertEquals(0, recorder.codes.getSize());
  }

  private static final class Recorder implements FlixelButtonListener, FlixelAxisListener {

    private final FlixelIntArray codes = new FlixelIntArray();

    @Override
    public void buttonDown(FlixelDeviceInputManager device, int code) {
      codes.add(code);
    }

    @Override
    public void buttonUp(FlixelDeviceInputManager device, int code) {
      codes.add(-code - 1);
    }

    @Override
    public void axisMoved(FlixelDeviceInputManager device, int code, float value) {
      codes.add(code);
    }
  }

  private static final class PolledDevice extends FlixelBaseInputDevice {

    private final boolean[] buttons = new boolean[FlixelMouseButton.COUNT];

    @Override
    public boolean isButtonPressed(int button) {
      return button >= 0 && button < buttons.length && buttons[button];
    }
  }
}
