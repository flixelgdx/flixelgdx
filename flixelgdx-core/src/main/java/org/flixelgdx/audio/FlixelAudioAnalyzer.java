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

/**
 * Listens to the audio passing through a sound or group so the game can draw it: frequency bars,
 * a waveform, or a level meter that pulses to the beat.
 *
 * <p>An analyzer is an effect that never changes what you hear. Add it anywhere in a chain, then
 * read it each frame into arrays you allocated once:
 *
 * <pre>{@code
 * FlixelAudioAnalyzer analyzer = new FlixelAudioAnalyzer(1024);
 * Flixel.sound.getMusicGroup().addEffect(analyzer);
 *
 * float[] bars = new float[analyzer.getBinCount()]; // Once, not every frame.
 *
 * // Each frame:
 * analyzer.getFrequencies(bars);   // bars[0] is the lowest frequency, each from 0 to 1.
 * float level = analyzer.getPeak(); // 0 to 1, handy for a beat pulse.
 * }</pre>
 *
 * <p>The size is how many recent samples each read looks at. A larger size splits the frequencies
 * into more, narrower bins but reacts a little later. Bin {@code k} covers frequencies around
 * {@code k * sampleRate / size} hertz, so with a 48,000 Hz output and a size of 1024, each bin is
 * about 47 Hz wide.
 *
 * <p>{@link #setMix(float)} and {@link #setEnabled(boolean)} have no effect: an analyzer always lets
 * audio through untouched. While it is not attached, or on a backend without analyzers, every read
 * returns silence.
 */
public class FlixelAudioAnalyzer extends FlixelAudioEffect {

  /** The size used when none is given. */
  public static final int DEFAULT_SIZE = 2048;

  /** The smallest size an analyzer accepts. */
  public static final int MIN_SIZE = 32;

  /** The largest size an analyzer accepts. */
  public static final int MAX_SIZE = 32768;

  /** The smoothing used until it is changed, the same as the Web Audio API's default. */
  public static final float DEFAULT_SMOOTHING = 0.8f;

  /** The highest smoothing allowed. At 1 the frequencies would never change again. */
  public static final float MAX_SMOOTHING = 0.99f;

  private final int size;

  private float smoothing = DEFAULT_SMOOTHING;

  /** Creates an analyzer that looks at the latest {@link #DEFAULT_SIZE} samples. */
  public FlixelAudioAnalyzer() {
    this(DEFAULT_SIZE);
  }

  /**
   * Creates an analyzer.
   *
   * @param size How many recent samples each read looks at: a power of two from {@link #MIN_SIZE} to
   *     {@link #MAX_SIZE}.
   * @throws IllegalArgumentException If {@code size} is not a power of two in that range.
   */
  public FlixelAudioAnalyzer(int size) {
    if (size < MIN_SIZE || size > MAX_SIZE || Integer.bitCount(size) != 1) {
      throw new IllegalArgumentException("size must be a power of two from " + MIN_SIZE + " to " + MAX_SIZE
          + ", but was " + size + ".");
    }
    this.size = size;
  }

  /**
   * Reads how loud each frequency band is right now.
   *
   * <p>Index 0 is the lowest band. Each value is from 0 to 1, mapped from -100 dB to -30 dB the same
   * way on every platform, and smoothed over time by {@link #getSmoothing()}.
   *
   * @param out Where to write the levels. Fills {@code out.length} values, or
   *     {@link #getBinCount()} if that is fewer.
   * @return How many values were written.
   */
  public int getFrequencies(@NotNull float[] out) {
    int count = Math.min(out.length, getBinCount());
    if (getPeer() instanceof Reader reader) {
      return reader.readFrequencies(out, count);
    }
    clear(out, count);
    return count;
  }

  /**
   * Reads the latest samples, mixed down to one channel, oldest first.
   *
   * @param out Where to write the samples, each from -1 to 1. Fills {@code out.length} values, or
   *     {@link #getSize()} if that is fewer; the newest samples are kept.
   * @return How many values were written.
   */
  public int getWaveform(@NotNull float[] out) {
    int count = Math.min(out.length, size);
    if (getPeer() instanceof Reader reader) {
      return reader.readWaveform(out, count);
    }
    clear(out, count);
    return count;
  }

  /**
   * Returns the loudest of the latest samples.
   *
   * @return The peak level, where 0 is silence and 1 is full scale.
   */
  public float getPeak() {
    return getPeer() instanceof Reader reader ? reader.readPeak() : 0f;
  }

  /**
   * Sets how much the frequencies are smoothed over time. Higher values make the bars move more
   * calmly; 0 shows each read as it is.
   *
   * @param smoothing The smoothing, clamped to 0 and {@link #MAX_SMOOTHING}.
   * @return {@code this} for chaining.
   */
  public FlixelAudioAnalyzer setSmoothing(float smoothing) {
    this.smoothing = Math.max(0f, Math.min(MAX_SMOOTHING, smoothing));
    changed();
    return this;
  }

  private static void clear(@NotNull float[] out, int count) {
    for (int i = 0; i < count; i++) {
      out[i] = 0f;
    }
  }

  /**
   * Returns how many frequency bands {@link #getFrequencies(float[])} reports.
   *
   * @return Half of {@link #getSize()}.
   */
  public int getBinCount() {
    return size / 2;
  }

  public int getSize() {
    return size;
  }

  public float getSmoothing() {
    return smoothing;
  }

  /**
   * The backend's side of an analyzer, which can read what it recorded.
   */
  public interface Reader extends Peer {

    /**
     * Writes frequency levels, as {@link FlixelAudioAnalyzer#getFrequencies(float[])} describes.
     *
     * @param out Where to write.
     * @param count How many values to write; never more than the bin count.
     * @return How many values were written.
     */
    int readFrequencies(@NotNull float[] out, int count);

    /**
     * Writes the newest samples, as {@link FlixelAudioAnalyzer#getWaveform(float[])} describes.
     *
     * @param out Where to write.
     * @param count How many values to write; never more than the size.
     * @return How many values were written.
     */
    int readWaveform(@NotNull float[] out, int count);

    /**
     * Returns the peak level, as {@link FlixelAudioAnalyzer#getPeak()} describes.
     *
     * @return The peak level.
     */
    float readPeak();
  }
}
