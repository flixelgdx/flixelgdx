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
 * A band-pass filter: lets a band of frequencies around a center through and fades out everything
 * above and below it.
 *
 * <p>It makes audio sound like it comes through a walkie-talkie or an old telephone. A higher Q makes
 * the band narrower.
 *
 * <pre>{@code
 * FlixelSound radio = Flixel.sound.play(Flixel.files.internal("voice/report.ogg"));
 * radio.addEffect(new FlixelBandPassEffect(1500f, 2f));
 * }</pre>
 */
public class FlixelBandPassEffect extends FlixelAudioEffect {

  /** The Q used when none is given. */
  public static final float DEFAULT_Q = 1f;

  private float frequency;
  private float q;

  /**
   * Creates the filter with a Q of {@link #DEFAULT_Q}.
   *
   * @param frequency The center frequency in hertz.
   */
  public FlixelBandPassEffect(float frequency) {
    this(frequency, DEFAULT_Q);
  }

  /**
   * Creates the filter.
   *
   * @param frequency The center frequency in hertz.
   * @param q How narrow the band is. Higher values pass a narrower band.
   */
  public FlixelBandPassEffect(float frequency, float q) {
    this.frequency = clampFrequency(frequency);
    this.q = clampQ(q);
  }

  /**
   * Sets the center frequency.
   *
   * @param frequency The frequency in hertz, clamped to {@link #MIN_FREQUENCY} and {@link #MAX_FREQUENCY}.
   * @return {@code this} for chaining.
   */
  public FlixelBandPassEffect setFrequency(float frequency) {
    this.frequency = clampFrequency(frequency);
    changed();
    return this;
  }

  /**
   * Sets how narrow the band is.
   *
   * @param q The quality factor, clamped to {@link #MIN_Q} and {@link #MAX_Q}.
   * @return {@code this} for chaining.
   */
  public FlixelBandPassEffect setQ(float q) {
    this.q = clampQ(q);
    changed();
    return this;
  }

  public float getFrequency() {
    return frequency;
  }

  public float getQ() {
    return q;
  }
}
