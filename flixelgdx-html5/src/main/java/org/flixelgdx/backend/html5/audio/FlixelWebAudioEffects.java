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
import org.teavm.jso.webaudio.AnalyserNode;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.AudioNode;
import org.teavm.jso.webaudio.BiquadFilterNode;

/** Builds Web Audio effect graphs and routes audio through them. Shared by sounds and groups. */
final class FlixelWebAudioEffects {

  private FlixelWebAudioEffects() {}

  /**
   * Builds the graph for an effect.
   *
   * @param context The shared audio context.
   * @param effect The effect that was added.
   * @return The peer, or {@code null} if the web backend has no graph for this effect.
   */
  @Nullable
  static FlixelAudioEffect.Peer createPeer(@NotNull AudioContext context, @NotNull FlixelAudioEffect effect) {
    if (effect instanceof FlixelAudioAnalyzer analyzer) {
      AnalyserNode node = context.createAnalyser();
      node.setFftSize(analyzer.getSize());
      return new FlixelWebAudioAnalyzerPeer(context, analyzer, node);
    }
    if (effect instanceof FlixelReverbEffect reverb) {
      return new FlixelWebAudioReverbPeer(context, reverb, context.createConvolver());
    }
    AudioNode processor = switch (effect) {
      case FlixelLowPassEffect _, FlixelHighPassEffect _, FlixelBandPassEffect _, FlixelEqEffect _ ->
        context.createBiquadFilter();
      case FlixelDelayEffect delay -> context.createDelay(delay.getMaxDelay());
      case FlixelCompressorEffect _ -> context.createDynamicsCompressor();
      default -> null;
    };
    return processor != null ? new FlixelWebAudioEffectPeer(context, effect, processor) : null;
  }

  /**
   * Routes a sound's or group's output through its effect chain and into {@code target}.
   *
   * <p>Only outgoing connections are dropped and rebuilt, so whatever plays into {@code source}
   * stays connected.
   *
   * @param source The node whose output is routed.
   * @param node The sound or group, whose effects are read in order.
   * @param target The node to play into.
   */
  static void route(@NotNull AudioNode source, @NotNull FlixelAudioNode node, @NotNull AudioNode target) {
    FlixelWebAudioFactory.connect(routeChain(source, node), target);
  }

  /**
   * Routes a sound's or group's output through its effect chain, leaving the last node's output for
   * the caller to connect.
   *
   * @param source The node whose output is routed.
   * @param node The sound or group, whose effects are read in order.
   * @return The last node of the chain: the last effect's output, or {@code source} when there are none.
   */
  @NotNull
  static AudioNode routeChain(@NotNull AudioNode source, @NotNull FlixelAudioNode node) {
    FlixelWebAudioFactory.disconnect(source);
    AudioNode previous = source;
    for (int i = 0; i < node.getEffectCount(); i++) {
      if (node.getEffect(i).getPeer() instanceof FlixelWebAudioEffectPeer peer) {
        FlixelWebAudioFactory.connect(previous, peer.getInput());
        FlixelWebAudioFactory.disconnect(peer.getOutput());
        previous = peer.getOutput();
      }
    }
    return previous;
  }

  /**
   * Maps an equalizer band type to its {@code BiquadFilterNode} type.
   *
   * @param type The band type.
   * @return The Web Audio filter type name.
   */
  @NotNull
  static String typeOf(@NotNull FlixelEqEffect.Type type) {
    return switch (type) {
      case NOTCH -> BiquadFilterNode.TYPE_NOTCH;
      case PEAKING -> BiquadFilterNode.TYPE_PEAKING;
      case LOW_SHELF -> BiquadFilterNode.TYPE_LOW_SHELF;
      case HIGH_SHELF -> BiquadFilterNode.TYPE_HIGH_SHELF;
    };
  }
}
