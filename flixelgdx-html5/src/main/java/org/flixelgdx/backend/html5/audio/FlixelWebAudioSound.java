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

import org.flixelgdx.audio.FlixelAudioEffect;
import org.flixelgdx.audio.FlixelSound;
import org.flixelgdx.audio.FlixelSoundBuffer;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.ArrayBuffer;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.webaudio.AudioBuffer;
import org.teavm.jso.webaudio.AudioBufferSourceNode;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.AudioNode;
import org.teavm.jso.webaudio.GainNode;
import org.teavm.jso.webaudio.StereoPannerNode;

/**
 * A single playable sound backed by the Web Audio API.
 *
 * <p>Web Audio models playback in a way that shapes this whole class. Decoding is asynchronous: the
 * browser hands back the decoded samples through a callback some time after the sound is created,
 * so a {@code play()} that arrives before decoding finishes is remembered and started once the
 * samples are ready. A playing "voice" is a one-shot {@code AudioBufferSourceNode} that cannot be
 * paused or restarted, only stopped and replaced, so pausing here means stopping the current source
 * and recording where it was, and resuming means creating a fresh source that starts from that
 * saved position.
 *
 * <p>Volume and pan are steady controls, so they live on persistent gain and stereo-pan nodes that
 * every source connects through: {@code source -> pan -> gain -> effects -> group}. Pitch maps to the
 * source's {@code playbackRate}.
 */
public class FlixelWebAudioSound extends FlixelSound {

  private double startContextTime;
  private double cursorOffsetSeconds;

  @NotNull
  private final AudioContext context;

  @NotNull
  private final GainNode gainNode;

  @NotNull
  private final StereoPannerNode panNode;

  /** Where the sound connects when it is in no group. */
  @NotNull
  private final AudioNode output;

  private AudioBuffer decodedBuffer;
  private AudioBufferSourceNode source;

  private float volume = 1f;
  private float pitch = 1f;
  private float pan;

  private boolean looping;
  private boolean playing;
  private boolean pendingPlay;
  private boolean suspendedByGroup;

  /**
   * Creates a sound and begins decoding its bytes in the background.
   *
   * @param context The shared audio context.
   * @param output The node a sound in no group connects into.
   * @param buffer The encoded audio bytes and their source path.
   * @param group The group this sound plays through, or {@code null} for none.
   */
  public FlixelWebAudioSound(@NotNull AudioContext context, @NotNull AudioNode output,
      @NotNull FlixelSoundBuffer buffer, FlixelSoundGroup group) {
    super(group);
    this.context = context;
    this.output = output;
    this.gainNode = context.createGain();
    this.panNode = context.createStereoPanner();

    FlixelWebAudioFactory.connect(panNode, gainNode);
    FlixelWebAudioFactory.connect(gainNode, FlixelWebAudioGroup.inputOf(group, output));

    decode(context, toArrayBuffer(buffer.data()), decoded -> {
      decodedBuffer = decoded;
      gainNode.getGain().setValue(volume);
      panNode.getPan().setValue(pan);
      if (pendingPlay) {
        pendingPlay = false;
        startSource(cursorOffsetSeconds);
      }
    });
  }

  @NotNull
  @Override
  public FlixelSound resume() {
    FlixelSoundGroup group = getGroup();
    if (group != null && group.isPausedInTree()) {
      // A paused group holds the sound back; resumeForGroup() starts it once the group resumes.
      suspendedByGroup = true;
      return this;
    }
    if (decodedBuffer == null) {
      pendingPlay = true;
      return this;
    }
    startSource(cursorOffsetSeconds);
    return this;
  }

  @NotNull
  @Override
  public FlixelSound pause() {
    // Pausing on purpose cancels a group's hold, so the sound stays paused when the group resumes.
    suspendedByGroup = false;
    if (playing) {
      cursorOffsetSeconds = currentCursor();
      stopSource();
      playing = false;
    }
    return this;
  }

  @NotNull
  @Override
  public FlixelSound stop() {
    pendingPlay = false;
    return super.stop();
  }

  @Override
  protected boolean isEnd() {
    if (decodedBuffer == null || looping || !playing) {
      return false;
    }
    return currentCursor() >= decodedBuffer.getDuration();
  }

  @Override
  public float getVolume() {
    return volume;
  }

  @Override
  public FlixelSound setVolume(float volume) {
    this.volume = volume;
    gainNode.getGain().setValue(volume);
    return this;
  }

  @Override
  public float getPitch() {
    return pitch;
  }

  @Override
  public FlixelSound setPitch(float pitch) {
    // Re-anchor the cursor bookkeeping so the position stays continuous across a rate change.
    if (playing) {
      cursorOffsetSeconds = currentCursor();
      startContextTime = context.getCurrentTime();
    }
    this.pitch = pitch;
    if (source != null) {
      source.getPlaybackRate().setValue(pitch);
    }
    return this;
  }

  @Override
  public float getPan() {
    return pan;
  }

