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
package org.flixelgdx.asset;

import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.functional.FlixelDestroyable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/// General-purpose [FlixelAsset] handle for content that does not need its own handle class, such as text files.
///
/// The handle starts empty and receives its content from the loader through [#set(Object)]. Calling [#get()] before that
/// loads the asset synchronously. Types with richer behavior (`FlixelGraphic` for textures, and the sound source for
/// audio) implement [FlixelAsset] themselves instead.
///
/// @param <T> The content type game code receives from [#get()] (for example, [String]).
public final class FlixelDefaultAsset<T> implements FlixelAsset<T>, FlixelDestroyable {

  @NotNull
  private final FlixelAssetManager assets;

  /// The file this handle is for, or `null` when its content was made in code.
  @Nullable
  private final FlixelFile file;

  @NotNull
  private final String path;

  @NotNull
  private final String key;

  @Nullable
  private T content;

  private int refCount;

  private boolean destroyed;

  /// Creates an empty handle for `file`.
  ///
  /// @param assets The owning asset manager.
  /// @param file The file the content is loaded from.
  public FlixelDefaultAsset(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
    this.assets = Objects.requireNonNull(assets, "assets cannot be null.");
    this.file = Objects.requireNonNull(file, "file cannot be null.");
    this.path = FlixelAssetPaths.normalizeAssetPath(file.getPath());
    this.key = file.getKey();
  }

  /// Creates a handle for content made in code, to share it with [FlixelAssetManager#register(FlixelAsset)].
  ///
  /// @param assets The owning asset manager.
  /// @param key A unique key, such as one from [FlixelAssetManager#allocateSyntheticKey()].
  /// @param content The finished content.
  public FlixelDefaultAsset(@NotNull FlixelAssetManager assets, @NotNull String key, @NotNull T content) {
    this.assets = Objects.requireNonNull(assets, "assets cannot be null.");
    this.file = null;
    this.path = Objects.requireNonNull(key, "key cannot be null.");
    this.key = key;
    this.content = Objects.requireNonNull(content, "content cannot be null.");
  }

  /// Returns the content, loading it synchronously first when it is not loaded yet.
  ///
  /// @return The content; never `null`.
  /// @throws IllegalStateException if the asset was unloaded, or could not be loaded.
  @NotNull
  @Override
  public T get() {
    T current = content;
    if (current == null) {
      if (destroyed || file == null) {
        throw new IllegalStateException("Asset '" + key + "' was unloaded.");
      }
      assets.finishLoadingAsset(file);
      current = content;
      if (current == null) {
        throw new IllegalStateException("Asset '" + key + "' could not be loaded.");
      }
    }
    return current;
  }

  /// Gives this handle its loaded content.
  ///
  /// Loaders call this from [FlixelAssetLoader#finish]. Game code rarely needs it.
  ///
  /// @param content The finished content.
  public void set(@NotNull T content) {
    this.content = Objects.requireNonNull(content, "content cannot be null.");
  }

  /// Frees the content, destroying it first when it is [FlixelDestroyable].
  ///
  /// The manager calls this when the asset is unloaded. Afterward [#get()] throws instead of loading the asset again,
  /// because this handle no longer belongs to the manager.
  @Override
  public void destroy() {
    if (content instanceof FlixelDestroyable destroyable) {
      destroyable.destroy();
    }
    content = null;
    destroyed = true;
  }

  @Override
  public boolean isLoaded() {
    return content != null;
  }

  @NotNull
  @Override
  public FlixelDefaultAsset<T> retain() {
    refCount++;
    return this;
  }

  @NotNull
  @Override
  public FlixelDefaultAsset<T> release() {
    if (refCount > 0) {
      refCount--;
    }
    return this;
  }

  @Nullable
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
  public int getRefCount() {
    return refCount;
  }
}
