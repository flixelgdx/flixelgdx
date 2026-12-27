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
import org.jetbrains.annotations.Nullable;

/// Describes the asset a [FlixelAssetLoader] is working on.
///
/// The manager passes the same context to both [FlixelAssetLoader#load] and [FlixelAssetLoader#finish] for one load, so
/// a loader can always tell which asset it is handling and which manager owns it.
public interface FlixelLoadContext {

  /// Returns the normalized path the asset was requested with, such as `"images/player.png"`.
  ///
  /// This is the key the handle is stored under. It can differ from [#getSourcePath()] when a compressed sibling is
  /// loaded in its place.
  ///
  /// @return The requested asset path; never `null`.
  @NotNull
  String getPath();

  /// Returns the options this asset was queued with.
  ///
  /// Check for the option type your loader understands, and fall back to defaults otherwise:
  ///
  /// ```java
  /// boolean full = ctx.getParams() instanceof LevelParams params && params.includeSecrets();
  /// ```
  ///
  /// @return The options, or `null` when the asset was queued without any.
  @Nullable
  FlixelAssetParams getParams();

  /// Reports another asset this one needs.
  ///
  /// The dependency is queued (if it is not loaded already), and this asset's `finish(...)` stage only runs once the
  /// dependency has loaded. If it fails, this asset fails too. This asset also holds a reference to it until it is
  /// unloaded. Reporting the same path twice has no extra effect. It is safe to call from a worker thread.
  ///
  /// @param path The dependency's asset path, relative to the assets root (see [#resolveSibling(String)] for paths
  ///          relative to this asset).
  /// @throws IllegalStateException if called outside the loader's `load(...)` stage.
  void depend(@NotNull String path);

  /// Reports another asset this one needs, loaded with the given options.
  ///
  /// This works like [#depend(String)]. If the dependency is already loaded or loading with different options, this
  /// asset fails instead of loading it twice.
  ///
  /// @param path The dependency's asset path.
  /// @param params The options to load it with, or `null` for none.
  /// @throws IllegalStateException if called outside the loader's `load(...)` stage.
  void depend(@NotNull String path, @Nullable FlixelAssetParams params);

  /// Returns the content of a dependency reported with [#depend(String)] or added by the caller.
  ///
  /// The dependency is always loaded by the time `finish(...)` runs, so this never blocks.
  ///
  /// @param path The dependency's asset path.
  /// @param <T> The dependency's content type, such as `FlixelGraphic` or [String].
  /// @return The dependency's content; never `null`.
  /// @throws IllegalStateException if called outside the loader's `finish(...)` stage, or if `path` is not a dependency
  ///           of this asset.
  @NotNull
  <T> T dependency(@NotNull String path);

  /// Resolves a path written relative to this asset's folder, such as the image name inside an atlas file.
  ///
  /// For an asset at `"tiles/forest.xml"`, `"forest.png"` becomes `"tiles/forest.png"` and `"../ui/icons.png"` becomes
  /// `"ui/icons.png"`. A path starting with `/` is taken from the assets root instead.
  ///
  /// @param relative The relative path.
  /// @return The resolved, normalized asset path.
  @NotNull
  String resolveSibling(@NotNull String relative);

  /// Returns the normalized path of the file actually being read.
  ///
  /// This equals [#getPath()] unless the manager swapped in a compressed `.ktx2` sibling for a texture (see
  /// [FlixelAssetManager#resolveTexturePath(String)]).
  ///
  /// @return The path of the file being read; never `null`.
  @NotNull
  String getSourcePath();

  /// Returns the asset manager running this load.
  ///
  /// @return The owning manager; never `null`.
  @NotNull
  FlixelAssetManager getAssets();
}
