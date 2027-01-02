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
package org.flixelgdx.file;

import org.flixelgdx.asset.FlixelAssetPaths;
import org.jetbrains.annotations.NotNull;

/// The place a [FlixelFile] was opened from, one for each method of [FlixelFiles].
///
/// Think of a file's path as a street address and its root as the city: `images/hero.png` can exist in several places,
/// and only the root says which one a handle means.
///
/// - `INTERNAL`: the game's bundled assets, from [FlixelFiles#internal(String)].
/// - `CLASSPATH`: resources packaged with code, from [FlixelFiles#classpath(String)].
/// - `EXTERNAL`: the user's own folder, from [FlixelFiles#external(String)].
/// - `LOCAL`: the folder the game runs from, from [FlixelFiles#local(String)].
/// - `ABSOLUTE`: a full path or URL, from [FlixelFiles#absolute(String)].
/// - `OTHER`: anything else, such as a file inside a zip archive or one the player picked.
public enum FlixelFileRoot {
  INTERNAL(""),
  CLASSPATH("classpath:"),
  EXTERNAL("external:"),
  LOCAL("local:"),
  ABSOLUTE("absolute:"),
  OTHER("other:");

  @NotNull
  private final String prefix;

  FlixelFileRoot(@NotNull String prefix) {
    this.prefix = prefix;
  }

  /// Builds the key that identifies `path` in this root.
  ///
  /// Internal files use their plain path, such as `images/hero.png`. Every other root adds its name in front, such as
  /// `local:mods/hero.png`.
  ///
  /// @param path The path inside this root.
  /// @return The key; never `null`.
  @NotNull
  public String keyOf(@NotNull String path) {
    String normalized = FlixelAssetPaths.normalizeAssetPath(path);
    return prefix.isEmpty() ? normalized : prefix + normalized;
  }
}
