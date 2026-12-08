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

import org.flixelgdx.audio.FlixelAudioEffect;
import org.flixelgdx.audio.FlixelBandPassEffect;
import org.flixelgdx.audio.FlixelCompressorEffect;
import org.flixelgdx.audio.FlixelDelayEffect;
import org.flixelgdx.audio.FlixelEqEffect;
import org.flixelgdx.audio.FlixelHighPassEffect;
import org.flixelgdx.audio.FlixelLowPassEffect;
import org.flixelgdx.audio.FlixelReverbEffect;
import org.jetbrains.annotations.NotNull;

/**
 * The miniaudio side of a {@link FlixelAudioEffect}: one effect node in miniaudio's mixing graph.
 *
 * <p>Every setting the effect has is pushed to the node with
 * {@link FlixelMiniAudioBinding#effectSetParam(long, int, float)}, and the audio thread applies it at
 * the start of its next block, so settings can change while audio plays.
 */
public class FlixelMiniAudioEffectPeer implements FlixelAudioEffect.Peer {

  /** Native effect handle, or {@code 0} once disposed. */
  private long handle;

  @NotNull
  private final FlixelMiniAudioBinding binding;

  @NotNull
  private final FlixelAudioEffect effect;

  /**
   * Wraps a native effect node.
   *
   * @param binding How to call the native library.
   * @param handle The handle from {@link FlixelMiniAudioBinding#effectInit(long, int, float)}.
   * @param effect The effect whose settings this node follows.
   */
  FlixelMiniAudioEffectPeer(@NotNull FlixelMiniAudioBinding binding, long handle, @NotNull FlixelAudioEffect effect) {
    this.binding = binding;
    this.handle = handle;
    this.effect = effect;
  }

  @Override
  public void update() {
    if (handle == 0L) {
      return;
    }
    binding.effectSetParam(handle, FlixelMiniAudioEffects.PARAM_MIX, effect.getMix());
    binding.effectSetParam(handle, FlixelMiniAudioEffects.PARAM_ENABLED, effect.isEnabled() ? 1f : 0f);
    switch (effect) {
      case FlixelLowPassEffect e -> biquad(FlixelMiniAudioEffects.BIQUAD_LOWPASS, e.getCutoff(), e.getResonance(), 0f);
      case FlixelHighPassEffect e ->
        biquad(FlixelMiniAudioEffects.BIQUAD_HIGHPASS, e.getCutoff(), e.getResonance(), 0f);
      case FlixelBandPassEffect e -> biquad(FlixelMiniAudioEffects.BIQUAD_BANDPASS, e.getFrequency(), e.getQ(), 0f);
      case FlixelEqEffect e ->
        biquad(FlixelMiniAudioEffects.kindOf(e.getType()), e.getFrequency(), e.getQ(), e.getGain());
      case FlixelDelayEffect e -> {
        binding.effectSetParam(handle, FlixelMiniAudioEffects.DELAY_TIME, e.getDelay());
        binding.effectSetParam(handle, FlixelMiniAudioEffects.DELAY_FEEDBACK, e.getFeedback());
      }
      case FlixelReverbEffect e -> {
        binding.effectSetParam(handle, FlixelMiniAudioEffects.REVERB_ROOM_SIZE, e.getRoomSize());
        binding.effectSetParam(handle, FlixelMiniAudioEffects.REVERB_DAMPING, e.getDamping());
        binding.effectSetParam(handle, FlixelMiniAudioEffects.REVERB_WIDTH, e.getWidth());
      }
      case FlixelCompressorEffect e -> {
        binding.effectSetParam(handle, FlixelMiniAudioEffects.COMPRESSOR_THRESHOLD, e.getThreshold());
        binding.effectSetParam(handle, FlixelMiniAudioEffects.COMPRESSOR_KNEE, e.getKnee());
        binding.effectSetParam(handle, FlixelMiniAudioEffects.COMPRESSOR_RATIO, e.getRatio());
        binding.effectSetParam(handle, FlixelMiniAudioEffects.COMPRESSOR_ATTACK, e.getAttack());
        binding.effectSetParam(handle, FlixelMiniAudioEffects.COMPRESSOR_RELEASE, e.getRelease());
      }
      default -> {
        // The node was built for a known type, so there is nothing else to push.
      }
    }
  }

  @Override
  public void dispose() {
    if (handle != 0L) {
      binding.effectUninit(handle);
      handle = 0L;
    }
  }

  private void biquad(int kind, float frequency, float q, float gain) {
    binding.effectSetParam(handle, FlixelMiniAudioEffects.BIQUAD_KIND, kind);
    binding.effectSetParam(handle, FlixelMiniAudioEffects.BIQUAD_FREQUENCY, frequency);
    binding.effectSetParam(handle, FlixelMiniAudioEffects.BIQUAD_Q, q);
    binding.effectSetParam(handle, FlixelMiniAudioEffects.BIQUAD_GAIN, gain);
  }

  /**
   * Returns the native effect handle, for platform code that calls the binding directly.
   *
   * @return The effect node pointer, or {@code 0} once disposed.
   */
  public long getHandle() {
    return handle;
  }
}
