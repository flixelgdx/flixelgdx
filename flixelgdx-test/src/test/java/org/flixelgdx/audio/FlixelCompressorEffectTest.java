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

class FlixelCompressorEffectTest {

  @Test
  void theDefaultsMatchTheWebAudioApi() {
    FlixelCompressorEffect compressor = new FlixelCompressorEffect();
    assertEquals(-24f, compressor.getThreshold());
    assertEquals(30f, compressor.getKnee());
    assertEquals(12f, compressor.getRatio());
    assertEquals(0.003f, compressor.getAttack());
    assertEquals(0.25f, compressor.getRelease());
    assertEquals(1f, compressor.getMix());
  }

  @Test
  void everySettingIsClamped() {
    FlixelCompressorEffect compressor = new FlixelCompressorEffect(10f, 50f);
    assertEquals(0f, compressor.getThreshold());
    assertEquals(20f, compressor.getRatio());
    compressor.setThreshold(-500f).setRatio(0.5f).setKnee(99f).setAttack(-1f).setRelease(5f);
    assertEquals(-100f, compressor.getThreshold());
    assertEquals(1f, compressor.getRatio());
    assertEquals(40f, compressor.getKnee());
    assertEquals(0f, compressor.getAttack());
    assertEquals(1f, compressor.getRelease());
    compressor.setKnee(-1f).setAttack(0.5f).setRelease(0.1f).setThreshold(-12f).setRatio(4f);
    assertEquals(0f, compressor.getKnee());
    assertEquals(0.5f, compressor.getAttack());
    assertEquals(0.1f, compressor.getRelease());
    assertEquals(-12f, compressor.getThreshold());
    assertEquals(4f, compressor.getRatio());
  }
}
