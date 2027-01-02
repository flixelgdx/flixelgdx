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

import org.flixelgdx.collections.FlixelMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/// The unpacked contents of one archive, which lets its files find each other.
///
/// Two archives often contain the same path, such as `images/hero.png` in two different mods. Every file added here
/// carries the archive's own key in its [FlixelFile#getKey()], so the asset manager never mixes them up. Files also keep
/// a link back to the archive, which is how [FlixelFile#sibling(String)] works inside of it.
///
/// [FlixelFiles#zip] builds one for you. Create your own only to support another archive format:
///
/// ```java
/// FlixelMemoryArchive archive = new FlixelMemoryArchive(file.getKey());
/// FlixelFile hero = archive.add("images/hero.png", heroBytes);
/// FlixelFile atlas = archive.add("images/hero.xml", atlasBytes);
/// atlas.sibling("hero.png"); // The same file as hero.
/// ```
///
/// Because of that link, keeping a single file keeps the whole unpacked archive in memory.
public final class FlixelMemoryArchive {

  @NotNull
  private final FlixelMap<String, FlixelMemoryFile> files = new FlixelMap<>();

  @NotNull
  private final String key;

  /// Creates an empty archive.
  ///
  /// @param key What identifies the archive, normally the [FlixelFile#getKey()] of the file it was read from.
  public FlixelMemoryArchive(@NotNull String key) {
    this.key = Objects.requireNonNull(key, "key cannot be null.");
  }

  /// Adds a file. Adding the same path again replaces the earlier file.
  ///
  /// @param path The file's path inside the archive.
  /// @param bytes The file's contents; the array is kept, not copied.
  /// @return The new file.
  @NotNull
  public FlixelMemoryFile add(@NotNull String path, byte @NotNull [] bytes) {
    FlixelMemoryFile file = new FlixelMemoryFile(this, path, Objects.requireNonNull(bytes, "bytes cannot be null."));
    files.put(file.getPath(), file);
    return file;
  }

  /// Returns the file at `path`.
  ///
  /// @param path The file's path inside the archive.
  /// @return The file. When the archive has no such file, a handle whose [FlixelFile#exists()] is `false`.
  @NotNull
  public FlixelMemoryFile get(@NotNull String path) {
    FlixelMemoryFile missing = new FlixelMemoryFile(this, path, (byte @Nullable []) null);
    FlixelMemoryFile file = files.get(missing.getPath());
    return file != null ? file : missing;
  }

  @NotNull
  public String getKey() {
    return key;
  }
}
