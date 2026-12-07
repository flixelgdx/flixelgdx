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
package org.flixelgdx.input.gamepad;

import org.flixelgdx.manager.FlixelManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlixelNoopGamepadInputManagerTest {

  private final FlixelGamepadInputManager gamepads = FlixelNoopGamepadInputManager.INSTANCE;

  @Test
  void noGamepadIsEverActive() {
    gamepads.addMappingResolver(g -> null);
    gamepads.removeMappingResolver(g -> null);
    gamepads.update();
    gamepads.endFrame();
    assertEquals(0, gamepads.getNumActiveGamepads());
    assertEquals(-1, gamepads.getFirstActiveGamepadId());
    assertNull(gamepads.getFirstActiveGamepad());
    assertEquals(0, gamepads.getActiveGamepadIds(new int[4]));
    assertEquals(0, gamepads.getActiveGamepads(new FlixelGamepadDevice[4]));
    assertFalse(gamepads.isConnected(0));
    assertNull(gamepads.gamepadAt(0));
    assertNull(gamepads.mappingAt(0));
    assertNull(gamepads.getById(0));
  }

  @Test
  void everyButtonAndAxisReadsAsIdle() {
    assertFalse(gamepads.pressed(0, FlixelGamepadButton.A));
    assertFalse(gamepads.justPressed(0, FlixelGamepadButton.A));
    assertFalse(gamepads.justReleased(0, FlixelGamepadButton.A));
    assertFalse(gamepads.anyPressed(FlixelGamepadButton.A));
    assertFalse(gamepads.anyJustPressed(FlixelGamepadButton.A));
    assertFalse(gamepads.anyJustReleased(FlixelGamepadButton.A));
    assertFalse(gamepads.anyInput());
    assertFalse(gamepads.anyMovedXAxis());
    assertFalse(gamepads.anyMovedYAxis());
    assertSame(FlixelGamepadButton.NONE, gamepads.firstPressed(0));
    assertSame(FlixelGamepadButton.NONE, gamepads.firstJustPressed(0));
    assertSame(FlixelGamepadButton.NONE, gamepads.firstJustReleased(0));
    assertEquals(0f, gamepads.getAxis(0, FlixelGamepadAxis.LEFT_X));
    assertEquals(0f, gamepads.getTriggerL(0));
    assertEquals(0f, gamepads.getTriggerR(0));
    assertSame(FlixelGamepadModel.UNKNOWN, gamepads.getModel(0));
  }

  @Test
  void vibrationIsIgnored() {
    assertFalse(gamepads.canVibrate(0));
    gamepads.vibrate(0, 0.1f);
    gamepads.vibrate(0, 0.5f, 0.1f);
    gamepads.vibrate(0, 0.5f, 0.5f, 0.1f);
    gamepads.stopVibration(0);
  }

  @Test
  void ensuredDevicesAreReusedAndNeverConnected() {
    FlixelGamepadDevice device = gamepads.ensureDevice(1);
    assertSame(device, gamepads.ensureDevice(1));
    assertEquals(1, device.getId());
    assertFalse(device.isConnected());
    assertFalse(device.pressed(FlixelGamepadButton.A));
    assertThrows(IllegalArgumentException.class, () -> gamepads.ensureDevice(-1));
    assertThrows(IllegalArgumentException.class, () -> gamepads.ensureDevice(FlixelGamepadInputManager.MAX_GAMEPADS));
  }

  @Test
  void settingsAreIgnoredButTheProviderIsStillChecked() {
    gamepads.setGlobalDeadZone(0.3f);
    gamepads.setEnabled(true);
    gamepads.setGamepadProvider(FlixelNoopGamepadProvider.INSTANCE);
    assertNull(gamepads.getGlobalDeadZone());
    assertFalse(gamepads.isEnabled());
    assertThrows(NullPointerException.class, () -> gamepads.setGamepadProvider(null));
  }

  @Test
  void theSignalsAreStableAndItKeepsTheGamepadSlot() {
    assertSame(gamepads.getDeviceConnected(), gamepads.getDeviceConnected());
    assertSame(gamepads.getDeviceDisconnected(), gamepads.getDeviceDisconnected());
    assertEquals(FlixelManager.ORDER_GAMEPADS, gamepads.getOrder());
    assertEquals("flixel.gamepads", gamepads.getName());
  }
}
