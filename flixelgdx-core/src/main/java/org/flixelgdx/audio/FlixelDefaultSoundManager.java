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
import org.flixelgdx.FlixelGame;
import org.flixelgdx.asset.FlixelAsset;
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFiles;
import org.flixelgdx.signal.FlixelSignalData.StateSwitchSignalData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The standard {@link FlixelSoundManager}, installed as {@code Flixel.sound} when the game starts.
 *
 * <p>It builds every group and sound through a {@link FlixelSoundFactory} (by default
 * {@link #defaultFactory}). For internal paths, sounds resolve through the asset pipeline: a loaded
 * {@link FlixelSoundSource} is used when present, otherwise the source is block-loaded first. All file access
 * goes through the {@link FlixelFiles Flixel.files} seam, so audio works identically from a folder, a packaged
 * JAR, or any custom file root.
 */
public class FlixelDefaultSoundManager implements FlixelSoundManager {

  /**
   * The platform-specific sound factory used when the game starts and builds {@code Flixel.sound}.
   *
   * <p>Platform launchers replace this with a real backend (for example, miniaudio on desktop or
   * the Web Audio API on HTML5) before {@link Flixel#start} runs. Leaving it as-is gives a silent
   * no-op, so audio calls never crash even if no factory is installed.
   *
   * <p>Example (in a platform launcher, before {@link Flixel#start}):
   * <pre>{@code
   * FlixelDefaultSoundManager.defaultFactory = FlixelMiniAudioFactory.create(new FlixelMiniAudioFfm());
   * }</pre>
   */
  public static FlixelSoundFactory defaultFactory = FlixelNoopSoundFactory.INSTANCE;

  private static final String[] AUDIO_EXTENSIONS = { ".mp3", ".ogg", ".wav", ".flac" };

  @Nullable
  private FlixelSound music;
  private final FlixelSoundFactory factory;
  private final FlixelArray<FlixelSound> activeSounds = new FlixelArray<>(false, 8);

  private final FlixelSoundGroup masterGroup;
  private FlixelSoundGroup musicGroup;
  private FlixelSoundGroup sfxGroup;

  /**
   * Constructs a new audio manager using the given backend factory.
   *
   * @param factory The platform-specific sound factory.
   */
  public FlixelDefaultSoundManager(@NotNull FlixelSoundFactory factory) {
    this.factory = factory;
    masterGroup = factory.createGroup(null);
    musicGroup = factory.createGroup(masterGroup);
    sfxGroup = factory.createGroup(masterGroup);
    FlixelSoundSourceLoader loader = new FlixelSoundSourceLoader();
    for (String ext : AUDIO_EXTENSIONS) {
      Flixel.assets.registerLoader(ext, loader);
    }
  }

  @Override
  public void resetSession() {
    if (music != null) {
      music.destroy();
      music = null;
    }
    for (int i = 0; i < activeSounds.getSize(); i++) {
      FlixelSound s = activeSounds.get(i);
      if (s.isExists()) {
        s.destroy();
      }
    }
    activeSounds.clear();
    musicGroup.destroy();
    sfxGroup.destroy();
    musicGroup = factory.createGroup(masterGroup);
    sfxGroup = factory.createGroup(masterGroup);
    masterGroup.resume();
  }

  @Override
  public void clearNonPersist() {
    for (int i = activeSounds.getSize() - 1; i >= 0; i--) {
      FlixelSound s = activeSounds.get(i);
      if (!s.isExists()) {
        activeSounds.removeIndex(i);
      } else if (!s.isPersist()) {
        s.destroy();
        activeSounds.removeIndex(i);
      }
    }
    if (music != null && !music.isPersist()) {
      music.destroy();
      music = null;
    }
  }

  @Override
  @NotNull
  public FlixelSound create(@NotNull FlixelFile file, @Nullable FlixelSoundGroup group) {
    FlixelSoundGroup targetGroup = (group != null) ? group : sfxGroup;
    FlixelSound sound = buildSound(file, targetGroup);
    sound.setManager(this);
    activeSounds.add(sound);
    return sound;
  }

  @Override
  @NotNull
  public FlixelSound play(@NotNull FlixelFile file, float volume, boolean looping, @Nullable FlixelSoundGroup group) {
    FlixelSoundGroup targetGroup = (group != null) ? group : sfxGroup;
    return createAndPlay(file, volume, looping, targetGroup);
  }

  @Override
  @NotNull
  public FlixelSound playMusic(@NotNull FlixelFile file, float volume, boolean looping) {
    if (music != null) {
      music.destroy();
      music = null;
    }
    music = createAndPlay(file, volume, looping, musicGroup);
    return music;
  }

  @Override
  @NotNull
  public FlixelSoundGroup createGroup(@Nullable FlixelSoundGroup parent) {
    return factory.createGroup(parent != null ? parent : masterGroup);
  }

  /**
   * Builds a new {@link FlixelSound} from {@code file} without starting playback.
   *
   * <p>A file goes through the asset manager cache (keyed by its path) only when it points at the
   * same location the asset manager would read for that path, which is the usual case for
   * {@link FlixelFiles#internal Flixel.files.internal} handles. Any other file (for example from
   * {@link FlixelFiles#absolute Flixel.files.absolute}, {@link FlixelFiles#external Flixel.files.external},
   * or {@link FlixelFiles#local Flixel.files.local}) is read directly from the handle that was passed
   * in, so the asset manager never tries to re-resolve its path as an internal asset.
   *
   * @param file Handle to the audio file.
   * @param targetGroup The group to create the sound in.
   * @return The new {@link FlixelSound} instance.
   */
  @NotNull
  private FlixelSound buildSound(@NotNull FlixelFile file, @NotNull FlixelSoundGroup targetGroup) {
    String path = file.getPath();
    FlixelAssetManager assets = Flixel.assets;
    if (!isAssetFile(assets, file)) {
      FlixelSoundBuffer buffer = FlixelSoundBuffer.read(file.getAbsolutePath(), file);
      return factory.createSound(buffer, targetGroup);
    }
    if (!assets.isLoaded(path)) {
      assets.queue(path);
      assets.finishLoadingAsset(path);
    }
    FlixelAsset<FlixelSoundSource> sourceHandle = assets.get(path);
    FlixelSound sound = sourceHandle.get().create(targetGroup);
    sound.setSourceAsset(sourceHandle.retain());
    return sound;
  }

  /**
   * Returns {@code true} when {@code file} is the same file the asset manager would read for its
   * path, meaning it is safe to load and cache it through the asset pipeline.
   *
   * <p>The resolved file must also exist. Some backends fall back to a classpath handle whose
   * absolute path is just the raw path, so an absolute path that is not an asset could otherwise
   * look like a match.
   *
   * @param assets The asset manager that would load the file.
   * @param file The file to check.
   * @return {@code true} if the asset manager resolves the file's path to the same, existing location.
   */
  private static boolean isAssetFile(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
    String path = file.getPath();
    if (path.isEmpty()) {
      return false;
    }
    FlixelFile resolved = assets.resolveFile(path);
    return resolved.exists() && resolved.getAbsolutePath().equals(file.getAbsolutePath());
  }

  /**
   * Builds a new {@link FlixelSound} from {@code file}, starts playback, and returns it.
   *
   * @param file Handle to the audio file.
   * @param volume The volume to play the sound at.
   * @param looping If {@code true}, the sound will loop.
   * @param targetGroup The group to play the sound in.
   * @return The new {@link FlixelSound} instance.
   */
  @NotNull
  private FlixelSound createAndPlay(
      @NotNull FlixelFile file,
      float volume,
      boolean looping,
      @NotNull FlixelSoundGroup targetGroup) {
    FlixelSound sound = buildSound(file, targetGroup);
    sound.setVolume(volume);
    sound.setLooped(looping);
    sound.play();
    activeSounds.add(sound);
    return sound;
  }

  /**
   * Ticks all active sounds so that {@link FlixelSound#onComplete} fires and
   * {@link FlixelSound#setAutoDestroy auto-destroy} is honored.
   *
   * <p>Called automatically by {@link FlixelGame} every frame
   * inside the game-update block; do not call this manually.
   *
   * <p>Sounds whose {@link FlixelSound#isExists() exists} flag is {@code false} (e.g.
   * because they auto-destroyed inside their own {@code update()}) are pruned from the
   * tracking list during this pass.
   *
   * @param elapsed Time in seconds since the last frame.
   */
  @Override
  public void update(float elapsed) {
    for (int i = activeSounds.getSize() - 1; i >= 0; i--) {
      FlixelSound s = activeSounds.get(i);
      if (s.isExists()) {
        s.update(elapsed);
      }
      if (!s.isExists()) {
        activeSounds.removeIndex(i);
      }
    }
  }

  @Override
  public void pause() {
    masterGroup.pause();
  }

  @Override
  public void resume() {
    masterGroup.resume();
  }

  /** Pauses every sound through {@link #pause()} when the window loses focus and {@link Flixel#autoPause} is on. */
  @Override
  public void onFocusLost() {
    if (Flixel.autoPause) {
      pause();
    }
  }

  /**
   * Resumes every sound through {@link #resume()} when the window regains focus and {@link Flixel#autoPause} is on,
   * unless the game itself is still paused.
   */
  @Override
  public void onFocusGained() {
    FlixelGame game = Flixel.game;
    if (Flixel.autoPause && (game == null || !game.isGamePaused())) {
      resume();
    }
  }

  /**
   * Pauses or resumes every sound along with the game, for example when the debugger pauses it.
   *
   * @param paused {@code true} when the game was just paused, {@code false} when it was resumed.
   */
  @Override
  public void onPaused(boolean paused) {
    if (paused) {
      pause();
    } else {
      resume();
    }
  }

  /**
   * Destroys the sounds of the old state through {@link #clearNonPersist()}, after the old state
   * was destroyed and before the new one starts any.
   *
   * @param data Holds the state that was just destroyed.
   */
  @Override
  public void onStateSwitch(@NotNull StateSwitchSignalData data) {
    clearNonPersist();
  }

  /** Destroys every sound and shuts the audio engine down when the game closes. */
  @Override
  public void destroy() {
    if (music != null) {
      music.destroy();
      music = null;
    }
    for (int i = 0; i < activeSounds.getSize(); i++) {
      FlixelSound s = activeSounds.get(i);
      if (s.isExists()) {
        s.destroy();
      }
    }
    activeSounds.clear();
    masterGroup.destroy();
    factory.destroyEngine();
  }

  @Nullable
  @Override
  public FlixelSound getMusic() {
    return music;
  }

  @Override
  @NotNull
  public FlixelSoundFactory getFactory() {
    return factory;
  }

  @Override
  @NotNull
  public FlixelSoundGroup getMasterGroup() {
    return masterGroup;
  }

  @Override
  @NotNull
  public FlixelSoundGroup getMusicGroup() {
    return musicGroup;
  }

  @Override
  @NotNull
  public FlixelSoundGroup getSfxGroup() {
    return sfxGroup;
  }

  @Override
  public float getMasterVolume() {
    return masterGroup.getVolume();
  }

  @Override
  public float setMasterVolume(float volume) {
    float clamped = Math.max(0f, Math.min(1f, volume));
    masterGroup.setVolume(clamped);
    return clamped;
  }
}
