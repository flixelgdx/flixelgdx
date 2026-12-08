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
import org.flixelgdx.audio.FlixelBandPassEffect;
import org.flixelgdx.audio.FlixelCompressorEffect;
import org.flixelgdx.audio.FlixelDelayEffect;
import org.flixelgdx.audio.FlixelEqEffect;
import org.flixelgdx.audio.FlixelHighPassEffect;
import org.flixelgdx.audio.FlixelLowPassEffect;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.teavm.jso.webaudio.AnalyserNode;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.AudioNode;
import org.teavm.jso.webaudio.BiquadFilterNode;
import org.teavm.jso.webaudio.DelayNode;
import org.teavm.jso.webaudio.DynamicsCompressorNode;
import org.teavm.jso.webaudio.GainNode;

/**
 * The web side of a {@link FlixelAudioEffect}: a small Web Audio graph with one input and one
 * output.
 *
 * <p>Audio entering {@link #getInput()} splits two ways. The dry path goes straight to
 * {@link #getOutput()}; the wet path runs through the effect's processing node first. Two gain nodes
 * blend the paths by the effect's mix, and a disabled effect turns the wet path off and the dry path
 * fully on.
 *
 * <pre>{@code
 * input -> dry gain -------------> output
 * input -> processor -> wet gain -> output
 * }</pre>
 *
 * <p>A delay adds a feedback loop around its processor: {@code processor -> feedback gain -> processor}.
 */
public class FlixelWebAudioEffectPeer implements FlixelAudioEffect.Peer {

  @NotNull
  private final GainNode input;

  @NotNull
  private final GainNode output;

  @NotNull
  private final GainNode dry;

  @NotNull
  private final GainNode wet;

  @NotNull
  private final AudioNode processor;

  /** The last node of the processing, which feeds the wet gain; the processor itself for most effects. */
  @NotNull
  private final AudioNode processorOutput;

  /** The gain that feeds a delay's output back into it, or {@code null} for other effects. */
  @Nullable
  private final GainNode feedback;

  @NotNull
  private final FlixelAudioEffect effect;

  /**
   * Builds the graph around a processing node.
   *
   * @param context The shared audio context.
   * @param effect The effect whose settings the graph follows.
   * @param processor The node that does the effect's work.
   */
  FlixelWebAudioEffectPeer(@NotNull AudioContext context, @NotNull FlixelAudioEffect effect,
      @NotNull AudioNode processor) {
    this(context, effect, processor, processor);
  }

  /**
   * Builds the graph around processing that runs through more than one node.
   *
   * <p>Audio enters {@code processor} and leaves {@code processorOutput}; the subclass connects the
   * nodes in between and disconnects them when it is disposed.
   *
   * @param context The shared audio context.
   * @param effect The effect whose settings the graph follows.
   * @param processor The node the processing starts at.
   * @param processorOutput The node the processing ends at.
   */
  FlixelWebAudioEffectPeer(@NotNull AudioContext context, @NotNull FlixelAudioEffect effect,
      @NotNull AudioNode processor, @NotNull AudioNode processorOutput) {
    this.effect = effect;
    this.processor = processor;
    this.processorOutput = processorOutput;
    this.input = context.createGain();
    this.output = context.createGain();
    this.dry = context.createGain();
    this.wet = context.createGain();
    FlixelWebAudioFactory.connect(input, dry);
    FlixelWebAudioFactory.connect(dry, output);
    FlixelWebAudioFactory.connect(input, processor);
    FlixelWebAudioFactory.connect(processorOutput, wet);
    FlixelWebAudioFactory.connect(wet, output);
    // Decide by the effect, not with "processor instanceof DelayNode": Web Audio nodes are JavaScript
    // objects with no Java type, so that check is true for every node and gave every effect a
    // feedback loop at full gain.
    if (effect instanceof FlixelDelayEffect) {
      feedback = context.createGain();
      FlixelWebAudioFactory.connect(processor, feedback);
      FlixelWebAudioFactory.connect(feedback, processor);
    } else {
      feedback = null;
    }
  }

  @Override
  public void update() {
    // An analyzer only listens, so the audio always takes the dry path past it.
    float mix = effect.isEnabled() && !(effect instanceof FlixelAudioAnalyzer) ? effect.getMix() : 0f;
    dry.getGain().setValue(1f - mix);
    wet.getGain().setValue(mix);
    switch (effect) {
      // Web Audio reads a low-pass or high-pass Q in decibels, while the framework uses a plain Q
      // like every other filter, so it is converted here.
      case FlixelLowPassEffect e ->
        biquad(BiquadFilterNode.TYPE_LOW_PASS, e.getCutoff(), decibels(e.getResonance()), 0f);
      case FlixelHighPassEffect e ->
        biquad(BiquadFilterNode.TYPE_HIGH_PASS, e.getCutoff(), decibels(e.getResonance()), 0f);
      case FlixelBandPassEffect e -> biquad(BiquadFilterNode.TYPE_BAND_PASS, e.getFrequency(), e.getQ(), 0f);
      case FlixelEqEffect e ->
        biquad(FlixelWebAudioEffects.typeOf(e.getType()), e.getFrequency(), e.getQ(), e.getGain());
      case FlixelDelayEffect e -> {
        ((DelayNode) processor).getDelayTime().setValue(e.getDelay());
        if (feedback != null) {
          feedback.getGain().setValue(e.getFeedback());
        }
      }
      case FlixelAudioAnalyzer e -> ((AnalyserNode) processor).setSmoothingTimeConstant(e.getSmoothing());
      case FlixelCompressorEffect e -> {
        DynamicsCompressorNode compressor = (DynamicsCompressorNode) processor;
        compressor.getThreshold().setValue(e.getThreshold());
        compressor.getKnee().setValue(e.getKnee());
        compressor.getRatio().setValue(e.getRatio());
        compressor.getAttack().setValue(e.getAttack());
        compressor.getRelease().setValue(e.getRelease());
      }
      default -> {
        // The graph was built for a known type, so there is nothing else to push.
      }
    }
  }

  @Override
  public void dispose() {
    FlixelWebAudioFactory.disconnect(input);
    FlixelWebAudioFactory.disconnect(dry);
    FlixelWebAudioFactory.disconnect(processor);
    FlixelWebAudioFactory.disconnect(processorOutput);
    if (feedback != null) {
      FlixelWebAudioFactory.disconnect(feedback);
    }
    FlixelWebAudioFactory.disconnect(wet);
    FlixelWebAudioFactory.disconnect(output);
  }

  private void biquad(@NotNull String type, float frequency, float q, float gain) {
    BiquadFilterNode filter = (BiquadFilterNode) processor;
    filter.setType(type);
    filter.getFrequency().setValue(frequency);
    filter.getQ().setValue(q);
    filter.getGain().setValue(gain);
  }

  private static float decibels(float q) {
    return (float) (20.0 * Math.log10(q));
  }

  /**
   * Returns the node audio enters the effect through.
   *
   * @return The input gain node.
   */
  @NotNull
  public GainNode getInput() {
    return input;
  }

  /**
   * Returns the node audio leaves the effect through.
   *
   * @return The output gain node.
   */
  @NotNull
  public GainNode getOutput() {
    return output;
  }

  /**
   * Returns the node that does the effect's work, for platform code that wants to tweak it.
   *
   * @return The processing node, such as a {@code BiquadFilterNode}.
   */
  @NotNull
  public AudioNode getProcessor() {
    return processor;
  }
}
