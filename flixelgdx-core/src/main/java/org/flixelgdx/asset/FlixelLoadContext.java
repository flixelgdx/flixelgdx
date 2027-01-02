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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Describes the asset a [FlixelAssetLoader] is working on.
///
/// The manager passes the same context to both [FlixelAssetLoader#load] and [FlixelAssetLoader#finish] for one load, so
/// a loader can always tell which asset it is handling and which manager owns it.
public interface FlixelLoadContext {

  /// Returns the normalized path the asset was requested with, such as `"images/player.png"`.
  ///
  /// It does not include the root, so use [#getFile()] to tell files from different places apart.
  ///
  /// @return The requested asset path; never `null`.
  @NotNull
  default String getPath() {
    return FlixelAssetPaths.normalizeAssetPath(getFile().getPath());
  }

  /// Returns the file the asset was requested with.
  ///
  /// It can differ from [#getSourceFile()], which is the one being read.
  ///
  /// @return The requested file; never `null`.
  @NotNull
  FlixelFile getFile();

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
  /// unloaded. Reporting the same file twice has no extra effect. It is safe to call from a worker thread.
  ///
  /// @param file The dependency's file (see [#resolveSibling(String)] for names written relative to this asset).
  /// @throws IllegalStateException if called outside the loader's `load(...)` stage.
  void depend(@NotNull FlixelFile file);

  /// Reports another asset this one needs, loaded with the given options.
  ///
  /// This works like [#depend(FlixelFile)]. If the dependency is already loaded or loading with different options, this
  /// asset fails instead of loading it twice.
  ///
  /// @param file The dependency's file.
  /// @param params The options to load it with, or `null` for none.
  /// @throws IllegalStateException if called outside the loader's `load(...)` stage.
  void depend(@NotNull FlixelFile file, @Nullable FlixelAssetParams params);

  /// Returns the content of a dependency reported with [#depend(FlixelFile)] or added by the caller.
  ///
  /// The dependency is always loaded by the time `finish(...)` runs, so this never blocks.
  ///
  /// @param file The dependency's file.
  /// @param <T> The dependency's content type, such as `FlixelGraphic` or [String].
  /// @return The dependency's content; never `null`.
  /// @throws IllegalStateException if called outside the loader's `finish(...)` stage, or if `file` is not a dependency
  ///           of this asset.
  @NotNull
  <T> T dependency(@NotNull FlixelFile file);

  /// Finds the file for a path written relative to this asset's folder, such as the image name inside an atlas file.
  ///
  /// For an asset at `"tiles/forest.xml"`, `"forest.png"` becomes `"tiles/forest.png"` and `"../ui/icons.png"` becomes
  /// `"ui/icons.png"`. A path starting with `/` is taken from the root instead.
  ///
  /// The file is looked up in the same place this asset came from, so an atlas inside a mod finds the mod's own image:
  ///
  /// - When a mod replaced this asset (see [FlixelAssetManager#setFileResolver(FlixelAssetFileResolver)]), the file next
  ///   to the replacement is used if it exists, and the file next to the original otherwise.
  /// - When this asset is not one of the bundled ones and its own root has no such file, the same path in the bundled
  ///   assets is used if that exists. Files from absolute paths are not looked up there.
  ///
  /// This may check whether files exist, so call it from `load(...)` rather than every frame. The answer is the same for
  /// `finish(...)`, as long as the files do not change in between.
  ///
  /// @param relative The relative path.
  /// @return The file, ready for [#depend(FlixelFile)]. It may not exist when nothing was found.
  @NotNull
  FlixelFile resolveSibling(@NotNull String relative);

  /// Returns the file actually being read.
  ///
  /// This is [#getFile()] unless the manager's file resolver replaced it, or a compressed `.ktx2` file was found for a
  /// texture (see [FlixelAssetManager#resolveTextureFile(FlixelFile)]).
  ///
  /// @return The file being read; never `null`.
  @NotNull
  FlixelFile getSourceFile();

  /// Returns the asset manager running this load.
  ///
  /// @return The owning manager; never `null`.
  @NotNull
  FlixelAssetManager getAssets();
}
