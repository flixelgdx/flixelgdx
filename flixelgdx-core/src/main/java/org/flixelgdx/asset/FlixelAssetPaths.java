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

import java.util.Objects;

/// Canonical path helpers for internal asset keys used with [FlixelAssetManager] and the file system.
///
/// Accidentally duplicated slashes (for example `"ui//mainmenu/bg.png"`) or backslashes can confuse loaders, especially
/// on HTML backends where manifest paths often match internal keys literally.
///
/// This helper collapses duplicate separators into one forward slash and maps `'\'` to `'/'`, matching the common layout
/// used inside `assets/`. Call sites include [FlixelAssetManager].
///
/// **Note:** This is aimed at internal resource paths such as `"fonts/foo.ttf"`, not arbitrary URLs or UNC paths.
public final class FlixelAssetPaths {

  private FlixelAssetPaths() {}

  /// Returns the same path with redundant slashes collapsed and backslashes converted to forward slashes.
  ///
  /// If the input already looks canonical, the original reference may be returned to avoid allocating.
  ///
  /// @param path Internal asset path. Must not be `null`.
  /// @return Canonical internal-style path (never `null`; empty stays empty).
  @NotNull
  public static String normalizeAssetPath(@NotNull String path) {
    Objects.requireNonNull(path, "path cannot be null.");
    if (path.isEmpty()) {
      return path;
    }
    if (!needsNormalization(path)) {
      return path;
    }

    int n = path.length();
    StringBuilder sb = new StringBuilder(n);
    boolean prevSlash = false;
    for (int i = 0; i < n; i++) {
      char c = path.charAt(i);
      if (c == '\\') {
        c = '/';
      }
      if (c == '/') {
        if (prevSlash) {
          continue;
        }
        prevSlash = true;
      } else {
        prevSlash = false;
      }
      sb.append(c);
    }
    return sb.toString();
  }

  /// Resolves `relative` against the folder that `base` is in, the same way a link in a web page resolves against the
  /// page's folder.
  ///
  /// `"."` segments are dropped and `".."` segments step out of a folder; stepping out of the assets root stays at the
  /// root. A `relative` path starting with `/` is taken from the assets root instead.
  ///
  /// ```java
  /// FlixelAssetPaths.resolveSibling("tiles/forest.xml", "forest.png");       // "tiles/forest.png"
  /// FlixelAssetPaths.resolveSibling("tiles/forest.xml", "../ui/icons.png");  // "ui/icons.png"
  /// FlixelAssetPaths.resolveSibling("tiles/forest.xml", "/music/theme.ogg"); // "music/theme.ogg"
  /// ```
  ///
  /// @param base The path of the asset the relative path belongs to.
  /// @param relative The relative path.
  /// @return The resolved, normalized path; never `null`.
  @NotNull
  public static String resolveSibling(@NotNull String base, @NotNull String relative) {
    Objects.requireNonNull(base, "base cannot be null.");
    String rel = normalizeAssetPath(Objects.requireNonNull(relative, "relative cannot be null."));
    String joined;
    if (rel.startsWith("/")) {
      joined = rel;
    } else {
      String normalizedBase = normalizeAssetPath(base);
      int slash = normalizedBase.lastIndexOf('/');
      joined = slash < 0 ? rel : normalizedBase.substring(0, slash + 1) + rel;
    }
    String[] segments = joined.split("/");
    String[] kept = new String[segments.length];
    int count = 0;
    for (String segment : segments) {
      if (segment.isEmpty() || segment.equals(".")) {
        continue;
      }
      if (segment.equals("..")) {
        if (count > 0) {
          count--;
        }
        continue;
      }
      kept[count++] = segment;
    }
    StringBuilder out = new StringBuilder(joined.length());
    for (int i = 0; i < count; i++) {
      if (i > 0) {
        out.append('/');
      }
      out.append(kept[i]);
    }
    return out.toString();
  }

  private static boolean needsNormalization(@NotNull String path) {
    int n = path.length();
    boolean prevSlash = false;
    for (int i = 0; i < n; i++) {
      char c = path.charAt(i);
      if (c == '\\') {
        return true;
      }
      if (c == '/') {
        if (prevSlash) {
          return true;
        }
        prevSlash = true;
      } else {
        prevSlash = false;
      }
    }
    return false;
  }
}
