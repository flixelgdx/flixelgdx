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
import org.teavm.jso.JSBody;
import org.teavm.jso.browser.TimerHandler;
import org.teavm.jso.browser.Window;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.webaudio.AudioBuffer;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.BiquadFilterNode;
import org.teavm.jso.webaudio.ChannelMergerNode;
import org.teavm.jso.webaudio.ChannelSplitterNode;
import org.teavm.jso.webaudio.ConvolverNode;
import org.teavm.jso.webaudio.GainNode;

/**
 * The web side of a {@link FlixelReverbEffect}: a {@code ConvolverNode} playing a generated impulse
 * response, followed by a damping filter and a stereo width mix.
 *
 * <p>An impulse response is the sound a room makes after a single click. This one is noise that dies
 * away exponentially, and the room size sets how long it lasts. The rest of the settings are applied
 * after the convolver, so changing them is as cheap as changing a gain:
 * <ul>
 *   <li>Damping is a low-pass filter. Filtering the output is the same as filtering the impulse
 *       response, so it sounds as if the tail loses its highs. Its cutoff falls from 22 kHz with no
 *       damping to a few hundred hertz with full damping.</li>
 *   <li>Width mixes the left and right channels into each other, the same way the desktop reverb
 *       does: 1 keeps them apart and 0 makes the reverb mono.</li>
 * </ul>
 *
 * <p>Only a new room size needs a new impulse response, and handing one to the convolver is slow: the
 * browser prepares the whole convolution on the main thread, about 50 milliseconds for the longest
 * tail. So while the room size keeps changing, for example while a slider is dragged or a tween runs,
 * the impulse response is rebuilt at most every {@value #MAX_WAIT_MS} milliseconds, plus once more
 * {@value #SETTLE_MS} milliseconds after the changes stop.
 */
public class FlixelWebAudioReverbPeer extends FlixelWebAudioEffectPeer {

  /** How long the room size has to stay the same before the impulse response is rebuilt. */
  private static final int SETTLE_MS = 120;

  /** The longest the impulse response lags behind a room size that keeps changing. */
  private static final int MAX_WAIT_MS = 500;

  /** A filter Q in decibels that gives the damping filter no resonant peak. */
  private static final float DAMPING_Q = -6f;

  /** The shortest and longest tail, in seconds, for a room size of 0 and 1. */
  private static final float MIN_SECONDS = 0.3f;
  private static final float MAX_SECONDS = 5f;

  /** When the room size last changed and when the impulse response was last built, in milliseconds. */
  private long lastChange;
  private long lastBuild;

  @NotNull
  private final AudioContext context;

  @NotNull
  private final ConvolverNode convolver;

  @NotNull
  private final BiquadFilterNode dampingFilter;

  @NotNull
  private final ChannelSplitterNode splitter;

  @NotNull
  private final GainNode leftToLeft;

  @NotNull
  private final GainNode leftToRight;

  @NotNull
  private final GainNode rightToLeft;

  @NotNull
  private final GainNode rightToRight;

  @NotNull
  private final FlixelReverbEffect reverb;

  /** Runs a scheduled rebuild. Kept in a field so scheduling one does not create a new handler. */
  @NotNull
  private final TimerHandler rebuild = this::rebuildIfSettled;

  /** The room size of the impulse response that was built last; NaN until the first one. */
  private float builtRoomSize = Float.NaN;

  /** The id of the scheduled rebuild, or 0 when none is scheduled. */
  private int timer;

  private boolean disposed;

  private FlixelWebAudioReverbPeer(@NotNull AudioContext context, @NotNull FlixelReverbEffect reverb,
      @NotNull ConvolverNode convolver, @NotNull ChannelSplitterNode splitter,
      @NotNull ChannelMergerNode merger) {
    super(context, reverb, convolver, merger);
    this.context = context;
    this.convolver = convolver;
    this.splitter = splitter;
    this.reverb = reverb;
    dampingFilter = context.createBiquadFilter();
    dampingFilter.setType(BiquadFilterNode.TYPE_LOW_PASS);
    dampingFilter.getQ().setValue(DAMPING_Q);
    FlixelWebAudioFactory.connect(convolver, dampingFilter);
    FlixelWebAudioFactory.connect(dampingFilter, splitter);
    leftToLeft = context.createGain();
    leftToRight = context.createGain();
    rightToLeft = context.createGain();
    rightToRight = context.createGain();
    // splitter output 0 is the left channel and 1 the right; merger input 0 is the left and 1 the right.
    FlixelWebAudioFactory.connect(splitter, leftToLeft, 0, 0);
    FlixelWebAudioFactory.connect(splitter, leftToRight, 0, 0);
    FlixelWebAudioFactory.connect(splitter, rightToLeft, 1, 0);
    FlixelWebAudioFactory.connect(splitter, rightToRight, 1, 0);
    FlixelWebAudioFactory.connect(leftToLeft, merger, 0, 0);
    FlixelWebAudioFactory.connect(rightToLeft, merger, 0, 0);
    FlixelWebAudioFactory.connect(leftToRight, merger, 0, 1);
    FlixelWebAudioFactory.connect(rightToRight, merger, 0, 1);
  }

