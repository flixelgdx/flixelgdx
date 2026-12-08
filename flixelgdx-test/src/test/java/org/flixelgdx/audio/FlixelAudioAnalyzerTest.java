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
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlixelAudioAnalyzerTest {

  @Test
  void theDefaultAnalyzerHasTheDefaultSize() {
    FlixelAudioAnalyzer analyzer = new FlixelAudioAnalyzer();
    assertEquals(FlixelAudioAnalyzer.DEFAULT_SIZE, analyzer.getSize());
    assertEquals(FlixelAudioAnalyzer.DEFAULT_SIZE / 2, analyzer.getBinCount());
    assertEquals(FlixelAudioAnalyzer.DEFAULT_SMOOTHING, analyzer.getSmoothing());
  }

  @Test
  void theSizeMustBeAPowerOfTwoInRange() {
    assertEquals(32, new FlixelAudioAnalyzer(32).getSize());
    assertEquals(32768, new FlixelAudioAnalyzer(32768).getSize());
    assertThrows(IllegalArgumentException.class, () -> new FlixelAudioAnalyzer(16));
    assertThrows(IllegalArgumentException.class, () -> new FlixelAudioAnalyzer(65536));
    assertThrows(IllegalArgumentException.class, () -> new FlixelAudioAnalyzer(1000));
  }

  @Test
  void theSmoothingIsClamped() {
    FlixelAudioAnalyzer analyzer = new FlixelAudioAnalyzer(64);
    analyzer.setSmoothing(1f);
    assertEquals(FlixelAudioAnalyzer.MAX_SMOOTHING, analyzer.getSmoothing());
    analyzer.setSmoothing(-1f);
    assertEquals(0f, analyzer.getSmoothing());
  }

  @Test
  void aDetachedAnalyzerReadsSilence() {
    FlixelAudioAnalyzer analyzer = new FlixelAudioAnalyzer(64);
    float[] bars = { 5f, 5f, 5f };
    assertEquals(3, analyzer.getFrequencies(bars));
    assertArrayEquals(new float[] { 0f, 0f, 0f }, bars);
    float[] wave = new float[100];
    wave[63] = 5f;
    wave[64] = 5f;
    assertEquals(64, analyzer.getWaveform(wave));
    assertEquals(0f, wave[63]);
    assertEquals(5f, wave[64]);
    assertEquals(0f, analyzer.getPeak());
  }

  @Test
  void readsAreLimitedToTheBinsAndTheSize() {
    FlixelAudioAnalyzer analyzer = new FlixelAudioAnalyzer(64);
    assertEquals(32, analyzer.getFrequencies(new float[100]));
    assertEquals(10, analyzer.getWaveform(new float[10]));
  }

  @Test
  void anAttachedAnalyzerReadsThroughItsBackend() {
    ReaderGroup group = new ReaderGroup();
    FlixelAudioAnalyzer analyzer = new FlixelAudioAnalyzer(64);
    group.addEffect(analyzer);
    float[] bars = new float[100];
    assertEquals(32, analyzer.getFrequencies(bars));
    assertEquals(0.5f, bars[31]);
    assertEquals(32, group.reader.lastCount);
    float[] wave = new float[8];
    assertEquals(8, analyzer.getWaveform(wave));
    assertEquals(-0.25f, wave[7]);
    assertEquals(0.75f, analyzer.getPeak());
  }

  private static final class ReaderGroup extends FlixelSoundGroup {

    final FakeReader reader = new FakeReader();

    ReaderGroup() {
      super(null);
    }

    @Override
    public float getVolume() {
      return 1f;
    }

    @Override
    public void setVolume(float volume) {}

    @Override
    protected void onPause() {}

    @Override
    protected void onResume() {}

    @Override
    protected void onParentChanged(@Nullable FlixelSoundGroup oldParent) {}

    @Override
    protected void disposeGroup() {}

    @Override
    protected FlixelAudioEffect.Peer createEffectPeer(@NotNull FlixelAudioEffect effect) {
      return reader;
    }
  }

  private static final class FakeReader implements FlixelAudioAnalyzer.Reader {

    int lastCount;

    @Override
    public int readFrequencies(@NotNull float[] out, int count) {
      lastCount = count;
      for (int i = 0; i < count; i++) {
        out[i] = 0.5f;
      }
      return count;
    }

    @Override
    public int readWaveform(@NotNull float[] out, int count) {
      for (int i = 0; i < count; i++) {
        out[i] = -0.25f;
      }
      return count;
    }

    @Override
    public float readPeak() {
      return 0.75f;
    }

    @Override
    public void update() {}

    @Override
    public void dispose() {}
  }
}
