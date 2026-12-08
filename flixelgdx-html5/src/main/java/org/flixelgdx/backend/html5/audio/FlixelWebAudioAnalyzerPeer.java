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
package org.flixelgdx.backend.html5.audio;

import org.flixelgdx.audio.FlixelAudioAnalyzer;
import org.jetbrains.annotations.NotNull;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.webaudio.AnalyserNode;
import org.teavm.jso.webaudio.AudioContext;

/**
 * The web side of a {@link FlixelAudioAnalyzer}, reading from a Web Audio {@code AnalyserNode}.
 *
 * <p>The typed arrays the browser fills are created once, so reading every frame does not allocate.
 * Frequency levels are mapped from decibels to 0 to 1 with the same -100 dB to -30 dB range the
 * miniaudio backend uses.
 */
public class FlixelWebAudioAnalyzerPeer extends FlixelWebAudioEffectPeer implements FlixelAudioAnalyzer.Reader {

  @NotNull
  private final AnalyserNode node;

  @NotNull
  private final Float32Array frequencies;

  @NotNull
  private final Float32Array samples;

  /**
   * Builds the graph around a Web Audio analyzer node.
   *
   * @param context The shared audio context.
   * @param analyzer The analyzer this node records for.
   * @param node The node, already set to the analyzer's size.
   */
  FlixelWebAudioAnalyzerPeer(@NotNull AudioContext context, @NotNull FlixelAudioAnalyzer analyzer,
      @NotNull AnalyserNode node) {
    super(context, analyzer, node);
    this.node = node;
    this.frequencies = new Float32Array(analyzer.getBinCount());
    this.samples = new Float32Array(analyzer.getSize());
  }

  @Override
  public int readFrequencies(@NotNull float[] out, int count) {
    node.getFloatFrequencyData(frequencies);
    for (int i = 0; i < count; i++) {
      float level = (frequencies.get(i) + 100f) / 70f;
      // Silence comes back as negative infinity, which the clamp turns into 0.
      out[i] = level > 0f ? Math.min(1f, level) : 0f;
    }
    return count;
  }

  @Override
  public int readWaveform(@NotNull float[] out, int count) {
    node.getFloatTimeDomainData(samples);
    int offset = samples.getLength() - count;
    for (int i = 0; i < count; i++) {
      out[i] = samples.get(offset + i);
    }
    return count;
  }

  @Override
  public float readPeak() {
    node.getFloatTimeDomainData(samples);
    float peak = 0f;
    for (int i = 0; i < samples.getLength(); i++) {
      peak = Math.max(peak, Math.abs(samples.get(i)));
    }
    return peak;
  }
}
