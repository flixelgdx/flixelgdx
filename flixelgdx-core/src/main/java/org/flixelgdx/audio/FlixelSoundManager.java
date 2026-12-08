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
 * sound groups (master, music, and SFX), and focus-based pause/resume.
 *
 * <p>Access via {@link Flixel#sound}. Every sound plays through a tree of {@link FlixelSoundGroup}s.
 * The {@link #getMasterGroup() master} group is the root, and the manager creates a
 * {@link #getMusicGroup() music} group and an {@link #getSfxGroup() SFX} group under it. Sounds go
 * into the SFX group and music into the music group unless you choose otherwise, and
 * {@link #createGroup(FlixelSoundGroup)} adds your own groups to the tree. Audio pauses
 * automatically when the game loses focus (and resumes when it regains focus).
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
   * Stops session audio and rebuilds the SFX and music groups on the existing engine.
   *
   * <p>Every sound is destroyed, and so are the SFX and music groups along with every group below
   * them; fresh ones take their place under the master group. Groups you created directly under
   * the master group survive. The master group is resumed and keeps its volume.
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
   * Sets and plays the current music (music group), looping. Stops any previous music.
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
   * Pauses all audio by pausing the {@link #getMasterGroup() master group}. Used when the game
   * loses focus or is minimized; {@link #resume()} brings it back.
   */
  void pause();

  /**
   * Resumes the {@link #getMasterGroup() master group} after {@link #pause()}. Called when the
   * game regains focus. Groups you paused yourself stay paused.
   */
  void resume();

  /**
   * Creates a group under the {@link #getMasterGroup() master group}.
   *
   * <pre>{@code
   * FlixelSoundGroup ambience = Flixel.sound.createGroup();
   * ambience.setVolume(0.4f);
   * Flixel.sound.play(Flixel.files.internal("sounds/wind.ogg"), 1f, true, ambience);
   * }</pre>
   *
   * @return The new group.
   */
  @NotNull
  default FlixelSoundGroup createGroup() {
    return createGroup(null);
  }

  /**
   * Creates a group under {@code parent}, so the parent's volume and pause apply to it as well.
   *
   * <pre>{@code
   * FlixelSoundGroup footsteps = Flixel.sound.createGroup(Flixel.sound.getSfxGroup());
   * }</pre>
   *
   * @param parent The group the new one plays through, or {@code null} for the master group.
   * @return The new group.
   * @throws IllegalArgumentException If {@code parent} was destroyed.
   */
  @NotNull
  FlixelSoundGroup createGroup(@Nullable FlixelSoundGroup parent);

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
   * Returns the master group: the root of the group tree, whose volume and pause reach every sound
   * that plays through a group.
   *
   * @return The master group.
   */
  @NotNull
  FlixelSoundGroup getMasterGroup();

  /**
   * Returns the music group, which {@link #playMusic(FlixelFile, float, boolean)} plays into. It
   * sits under the master group.
   *
   * @return The music group.
   */
  @NotNull
  FlixelSoundGroup getMusicGroup();

  /**
   * Returns the SFX group, which sounds play into when no group is given. It sits under the master
   * group.
   *
   * @return The SFX group.
   */
  @NotNull
  FlixelSoundGroup getSfxGroup();

  /**
   * Returns the master group's volume.
   *
   * @return Master volume.
   */
  float getMasterVolume();

  /**
   * Sets the master group's volume, which applies to all sounds.
   *
   * @param volume New master volume (values outside [0, 1] are clamped).
   * @return The clamped master volume.
   */
  float setMasterVolume(float volume);
}
