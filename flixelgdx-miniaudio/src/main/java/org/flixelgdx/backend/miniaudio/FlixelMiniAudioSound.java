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
import org.flixelgdx.audio.FlixelSound;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A {@link FlixelSound} backed by one miniaudio voice.
 *
 * <p>Every gameplay-facing behavior (fades, completion signals, effect bookkeeping) lives in the
 * shared {@link FlixelSound} base; this subclass only forwards audio operations to the native
 * library through a {@link FlixelMiniAudioBinding}.
 */
public class FlixelMiniAudioSound extends FlixelSound {

  /** Native miniaudio engine handle. */
  private final long engine;

  /** Native miniaudio sound handle, or {@code 0} once disposed. */
  private long handle;

  @NotNull
  private final FlixelMiniAudioBinding binding;

  /**
   * The sound's length in milliseconds, read once when the sound is created.
   *
   * <p>For streamed formats such as MP3, miniaudio measures the length by scanning the whole
   * stream, which seeks the same decoder the audio thread is reading from. Doing that while the
   * sound plays races with playback and can crash, so it is done once, before the sound has ever
   * started. A sound's length never changes, so the cached value is always correct.
   */
  private final float length;

  /** Cached pitch; miniaudio has no pitch getter. */
  private float pitch = 1f;

  /** Cached pan; miniaudio has no pan getter. */
  private float pan = 0f;

  /**
   * Wraps a native sound handle that was already loaded into {@code group}.
   *
   * @param binding How to call the native library.
   * @param engine The engine handle.
   * @param handle The native handle from {@link FlixelMiniAudioBinding#soundLoad}.
   * @param group The group this sound plays through, or {@code null} for none.
   */
  FlixelMiniAudioSound(@NotNull FlixelMiniAudioBinding binding, long engine, long handle,
      @Nullable FlixelSoundGroup group) {
    super(group);
    this.binding = binding;
    this.engine = engine;
    this.handle = handle;
    this.length = handle == 0L ? 0f : binding.soundGetLength(handle) * 1000f;
  }

  @NotNull
  @Override
  public FlixelSound resume() {
    if (handle != 0L) {
      binding.soundStart(handle);
    }
    return this;
  }

  @NotNull
  @Override
  public FlixelSound pause() {
    if (handle != 0L) {
      binding.soundStop(handle);
    }
    return this;
  }

  @Override
  protected boolean isEnd() {
    return handle == 0L || binding.soundIsAtEnd(handle);
  }

  @Override
  public float getVolume() {
    return handle == 0L ? 0f : binding.soundGetVolume(handle);
  }

  @Override
  public FlixelSound setVolume(float volume) {
    if (handle != 0L) {
      binding.soundSetVolume(handle, volume);
    }
    return this;
  }

  @Override
  public float getPitch() {
    return pitch;
  }

  @Override
  public FlixelSound setPitch(float pitch) {
    this.pitch = pitch;
    if (handle != 0L) {
      binding.soundSetPitch(handle, pitch);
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
    if (handle != 0L) {
      binding.soundSetPan(handle, pan);
    }
    return this;
  }

  @Override
  public float getTime() {
    return handle == 0L ? 0f : binding.soundGetCursor(handle) * 1000f;
  }

  @Override
  public FlixelSound setTime(float timeMs) {
    if (handle != 0L) {
      binding.soundSeek(handle, timeMs / 1000f);
    }
    return this;
  }

  @Override
  public float getLength() {
    return handle == 0L ? 0f : length;
  }

  @Override
  public boolean isLooped() {
    return handle != 0L && binding.soundIsLooping(handle);
  }

  @Override
  public FlixelSound setLooped(boolean looped) {
    if (handle != 0L) {
      binding.soundSetLooping(handle, looped);
    }
    return this;
  }

  @Override
  public boolean isPlaying() {
    return handle != 0L && binding.soundIsPlaying(handle);
  }

  @Override
  protected void applyPosition(float x, float y, float z) {
    if (handle != 0L) {
      binding.soundSetPosition(handle, x, y, z);
    }
  }

  @Override
  protected void onGroupChanged() {
    FlixelMiniAudioEffects.route(binding, engine, handle, this, FlixelMiniAudioGroup.handleOf(getGroup()));
  }

  @Nullable
  @Override
  protected FlixelAudioEffect.Peer createEffectPeer(@NotNull FlixelAudioEffect effect) {
    return handle != 0L ? FlixelMiniAudioEffects.createPeer(binding, engine, effect) : null;
  }

  @Override
  protected void onEffectsChanged() {
    FlixelMiniAudioEffects.route(binding, engine, handle, this, FlixelMiniAudioGroup.handleOf(getGroup()));
  }

  @Override
  protected void disposeAudio() {
    if (handle != 0L) {
      binding.soundUninit(handle);
      handle = 0L;
    }
  }

  /**
   * Returns the native sound handle, for platform code that calls the binding directly.
   *
   * @return The sound pointer, or {@code 0} once destroyed.
   */
  public long getHandle() {
    return handle;
  }
}
