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
package org.flixelgdx.backend.miniaudio;

import org.flixelgdx.audio.FlixelAudioAnalyzer;
import org.jetbrains.annotations.NotNull;

/**
 * The miniaudio side of a {@link FlixelAudioAnalyzer}: an effect node that records the audio passing
 * through it, which these reads turn into a waveform, frequency levels, and a peak.
 *
 * <p>The audio thread only records. The windowing and FFT run on the game thread during
 * {@link #readFrequencies(float[], int)}, using buffers the node allocated when it was created.
 */
public class FlixelMiniAudioAnalyzerPeer extends FlixelMiniAudioEffectPeer implements FlixelAudioAnalyzer.Reader {

  @NotNull
  private final FlixelMiniAudioBinding binding;

  @NotNull
  private final FlixelAudioAnalyzer analyzer;

  /**
   * Wraps a native analyzer node.
   *
   * @param binding How to call the native library.
   * @param handle The handle from {@link FlixelMiniAudioBinding#effectInit(long, int, float)}.
   * @param analyzer The analyzer this node records for.
   */
  FlixelMiniAudioAnalyzerPeer(@NotNull FlixelMiniAudioBinding binding, long handle,
      @NotNull FlixelAudioAnalyzer analyzer) {
    super(binding, handle, analyzer);
    this.binding = binding;
    this.analyzer = analyzer;
  }

  @Override
  public int readFrequencies(@NotNull float[] out, int count) {
    long handle = getHandle();
    return handle != 0L ? binding.analyzerGetFrequencies(handle, out, count, analyzer.getSmoothing()) : 0;
  }

  @Override
  public int readWaveform(@NotNull float[] out, int count) {
    long handle = getHandle();
    return handle != 0L ? binding.analyzerGetWaveform(handle, out, count) : 0;
  }

  @Override
  public float readPeak() {
    long handle = getHandle();
    return handle != 0L ? binding.analyzerGetPeak(handle) : 0f;
  }
}