  /**
   * Builds the nodes of a reverb and the peer that drives them.
   *
   * @param context The shared audio context.
   * @param reverb The reverb whose settings the graph follows.
   * @return The new peer.
   */
  @NotNull
  static FlixelWebAudioReverbPeer create(@NotNull AudioContext context, @NotNull FlixelReverbEffect reverb) {
    return new FlixelWebAudioReverbPeer(context, reverb, context.createConvolver(),
        context.createChannelSplitter(2), context.createChannelMerger(2));
  }

  @Override
  public void update() {
    super.update();
    float width = reverb.getWidth();
    float same = (1f + width) * 0.5f;
    float cross = (1f - width) * 0.5f;
    leftToLeft.getGain().setValue(same);
    rightToRight.getGain().setValue(same);
    leftToRight.getGain().setValue(cross);
    rightToLeft.getGain().setValue(cross);

    dampingFilter.getFrequency().setValue(dampingCutoff(reverb.getDamping()));

    float roomSize = reverb.getRoomSize();
    if (Float.isNaN(builtRoomSize)) {
      // The first impulse response is built right away, so the reverb is heard from the start.
      buildImpulse();
    } else if (roomSize != builtRoomSize) {
      lastChange = System.currentTimeMillis();
      if (timer == 0) {
        timer = Window.setTimeout(rebuild, SETTLE_MS);
      }
    }
  }

  @Override
  public void dispose() {
    disposed = true;
    if (timer != 0) {
      Window.clearTimeout(timer);
      timer = 0;
    }
    FlixelWebAudioFactory.disconnect(dampingFilter);
    FlixelWebAudioFactory.disconnect(splitter);
    FlixelWebAudioFactory.disconnect(leftToLeft);
    FlixelWebAudioFactory.disconnect(leftToRight);
    FlixelWebAudioFactory.disconnect(rightToLeft);
    FlixelWebAudioFactory.disconnect(rightToRight);
    super.dispose();
  }

  /** Rebuilds the impulse response once the room size settles, or when it has waited long enough. */
  private void rebuildIfSettled() {
    timer = 0;
    if (disposed) {
      return;
    }
    long now = System.currentTimeMillis();
    long settleLeft = SETTLE_MS - (now - lastChange);
    long waitLeft = MAX_WAIT_MS - (now - lastBuild);
    if (settleLeft > 0 && waitLeft > 0) {
      timer = Window.setTimeout(rebuild, (int) Math.min(settleLeft, waitLeft));
      return;
    }
    buildImpulse();
  }

  /**
   * Returns the damping filter's cutoff for a damping, in hertz.
   *
   * <p>It is the cutoff of a one-pole low-pass whose output leans on its last output by
   * {@code damping * 0.95}, which is how the damping was first modeled: 22 kHz at 0, and about
   * 390 Hz at 1 for a 48 kHz context.
   */
  private float dampingCutoff(float damping) {
    float smooth = damping * 0.95f;
    if (smooth <= 0f) {
      return FlixelReverbEffect.MAX_FREQUENCY;
    }
    double cutoff = -Math.log(smooth) * context.getSampleRate() / (2.0 * Math.PI);
    return (float) Math.min(FlixelReverbEffect.MAX_FREQUENCY, cutoff);
  }

  /** Builds the impulse response for the current room size and hands it to the convolver. */
  private void buildImpulse() {
    float roomSize = reverb.getRoomSize();
    builtRoomSize = roomSize;
    lastBuild = System.currentTimeMillis();
    float sampleRate = context.getSampleRate();
    float seconds = MIN_SECONDS + (MAX_SECONDS - MIN_SECONDS) * roomSize;
    int length = Math.max(1, (int) (seconds * sampleRate));
    AudioBuffer buffer = context.createBuffer(2, length, sampleRate);
    fillImpulse(buffer.getChannelData(0), buffer.getChannelData(1), length);
    convolver.setBuffer(buffer);
  }

  /**
   * Fills both channels with independent noise that falls by 60 dB over the tail.
   *
   * <p>This runs as one call into the browser: filling the samples one call at a time from Java would
   * cost a call per sample, up to half a million for the longest tail. A fixed seed keeps the same
   * room size sounding the same every time it is built.
   */
  @JSBody(params = { "left", "right", "length" }, script = ""
      + "var seed = 0x2545F491 | 0;"
      + "var envelope = 1;"
      + "var decay = Math.exp(-6.9 / length);"
      + "for (var i = 0; i < length; i++) {"
      + "  seed = (Math.imul(seed, 1664525) + 1013904223) | 0;"
      + "  left[i] = ((seed >>> 8) / 8388608 - 1) * envelope;"
      + "  seed = (Math.imul(seed, 1664525) + 1013904223) | 0;"
      + "  right[i] = ((seed >>> 8) / 8388608 - 1) * envelope;"
      + "  envelope *= decay;"
      + "}")
  private static native void fillImpulse(Float32Array left, Float32Array right, int length);
}
