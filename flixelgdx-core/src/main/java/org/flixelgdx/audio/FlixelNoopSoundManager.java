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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Safe default {@link FlixelSoundManager} that {@link Flixel#sound Flixel.sound} holds before the game starts.
 *
 * <p>Nothing is ever heard. Every {@code play...} and {@code create...} call returns a new silent
 * {@link FlixelSound} that remembers its settings (volume, looping, and so on) but has no voice behind it, so code
 * that uses the sound it gets back keeps working. Those sounds are not tracked, so they are not cleaned up on a
 * state switch and are not carried over to the real manager. The master volume stays at {@code 1}.
 */
public enum FlixelNoopSoundManager implements FlixelSoundManager {

  /** Shared no-op instance. */
  INSTANCE;

  private final FlixelSoundGroup masterGroup = new FlixelNoopSoundFactory.NoopGroup(null);
  private final FlixelSoundGroup musicGroup = new FlixelNoopSoundFactory.NoopGroup(masterGroup);
  private final FlixelSoundGroup sfxGroup = new FlixelNoopSoundFactory.NoopGroup(masterGroup);

  @Override
  public void resetSession() {}

  @Override
  public void clearNonPersist() {}

  @NotNull
  @Override
  public FlixelSound create(@NotNull FlixelFile file, @Nullable FlixelSoundGroup group) {
    return new FlixelNoopSoundFactory.NoopSound();
  }

  @NotNull
  @Override
  public FlixelSound play(@NotNull FlixelFile file, float volume, boolean looping, @Nullable FlixelSoundGroup group) {
    FlixelSound sound = new FlixelNoopSoundFactory.NoopSound();
    sound.setVolume(volume);
    sound.setLooped(looping);
    return sound;
  }

  @NotNull
  @Override
  public FlixelSound playMusic(@NotNull FlixelFile file, float volume, boolean looping) {
    return play(file, volume, looping, null);
  }

  @NotNull
  @Override
  public FlixelSoundGroup createGroup(@Nullable FlixelSoundGroup parent) {
    return new FlixelNoopSoundFactory.NoopGroup(parent != null ? parent : masterGroup);
  }

  @Override
  public void pause() {}

  @Override
  public void resume() {}

  /**
   * Returns {@code null}, since this manager never plays music.
   *
   * @return Always {@code null}.
   */
  @Nullable
  @Override
  public FlixelSound getMusic() {
    return null;
  }

  @NotNull
  @Override
  public FlixelSoundFactory getFactory() {
    return FlixelNoopSoundFactory.INSTANCE;
  }

  @NotNull
  @Override
  public FlixelSoundGroup getMasterGroup() {
    return masterGroup;
  }

  @NotNull
  @Override
  public FlixelSoundGroup getMusicGroup() {
    return musicGroup;
  }

  @NotNull
  @Override
  public FlixelSoundGroup getSfxGroup() {
    return sfxGroup;
  }

  @Override
  public float getMasterVolume() {
    return 1f;
  }

  /**
   * Ignores the new volume, since this manager plays nothing.
   *
   * @param volume Ignored.
   * @return Always {@code 1}, the unchanged master volume.
   */
  @Override
  public float setMasterVolume(float volume) {
    return 1f;
  }
}
