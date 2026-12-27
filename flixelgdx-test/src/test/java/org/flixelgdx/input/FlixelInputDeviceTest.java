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
import org.flixelgdx.manager.FlixelManager;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelInputDeviceTest {

  @Test
  void constructorChecksItsArguments() {
    assertThrows(NullPointerException.class, () -> new Pad(null, 1, 0, 0));
    assertThrows(IllegalArgumentException.class, () -> new Pad("pad", -1, 0, 0));
    assertThrows(IllegalArgumentException.class, () -> new Pad("pad", 1, -1, 0));
    assertThrows(IllegalArgumentException.class, () -> new Pad("pad", 1, 0, -1));
  }

  @Test
  void reportsItsShape() {
    Pad pad = new Pad("pad", 4, 2, 0);
    assertEquals("pad", pad.getName());
    assertEquals(4, pad.getButtonCount());
    assertEquals(2, pad.getAxisCount());
    assertEquals(0, pad.getQueueCapacity());
    assertEquals(FlixelManager.ORDER_DEVICES, pad.getOrder());
    assertFalse(pad.isPausable());
    assertTrue(pad.isConnected());
    assertTrue(pad.canInject());
    assertTrue(pad.isValid(3));
    assertFalse(pad.isValid(4));
    assertFalse(pad.isValid(-1));
    assertTrue(pad.isValidAxis(1));
    assertFalse(pad.isValidAxis(2));
  }

  @Test
  void polledButtonsHaveFrameEdges() {
    Pad pad = new Pad("pad", 4, 0, 0);
    pad.polling = true;
    pad.held[1] = true;
    pad.update(0f);
    assertTrue(pad.pressed(1));
    assertTrue(pad.justPressed(1));
    assertFalse(pad.justReleased(1));

    pad.endFrame();
    pad.update(0f);
    assertTrue(pad.pressed(1));
    assertFalse(pad.justPressed(1));

    pad.held[1] = false;
    pad.endFrame();
    pad.update(0f);
    assertFalse(pad.pressed(1));
    assertTrue(pad.justReleased(1));
  }

  @Test
  void aTapWithinOneFrameCountsAsPressedAndReleased() {
    Pad pad = new Pad("pad", 2, 0, 0);
    assertTrue(pad.setButton(0, true));
    assertTrue(pad.setButton(0, false));
    assertFalse(pad.pressed(0));
    assertTrue(pad.justPressed(0));
    assertTrue(pad.justReleased(0));
    pad.endFrame();
    assertFalse(pad.justPressed(0));
    assertFalse(pad.justReleased(0));
  }

  @Test
  void settingTheSameStateOrABadCodeChangesNothing() {
    Pad pad = new Pad("pad", 2, 0, 0);
    assertFalse(pad.setButton(0, false));
    assertTrue(pad.setButton(0, true));
    assertFalse(pad.setButton(0, true));
    assertFalse(pad.setButton(5, true));
    assertFalse(pad.setButton(-1, true));
    assertFalse(pad.pressed(5));
    assertFalse(pad.rawJustPressed(5));
    assertFalse(pad.rawJustReleased(-1));
  }

  @Test
  void blockingHidesButtonsFromGameCodeButNotRawReads() {
    Pad pad = new Pad("pad", 3, 0, 0);
    pad.setButton(2, true);
    pad.block(2);
    pad.block(2);
    assertTrue(pad.isBlocked(2));
    assertFalse(pad.pressed(2));
    assertFalse(pad.justPressed(2));
    assertTrue(pad.rawPressed(2));
    assertTrue(pad.rawJustPressed(2));
    assertEquals(FlixelInputDevice.NONE, pad.firstPressed());
    pad.unblock(2);
    pad.unblock(2);
    assertTrue(pad.pressed(2));
    pad.block(0);
    pad.block(1);
    pad.unblockAll();
    assertFalse(pad.isBlocked(0));
    assertFalse(pad.isBlocked(1));
    pad.block(9);
    assertFalse(pad.isBlocked(9));
  }

  @Test
  void injectedButtonsIgnoreHardwareReleasesAndShowThroughBlocking() {
    Pad pad = new Pad("pad", 3, 0, 0);
    pad.block(1);
    pad.injectButton(1, true);
    assertTrue(pad.isInjected(1));
    assertTrue(pad.pressed(1));
    assertFalse(pad.setButton(1, false));
    assertTrue(pad.pressed(1));
    pad.injectButton(1, false);
    assertFalse(pad.isInjected(1));
    assertFalse(pad.rawPressed(1));
  }

  @Test
  void injectingAReleaseNeverLetsGoOfARealPress() {
    Pad pad = new Pad("pad", 2, 0, 0);
    pad.setButton(0, true);
    pad.injectButton(0, false);
    assertTrue(pad.pressed(0));
    pad.injectButton(7, true);
    assertFalse(pad.isInjected(7));
  }

  @Test
  void releaseInjectedLetsGoOfEveryInjectedButton() {
    Pad pad = new Pad("pad", 3, 0, 0);
    pad.releaseInjected();
    pad.injectButton(0, true);
    pad.injectButton(0, true);
    pad.injectButton(2, true);
    pad.releaseInjected();
    assertFalse(pad.rawPressed(0));
    assertFalse(pad.rawPressed(2));
    assertFalse(pad.isInjected(0));
  }

  @Test
  void devicesThatRefuseInjectionIgnoreIt() {
    Pad pad = new Pad("pad", 2, 1, 0);
    pad.injectable = false;
    pad.injectButton(0, true);
    pad.injectAxis(0, 1f);
    assertFalse(pad.rawPressed(0));
    assertEquals(0f, pad.getAxis(0));
    pad.injectable = true;
    pad.injectAxis(0, 0.5f);
    assertEquals(0.5f, pad.getAxis(0));
  }

  @Test
  void anyAndFirstHelpersFollowThePressOrder() {
    Pad pad = new Pad("pad", 8, 0, 0);
    assertFalse(pad.pressed(FlixelInputDevice.ANY));
    assertFalse(pad.justPressed(FlixelInputDevice.ANY));
    assertFalse(pad.justReleased(FlixelInputDevice.ANY));
    assertEquals(FlixelInputDevice.NONE, pad.firstPressed());
    assertEquals(FlixelInputDevice.NONE, pad.firstJustPressed());
    assertEquals(FlixelInputDevice.NONE, pad.firstJustReleased());

    assertFalse(pad.rawPressed(FlixelInputDevice.ANY));
    assertFalse(pad.rawJustReleased(FlixelInputDevice.ANY));
    pad.setButton(5, true);
    pad.setButton(2, true);
    assertTrue(pad.rawJustPressed(FlixelInputDevice.ANY));
    assertEquals(5, pad.firstPressed());
    assertEquals(2, pad.firstJustPressed());
    assertTrue(pad.pressed(FlixelInputDevice.ANY));
    assertTrue(pad.anyPressed(2));
    assertTrue(pad.anyPressed(0, 2));
    assertTrue(pad.anyPressed(0, 1, 2));
    assertTrue(pad.anyPressed(0, 1, 3, 5));
    assertTrue(pad.anyPressed(0, 1, 3, 4, 5));
    assertTrue(pad.anyPressed(0, 1, 3, 4, 6, 5));
    assertTrue(pad.anyPressed(new int[] { 0, 5 }));
    assertFalse(pad.anyPressed(0, 1, 3, 4, 6, 7));
    assertFalse(pad.anyPressed(new int[] { 0, 1 }));
    assertTrue(pad.justPressed(FlixelInputDevice.ANY));
    assertTrue(pad.anyJustPressed(2));
    assertTrue(pad.anyJustPressed(0, 2));
    assertTrue(pad.anyJustPressed(0, 1, 2));
    assertTrue(pad.anyJustPressed(0, 1, 3, 2));
    assertTrue(pad.anyJustPressed(0, 1, 3, 4, 2));
    assertTrue(pad.anyJustPressed(0, 1, 3, 4, 6, 2));
    assertTrue(pad.anyJustPressed(new int[] { 2 }));
    assertFalse(pad.anyJustPressed(new int[] { 0 }));

    pad.endFrame();
    pad.setButton(5, false);
    assertEquals(2, pad.firstPressed());
    assertEquals(5, pad.firstJustReleased());
    assertTrue(pad.justReleased(FlixelInputDevice.ANY));
    assertTrue(pad.anyJustReleased(5));
    assertTrue(pad.anyJustReleased(0, 5));
    assertTrue(pad.anyJustReleased(0, 1, 5));
    assertTrue(pad.anyJustReleased(0, 1, 3, 5));
    assertTrue(pad.anyJustReleased(0, 1, 3, 4, 5));
    assertTrue(pad.anyJustReleased(0, 1, 3, 4, 6, 5));
    assertTrue(pad.anyJustReleased(new int[] { 5 }));
    assertFalse(pad.anyJustReleased(new int[] { 2 }));
  }

  @Test
  void axesApplyTheDeadZoneAndTrackDeltas() {
    Pad pad = new Pad("pad", 1, 2, 0);
    pad.setDeadZone(0.2f);
    assertEquals(0.2f, pad.getDeadZone());
    assertFalse(pad.setAxis(0, 0.1f));
    assertEquals(0f, pad.getAxis(0));
    assertEquals(0.1f, pad.getRawAxis(0));
    assertTrue(pad.setAxis(0, 0.5f));
    assertEquals(0.5f, pad.getAxis(0));
    assertEquals(0.5f, pad.getAxisDelta(0));
    pad.endFrame();
    pad.setAxis(0, 0.75f);
    assertEquals(0.25f, pad.getAxisDelta(0));
    assertFalse(pad.setAxis(0, Float.NaN));
    assertFalse(pad.setAxis(0, Float.POSITIVE_INFINITY));
    assertFalse(pad.setAxis(9, 1f));
    assertEquals(0f, pad.getAxis(9));
    assertEquals(0f, pad.getRawAxis(-1));
    assertEquals(0f, pad.getAxisDelta(9));
    pad.setDeadZone(-1f);
    assertEquals(0f, pad.getDeadZone());
    pad.setDeadZone(Float.NaN);
    assertEquals(0f, pad.getDeadZone());
  }

  @Test
  void aDisabledOrDisconnectedDeviceReportsNothing() {
    Pad pad = new Pad("pad", 2, 1, 0);
    pad.setButton(0, true);
    pad.setAxis(0, 1f);
    pad.setEnabled(false);
    assertFalse(pad.isEnabled());
    assertFalse(pad.pressed(0));
    assertFalse(pad.justPressed(0));
    assertFalse(pad.pressed(FlixelInputDevice.ANY));
    assertEquals(FlixelInputDevice.NONE, pad.firstPressed());
    assertEquals(0f, pad.getAxis(0));
    assertEquals(0f, pad.getAxisDelta(0));
    assertFalse(pad.rawPressed(0));
    assertFalse(pad.rawJustPressed(0));
    assertFalse(pad.rawPressed(FlixelInputDevice.ANY));
    pad.setEnabled(true);
    pad.connected = false;
    assertFalse(pad.pressed(0));
    pad.connected = true;
    assertTrue(pad.pressed(0));
  }

  @Test
  void postedEventsApplyOnTheNextUpdate() {
    Pad pad = new Pad("pad", 2, 1, 2);
    assertEquals(2, pad.getQueueCapacity());
    assertTrue(pad.postButton(1, true));
    assertTrue(pad.postAxis(0, 0.5f));
    assertFalse(pad.postButton(0, true));
    assertEquals(1, pad.getDropped());
    assertFalse(pad.rawPressed(1));
    pad.update(0f);
    assertTrue(pad.pressed(1));
    assertEquals(0.5f, pad.getAxis(0));
    assertTrue(pad.postButton(1, false));
    pad.update(0f);
    assertFalse(pad.pressed(1));
  }

  @Test
  void postingWithoutAQueueThrows() {
    Pad pad = new Pad("pad", 1, 1, 0);
    assertThrows(IllegalStateException.class, () -> pad.postButton(0, true));
    assertThrows(IllegalStateException.class, () -> pad.postAxis(0, 1f));
  }

  @Test
  void resetClearsStateAndTheQueueButKeepsBlocking() {
    Pad pad = new Pad("pad", 2, 1, 4);
    pad.setButton(0, true);
    pad.injectButton(1, true);
    pad.setAxis(0, 1f);
    pad.block(0);
    pad.postButton(1, true);
    pad.reset();
    assertFalse(pad.rawPressed(0));
    assertFalse(pad.isInjected(1));
    assertEquals(0f, pad.getRawAxis(0));
    assertTrue(pad.isBlocked(0));
    assertEquals(FlixelInputDevice.NONE, pad.firstPressed());
    pad.update(0f);
    assertFalse(pad.rawPressed(1));
  }

  @Test
  void listenersHearTheDeviceFirstThenTheSharedList() {
    Pad pad = new Pad("pad", 3, 1, 0);
    FlixelIntArray events = new FlixelIntArray();
    FlixelInputListener own = new Recorder(events, 0);
    FlixelInputListener shared = new Recorder(events, 100);
    pad.addListener(own);
    pad.addListener(own);
    Flixel.inputs.addListener(shared);
    Flixel.inputs.addListener(shared);
    try {
      pad.setButton(1, true);
      pad.repeatButton(1);
      pad.repeatButton(2);
      pad.repeatButton(9);
      pad.setButton(1, false);
      pad.setAxis(0, 0.5f);
      pad.typeChar('a');
      int[] expected = { 1, 101, 21, 121, -2, 98, 30, 130, 'a' + 1000, 'a' + 1100 };
      assertEquals(expected.length, events.getSize());
      for (int i = 0; i < expected.length; i++) {
        assertEquals(expected[i], events.get(i), "event " + i);
      }
      pad.removeListener(own);
      Flixel.inputs.removeListener(shared);
      pad.setButton(0, true);
      assertEquals(expected.length, events.getSize());
    } finally {
      Flixel.inputs.removeListener(shared);
    }
    assertThrows(NullPointerException.class, () -> pad.addListener(null));
    assertThrows(NullPointerException.class, () -> Flixel.inputs.addListener(null));
  }

  @Test
  void namesDefaultToTheCode() {
    Pad pad = new Pad("pad", 2, 1, 0);
    assertEquals("1", pad.getButtonName(1));
    assertNull(pad.getButtonName(2));
    assertEquals("0", pad.getAxisName(0));
    assertNull(pad.getAxisName(1));
    assertEquals(1, pad.findButton("1"));
    assertEquals(FlixelInputDevice.NONE, pad.findButton("9"));
    assertEquals(FlixelInputDevice.NONE, pad.findButton(null));
  }

  private static final class Recorder implements FlixelInputListener {

    private final FlixelIntArray events;
    private final int offset;

    private Recorder(FlixelIntArray events, int offset) {
      this.events = events;
      this.offset = offset;
    }

    @Override
    public void buttonDown(@NotNull FlixelInputDevice device, int code) {
      events.add(offset + code);
    }

    @Override
    public void buttonUp(@NotNull FlixelInputDevice device, int code) {
      events.add(offset == 0 ? -code - 1 : 98);
    }

    @Override
    public void buttonRepeated(@NotNull FlixelInputDevice device, int code) {
      events.add(offset + 20 + code);
    }

    @Override
    public void axisMoved(@NotNull FlixelInputDevice device, int code, float value) {
      events.add(offset + 30 + code);
    }

    @Override
    public void textTyped(@NotNull FlixelInputDevice device, char character) {
      events.add(offset + 1000 + character);
    }
  }

  static final class Pad extends FlixelInputDevice {

    final boolean[] held;
    boolean polling;
    boolean connected = true;
    boolean injectable = true;

    Pad(String name, int buttons, int axes, int queue) {
      super(name, buttons, axes, queue);
      held = new boolean[Math.max(buttons, 0)];
    }

    @Override
    protected void poll() {
      if (polling) {
        for (int i = 0; i < held.length; i++) {
          setButton(i, held[i]);
        }
      }
    }

    @Override
    public boolean isConnected() {
      return connected;
    }

    @Override
    public boolean canInject() {
      return injectable;
    }
  }
}
