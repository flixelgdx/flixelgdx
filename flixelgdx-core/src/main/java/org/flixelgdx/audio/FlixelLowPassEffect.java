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
 * A low-pass filter: lets the low frequencies through and fades out the high ones above the cutoff.
 *
 * <p>It makes audio sound muffled, as if heard through a wall or underwater.
 *
 * <pre>{@code
 * // Music heard from the next room.
 * Flixel.sound.getMusicGroup().addEffect(new FlixelLowPassEffect(600f));
 * }</pre>
 *
 * <p>The filter rolls off at 12 dB per octave past the cutoff. Resonance (the filter's Q) adds a
 * bump right at the cutoff; the default of about 0.707 gives a smooth, flat response with no bump.
 */
public class FlixelLowPassEffect extends FlixelAudioEffect {

  /** The resonance that gives a flat response with no bump at the cutoff. */
  public static final float DEFAULT_RESONANCE = 0.7071f;

  private float cutoff;
  private float resonance;

  /**
   * Creates the filter with a flat response.
   *
   * @param cutoff The cutoff frequency in hertz.
   */
  public FlixelLowPassEffect(float cutoff) {
    this(cutoff, DEFAULT_RESONANCE);
  }

  /**
   * Creates the filter.
   *
   * @param cutoff The cutoff frequency in hertz.
   * @param resonance The resonance (Q). Higher values add a sharper bump at the cutoff.
   */
  public FlixelLowPassEffect(float cutoff, float resonance) {
    this.cutoff = clampFrequency(cutoff);
    this.resonance = clampQ(resonance);
  }

  /**
   * Sets the cutoff frequency.
   *
   * @param cutoff The frequency in hertz, clamped to {@link #MIN_FREQUENCY} and {@link #MAX_FREQUENCY}.
   * @return {@code this} for chaining.
   */
  public FlixelLowPassEffect setCutoff(float cutoff) {
    this.cutoff = clampFrequency(cutoff);
    changed();
    return this;
  }

  /**
   * Sets the resonance (Q) at the cutoff.
   *
   * @param resonance The resonance, clamped to {@link #MIN_Q} and {@link #MAX_Q}.
   * @return {@code this} for chaining.
   */
  public FlixelLowPassEffect setResonance(float resonance) {
    this.resonance = clampQ(resonance);
    changed();
    return this;
  }

  public float getCutoff() {
    return cutoff;
  }

  public float getResonance() {
    return resonance;
  }
}
