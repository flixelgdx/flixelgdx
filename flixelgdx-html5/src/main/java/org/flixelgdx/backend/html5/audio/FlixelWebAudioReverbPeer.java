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

import org.flixelgdx.audio.FlixelReverbEffect;
import org.jetbrains.annotations.NotNull;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.webaudio.AudioBuffer;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.ConvolverNode;

/**
 * The web side of a {@link FlixelReverbEffect}: a {@code ConvolverNode} playing a generated impulse
 * response.
 *
 * <p>An impulse response is the sound a room makes after a single click. This one is noise that dies
 * away exponentially: the room size sets how long it lasts, the damping smooths the noise so the
 * tail loses its highs, and the width decides how different the left and right channels are. It is
 * only rebuilt when one of those three settings changes; the mix and enabled settings are just
 * gains.
 *
 * <p>The browser's own loudness matching ({@code ConvolverNode.normalize}) is turned off. It scales
 * the impulse by its overall loudness, so a heavily damped impulse, which has lost its highs, was
 * boosted until its bass played far louder than the dry sound and clipped. Instead, the impulse is
 * scaled by how loud it would be without damping, so damping only takes treble away, and the level
 * stays close to the desktop reverb at every room size.
 */
public class FlixelWebAudioReverbPeer extends FlixelWebAudioEffectPeer {

  /**
   * The energy of an undamped impulse, which sets how loud the reverb is: white noise comes out at
   * about this fraction of its power, 3 dB below the dry sound, as on desktop.
   */
  private static final double TARGET_ENERGY = 0.5;

  /** The shortest and longest tail, in seconds, for a room size of 0 and 1. */
  private static final float MIN_SECONDS = 0.3f;
  private static final float MAX_SECONDS = 5f;

  @NotNull
  private final AudioContext context;

  @NotNull
  private final ConvolverNode convolver;

  @NotNull
  private final FlixelReverbEffect reverb;

  /** The settings of the impulse response that was built last; NaN until the first one. */
  private float builtRoomSize = Float.NaN;
  private float builtDamping = Float.NaN;
  private float builtWidth = Float.NaN;

  /**
   * Builds the graph around a convolver node.
   *
   * @param context The shared audio context.
   * @param reverb The reverb whose settings the impulse response follows.
   * @param convolver The node.
   */
  FlixelWebAudioReverbPeer(@NotNull AudioContext context, @NotNull FlixelReverbEffect reverb,
      @NotNull ConvolverNode convolver) {
    super(context, reverb, convolver);
    this.context = context;
    this.convolver = convolver;
    this.reverb = reverb;
    convolver.setNormalize(false);
  }

  @Override
  public void update() {
    super.update();
    float roomSize = reverb.getRoomSize();
    float damping = reverb.getDamping();
    float width = reverb.getWidth();
    if (roomSize == builtRoomSize && damping == builtDamping && width == builtWidth) {
      return;
    }
    builtRoomSize = roomSize;
    builtDamping = damping;
    builtWidth = width;
    convolver.setBuffer(buildImpulse(roomSize, damping, width));
  }

  @NotNull
  private AudioBuffer buildImpulse(float roomSize, float damping, float width) {
    float sampleRate = context.getSampleRate();
    float seconds = MIN_SECONDS + (MAX_SECONDS - MIN_SECONDS) * roomSize;
    int length = Math.max(1, (int) (seconds * sampleRate));
    AudioBuffer buffer = context.createBuffer(2, length, sampleRate);
    Float32Array left = buffer.getChannelData(0);
    Float32Array right = buffer.getChannelData(1);
    // Falls by 60 dB over the tail. The envelope is applied one step at a time, so the loop needs
    // no exp() per sample.
    double decay = Math.exp(-6.9 / length);
    // The undamped impulse is uniform noise (mean square 1/3) under the envelope, so its energy is a
    // geometric series. Scaling to the target before damping keeps damping from changing the bass.
    double decaySquared = decay * decay;
    double envelopeEnergy = (1.0 - Math.pow(decaySquared, length)) / (1.0 - decaySquared);
    double envelope = Math.sqrt(TARGET_ENERGY / (envelopeEnergy / 3.0));
    // A one-pole low-pass on the noise: the more damping, the more each sample leans on the last one.
    // It passes low frequencies at full level and only removes highs.
    float smooth = damping * 0.95f;
    // A fixed seed keeps the same settings sounding the same every time they are built.
    int seed = 0x2545F491;
    float lowLeft = 0f;
    float lowRight = 0f;
    for (int i = 0; i < length; i++) {
      seed = seed * 1664525 + 1013904223;
      float noiseLeft = (seed >>> 8) / 8388608f - 1f;
      seed = seed * 1664525 + 1013904223;
      float noiseRight = (seed >>> 8) / 8388608f - 1f;
      noiseRight = noiseLeft + (noiseRight - noiseLeft) * width;
      lowLeft += (noiseLeft - lowLeft) * (1f - smooth);
      lowRight += (noiseRight - lowRight) * (1f - smooth);
      left.set(i, (float) (lowLeft * envelope));
      right.set(i, (float) (lowRight * envelope));
      envelope *= decay;
    }
    return buffer;
  }
}
