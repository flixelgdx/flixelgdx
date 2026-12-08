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
package org.flixelgdx.audio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FlixelReverbEffectTest {

  @Test
  void aNewReverbHasTheDefaults() {
    FlixelReverbEffect reverb = new FlixelReverbEffect(0.6f);
    assertEquals(0.6f, reverb.getRoomSize());
    assertEquals(FlixelReverbEffect.DEFAULT_DAMPING, reverb.getDamping());
    assertEquals(1f, reverb.getWidth());
    assertEquals(0.35f, reverb.getMix());
  }

  @Test
  void everySettingIsClampedToZeroAndOne() {
    FlixelReverbEffect reverb = new FlixelReverbEffect(2f, -1f);
    assertEquals(1f, reverb.getRoomSize());
    assertEquals(0f, reverb.getDamping());
    reverb.setRoomSize(-3f).setDamping(4f).setWidth(9f);
    assertEquals(0f, reverb.getRoomSize());
    assertEquals(1f, reverb.getDamping());
    assertEquals(1f, reverb.getWidth());
    reverb.setWidth(-1f);
    assertEquals(0f, reverb.getWidth());
    reverb.setRoomSize(0.3f).setDamping(0.7f).setWidth(0.5f);
    assertEquals(0.3f, reverb.getRoomSize());
    assertEquals(0.7f, reverb.getDamping());
    assertEquals(0.5f, reverb.getWidth());
  }
}
