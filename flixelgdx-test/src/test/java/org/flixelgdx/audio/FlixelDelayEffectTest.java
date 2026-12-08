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

class FlixelDelayEffectTest {

  @Test
  void aNewDelayHasAnEvenMixAndTheDefaultMaximum() {
    FlixelDelayEffect delay = new FlixelDelayEffect(0.3f, 0.5f);
    assertEquals(0.3f, delay.getDelay());
    assertEquals(0.5f, delay.getFeedback());
    assertEquals(0.5f, delay.getMix());
    assertEquals(FlixelDelayEffect.DEFAULT_MAX_DELAY, delay.getMaxDelay());
  }

  @Test
  void aLongStartingDelayRaisesTheMaximum() {
    FlixelDelayEffect delay = new FlixelDelayEffect(5f, 0.2f);
    assertEquals(5f, delay.getMaxDelay());
    assertEquals(5f, delay.getDelay());
  }

  @Test
  void theMaximumIsLimited() {
    assertEquals(FlixelDelayEffect.MAX_DELAY_LIMIT, new FlixelDelayEffect(1f, 0f, 500f).getMaxDelay());
    assertEquals(0.01f, new FlixelDelayEffect(0f, 0f, 0f).getMaxDelay());
  }

  @Test
  void theDelayStaysWithinTheMaximum() {
    FlixelDelayEffect delay = new FlixelDelayEffect(0.5f, 0.5f, 1f);
    delay.setDelay(3f);
    assertEquals(1f, delay.getDelay());
    delay.setDelay(-1f);
    assertEquals(0f, delay.getDelay());
    assertEquals(1f, new FlixelDelayEffect(4f, 0f, 1f).getDelay());
  }

  @Test
  void theFeedbackNeverReachesOne() {
    FlixelDelayEffect delay = new FlixelDelayEffect(0.5f, 2f);
    assertEquals(FlixelDelayEffect.MAX_FEEDBACK, delay.getFeedback());
    delay.setFeedback(-1f);
    assertEquals(0f, delay.getFeedback());
    delay.setFeedback(0.7f);
    assertEquals(0.7f, delay.getFeedback());
  }
}
