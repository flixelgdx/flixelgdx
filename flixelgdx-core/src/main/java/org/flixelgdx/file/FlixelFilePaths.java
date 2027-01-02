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

/** Path math for {@link FlixelFile#sibling(String)}, which also has to work outside of the assets folder. */
final class FlixelFilePaths {

  private FlixelFilePaths() {}

  /**
   * Resolves a relative path against the folder of {@code base}.
   *
   * <p>The start of {@code base} that names a place rather than a folder is kept as it is: leading {@code ../} steps,
   * and for absolute paths the leading slashes, the Windows drive, or the scheme and host of a URL.
   *
   * @param base The path of the file to start from.
   * @param relative The relative path. A leading slash starts at the root instead of the folder.
   * @param absolute Whether {@code base} is an absolute path or a URL.
   * @return The resolved path.
   */
  @NotNull
  static String sibling(@NotNull String base, @NotNull String relative, boolean absolute) {
    String path = base.replace('\\', '/');
    int start = absolute ? absolutePrefix(path) : parentPrefix(path);
    String resolved = FlixelAssetPaths.resolveSibling(path.substring(start), relative);
    boolean fromRoot = relative.startsWith("/") || relative.startsWith("\\");
    return start == 0 || (fromRoot && !absolute) ? resolved : path.substring(0, start) + resolved;
  }

  private static int absolutePrefix(@NotNull String path) {
    int scheme = path.indexOf("://");
    if (scheme > 0) {
      int host = path.indexOf('/', scheme + 3);
      return host < 0 ? path.length() : host + 1;
    }
    int start = path.length() > 1 && path.charAt(1) == ':' ? 2 : 0;
    while (start < path.length() && path.charAt(start) == '/') {
      start++;
    }
    return start;
  }

  private static int parentPrefix(@NotNull String path) {
    int start = 0;
    while (path.startsWith("../", start)) {
      start += 3;
    }
    return start;
  }
}
