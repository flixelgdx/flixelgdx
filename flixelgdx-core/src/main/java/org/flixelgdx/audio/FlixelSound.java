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

import org.flixelgdx.FlixelBasic;
import org.flixelgdx.asset.FlixelAsset;
import org.flixelgdx.signal.FlixelSignal;
import org.flixelgdx.tween.FlixelTween;
import org.flixelgdx.tween.settings.FlixelTweenSettings;
import org.flixelgdx.tween.settings.FlixelTweenType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One playable sound instance, implemented by the platform's audio backend.
 *
 * <p>Provides volume, pitch, pan, play/pause/stop/resume, fade-in/fade-out,
 * position (time), and an {@link #onComplete} signal when the sound finishes (for non-looping sounds).
 *
 * <p>A sound is also a {@link FlixelAudioNode}, so it can carry its own {@link FlixelAudioEffect}s,
 * which run before the effects of the group it plays through.
 *
 * <p>Backends (miniaudio on native platforms, the Web Audio API on web) extend this class and
 * implement the abstract methods directly; all the gameplay-facing behavior
 * (fades, completion signals, effect-chain bookkeeping, persistence rules) lives here so it
 * works identically on every platform. Obtain instances from
 * {@link FlixelSoundManager#play Flixel.sound.play(...)},
 * {@link FlixelSoundManager#playMusic Flixel.sound.playMusic(...)}, or the non-playing
 * {@link FlixelSoundManager#create Flixel.sound.create(...)} escape hatch.
 *
 * <p>This class implements {@link FlixelAsset}{@code <FlixelSound>} for a refcount contract:
 * each instance {@link #retain()}s once on construction, and {@link #destroy()}
 * {@link #release()}s to balance it. Use extra {@link #retain()} / {@link #release()} for
 * advanced sharing. {@link #isPersist() persist} controls state-switch behavior.
 */
public abstract class FlixelSound extends FlixelBasic implements FlixelAsset<FlixelSound>, FlixelAudioNode {

  /** Signal dispatched when the sound reaches its end (non-looping). */
  @NotNull
  public final FlixelSignal<Void> onComplete = new FlixelSignal<>();

  @NotNull
  private final String path;

  @NotNull
  private final FlixelEffectChain effects = new FlixelEffectChain(this);

  @Nullable
  private FlixelSoundManager manager;

  @Nullable
  private FlixelSoundGroup group;

  @Nullable
  private FlixelAsset<FlixelSoundSource> sourceAsset;

  private int refCount;

  /** World x position for proximity/panning. */
  private float x;

  /** World y position for proximity/panning. */
  private float y;

  /** If set, playback stops at this position in milliseconds. */
  @Nullable
  private Float endTimeMs;

  /** Current fade tween, so it can be canceled when starting a new fade. */
  @Nullable
  private FlixelTween fadeTween;

  /** When true, {@link #destroy()} is called when the sound finishes (non-looping). */
  private boolean autoDestroy;

  /** When true, this sound is not automatically destroyed on state switch. */
  private boolean persist;

  /** Guards {@link #onComplete} so it fires at most once per play session. */
  private boolean completeFired;

  /**
   * Creates a new sound outside every group. Backends call this from their constructor.
   */
  protected FlixelSound() {
    super();
    this.path = "__flixel_sound__/" + id;
    retain();
  }

  /**
   * Creates a new sound that plays through {@code group}. Backends call this from their constructor,
   * after routing their native voice into the group's.
   *
   * @param group The group to join, or {@code null} for none.
   * @throws IllegalArgumentException If {@code group} was destroyed.
   */
  protected FlixelSound(@Nullable FlixelSoundGroup group) {
    this();
    if (group != null) {
      if (group.isDestroyed()) {
        throw new IllegalArgumentException("Cannot create a sound in a destroyed group.");
      }
      group.addSound(this);
      this.group = group;
    }
  }

  @NotNull
  @Override
  public String getPath() {
    return path;
  }

  @NotNull
  @Override
  public FlixelSound get() {
    return this;
  }

  @Override
  public boolean isLoaded() {
    return true;
  }

  @Override
  public int getRefCount() {
    return refCount;
  }

  @NotNull
  @Override
  public FlixelSound retain() {
    refCount++;
    return this;
  }

  @NotNull
  @Override
  public FlixelSound release() {
    if (refCount <= 0) {
      refCount = 0;
      return this;
    }
    refCount--;
    return this;
  }

  /** {@inheritDoc} */
  @Override
  public void addEffect(@NotNull FlixelAudioEffect effect) {
    addEffect(effect, effects.size());
  }

  /** {@inheritDoc} */
  @Override
  public void addEffect(@NotNull FlixelAudioEffect effect, int index) {
    effects.add(effect, index);
  }

  @Override
  public boolean removeEffect(@NotNull FlixelAudioEffect effect) {
    return effects.remove(effect);
  }

  @Override
  public void clearEffects() {
    effects.clear();
  }

  /**
   * Returns the current volume.
   *
   * @return Volume level (0 = silent, 1 = default, values above 1 are allowed).
   */
  public abstract float getVolume();

  /**
   * Sets the volume.
   *
   * @param volume Volume level (0 = silent, 1 = default, values above 1 amplify).
   * @return {@code this} for chaining.
   */
  public abstract FlixelSound setVolume(float volume);

  /**
   * Returns the pitch multiplier.
   *
   * @return Pitch multiplier; 1 = default, values above 1 raise pitch.
   */
  public abstract float getPitch();

  /**
   * Sets the pitch multiplier.
   *
   * @param pitch Pitch value; must be greater than 0.
   * @return {@code this} for chaining.
   */
  public abstract FlixelSound setPitch(float pitch);

  /**
   * Returns the stereo pan.
   *
   * @return Pan in [-1, 1]; -1 = left, 0 = center, 1 = right.
   */
  public abstract float getPan();

  /**
   * Sets the stereo pan.
   *
   * @param pan Pan value in [-1, 1].
   * @return {@code this} for chaining.
   */
  public abstract FlixelSound setPan(float pan);

  /**
   * Returns the current playback position in milliseconds.
   *
   * <p>If set while paused, the change takes effect after {@link #resume()}.
   *
   * @return Playback position in milliseconds.
   */
  public abstract float getTime();

  /**
   * Sets the playback position in milliseconds.
   *
   * @param timeMs The time to set the playback position to in milliseconds.
   * @return {@code this} for chaining.
   */
  public abstract FlixelSound setTime(float timeMs);

  /**
   * Returns the total length of the sound in milliseconds.
   *
   * @return Duration in milliseconds, or 0 if unknown.
   */
  public abstract float getLength();

  /**
   * Returns whether this sound is set to loop.
   *
   * @return {@code true} if looping is enabled.
   */
  public abstract boolean isLooped();

  /**
   * Returns whether this sound is set to loop.
   *
   * @return {@code true} if looping is enabled.
   */
  public boolean getLooped() {
    return isLooped();
  }

  /**
   * Enables or disables looping.
   *
   * @param looped {@code true} to loop, {@code false} to play once.
   * @return {@code this} for chaining.
   */
  public abstract FlixelSound setLooped(boolean looped);

  /**
   * Returns whether this sound is currently playing.
   *
   * @return {@code true} if the sound is actively playing.
   */
  public abstract boolean isPlaying();

  /**
   * Returns whether this sound is currently playing.
   *
   * @return {@code true} if the sound is actively playing.
   */
  public boolean getPlaying() {
    return isPlaying();
  }

  /**
   * Plays the sound from the beginning.
   *
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound play() {
    return play(true, 0f);
  }

  /**
   * Plays the sound.
   *
   * @param forceRestart Should the sound be restarted if it is already playing?
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound play(boolean forceRestart) {
    return play(forceRestart, 0f);
  }

  /**
   * Plays the sound.
   *
   * @param forceRestart Whether to restart the sound if it is already playing.
   * @param startTimeMs The time to start the sound at in milliseconds.
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound play(boolean forceRestart, float startTimeMs) {
    cancelFadeTween();
    completeFired = false;
    if (forceRestart) {
      setTime(startTimeMs);
    }
    resume();
    return this;
  }

  /**
   * Pauses the sound at its current position.
   *
   * @return {@code this} for chaining.
   */
  @NotNull
  public abstract FlixelSound pause();

  /**
   * Stops the sound and resets position to 0.
   *
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound stop() {
    cancelFadeTween();
    pause();
    setTime(0f);
    return this;
  }

  /**
   * Resumes from the current position after a pause.
   *
   * @return {@code this} for chaining.
   */
  @NotNull
  public abstract FlixelSound resume();

  /**
   * Returns the position (in milliseconds) at which playback will stop, or
   * {@code null} if the sound will play to the end.
   *
   * @return End time in milliseconds, or {@code null}.
   */
  @Nullable
  public Float getEndTime() {
    return endTimeMs;
  }

  /**
   * Sets the position (ms) at which to stop. {@code null} means play to the end.
   *
   * @param endTimeMs End time in milliseconds, or {@code null}.
   * @return {@code this} for chaining.
   */
  public FlixelSound setEndTime(@Nullable Float endTimeMs) {
    this.endTimeMs = endTimeMs;
    return this;
  }

  /**
   * Fades in from 0 to 1 over the given duration (seconds).
   *
   * @param durationSeconds Fade duration in seconds.
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound fadeIn(float durationSeconds) {
    return fadeIn(durationSeconds, 0f, 1f);
  }

  /**
   * Fades volume from {@code from} to {@code to} over {@code durationSeconds}.
   *
   * @param durationSeconds Fade duration in seconds.
   * @param from Start volume.
   * @param to End volume.
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound fadeIn(float durationSeconds, float from, float to) {
    cancelFadeTween();
    setVolume(from);
    fadeTween = FlixelTween.tween(this, new FlixelTweenSettings(FlixelTweenType.ONESHOT)
        .setDuration(durationSeconds)
        .addGoal(this::getVolume, to, this::setVolume));
    return this;
  }

  /**
   * Fades out to 0 over the given duration (seconds).
   *
   * @param durationSeconds Fade duration in seconds.
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound fadeOut(float durationSeconds) {
    return fadeOut(durationSeconds, 0f);
  }

  /**
   * Fades volume to {@code to} over {@code durationSeconds}.
   *
   * @param durationSeconds Fade duration in seconds.
   * @param to Target volume (typically 0).
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound fadeOut(float durationSeconds, float to) {
    cancelFadeTween();
    fadeTween = FlixelTween.tween(this, new FlixelTweenSettings(FlixelTweenType.ONESHOT)
        .setDuration(durationSeconds)
        .addGoal(this::getVolume, to, this::setVolume));
    return this;
  }

  /**
   * Returns the tween used for fade-in/fade-out, if any.
   *
   * @return The active fade tween, or {@code null}.
   */
  @Nullable
  public FlixelTween getFadeTween() {
    return fadeTween;
  }

  /**
   * Returns the X position in world coordinates (for proximity/panning).
   *
   * @return World X position.
   */
  public float getX() {
    return x;
  }

  /**
   * Returns the Y position in world coordinates (for proximity/panning).
   *
   * @return World Y position.
   */
  public float getY() {
    return y;
  }

  /**
   * Sets world position for proximity/panning.
   *
   * @param x World X coordinate.
   * @param y World Y coordinate.
   * @return {@code this} for chaining.
   */
  public FlixelSound setPosition(float x, float y) {
    this.x = x;
    this.y = y;
    applyPosition(x, y, 0f);
    return this;
  }

  /**
   * Returns whether this sound auto-destroys when playback completes.
   *
   * @return {@code true} if auto-destroy is enabled.
   */
  public boolean isAutoDestroy() {
    return autoDestroy;
  }

  /**
   * Sets whether this sound auto-destroys when playback completes.
   *
   * @param autoDestroy {@code true} to enable auto-destroy.
   * @return {@code this} for chaining.
   */
  public FlixelSound setAutoDestroy(boolean autoDestroy) {
    this.autoDestroy = autoDestroy;
    return this;
  }

  /**
   * Returns whether this sound persists across state transitions.
   *
   * @return {@code true} if this sound keeps playing when the game state changes.
   */
  public boolean isPersist() {
    return persist;
  }

  /**
   * Returns whether this sound persists across state transitions.
   *
   * @return {@code true} if this sound keeps playing when the game state changes.
   */
  public boolean getPersist() {
    return persist;
  }

  /**
   * Sets whether this sound persists across state transitions.
   *
   * @param persist {@code true} to keep this sound playing when the game state changes.
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound setPersist(boolean persist) {
    this.persist = persist;
    return this;
  }

  /**
   * Returns the manager that {@code this} sound is a member of.
   *
   * @return The manager, or {@code null} if not assigned to one.
   */
  @Nullable
  public FlixelSoundManager getManager() {
    return manager;
  }

  /**
   * Sets the manager that {@code this} sound is a member of.
   *
   * @param manager The manager to set.
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound setManager(@Nullable FlixelSoundManager manager) {
    this.manager = manager;
    return this;
  }

  @Override
  public int getEffectCount() {
    return effects.size();
  }

  @NotNull
  @Override
  public FlixelAudioEffect getEffect(int index) {
    return effects.get(index);
  }

  /**
   * Returns the group this sound plays through.
   *
   * @return The group, or {@code null} when the sound plays straight to the output device.
   */
  @Nullable
  public FlixelSoundGroup getGroup() {
    return group;
  }

  /**
   * Moves this sound to another group, so that group's volume, pause, and effects apply to it.
   *
   * <pre>{@code
   * FlixelSound radio = Flixel.sound.play(Flixel.files.internal("music/radio.ogg"));
   * radio.setGroup(Flixel.sound.getMusicGroup()); // Follows the music slider from now on.
   * }</pre>
   *
   * @param group The new group, or {@code null} to play straight to the output device, ignoring
   *     every group volume.
   * @return {@code this} for chaining.
   * @throws IllegalArgumentException If {@code group} was destroyed.
   */
  @NotNull
  public FlixelSound setGroup(@Nullable FlixelSoundGroup group) {
    if (group == this.group) {
      return this;
    }
    if (group != null && group.isDestroyed()) {
      throw new IllegalArgumentException("Cannot move a sound into a destroyed group.");
    }
    if (this.group != null) {
      this.group.removeSound(this);
    }
    this.group = group;
    if (group != null) {
      group.addSound(this);
    }
    onGroupChanged();
    return this;
  }

  /**
   * Attaches the backing {@link FlixelAsset} handle for the {@link FlixelSoundSource} that was
   * retained when this sound was created through {@link FlixelSoundManager}. The handle is
   * released in {@link #destroy()} so the source asset's reference count is decremented.
   *
   * @param sourceAsset The retained source handle, or {@code null} to clear it.
   * @return {@code this} for chaining.
   */
  @NotNull
  public FlixelSound setSourceAsset(@Nullable FlixelAsset<FlixelSoundSource> sourceAsset) {
    this.sourceAsset = sourceAsset;
    return this;
  }

  @Override
  public void update(float elapsed) {
    if (!active || !exists) {
      return;
    }

    if (isEnd() && !isLooped() && !completeFired) {
      completeFired = true;
      onComplete.dispatch();
      if (autoDestroy) {
        destroy();
      }
      return;
    }

    if (endTimeMs != null && getTime() >= endTimeMs) {
      stop();
      onComplete.dispatch();
      if (autoDestroy) {
        destroy();
      }
    }
  }

  @Override
  public void destroy() {
    super.destroy();
    release();
    if (sourceAsset != null) {
      sourceAsset.release();
      sourceAsset = null;
    }
    cancelFadeTween();
    onComplete.clear();
    pause();
    setTime(0f);
    setPitch(1f);
    setPan(0f);
    setPosition(0f, 0f);
    endTimeMs = null;
    autoDestroy = false;
    persist = false;
    completeFired = false;
    effects.detachAll();
    disposeAudio();
    if (group != null) {
      group.removeSound(this);
      group = null;
    }
  }

  /**
   * Returns {@code true} when the cursor is at or past the end of the stream.
   * Used internally by {@link #update(float)} to fire {@link #onComplete}.
   */
  protected abstract boolean isEnd();

  /**
   * Applies a 3-D position for spatial audio. Backends without spatial audio ignore this.
   * Called by {@link #setPosition(float, float)} and {@link #destroy()}.
   *
   * @param x X position.
   * @param y Y position.
   * @param z Z position.
   */
  protected abstract void applyPosition(float x, float y, float z);

  /** Releases the backend voice's native resources. Called at the end of {@link #destroy()}. */
  protected abstract void disposeAudio();

  /**
   * Lets the backend route this sound's voice into its new group. Called by
   * {@link #setGroup(FlixelSoundGroup)} after the membership has changed. Does nothing by default.
   */
  protected void onGroupChanged() {}

  /**
   * Lets the backend build its side of an effect that was just added. Returns {@code null} by
   * default, which lets audio through unchanged.
   *
   * @param effect The effect being added.
   * @return The backend's effect, or {@code null} if this backend does not support it.
   */
  @Nullable
  protected FlixelAudioEffect.Peer createEffectPeer(@NotNull FlixelAudioEffect effect) {
    return null;
  }

  /**
   * Lets the backend route audio through the effect chain again after an effect was added or
   * removed. Read the chain with {@link #getEffectCount()} and {@link #getEffect(int)}. Does nothing
   * by default.
   */
  protected void onEffectsChanged() {}

  private void cancelFadeTween() {
    if (fadeTween != null) {
      fadeTween.cancel();
      fadeTween = null;
    }
  }
}
