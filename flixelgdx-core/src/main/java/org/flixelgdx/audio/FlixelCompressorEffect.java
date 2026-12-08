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
 * A compressor: turns loud moments down so the overall level stays even.
 *
 * <p>Think of a sound engineer with a hand on the fader who pulls it down whenever things get too
 * loud and lets it back up when they quiet down. The threshold is how loud audio may get before the
 * hand moves, the ratio is how hard it pulls (4 means 4 dB over the threshold comes out as 1 dB
 * over), the knee is how gently it starts, and the attack and release are how quickly the hand
 * reacts and lets go. Like the Web Audio API's compressor, it then raises everything by a fixed
 * amount based on the settings, so compressed audio is not simply quieter.
 *
 * <pre>{@code
 * // Keep explosions from drowning out everything else.
 * Flixel.sound.getSfxGroup().addEffect(new FlixelCompressorEffect(-18f, 4f));
 * }</pre>
 *
 * <p>The defaults match the Web Audio API's {@code DynamicsCompressorNode}.
 */
public class FlixelCompressorEffect extends FlixelAudioEffect {

  /** The default threshold, in decibels. */
  public static final float DEFAULT_THRESHOLD = -24f;

  /** The default knee, in decibels. */
  public static final float DEFAULT_KNEE = 30f;

  /** The default ratio. */
  public static final float DEFAULT_RATIO = 12f;

  /** The default attack, in seconds. */
  public static final float DEFAULT_ATTACK = 0.003f;

  /** The default release, in seconds. */
  public static final float DEFAULT_RELEASE = 0.25f;

  private float threshold;
  private float knee = DEFAULT_KNEE;
  private float ratio;
  private float attack = DEFAULT_ATTACK;
  private float release = DEFAULT_RELEASE;

  /** Creates a compressor with the Web Audio API's default settings. */
  public FlixelCompressorEffect() {
    this(DEFAULT_THRESHOLD, DEFAULT_RATIO);
  }

  /**
   * Creates a compressor with the default knee, attack, and release.
   *
   * @param threshold The level, in decibels from -100 to 0, above which audio is turned down.
   * @param ratio How hard it is turned down, from 1 (not at all) to 20.
   */
  public FlixelCompressorEffect(float threshold, float ratio) {
    this.threshold = clampThreshold(threshold);
    this.ratio = clampRatio(ratio);
  }

  /**
   * Sets the level above which audio is turned down.
   *
   * @param threshold The threshold in decibels, clamped to -100 and 0.
   * @return {@code this} for chaining.
   */
  public FlixelCompressorEffect setThreshold(float threshold) {
    this.threshold = clampThreshold(threshold);
    changed();
    return this;
  }

  /**
   * Sets how gradually compression starts around the threshold.
   *
   * @param knee The width of the soft knee in decibels, clamped to 0 (a hard knee) and 40.
   * @return {@code this} for chaining.
   */
  public FlixelCompressorEffect setKnee(float knee) {
    this.knee = Math.max(0f, Math.min(40f, knee));
    changed();
    return this;
  }

  /**
   * Sets how hard audio above the threshold is turned down.
   *
   * @param ratio The ratio, clamped to 1 (no compression) and 20.
   * @return {@code this} for chaining.
   */
  public FlixelCompressorEffect setRatio(float ratio) {
    this.ratio = clampRatio(ratio);
    changed();
    return this;
  }

  /**
   * Sets how quickly the compressor reacts when audio gets louder.
   *
   * @param attack The attack in seconds, clamped to 0 and 1.
   * @return {@code this} for chaining.
   */
  public FlixelCompressorEffect setAttack(float attack) {
    this.attack = clampSeconds(attack);
    changed();
    return this;
  }

  /**
   * Sets how quickly the compressor lets go when audio gets quieter.
   *
   * @param release The release in seconds, clamped to 0 and 1.
   * @return {@code this} for chaining.
   */
  public FlixelCompressorEffect setRelease(float release) {
    this.release = clampSeconds(release);
    changed();
    return this;
  }

  private static float clampThreshold(float decibels) {
    return Math.max(-100f, Math.min(0f, decibels));
  }

  private static float clampRatio(float ratio) {
    return Math.max(1f, Math.min(20f, ratio));
  }

  private static float clampSeconds(float seconds) {
    return Math.max(0f, Math.min(1f, seconds));
  }

  public float getThreshold() {
    return threshold;
  }

  public float getKnee() {
    return knee;
  }

  public float getRatio() {
    return ratio;
  }

  public float getAttack() {
    return attack;
  }

  public float getRelease() {
    return release;
  }
}
