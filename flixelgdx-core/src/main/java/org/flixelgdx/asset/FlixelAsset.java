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

import org.jetbrains.annotations.NotNull;

/// A handle to one asset, with reference counting.
///
/// Think of a handle as a library card for a book: the manager keeps one card per asset path and hands the same card to
/// everyone who asks for it. The card exists before the book has arrived, and it holds the book once it has. Every
/// handle from [FlixelAssetManager#get(String)] implements this interface. `FlixelGraphic` and the sound source are
/// their own handles (their [#get()] returns themselves), while plain content such as text uses [FlixelDefaultAsset].
///
/// Assets stay in memory until [FlixelAssetManager#unload(String)] is called explicitly. Call [#retain()] when you take
/// ownership of a handle and [#release()] when done. The manager logs a warning if you unload an asset whose reference
/// count is still above zero, which helps catch use-after-free bugs.
///
/// Typical usage in a sprite class:
///
/// ```java
/// // In a loading state.
/// Flixel.assets.load("player.png");
/// /// // In a game state.
/// FlixelAsset<FlixelGraphic> asset = Flixel.assets.get("player.png");
/// asset.retain();
/// FlixelGraphic graphic = asset.get();
/// /// // In destroy().
/// asset.release();
/// /// // When the asset is no longer needed by anyone.
/// Flixel.assets.unload("player.png");
/// ```
///
/// @param <T> The content type game code receives from [#get()], such as `FlixelGraphic` or [String].
public interface FlixelAsset<T> {

  /// Returns the normalized asset path this handle was created for.
  ///
  /// @return The asset path; never `null`.
  @NotNull
  String getPath();

  /// Returns the content for this asset, loading it synchronously if it is not ready yet.
  ///
  /// Prefer loading assets ahead of time in a loading state with [FlixelAssetManager#load(String)] and
  /// [FlixelAssetManager#update()], to avoid mid-frame stalls caused by a synchronous load.
  ///
  /// @return The asset content; never `null`.
  /// @throws IllegalStateException if the asset was unloaded, or could not be loaded.
  @NotNull
  T get();

  /// Returns `true` if the content for this asset is already available without triggering a synchronous load.
  ///
  /// @return `true` if [#get()] can return immediately without blocking.
  boolean isLoaded();

  /// Returns the current reference count. Zero means no owner holds this asset.
  ///
  /// @return The reference count.
  int getRefCount();

  /// Increments the reference count. Call this when you take ownership of the asset.
  ///
  /// @return `this` for chaining.
  @NotNull
  FlixelAsset<T> retain();

  /// Decrements the reference count. Call this when you are done with the asset.
  ///
  /// @return `this` for chaining.
  @NotNull
  FlixelAsset<T> release();
}
