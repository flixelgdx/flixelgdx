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

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * One band of an equalizer: boosts, cuts, or removes the frequencies around a point.
 *
 * <p>Chain a few of these to build a full equalizer, the way a music app's bass and treble controls
 * work:
 *
 * <pre>{@code
 * FlixelSoundGroup music = Flixel.sound.getMusicGroup();
 * music.addEffect(new FlixelEqEffect(FlixelEqEffect.Type.LOW_SHELF, 200f, 6f));   // More bass.
 * music.addEffect(new FlixelEqEffect(FlixelEqEffect.Type.HIGH_SHELF, 4000f, -3f)); // Softer treble.
 * }</pre>
 *
 * <p>What the frequency, gain, and Q do depends on the {@link Type}; see each constant.
 */
public class FlixelEqEffect extends FlixelAudioEffect {

  /** The Q used when none is given. */
  public static final float DEFAULT_Q = 1f;

  @NotNull
  private Type type;

  private float frequency;
  private float gain;
  private float q;

  /**
   * Creates a band with a Q of {@link #DEFAULT_Q}.
   *
   * @param type What the band does.
   * @param frequency The band's frequency in hertz.
   * @param gain The boost (positive) or cut (negative) in decibels. Ignored by {@link Type#NOTCH}.
   */
  public FlixelEqEffect(@NotNull Type type, float frequency, float gain) {
    this(type, frequency, gain, DEFAULT_Q);
  }

  /**
   * Creates a band.
   *
   * @param type What the band does.
   * @param frequency The band's frequency in hertz.
   * @param gain The boost (positive) or cut (negative) in decibels. Ignored by {@link Type#NOTCH}.
   * @param q How narrow the band is. Ignored by the shelves.
   * @throws NullPointerException If {@code type} is {@code null}.
   */
  public FlixelEqEffect(@NotNull Type type, float frequency, float gain, float q) {
    this.type = Objects.requireNonNull(type, "type cannot be null.");
    this.frequency = clampFrequency(frequency);
    this.gain = clampGain(gain);
    this.q = clampQ(q);
  }

  /**
   * Changes what the band does, keeping its frequency, gain, and Q.
   *
   * @param type The new type.
   * @return {@code this} for chaining.
   * @throws NullPointerException If {@code type} is {@code null}.
   */
  public FlixelEqEffect setType(@NotNull Type type) {
    this.type = Objects.requireNonNull(type, "type cannot be null.");
    changed();
    return this;
  }

  /**
   * Sets the band's frequency.
   *
   * @param frequency The frequency in hertz, clamped to {@link #MIN_FREQUENCY} and {@link #MAX_FREQUENCY}.
   * @return {@code this} for chaining.
   */
  public FlixelEqEffect setFrequency(float frequency) {
    this.frequency = clampFrequency(frequency);
    changed();
    return this;
  }

  /**
   * Sets the boost or cut.
   *
   * @param gain The gain in decibels, clamped to plus or minus {@link #MAX_GAIN_DB}.
   * @return {@code this} for chaining.
   */
  public FlixelEqEffect setGain(float gain) {
    this.gain = clampGain(gain);
    changed();
    return this;
  }

  /**
   * Sets how narrow the band is.
   *
   * @param q The quality factor, clamped to {@link #MIN_Q} and {@link #MAX_Q}.
   * @return {@code this} for chaining.
   */
  public FlixelEqEffect setQ(float q) {
    this.q = clampQ(q);
    changed();
    return this;
  }

  @NotNull
  public Type getType() {
    return type;
  }

  public float getFrequency() {
    return frequency;
  }

  public float getGain() {
    return gain;
  }

  public float getQ() {
    return q;
  }

  /** What an equalizer band does to the frequencies around its point. */
  public enum Type {

    /** Removes a narrow band around the frequency, such as a hum. Uses the Q; ignores the gain. */
    NOTCH,

    /** Boosts or cuts a band around the frequency. Uses the gain and the Q. */
    PEAKING,

    /** Boosts or cuts everything below the frequency, like a bass knob. Uses the gain; ignores the Q. */
    LOW_SHELF,

    /** Boosts or cuts everything above the frequency, like a treble knob. Uses the gain; ignores the Q. */
    HIGH_SHELF
  }
}
