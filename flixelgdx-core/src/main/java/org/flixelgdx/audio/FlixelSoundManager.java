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

import org.flixelgdx.Flixel;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFiles;
import org.flixelgdx.manager.FlixelManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Central manager for all audio. {@link FlixelSound} instances, master volume,
 * sound groups (SFX and music), and focus-based pause/resume.
 *
 * <p>Access via {@link Flixel#sound}. Supports
 * separate groups for sound effects and music, global master volume, and
 * automatic pause when the game loses focus (and resume when it regains focus).
 *
 * <p>Until {@link Flixel#start} runs, {@code Flixel.sound} holds {@link FlixelNoopSoundManager}, which
 * plays nothing but still hands out silent {@link FlixelSound} objects, so audio calls made early never crash.
 * Starting the game replaces it with a {@link FlixelDefaultSoundManager}.
 *
 * <p>The platform's {@link FlixelSoundFactory} powers everything: install one in
 * {@link FlixelDefaultSoundManager#defaultFactory} before {@link Flixel#start} (the platform launchers do this for
 * you) and the manager builds its groups and sounds through it. Most games only need
 * {@link #play}, {@link #playMusic}, and the volume controls; use {@link #create} when you want
 * a {@link FlixelSound} configured up front without hearing it yet.
 *
 * <p>For internal paths, sounds resolve through the asset pipeline: a loaded
 * {@link FlixelSoundSource} is used when present, otherwise the source is block-loaded first.
 * All file access goes through the {@link FlixelFiles Flixel.files} seam, so
 * audio works identically from a folder, a packaged JAR, or any custom file root.
 */
public interface FlixelSoundManager extends FlixelManager {

  @Override
  default int getOrder() {
    return ORDER_SOUND;
  }

  @NotNull
  @Override
  default String getName() {
    return "flixel.sound";
  }

  /**
   * Stops session audio and rebuilds SFX and music groups on the existing engine.
   *
   * <p>Use this instead of {@link #destroy()} so the native backend is not torn down and re-created
   * in one frame (which can break PulseAudio and similar backends) unless you know for sure you don't want to
   * use the audio system anymore.
   */
  void resetSession();

  /**
   * Destroys all non-persistent {@link FlixelSound} instances tracked by this manager, including
   * the current music track if it is not persistent.
   *
   * <p>Called automatically by {@link #onStateSwitch(StateSwitchSignalData)} on every state switch. Sounds whose
   * {@link FlixelSound#isPersist()} flag is set survive the switch unchanged.
   *
   * <p>Sounds that were already destroyed (for example, via {@link FlixelSound#setAutoDestroy}) are
   * pruned from the tracking list without being double-destroyed.
   */
  void clearNonPersist();

  /**
   * Changes the global master volume by the given amount.
   *
   * @param amount The amount to change the master volume by.
   * @return The new master volume.
   */
  default float changeMasterVolume(float amount) {
    return setMasterVolume(getMasterVolume() + amount);
  }

  /**
   * Creates a sound without playing it: the escape hatch for configuring a {@link FlixelSound}
   * (volume, effects, looping) before its first {@link FlixelSound#play()}.
   *
   * <p>The sound joins the SFX group and is tracked by this manager like any played sound, so
   * state-switch cleanup and focus pausing still apply. Obtain a file handle from
   * {@link FlixelFiles Flixel.files}:
   *
   * <pre>{@code
   * FlixelSound sfx = Flixel.sound.create(Flixel.files.internal("sfx/jump.ogg"));
   * sfx.setVolume(0.8f);
   * sfx.play();
   * }</pre>
   *
   * @param file Handle to the audio file. Must not be {@code null}.
   * @return The new, idle {@link FlixelSound} instance.
   */
  @NotNull
  default FlixelSound create(@NotNull FlixelFile file) {
    return create(file, null);
  }

  /**
   * Creates a sound without playing it, in the given group.
   *
   * @param file Handle to the audio file. Must not be {@code null}.
   * @param group Sound group, or {@code null} to use the default SFX group.
   * @return The new, idle {@link FlixelSound} instance.
   */
  @NotNull
  FlixelSound create(@NotNull FlixelFile file, @Nullable FlixelSoundGroup group);

  /**
   * Plays a new sound effect (SFX group) at full volume, without looping.
   *
   * <pre>{@code
   * Flixel.sound.play(Flixel.files.internal("sfx/coin.ogg"));
   * }</pre>
   *
   * @param file Handle to the audio file. Must not be {@code null}.
   * @return The new {@link FlixelSound} instance.
   */
  @NotNull
  default FlixelSound play(@NotNull FlixelFile file) {
    return play(file, 1f, false, null);
  }

  /**
   * Plays a new sound effect at the given volume.
   *
   * @param file Handle to the audio file. Must not be {@code null}.
   * @param volume Volume to play with.
   * @return The new {@link FlixelSound} instance.
   */
  @NotNull
  default FlixelSound play(@NotNull FlixelFile file, float volume) {
    return play(file, volume, false, null);
  }

  /**
   * Plays a new sound effect.
   *
   * @param file Handle to the audio file. Must not be {@code null}.
   * @param volume Volume to play with.
   * @param looping Whether to loop.
   * @return The new {@link FlixelSound} instance.
   */
  @NotNull
  default FlixelSound play(@NotNull FlixelFile file, float volume, boolean looping) {
    return play(file, volume, looping, null);
  }

  /**
   * Plays a new sound effect.
   *
   * @param file Handle to the audio file. Must not be {@code null}.
   * @param volume Volume to play with.
   * @param looping Whether to loop.
   * @param group Sound group, or {@code null} to use the default SFX group.
   * @return The new {@link FlixelSound} instance.
   */
  @NotNull
  FlixelSound play(@NotNull FlixelFile file, float volume, boolean looping, @Nullable FlixelSoundGroup group);

  /**
   * Sets and plays the current music (SFX group), looping. Stops any previous music.
   *
   * <pre>{@code
   * Flixel.sound.playMusic(Flixel.files.internal("music/theme.ogg"));
   * }</pre>
   *
   * @param file Handle to the music file. Must not be {@code null}.
   * @return The new music {@link FlixelSound} instance.
   */
  @NotNull
  default FlixelSound playMusic(@NotNull FlixelFile file) {
    return playMusic(file, 1f, true);
  }

  /**
   * Sets and plays the current music. Stops any previous music.
   *
   * @param file Handle to the music file. Must not be {@code null}.
   * @param volume Volume.
   * @return The new music {@link FlixelSound} instance.
   */
  @NotNull
  default FlixelSound playMusic(@NotNull FlixelFile file, float volume) {
    return playMusic(file, volume, true);
  }

  /**
   * Sets and plays the current music. Stops any previous music.
   *
   * @param file Handle to the music file. Must not be {@code null}.
   * @param volume Volume.
   * @param looping Whether to loop.
   * @return The new music {@link FlixelSound} instance.
   */
  @NotNull
  FlixelSound playMusic(@NotNull FlixelFile file, float volume, boolean looping);

  /**
   * Pauses all currently playing sounds. Used when the game loses focus or
   * is minimized. Only sounds that were playing are paused; they can be
   * resumed with {@link #resume()}.
   */
  void pause();

  /**
   * Resumes all sounds that were paused by {@link #pause()}. Called when the
   * game regains focus.
   */
  void resume();

  /**
   * Returns the music that is playing, which {@link #playMusic(FlixelFile, float, boolean)} sets.
   *
   * @return The current music, or {@code null} when no music was started or it was destroyed.
   */
  @Nullable
  FlixelSound getMusic();

  /**
   * Returns the underlying backend factory for advanced use.
   *
   * @return The sound factory powering this manager.
   */
  @NotNull
  FlixelSoundFactory getFactory();

  /**
   * Returns the SFX group. Use for playing sounds or custom sounds
   * that should be categorized as SFX.
   *
   * @return The SFX group.
   */
  @NotNull
  FlixelSoundGroup getSfxGroup();

  /**
   * Returns the current master volume.
   *
   * @return Master volume in [0, 1].
   */
  float getMasterVolume();

  /**
   * Sets the global master volume applied to all sounds.
   *
   * @param volume New master volume (values outside [0, 1] are clamped).
   * @return The clamped master volume.
   */
  float setMasterVolume(float volume);
}
