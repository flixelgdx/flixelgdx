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

/// Decides which file is really read when an asset is asked for, so mods can replace the game's own files.
///
/// Think of it as mail forwarding: letters are still addressed to the old house, and the post office delivers them to
/// the new one. The game keeps asking for its own file, and the asset keeps that identity, but the content comes from
/// the file returned here.
///
/// ```java
/// Flixel.assets.setFileResolver(file -> {
///   if (file.getRoot() != FlixelFileRoot.INTERNAL) {
///     return file; // Only the game's own files can be replaced.
///   }
///   FlixelFile modded = Flixel.files.local("mods/forest/" + file.getPath());
///   return modded.exists() ? modded : file;
/// });
/// ```
@FunctionalInterface
public interface FlixelAssetFileResolver {

  /// Picks the file to read for a request.
  ///
  /// This can run on a worker thread, and more than once for the same asset, so keep it quick and only read data that
  /// is safe to share between threads.
  ///
  /// @param file The requested file, from any root.
  /// @return The file to read instead, or `file` itself to leave the request alone; never `null`. It should hold the
  ///         same kind of asset, such as an image for an image.
  @NotNull
  FlixelFile resolve(@NotNull FlixelFile file);
}