  @Override
  public FlixelSound setPan(float pan) {
    this.pan = pan;
    panNode.getPan().setValue(pan);
    return this;
  }

  @Override
  public float getTime() {
    return (float) (currentCursor() * 1000.0);
  }

  @Override
  public FlixelSound setTime(float timeMs) {
    cursorOffsetSeconds = timeMs / 1000.0;
    if (playing) {
      startSource(cursorOffsetSeconds);
    }
    return this;
  }

  @Override
  public float getLength() {
    return decodedBuffer != null ? (float) (decodedBuffer.getDuration() * 1000.0) : 0f;
  }

  @Override
  public boolean isLooped() {
    return looping;
  }

  @Override
  public FlixelSound setLooped(boolean looped) {
    this.looping = looped;
    if (source != null) {
      source.setLoop(looped);
    }
    return this;
  }

  @Override
  public boolean isPlaying() {
    return playing && !isEnd();
  }

  @Override
  protected void applyPosition(float x, float y, float z) {
    // The web backend uses a stereo panner rather than a 3D spatializer, so positional audio is
    // not supported here.
  }

  @Override
  protected void onGroupChanged() {
    FlixelSoundGroup group = getGroup();
    FlixelWebAudioEffects.route(gainNode, this, FlixelWebAudioGroup.inputOf(group, output));
    if (group != null && group.isPausedInTree()) {
      suspendForGroup();
    } else {
      resumeForGroup();
    }
  }

  @Nullable
  @Override
  protected FlixelAudioEffect.Peer createEffectPeer(@NotNull FlixelAudioEffect effect) {
    return FlixelWebAudioEffects.createPeer(context, effect);
  }

  @Override
  protected void onEffectsChanged() {
    FlixelWebAudioEffects.route(gainNode, this, FlixelWebAudioGroup.inputOf(getGroup(), output));
  }

  @Override
  protected void disposeAudio() {
    stopSource();
    FlixelWebAudioFactory.disconnect(gainNode);
  }

  /** Suspends this sound because its group was paused, remembering that the group did it. */
  void suspendForGroup() {
    if (playing) {
      pause();
      suspendedByGroup = true;
    }
  }

  /** Resumes this sound if it was suspended by its group being paused. */
  void resumeForGroup() {
    if (suspendedByGroup) {
      suspendedByGroup = false;
      resume();
    }
  }

  /**
   * Starts a fresh source voice from the given position and updates the cursor anchor.
   *
   * @param offsetSeconds Where in the clip to begin playback.
   */
  private void startSource(double offsetSeconds) {
    stopSource();
    AudioBufferSourceNode node = context.createBufferSource();
    node.setBuffer(decodedBuffer);
    node.setLoop(looping);
    node.getPlaybackRate().setValue(pitch);
    FlixelWebAudioFactory.connect(node, panNode);
    node.start(0.0, offsetSeconds);

    source = node;
    startContextTime = context.getCurrentTime();
    cursorOffsetSeconds = offsetSeconds;
    playing = true;
  }

  /** Stops the current source voice, if any, tolerating an already-stopped node. */
  private void stopSource() {
    if (source != null) {
      safeStop(source);
      source = null;
    }
  }

  /**
   * Computes the current playback position in seconds from the cursor anchor and elapsed context
   * time, wrapping within the clip length while looping.
   *
   * @return The current cursor position in seconds.
   */
  private double currentCursor() {
    if (!playing) {
      return cursorOffsetSeconds;
    }
    double cursor = cursorOffsetSeconds + (context.getCurrentTime() - startContextTime) * pitch;
    if (looping && decodedBuffer != null) {
      double length = decodedBuffer.getDuration();
      if (length > 0.0) {
        cursor %= length;
      }
    }
    return cursor;
  }

  /**
   * Copies the encoded bytes into a JavaScript {@code ArrayBuffer} suitable for
   * {@code decodeAudioData}.
   *
   * @param data The encoded audio bytes.
   * @return An array buffer holding a copy of the bytes.
   */
  private static ArrayBuffer toArrayBuffer(byte[] data) {
    return Int8Array.copyFromJavaArray(data).getBuffer();
  }

  @JSBody(params = { "context", "buffer", "callback" },
      script = """
          try {
            var p = context.decodeAudioData(buffer, function(decoded) { callback(decoded); }, function() {});
            if (p && typeof p.catch === 'function') { p.catch(function() {}); }
          } catch (e) {}
          """)
  private static native void decode(AudioContext context, ArrayBuffer buffer, AudioBufferCallback callback);

  @JSBody(params = "source", script = "try { source.stop(); } catch (e) {}")
  private static native void safeStop(AudioBufferSourceNode source);

  public AudioContext getContext() {
    return context;
  }

  public GainNode getGainNode() {
    return gainNode;
  }

  public StereoPannerNode getPanNode() {
    return panNode;
  }

  /** Receives the decoded audio buffer once the browser finishes decoding. */
  @JSFunctor
  private interface AudioBufferCallback extends JSObject {
    void accept(AudioBuffer buffer);
  }
}
