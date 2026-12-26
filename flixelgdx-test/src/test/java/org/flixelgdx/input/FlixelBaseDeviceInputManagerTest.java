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

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.input.action.FlixelAnalogBinding;
import org.flixelgdx.input.action.FlixelDigitalBinding;
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.math.FlixelVector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelBaseDeviceInputManagerTest {

  @Test
  void constructorChecksItsArguments() {
    assertThrows(NullPointerException.class, () -> new TestDevice(null, 1, 0, 0));
    assertThrows(IllegalArgumentException.class, () -> new TestDevice("pad", 0, 0, 0));
    assertThrows(IllegalArgumentException.class, () -> new TestDevice("pad", 1, -1, 0));
    assertThrows(IllegalArgumentException.class, () -> new TestDevice("pad", 1, 0, -1));
  }

  @Test
  void reportsItsShape() {
    TestDevice device = new TestDevice("pad", 4, 2, 0);
    assertEquals("pad", device.getName());
    assertEquals(4, device.getButtonCount());
    assertEquals(2, device.getAxisCount());
    assertEquals(FlixelManager.ORDER_DEVICES, device.getOrder());
    assertTrue(device.isConnected());
    assertNull(device.getQueue());
    assertSame(device.getButtons(), device.getButtons());
    assertEquals(2, device.getAxes().getCount());
  }

  @Test
  void polledButtonsHaveFrameEdges() {
    TestDevice device = new TestDevice("pad", 4, 0, 0);
    device.held[1] = true;
    device.update();
    assertTrue(device.pressed(1));
    assertTrue(device.justPressed(1));

    device.endFrame();
    device.update();
    assertFalse(device.justPressed(1));

    device.held[1] = false;
    device.endFrame();
    device.update();
    assertTrue(device.justReleased(1));
    assertFalse(device.pressed(1));
  }

  @Test
  void listenersHearOnlyChanges() {
    TestDevice device = new TestDevice("pad", 4, 1, 0);
    Recorder recorder = new Recorder();
    device.addButtonListener(recorder);
    device.addButtonListener(recorder);
    device.addAxisListener(recorder);

    device.press(2, true);
    device.press(2, true);
    device.press(2, false);
    device.move(0, 0.5f);
    device.move(0, 0.5f);

    assertEquals("down 2,up 2,axis 0 0.5", recorder.joined());
    assertSame(device, recorder.lastDevice);

    device.removeButtonListener(recorder);
    device.removeAxisListener(recorder);
    device.press(3, true);
    device.move(0, 1f);
    assertEquals(3, recorder.events.getSize());
  }

  @Test
  void disabledDeviceReportsNothingButKeepsTracking() {
    TestDevice device = new TestDevice("pad", 2, 1, 0);
    device.press(0, true);
    device.move(0, 1f);
    device.setEnabled(false);
    assertFalse(device.isEnabled());
    assertFalse(device.pressed(0));
    assertFalse(device.justPressed(0));
    assertFalse(device.justReleased(0));
    assertEquals(0f, device.getAxis(0));

    device.setEnabled(true);
    assertTrue(device.pressed(0));
    assertEquals(1f, device.getAxis(0));
  }

  @Test
  void disconnectedDeviceReportsNothing() {
    TestDevice device = new TestDevice("pad", 2, 1, 0);
    device.press(0, true);
    device.move(0, 1f);
    device.connected = false;
    assertFalse(device.pressed(0));
    assertEquals(0f, device.getAxis(0));
  }

  @Test
  void injectedButtonSurvivesHardwareReleaseUntilReleased() {
    TestDevice device = new TestDevice("pad", 3, 0, 0);
    device.getButtons().block(1);
    device.injectButton(1, true);
    assertTrue(device.isInjected(1));
    assertTrue(device.pressed(1));

    device.update();
    assertTrue(device.pressed(1));

    device.releaseInjected();
    assertFalse(device.isInjected(1));
    assertFalse(device.getButtons().rawPressed(1));
  }

  @Test
  void injectingAnUnheldReleaseOrABadCodeDoesNothing() {
    TestDevice device = new TestDevice("pad", 2, 0, 0);
    device.press(0, true);
    device.injectButton(0, false);
    assertTrue(device.pressed(0));
    device.injectButton(5, true);
    assertFalse(device.isInjected(5));
    device.releaseInjected();
    assertTrue(device.pressed(0));
  }

  @Test
  void injectedAxisReachesTheGame() {
    TestDevice device = new TestDevice("pad", 1, 1, 0);
    device.injectAxis(0, -0.75f);
    assertEquals(-0.75f, device.getAxis(0));
  }

  @Test
  void postedChangesWaitForTheNextUpdate() {
    TestDevice device = new TestDevice("pad", 4, 1, 8);
    assertTrue(device.post(3, true));
    assertTrue(device.postValue(0, 0.25f));
    assertFalse(device.pressed(3));

    device.update();
    assertTrue(device.pressed(3));
    assertEquals(0.25f, device.getAxis(0));
  }

  @Test
  void postingWithoutAQueueThrows() {
    TestDevice device = new TestDevice("pad", 1, 1, 0);
    assertThrows(IllegalStateException.class, () -> device.post(0, true));
    assertThrows(IllegalStateException.class, () -> device.postValue(0, 1f));
  }

  @Test
  void postingFromAnotherThreadArrivesInOrder() throws InterruptedException {
    TestDevice device = new TestDevice("pad", 2, 0, 64);
    Recorder recorder = new Recorder();
    device.addButtonListener(recorder);
    Thread writer = new Thread(() -> {
      device.post(0, true);
      device.post(0, false);
      device.post(1, true);
    });
    writer.start();
    writer.join();

    device.update();
    assertEquals("down 0,up 0,down 1", recorder.joined());
  }

  @Test
  void resetClearsEverything() {
    TestDevice device = new TestDevice("pad", 2, 1, 4);
    device.press(0, true);
    device.move(0, 1f);
    device.post(1, true);
    device.reset();
    device.update();
    assertFalse(device.pressed(0));
    assertFalse(device.pressed(1));
    assertEquals(0f, device.getAxis(0));
  }

  @Test
  void findButtonUsesButtonNames() {
    TestDevice device = new TestDevice("pad", 3, 0, 0);
    assertEquals(2, device.findButton("button2"));
    assertEquals(-1, device.findButton("missing"));
    assertNull(device.getAxisName(0));
  }

  @Test
  void bindingsReadAnyDevice() {
    TestDevice device = new TestDevice("pad", 2, 2, 0);
    FlixelDigitalBinding fire = FlixelDigitalBinding.button(device, 1);
    FlixelAnalogBinding horizontal = FlixelAnalogBinding.axisX(device, 0);
    FlixelAnalogBinding vertical = FlixelAnalogBinding.axisY(device, 1);
    FlixelVector out = new FlixelVector();

    assertFalse(fire.evaluate());
    device.press(1, true);
    device.move(0, 0.5f);
    device.move(1, -1f);
    horizontal.accumulate(out);
    vertical.accumulate(out);

    assertTrue(fire.evaluate());
    assertEquals(0.5f, out.x);
    assertEquals(-1f, out.y);
    assertThrows(NullPointerException.class, () -> FlixelDigitalBinding.button(null, 0));
    assertThrows(NullPointerException.class, () -> FlixelAnalogBinding.axisX(null, 0));
    assertThrows(NullPointerException.class, () -> FlixelAnalogBinding.axisY(null, 0));
  }

  private static final class TestDevice extends FlixelBaseDeviceInputManager {

    private final boolean[] held;

    private boolean connected = true;
    private boolean polling;

    private TestDevice(String name, int buttons, int axes, int queue) {
      super(name, buttons, axes, queue);
      held = new boolean[Math.max(buttons, 0)];
      polling = queue == 0;
    }

    @Override
    protected void poll() {
      if (!polling) {
        return;
      }
      for (int i = 0; i < held.length; i++) {
        setButton(i, held[i]);
      }
    }

    private void press(int code, boolean down) {
      held[code] = down;
      setButton(code, down);
    }

    private void move(int code, float value) {
      setAxis(code, value);
    }

    private boolean post(int code, boolean down) {
      return postButton(code, down);
    }

    private boolean postValue(int code, float value) {
      return postAxis(code, value);
    }

    @Override
    public String getButtonName(int code) {
      return "button" + code;
    }

    @Override
    public boolean isConnected() {
      return connected;
    }
  }

  private static final class Recorder implements FlixelButtonListener, FlixelAxisListener {

    private final FlixelArray<String> events = new FlixelArray<>();

    private FlixelDeviceInputManager lastDevice;

    @Override
    public void buttonDown(FlixelDeviceInputManager device, int code) {
      lastDevice = device;
      events.add("down " + code);
    }

    @Override
    public void buttonUp(FlixelDeviceInputManager device, int code) {
      lastDevice = device;
      events.add("up " + code);
    }

    @Override
    public void axisMoved(FlixelDeviceInputManager device, int code, float value) {
      lastDevice = device;
      events.add("axis " + code + " " + value);
    }

    private String joined() {
      StringBuilder out = new StringBuilder();
      for (int i = 0; i < events.getSize(); i++) {
        if (i > 0) {
          out.append(',');
        }
        out.append(events.get(i));
      }
      return out.toString();
    }
  }
}
