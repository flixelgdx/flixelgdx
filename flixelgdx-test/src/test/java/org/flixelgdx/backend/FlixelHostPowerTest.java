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
package org.flixelgdx.backend;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

class FlixelHostPowerTest {

  @Test
  void noopHostReportsUnknownBatteryLevel() {
    assertEquals(-1, FlixelNoopHostIntegration.INSTANCE.getBatteryLevel());
  }

  @Test
  void noopHostReportsUnknownBatteryState() {
    assertSame(FlixelBatteryState.UNKNOWN, FlixelNoopHostIntegration.INSTANCE.getBatteryState());
  }

  @Test
  void noopHostReportsPowerSaveOff() {
    assertFalse(FlixelNoopHostIntegration.INSTANCE.isPowerSaveMode());
  }

  @Test
  void noopHostReportsUnknownThermalState() {
    assertSame(FlixelThermalState.UNKNOWN, FlixelNoopHostIntegration.INSTANCE.getThermalState());
  }

  @Test
  void thermalStatesRunFromCoolestToHottest() {
    assertEquals(0, FlixelThermalState.UNKNOWN.ordinal());
    assertEquals(1, FlixelThermalState.NOMINAL.ordinal());
    assertEquals(2, FlixelThermalState.FAIR.ordinal());
    assertEquals(3, FlixelThermalState.SERIOUS.ordinal());
    assertEquals(4, FlixelThermalState.CRITICAL.ordinal());
  }
}
