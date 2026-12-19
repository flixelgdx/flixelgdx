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

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/// A read-only [FlixelFile] backed by an in-memory byte array.
///
/// Think of this like an unpacked index card from a zip envelope: you can read its contents
/// immediately without keeping the archive open or touching disk. Most callers should obtain
/// instances through [FlixelFiles#zip(FlixelFile)] rather than constructing them directly.
public final class FlixelMemoryFile implements FlixelFile {

  @NotNull
  private final String path;

  private final byte @NotNull [] bytes;

  /// Creates a read-only memory file with a defensive copy of the given bytes.
  ///
  /// @param path Normalized archive-relative path using forward slashes.
  /// @param bytes Raw file contents.
  public FlixelMemoryFile(@NotNull String path, byte @NotNull [] bytes) {
    this.path = normalizePath(path);
    this.bytes = Arrays.copyOf(bytes, bytes.length);
  }

  @NotNull
  @Override
  public String getPath() {
    return path;
  }

  @NotNull
  @Override
  public String getAbsolutePath() {
    return path;
  }

  @NotNull
  @Override
  public String getName() {
    int slash = path.lastIndexOf('/');
    return slash >= 0 ? path.substring(slash + 1) : path;
  }

  @Override
  public boolean exists() {
    return true;
  }

  @NotNull
  @Override
  public String readString() {
    return new String(bytes, StandardCharsets.UTF_8);
  }

  @NotNull
  @Override
  public String readString(@Nullable String charset) {
    Charset cs = StandardCharsets.UTF_8;
    if (charset != null) {
      try {
        cs = Charset.forName(charset);
      } catch (IllegalArgumentException ignored) {
        // Fall back to UTF-8 for unknown charset names.
      }
    }
    return new String(bytes, cs);
  }

  @Override
  public byte @NotNull [] readBytes() {
    return Arrays.copyOf(bytes, bytes.length);
  }

  @Override
  public long length() {
    return bytes.length;
  }

  @NotNull
  private static String normalizePath(@NotNull String raw) {
    String normalized = raw.replace('\\', '/');
    while (normalized.startsWith("/")) {
      normalized = normalized.substring(1);
    }
    return normalized;
  }
}
