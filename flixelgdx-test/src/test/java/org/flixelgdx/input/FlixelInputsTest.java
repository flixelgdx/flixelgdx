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
import org.flixelgdx.FlixelHeadlessExtension;
import org.flixelgdx.input.FlixelInputDeviceTest.Pad;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FlixelHeadlessExtension.class)
class FlixelInputsTest {

  @Test
  void builtInDevicesComeFirst() {
    assertEquals(FlixelInputs.BUILT_IN_DEVICES, Flixel.inputs.getDeviceCount());
    assertSame(Flixel.keys, Flixel.inputs.getDevice(0));
    assertSame(Flixel.mouse, Flixel.inputs.getDevice(1));
    assertSame(Flixel.touches, Flixel.inputs.getDevice(2));
    assertSame(Flixel.gamepads.ensureDevice(0), Flixel.inputs.getDevice(3));
    assertSame(Flixel.gamepads.ensureDevice(3), Flixel.inputs.get("flixel.gamepad3"));
    assertSame(Flixel.keys, Flixel.inputs.get("flixel.keys"));
    assertSame(Flixel.mouse, Flixel.inputs.get("flixel.mouse"));
    assertFalse(Flixel.inputs.remove(Flixel.keys));
    assertThrows(IllegalArgumentException.class, () -> Flixel.inputs.add(new Pad("flixel.keys", 1, 0, 0)));
  }

  @Test
  void addedDevicesAreListedFoundAndUpdated() {
    int before = Flixel.inputs.getDeviceCount();
    Pad pad = Flixel.inputs.add(new Pad("pad", 4, 1, 0));
    assertEquals(before + 1, Flixel.inputs.getDeviceCount());
    assertSame(pad, Flixel.inputs.getDevice(before));
    assertSame(pad, Flixel.inputs.get("pad"));
    assertTrue(Flixel.managers.contains(pad));
    assertSame(pad, Flixel.inputs.add(pad));
    assertEquals(before + 1, Flixel.inputs.getDeviceCount());
    assertNull(Flixel.inputs.get("missing"));
    assertNull(Flixel.inputs.get(null));
    assertThrows(IndexOutOfBoundsException.class, () -> Flixel.inputs.getDevice(-1));
    assertThrows(IndexOutOfBoundsException.class, () -> Flixel.inputs.getDevice(Flixel.inputs.getDeviceCount()));
  }

  @Test
  void namesMustBeUnique() {
    Flixel.inputs.add(new Pad("pad", 1, 0, 0));
    assertThrows(IllegalArgumentException.class, () -> Flixel.inputs.add(new Pad("pad", 1, 0, 0)));
    assertThrows(NullPointerException.class, () -> Flixel.inputs.add(null));
  }

  @Test
  void removeTakesOnlyAddedDevices() {
    Pad pad = Flixel.inputs.add(new Pad("pad", 1, 0, 0));
    assertFalse(Flixel.inputs.remove(new Pad("other", 1, 0, 0)));
    assertFalse(Flixel.inputs.remove(null));
    assertTrue(Flixel.inputs.remove(pad));
    assertFalse(Flixel.managers.contains(pad));
    assertNull(Flixel.inputs.get("pad"));
    assertFalse(Flixel.inputs.remove(pad));
  }

  @Test
  void aPlainInputsReportsNothingPressed() {
    FlixelInputs inputs = new FlixelInputs();
    assertFalse(inputs.hasScreenKeyboard());
    assertFalse(inputs.supportsPointerWarp());
    assertFalse(inputs.isTextInputActive());
  }
}
