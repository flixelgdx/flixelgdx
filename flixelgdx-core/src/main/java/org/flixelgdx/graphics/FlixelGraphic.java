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
package org.flixelgdx.graphics;

import org.flixelgdx.asset.FlixelAsset;
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.asset.FlixelAssetPaths;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.functional.FlixelDestroyable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/// Reference-counted handle to a loaded image, and the cross-platform source of truth for a texture.
///
/// A graphic wraps an opaque [FlixelTexture] owned by the active graphics backend. It implements
/// `FlixelAsset<FlixelGraphic>`, so the graphic is its own handle and [#get()] returns itself.
///
/// Graphics are shared: multiple sprites loading the same file get the same `FlixelGraphic` instance from
/// [FlixelAssetManager#get(FlixelFile)]. Each user should call [#retain()] on the handle and [#release()] when done, so
/// the manager can warn if the asset is unloaded while still in use.
///
/// Use [#getTexture()] to access the underlying [FlixelTexture]. If the texture is not loaded yet it is loaded
/// synchronously; queue the asset with [FlixelAssetManager#queue(FlixelFile)] in a loading state to avoid mid-frame
/// stalls.
///
/// ## Owned and file-based graphics
///
/// - **File-based**: created for a file (for example, `Flixel.files.internal("images/player.png")`). The graphic starts
///   empty, the image loader gives it its texture through [#setTexture(FlixelTexture)], and the texture stays until
///   [FlixelAssetManager#unload(FlixelFile)] is called explicitly.
/// - **Owned**: created with a dedicated [FlixelTexture], such as one built from a [FlixelImage] by
///   `FlixelSprite.makeGraphic(...)`. [#isOwned()] is `true`, and the texture is destroyed directly when the graphic
///   is unloaded.
public class FlixelGraphic implements FlixelAsset<FlixelGraphic>, FlixelDestroyable {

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
  private FlixelTexture texture;

  /// Full-texture frame created lazily by [#getFrame()] and reused afterward.
  @Nullable
  private FlixelFrame frame;

  private int refCount;

  private final boolean owned;
  private boolean destroyed;

  /// Creates an empty graphic for an image file.
  ///
  /// Its texture is loaded through the asset manager, either ahead of time by the image loader or on the first
  /// [#getTexture()] call.
  ///
  /// @param assets The owning asset manager.
  /// @param file The image file.
  public FlixelGraphic(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
    this.assets = Objects.requireNonNull(assets, "assets cannot be null.");
    this.file = Objects.requireNonNull(file, "file cannot be null.");
    this.path = FlixelAssetPaths.normalizeAssetPath(file.getPath());
    this.key = file.getKey();
    this.owned = false;
  }

  /// Creates an owned graphic wrapping a dedicated texture (for example, one built from a [FlixelImage]).
  ///
  /// @param assets The owning asset manager.
  /// @param key A unique key, such as one from [FlixelAssetManager#allocateSyntheticKey()].
  /// @param ownedTexture The dedicated texture.
  public FlixelGraphic(
      @NotNull FlixelAssetManager assets,
      @NotNull String key,
      @NotNull FlixelTexture ownedTexture) {
    this.assets = Objects.requireNonNull(assets, "assets cannot be null.");
    this.file = null;
    this.path = Objects.requireNonNull(key, "key cannot be null.");
    this.key = key;
    this.texture = Objects.requireNonNull(ownedTexture, "ownedTexture cannot be null.");
    this.owned = true;
  }

  /// Returns `this`, since the graphic is its own handle.
  @NotNull
  @Override
  public FlixelGraphic get() {
    return this;
  }

  @NotNull
  @Override
  public FlixelGraphic retain() {
    refCount++;
    return this;
  }

  @NotNull
  @Override
  public FlixelGraphic release() {
    if (refCount > 0) {
      refCount--;
    }
    return this;
  }

  /// Returns the underlying [FlixelTexture], loading it synchronously first when it is not loaded yet.
  ///
  /// Prefer loading assets in a loading state to avoid stalls.
  ///
  /// @return The texture; never `null`.
  /// @throws IllegalStateException if the graphic was unloaded, or its image could not be loaded.
  @NotNull
  public FlixelTexture getTexture() {
    FlixelTexture current = texture;
    if (current == null) {
      if (destroyed || file == null) {
        throw new IllegalStateException("Graphic '" + key + "' was unloaded.");
      }
      assets.finishLoadingAsset(file);
      current = texture;
      if (current == null) {
        throw new IllegalStateException("Graphic '" + key + "' could not be loaded.");
      }
    }
    return current;
  }

  /// Gives this graphic its loaded texture.
  ///
  /// Image loaders call this from their `finish(...)` stage. Game code rarely needs it.
  ///
  /// @param texture The finished texture.
  public void setTexture(@NotNull FlixelTexture texture) {
    this.texture = Objects.requireNonNull(texture, "texture cannot be null.");
  }

  /// Returns a frame covering this graphic's whole texture, creating it lazily and reusing it on later calls.
  ///
  /// This is convenient for drawing an unanimated image through the batch.
  ///
  /// @return The cached full-texture frame; never `null`.
  @NotNull
  public FlixelFrame getFrame() {
    FlixelTexture current = getTexture();
    if (frame == null || frame.getTexture() != current) {
      frame = new FlixelFrame(current);
    }
    return frame;
  }

  /// Destroys the texture and empties the graphic.
  ///
  /// The asset manager calls this when the graphic is unloaded. Afterward [#getTexture()] throws instead of loading the
  /// image again, because this graphic no longer belongs to the manager.
  @Override
  public void destroy() {
    FlixelTexture current = texture;
    if (current != null) {
      current.destroy();
    }
    texture = null;
    frame = null;
    destroyed = true;
  }

  /// Returns the file the texture was really read from (see [FlixelAssetManager#getSourceFile(FlixelFile)]).
  ///
  /// This is [#getFile()] unless a `.ktx2` file was found next to the image, or the asset manager's file resolver
  /// replaced it, with a mod's version for example.
  ///
  /// @return The file, or `null` for an owned graphic, which was not read from a file.
  @Nullable
  public FlixelFile getSourceFile() {
    return file == null ? null : assets.getSourceFile(file);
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
  public boolean isLoaded() {
    return texture != null;
  }

  /// Returns whether this graphic's texture has been loaded into memory.
  ///
  /// @return `true` if the texture is currently loaded and ready to use.
  public boolean getLoaded() {
    return isLoaded();
  }

  @Override
  public int getRefCount() {
    return refCount;
  }

  /// Returns the dedicated texture of an owned graphic, or `null` for file-based ones.
  ///
  /// @return The owned texture, or `null`.
  @Nullable
  public FlixelTexture getOwnedTexture() {
    return owned ? texture : null;
  }

  /// Returns `true` if this graphic wraps a dedicated texture that is destroyed directly when the graphic is unloaded.
  ///
  /// @return `true` if owned.
  public boolean isOwned() {
    return owned;
  }

  /// Returns whether this graphic owns its texture and destroys it on eviction.
  ///
  /// @return `true` if this graphic is responsible for destroying its texture.
  public boolean getOwned() {
    return owned;
  }
}
