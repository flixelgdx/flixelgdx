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
import org.flixelgdx.FlixelHeadlessExtension;
import org.flixelgdx.input.FlixelInputDevice;
import org.flixelgdx.input.keyboard.FlixelKey;
import org.flixelgdx.input.keyboard.FlixelKeyInputManager;
import org.flixelgdx.input.mouse.FlixelMouseButton;
import org.flixelgdx.input.mouse.FlixelMouseInputManager;
import org.flixelgdx.math.FlixelVector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(FlixelHeadlessExtension.class)
class FlixelDeviceBindingTest {

  @Test
  void buttonBindingsFireWhileHeldAndForATap() {
    Board board = new Board();
    FlixelDigitalBinding red = FlixelDigitalBinding.button(board, 1);
    assertFalse(red.evaluate());
    board.setButton(1, true);
    assertTrue(red.evaluate());
    board.endFrame();
    board.setButton(1, false);
    assertFalse(red.evaluate());
    board.endFrame();
    board.setButton(1, true);
    board.setButton(1, false);
    assertTrue(red.evaluate());
    board.endFrame();
    assertFalse(red.evaluate());
    assertThrows(NullPointerException.class, () -> FlixelDigitalBinding.button(null, 0));
  }

  @Test
  void axisBindingsAddTheAxisToOneComponent() {
    Board board = new Board();
    board.setAxis(0, 0.25f);
    board.setAxis(1, -0.5f);
    FlixelVector out = new FlixelVector();
    FlixelAnalogBinding.axisX(board, 0).accumulate(out);
    FlixelAnalogBinding.axisY(board, 1).accumulate(out);
    assertEquals(0.25f, out.x);
    assertEquals(-0.5f, out.y);
    assertThrows(NullPointerException.class, () -> FlixelAnalogBinding.axisX(null, 0));
    assertThrows(NullPointerException.class, () -> FlixelAnalogBinding.axisY(null, 0));
  }

  @Test
  void actionsSeeATapOnADevice() {
    Board board = new Board();
    FlixelActionDigital fire = new FlixelActionDigital("fire");
    fire.addBinding("red", FlixelDigitalBinding.button(board, 0));
    board.setButton(0, true);
    board.setButton(0, false);
    fire.updateAction(0f);
    assertTrue(fire.justPressed());
  }

  @Test
  void keyAndMouseBindingsSeeATap() {
    Flixel.keys = new FlixelKeyInputManager();
    Flixel.mouse = new FlixelMouseInputManager();
    Flixel.keys.setButton(FlixelKey.Z, true);
    Flixel.keys.setButton(FlixelKey.Z, false);
    Flixel.mouse.setButton(FlixelMouseButton.LEFT, true);
    Flixel.mouse.setButton(FlixelMouseButton.LEFT, false);
    assertTrue(FlixelDigitalBinding.key(FlixelKey.Z).evaluate());
    assertTrue(FlixelDigitalBinding.mouseButton(FlixelMouseButton.LEFT).evaluate());
    Flixel.keys.endFrame();
    Flixel.mouse.endFrame();
    assertFalse(FlixelDigitalBinding.key(FlixelKey.Z).evaluate());
    assertFalse(FlixelDigitalBinding.mouseButton(FlixelMouseButton.LEFT).evaluate());
  }

  private static final class Board extends FlixelInputDevice {

    private Board() {
      super("test.board", 2, 2);
    }
  }
}
