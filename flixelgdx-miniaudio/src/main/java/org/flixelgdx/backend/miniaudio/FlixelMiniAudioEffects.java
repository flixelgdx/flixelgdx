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
import org.flixelgdx.audio.FlixelAudioEffect;
import org.flixelgdx.audio.FlixelAudioNode;
import org.flixelgdx.audio.FlixelBandPassEffect;
import org.flixelgdx.audio.FlixelCompressorEffect;
import org.flixelgdx.audio.FlixelDelayEffect;
import org.flixelgdx.audio.FlixelEqEffect;
import org.flixelgdx.audio.FlixelHighPassEffect;
import org.flixelgdx.audio.FlixelLowPassEffect;
import org.flixelgdx.audio.FlixelReverbEffect;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Builds miniaudio effect nodes and routes audio through them. Shared by sounds and groups.
 *
 * <p>The constants mirror the ones in {@code flixel_miniaudio.h} and must stay in step with them.
 */
final class FlixelMiniAudioEffects {

  static final int EFFECT_BIQUAD = 1;
  static final int EFFECT_DELAY = 2;
  static final int EFFECT_ANALYZER = 3;
  static final int EFFECT_REVERB = 4;
  static final int EFFECT_COMPRESSOR = 5;

  static final int PARAM_MIX = 14;
  static final int PARAM_ENABLED = 15;

  static final int BIQUAD_FREQUENCY = 0;
  static final int BIQUAD_Q = 1;
  static final int BIQUAD_GAIN = 2;
  static final int BIQUAD_KIND = 3;

  static final int DELAY_TIME = 0;
  static final int DELAY_FEEDBACK = 1;

  static final int REVERB_ROOM_SIZE = 0;
  static final int REVERB_DAMPING = 1;
  static final int REVERB_WIDTH = 2;

  static final int COMPRESSOR_THRESHOLD = 0;
  static final int COMPRESSOR_KNEE = 1;
  static final int COMPRESSOR_RATIO = 2;
  static final int COMPRESSOR_ATTACK = 3;
  static final int COMPRESSOR_RELEASE = 4;

  static final int BIQUAD_LOWPASS = 0;
  static final int BIQUAD_HIGHPASS = 1;
  static final int BIQUAD_BANDPASS = 2;
  static final int BIQUAD_NOTCH = 3;
  static final int BIQUAD_PEAKING = 4;
  static final int BIQUAD_LOWSHELF = 5;
  static final int BIQUAD_HIGHSHELF = 6;

  private FlixelMiniAudioEffects() {}

  /**
   * Builds the native node for an effect.
   *
   * @param binding How to call the native library.
   * @param engine The engine handle.
   * @param effect The effect that was added.
   * @return The peer, or {@code null} if miniaudio has no node for this effect.
   */
  @Nullable
  static FlixelAudioEffect.Peer createPeer(@NotNull FlixelMiniAudioBinding binding, long engine,
      @NotNull FlixelAudioEffect effect) {
    int type = switch (effect) {
      case FlixelLowPassEffect _, FlixelHighPassEffect _, FlixelBandPassEffect _, FlixelEqEffect _ -> EFFECT_BIQUAD;
      case FlixelDelayEffect _ -> EFFECT_DELAY;
      case FlixelAudioAnalyzer _ -> EFFECT_ANALYZER;
      case FlixelReverbEffect _ -> EFFECT_REVERB;
      case FlixelCompressorEffect _ -> EFFECT_COMPRESSOR;
      default -> 0;
    };
    if (type == 0) {
      return null;
    }
    float size = switch (effect) {
      case FlixelDelayEffect delay -> delay.getMaxDelay();
      case FlixelAudioAnalyzer analyzer -> analyzer.getSize();
      default -> 0f;
    };
    long handle = binding.effectInit(engine, type, size);
    if (handle == 0L) {
      return null;
    }
    if (effect instanceof FlixelAudioAnalyzer analyzer) {
      return new FlixelMiniAudioAnalyzerPeer(binding, handle, analyzer);
    }
    return new FlixelMiniAudioEffectPeer(binding, handle, effect);
  }

  /**
   * Routes a sound's or group's output through its effect chain and into {@code target}.
   *
   * <p>Each attach replaces where that node's output went before, so calling this again after the
   * chain changed rewires it from the source onward.
   *
   * @param binding How to call the native library.
   * @param engine The engine handle.
   * @param source The handle of the sound or group whose output is routed.
   * @param node The sound or group, whose effects are read in order.
   * @param target The group to play into, or {@code 0} for the output device.
   */
  static void route(@NotNull FlixelMiniAudioBinding binding, long engine, long source, @NotNull FlixelAudioNode node,
      long target) {
    if (source != 0L) {
      binding.nodeAttach(engine, routeChain(binding, engine, source, node), target);
    }
  }

  /**
   * Routes a sound's or group's output through its effect chain, leaving the last node's output for
   * the caller to attach.
   *
   * @param binding How to call the native library.
   * @param engine The engine handle.
   * @param source The handle of the sound or group whose output is routed.
   * @param node The sound or group, whose effects are read in order.
   * @return The last node of the chain: the last effect, or {@code source} when there are none.
   */
  static long routeChain(@NotNull FlixelMiniAudioBinding binding, long engine, long source,
      @NotNull FlixelAudioNode node) {
    long previous = source;
    for (int i = 0; i < node.getEffectCount(); i++) {
      if (node.getEffect(i).getPeer() instanceof FlixelMiniAudioEffectPeer peer && peer.getHandle() != 0L) {
        binding.nodeAttach(engine, previous, peer.getHandle());
        previous = peer.getHandle();
      }
    }
    return previous;
  }

  /**
   * Maps an equalizer band type to its native biquad kind.
   *
   * @param type The band type.
   * @return The {@code FMA_BIQUAD_*} kind.
   */
  static int kindOf(@NotNull FlixelEqEffect.Type type) {
    return switch (type) {
      case NOTCH -> BIQUAD_NOTCH;
      case PEAKING -> BIQUAD_PEAKING;
      case LOW_SHELF -> BIQUAD_LOWSHELF;
      case HIGH_SHELF -> BIQUAD_HIGHSHELF;
    };
  }
}
