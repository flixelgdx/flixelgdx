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

/**
 * An echo: repeats the audio after a delay, each repeat a little quieter than the last.
 *
 * <p>Picture shouting in a canyon. The delay is how long the shout takes to come back, and the
 * feedback is how much of each echo bounces back again: 0 gives a single echo, and values near 1 make
 * echoes that fade very slowly.
 *
 * <pre>{@code
 * // A cave: echoes a third of a second apart that fade out.
 * Flixel.sound.getSfxGroup().addEffect(new FlixelDelayEffect(0.33f, 0.5f));
 * }</pre>
 *
 * <p>The effect starts with a {@link #getMix() mix} of 0.5, so the original sound and its echoes are
 * equally loud. The longest delay is fixed when the effect is created, because the backend reserves
 * memory for it up front; {@link #setDelay(float)} can change the delay freely up to that length.
 */
public class FlixelDelayEffect extends FlixelAudioEffect {

  /** The longest delay reserved when none is given, in seconds, unless the starting delay is longer. */
  public static final float DEFAULT_MAX_DELAY = 2f;

  /** The longest delay an effect can reserve, in seconds. */
  public static final float MAX_DELAY_LIMIT = 60f;

  /** The highest feedback allowed. Anything at or above 1 would make the echoes grow forever. */
  public static final float MAX_FEEDBACK = 0.95f;

  private final float maxDelay;

  private float delay;
  private float feedback;

  /**
   * Creates an echo that can be lengthened up to {@link #DEFAULT_MAX_DELAY} seconds, or up to
   * {@code delay} if that is longer.
   *
   * @param delay The time between echoes, in seconds.
   * @param feedback How much of each echo comes back again, from 0 to {@link #MAX_FEEDBACK}.
   */
  public FlixelDelayEffect(float delay, float feedback) {
    this(delay, feedback, Math.max(DEFAULT_MAX_DELAY, delay));
  }

  /**
   * Creates an echo.
   *
   * @param delay The time between echoes, in seconds.
   * @param feedback How much of each echo comes back again, from 0 to {@link #MAX_FEEDBACK}.
   * @param maxDelay The longest delay this effect will ever need, in seconds, up to
   *     {@link #MAX_DELAY_LIMIT}. Longer delays need more memory.
   */
  public FlixelDelayEffect(float delay, float feedback, float maxDelay) {
    this.maxDelay = Math.max(0.01f, Math.min(MAX_DELAY_LIMIT, maxDelay));
    this.delay = clampDelay(delay);
    this.feedback = clampFeedback(feedback);
    setMix(0.5f);
  }

  /**
   * Sets the time between echoes.
   *
   * @param delay The delay in seconds, clamped to 0 and {@link #getMaxDelay()}.
   * @return {@code this} for chaining.
   */
  public FlixelDelayEffect setDelay(float delay) {
    this.delay = clampDelay(delay);
    changed();
    return this;
  }

  /**
   * Sets how much of each echo comes back again.
   *
   * @param feedback The feedback, clamped to 0 and {@link #MAX_FEEDBACK}.
   * @return {@code this} for chaining.
   */
  public FlixelDelayEffect setFeedback(float feedback) {
    this.feedback = clampFeedback(feedback);
    changed();
    return this;
  }

  private float clampDelay(float seconds) {
    return Math.max(0f, Math.min(maxDelay, seconds));
  }

  private static float clampFeedback(float feedback) {
    return Math.max(0f, Math.min(MAX_FEEDBACK, feedback));
  }

  public float getDelay() {
    return delay;
  }

  public float getFeedback() {
    return feedback;
  }

  public float getMaxDelay() {
    return maxDelay;
  }
}
