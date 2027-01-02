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
import org.flixelgdx.asset.FlixelAsset;
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.asset.FlixelAssetPaths;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.functional.FlixelDestroyable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/// A cached sound "source" (asset) that spawns fresh [FlixelSound] instances on demand.
///
/// It implements `FlixelAsset<FlixelSoundSource>`, so the source is its own handle and [#get()] returns itself.
///
/// Do not cache [FlixelSound] playback objects directly: a playback object has mutable state (volume, pan, time,
/// playing) and cannot be safely shared across callers or overlapping plays. Cache this source instead and call
/// [#create()] for each play.
///
/// The source holds a [FlixelSoundBuffer] (the encoded file bytes) once its loader has finished, so spawning a sound
/// never touches the file system after loading.
public final class FlixelSoundSource implements FlixelAsset<FlixelSoundSource>, FlixelDestroyable {

  @NotNull
  private final FlixelAssetManager assets;

  @NotNull
  private final FlixelFile file;

  @NotNull
  private final String path;

  @NotNull
  private final String key;

  @Nullable
  private FlixelSoundBuffer buffer;

  private int refCount;

  private boolean destroyed;

  /// Creates an empty sound source for the given audio file.
  ///
  /// @param assets The owning asset manager.
  /// @param file The audio file.
  public FlixelSoundSource(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
    this.assets = Objects.requireNonNull(assets, "assets cannot be null.");
    this.file = Objects.requireNonNull(file, "file cannot be null.");
    this.path = FlixelAssetPaths.normalizeAssetPath(file.getPath());
    this.key = file.getKey();
  }

  /// Returns `this`, since the source is its own handle.
  @NotNull
  @Override
  public FlixelSoundSource get() {
    return this;
  }

  @NotNull
  @Override
  public FlixelSoundSource retain() {
    refCount++;
    return this;
  }

  @NotNull
  @Override
  public FlixelSoundSource release() {
    if (refCount > 0) {
      refCount--;
    }
    return this;
  }

  /// Returns this source's encoded audio bytes, loading them synchronously first when they are not loaded yet.
  ///
  /// @return The audio buffer; never `null`.
  /// @throws IllegalStateException if the source was unloaded, or its file could not be loaded.
  @NotNull
  public FlixelSoundBuffer getBuffer() {
    FlixelSoundBuffer current = buffer;
    if (current == null) {
      if (destroyed) {
        throw new IllegalStateException("Sound '" + key + "' was unloaded.");
      }
      assets.finishLoadingAsset(file);
      current = buffer;
      if (current == null) {
        throw new IllegalStateException("Sound '" + key + "' could not be loaded.");
      }
    }
    return current;
  }

  /// Gives this source its loaded audio bytes.
  ///
  /// The sound loader calls this from its `finish(...)` stage. Game code rarely needs it.
  ///
  /// @param buffer The finished audio buffer.
  public void setBuffer(@NotNull FlixelSoundBuffer buffer) {
    this.buffer = Objects.requireNonNull(buffer, "buffer cannot be null.");
  }

  /// Creates a new playable [FlixelSound] instance in the default SFX group.
  ///
  /// @return A new sound instance.
  @NotNull
  public FlixelSound create() {
    return create(null);
  }

  /// Creates a new playable [FlixelSound] instance in the provided group, or the default SFX group if `null`.
  ///
  /// @param group The group for the new sound, or `null` for the SFX group.
  /// @return A new sound instance.
  @NotNull
  public FlixelSound create(@Nullable FlixelSoundGroup group) {
    FlixelSoundGroup targetGroup = (group != null) ? group : Flixel.sound.getSfxGroup();
    return Flixel.sound.getFactory().createSound(getBuffer(), targetGroup);
  }

  /// Drops the audio bytes.
  ///
  /// The asset manager calls this when the source is unloaded. Afterward [#getBuffer()] throws instead of loading the
  /// file again, because this source no longer belongs to the manager. Sounds already created from it keep playing.
  @Override
  public void destroy() {
    buffer = null;
    destroyed = true;
  }

  @NotNull
  @Override
  public FlixelFile getFile() {
    return file;
  }

  @NotNull
  @Override
  public String getKey() {
    return key;
  }

  @NotNull
  @Override
  public String getPath() {
    return path;
  }

  @Override
  public boolean isLoaded() {
    return buffer != null;
  }

  @Override
  public int getRefCount() {
    return refCount;
  }
}
