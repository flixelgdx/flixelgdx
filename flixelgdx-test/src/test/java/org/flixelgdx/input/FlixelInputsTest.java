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
import org.flixelgdx.input.gamepad.FlixelGamepadInputManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelInputsTest {

  @Test
  void builtInDevicesComeFirst() {
    FlixelInputs inputs = Flixel.inputs;
    assertEquals(2 + FlixelGamepadInputManager.MAX_GAMEPADS, FlixelDefaultInputs.BUILT_IN_DEVICES);
    assertEquals(FlixelDefaultInputs.BUILT_IN_DEVICES, inputs.getDeviceCount());
    assertSame(Flixel.keys, inputs.getDevice(0));
    assertSame(Flixel.mouse, inputs.getDevice(1));
    assertSame(Flixel.gamepads.ensureDevice(0), inputs.getDevice(2));
    assertSame(Flixel.keys, inputs.get("flixel.keys"));
    assertSame(Flixel.gamepads.ensureDevice(3), inputs.get("flixel.gamepad3"));
    assertNull(inputs.get("missing"));
    assertNull(inputs.get(null));
    assertThrows(IndexOutOfBoundsException.class, () -> inputs.getDevice(-1));
    assertThrows(IndexOutOfBoundsException.class, () -> inputs.getDevice(inputs.getDeviceCount()));
  }

  @Test
  void addedDevicesAreListedFoundAndUpdated() {
    Pad pad = Flixel.inputs.add(new Pad("pad"));
    assertEquals(FlixelDefaultInputs.BUILT_IN_DEVICES + 1, Flixel.inputs.getDeviceCount());
    assertSame(pad, Flixel.inputs.getDevice(FlixelDefaultInputs.BUILT_IN_DEVICES));
    assertSame(pad, Flixel.inputs.get("pad"));
    assertTrue(Flixel.managers.contains(pad));
    assertSame(pad, Flixel.inputs.add(pad));
    assertEquals(FlixelDefaultInputs.BUILT_IN_DEVICES + 1, Flixel.inputs.getDeviceCount());
  }

  @Test
  void namesMustBeUnique() {
    Flixel.inputs.add(new Pad("pad"));
    assertThrows(IllegalArgumentException.class, () -> Flixel.inputs.add(new Pad("pad")));
    assertThrows(IllegalArgumentException.class, () -> Flixel.inputs.add(new Pad("flixel.keys")));
    assertThrows(NullPointerException.class, () -> Flixel.inputs.add(null));
  }

  @Test
  void removeTakesOnlyAddedDevices() {
    Pad pad = Flixel.inputs.add(new Pad("pad"));
    assertFalse(Flixel.inputs.remove(Flixel.keys));
    assertFalse(Flixel.inputs.remove(null));
    assertTrue(Flixel.inputs.remove(pad));
    assertFalse(Flixel.managers.contains(pad));
    assertNull(Flixel.inputs.get("pad"));
    assertFalse(Flixel.inputs.remove(pad));
  }

  @Test
  void sharedListenersHearEveryDevice() {
    Pad pad = Flixel.inputs.add(new Pad("pad"));
    FlixelIntArray events = new FlixelIntArray();
    FlixelButtonListener buttons = new FlixelButtonListener() {
      @Override
      public void buttonDown(FlixelDeviceInputManager device, int code) {
        events.add(device == pad ? code : 1000 + code);
      }

      @Override
      public void buttonUp(FlixelDeviceInputManager device, int code) {
        events.add(-code - 1);
      }
    };
    FlixelAxisListener axes = (device, code, value) -> events.add(500 + code);
    Flixel.inputs.addButtonListener(buttons);
    Flixel.inputs.addButtonListener(buttons);
    Flixel.inputs.addAxisListener(axes);
    Flixel.inputs.addAxisListener(axes);

    pad.press(2, true);
    pad.press(2, false);
    pad.move(0, 1f);

    assertEquals(3, events.getSize());
    assertEquals(2, events.get(0));
    assertEquals(-3, events.get(1));
    assertEquals(500, events.get(2));

    Flixel.inputs.removeButtonListener(buttons);
    Flixel.inputs.removeAxisListener(axes);
    pad.press(1, true);
    pad.move(0, 0f);
    assertEquals(3, events.getSize());
    assertThrows(NullPointerException.class, () -> Flixel.inputs.addButtonListener(null));
    assertThrows(NullPointerException.class, () -> Flixel.inputs.addAxisListener(null));
  }

  @Test
  void aDefaultInputsWithoutAPlatformReportsNothingPressed() {
    FlixelDefaultInputs inputs = new FlixelDefaultInputs();
    assertFalse(inputs.isKeyPressed(0));
    assertFalse(inputs.isButtonPressed(0));
    assertEquals(0, inputs.getX());
    assertFalse(inputs.hasScreenKeyboard());
  }

  private static final class Pad extends FlixelBaseDeviceInputManager {

    private Pad(String name) {
      super(name, 4, 1);
    }

    private void press(int code, boolean down) {
      setButton(code, down);
    }

    private void move(int code, float value) {
      setAxis(code, value);
    }
  }
}
