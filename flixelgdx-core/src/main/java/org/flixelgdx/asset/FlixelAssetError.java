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

/// Describes why an asset failed to load, as reported by [FlixelAssetManager#getError(FlixelFile)].
///
/// ```java
/// FlixelAssetError error = Flixel.assets.getError(Flixel.files.internal("levels/forest.json"));
/// if (error != null) {
///   Flixel.error("Could not load {}: {}", error.path(), error.cause().getMessage());
/// }
/// ```
///
/// @param file The file of the asset that failed. Pass it to [FlixelAssetManager#queue(FlixelFile)] to try again.
/// @param causeFile The file of another asset whose failure caused this one, or `null` when this asset failed by
/// itself.
/// @param cause The exception that ended the load.
public record FlixelAssetError(@NotNull FlixelFile file, @Nullable FlixelFile causeFile, @NotNull Throwable cause) {

  /// Returns the path of the asset that failed, which is handy for messages.
  ///
  /// @return The normalized path, without the root it belongs to.
  @NotNull
  public String path() {
    return FlixelAssetPaths.normalizeAssetPath(file.getPath());
  }

  /// Returns the path of the asset whose failure caused this one.
  ///
  /// @return The normalized path, or `null` when this asset failed by itself.
  @Nullable
  public String causePath() {
    return causeFile != null ? FlixelAssetPaths.normalizeAssetPath(causeFile.getPath()) : null;
  }
}
