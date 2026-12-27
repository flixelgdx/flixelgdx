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
import org.flixelgdx.functional.FlixelDestroyable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/// Reference-counted handle to a loaded image, and the cross-platform source of truth for a texture.
///
/// A graphic wraps an opaque [FlixelTexture] owned by the active graphics backend. It implements
/// `FlixelAsset<FlixelGraphic>`, so the graphic is its own handle and [#get()] returns itself.
///
/// Graphics are shared: multiple sprites loading the same path get the same `FlixelGraphic` instance from
/// [FlixelAssetManager#get(String)]. Each user should call [#retain()] on the handle and [#release()] when done, so the
/// manager can warn if the asset is unloaded while still in use.
///
/// Use [#getTexture()] to access the underlying [FlixelTexture]. If the texture is not loaded yet it is loaded
/// synchronously; queue the asset with [FlixelAssetManager#queue(String)] in a loading state to avoid mid-frame stalls.
///
/// ## Owned and path-keyed graphics
///
/// - **Path-keyed**: created for a file path (for example, `"images/player.png"`). The graphic starts empty, the image
///   loader gives it its texture through [#setTexture(FlixelTexture)], and the texture stays until
///   [FlixelAssetManager#unload(String)] is called explicitly.
/// - **Owned**: created with a dedicated [FlixelTexture], such as one built from a [FlixelImage] by
///   `FlixelSprite.makeGraphic(...)`. [#isOwned()] is `true`, and the texture is destroyed directly when the graphic
///   is unloaded.
public class FlixelGraphic implements FlixelAsset<FlixelGraphic>, FlixelDestroyable {

  @NotNull
  private final FlixelAssetManager assets;

  @NotNull
  private final String path;

  @Nullable
  private FlixelTexture texture;

  /// Full-texture frame created lazily by [#getFrame()] and reused afterward.
  @Nullable
  private FlixelFrame frame;

  private int refCount;

  private final boolean owned;
  private boolean destroyed;

  /// Creates an empty path-keyed graphic.
  ///
  /// Its texture is loaded through the asset manager, either ahead of time by the image loader or on the first
  /// [#getTexture()] call.
  ///
  /// @param assets The owning asset manager.
  /// @param path Normalized asset path.
  public FlixelGraphic(@NotNull FlixelAssetManager assets, @NotNull String path) {
    this(assets, path, null);
  }

  /// Creates an owned graphic wrapping a dedicated texture (for example, one built from a [FlixelImage]).
  ///
  /// Pass `null` for `ownedTexture` to create an empty path-keyed graphic instead.
  ///
  /// @param assets The owning asset manager.
  /// @param path Asset path or synthetic key.
  /// @param ownedTexture The dedicated texture, or `null` for path-keyed loading.
  public FlixelGraphic(
      @NotNull FlixelAssetManager assets,
      @NotNull String path,
      @Nullable FlixelTexture ownedTexture) {
    this.assets = Objects.requireNonNull(assets, "assets cannot be null.");
    this.path = Objects.requireNonNull(path, "path cannot be null.");
    this.texture = ownedTexture;
    this.owned = (ownedTexture != null);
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
      if (destroyed) {
        throw new IllegalStateException("Graphic '" + path + "' was unloaded.");
      }
      assets.finishLoadingAsset(path);
      current = texture;
      if (current == null) {
        throw new IllegalStateException("Graphic '" + path + "' could not be loaded.");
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

  /// Returns the path actually used to load the underlying texture, resolved on demand through
  /// [FlixelAssetManager#resolveTexturePath(String)].
  ///
  /// This equals [#getPath()] unless a `.ktx2` sibling was found for this graphic, in which case that sibling's path is
  /// returned instead.
  ///
  /// @return The resolved texture path.
  @NotNull
  public String getResolvedPath() {
    return owned ? path : assets.resolveTexturePath(path);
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

  /// Returns the dedicated texture of an owned graphic, or `null` for path-keyed ones.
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
