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
package org.flixelgdx.backend.jvm.file;

import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFileRoot;
import org.flixelgdx.file.FlixelFiles;
import org.flixelgdx.file.FlixelMemoryArchive;
import org.flixelgdx.file.FlixelZipCallback;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;

/**
 * The file system shared by every JVM backend (desktop and Android).
 *
 * <p>Four of the five roots work the same way on every JVM platform, so this class implements
 * them once with {@link FlixelJvmFile}:
 * <ul>
 *   <li>{@link #classpath(String)}: resources on the Java classpath.</li>
 *   <li>{@link #local(String)}: files under the local root given to the constructor.</li>
 *   <li>{@link #external(String)}: files under the external root given to the constructor.</li>
 *   <li>{@link #absolute(String)}: an absolute file system path.</li>
 * </ul>
 *
 * <p>Only {@link #internal(String)} differs, because each platform ships its bundled assets in
 * a different place (a folder on disk, a JAR, or an APK). A platform subclass passes its two
 * roots to the constructor and implements that one method.
 */
public abstract class FlixelJvmFiles implements FlixelFiles {

  @NotNull
  private final File localRoot;

  @NotNull
  private final File externalRoot;

  /**
   * Creates the file system with the given roots.
   *
   * @param localRoot The directory {@link #local(String)} paths are resolved against.
   * @param externalRoot The directory {@link #external(String)} paths are resolved against.
   */
  protected FlixelJvmFiles(@NotNull File localRoot, @NotNull File externalRoot) {
    this.localRoot = localRoot;
    this.externalRoot = externalRoot;
  }

  @NotNull
  @Override
  public FlixelFile classpath(@NotNull String path) {
    return new FlixelJvmFile(path, null, true);
  }

  @NotNull
  @Override
  public FlixelFile local(@NotNull String path) {
    return new FlixelJvmFile(path, new File(localRoot, path), false, FlixelFileRoot.LOCAL);
  }

  @NotNull
  @Override
  public FlixelFile external(@NotNull String path) {
    return new FlixelJvmFile(path, new File(externalRoot, path), false, FlixelFileRoot.EXTERNAL);
  }

  @NotNull
  @Override
  public FlixelFile absolute(@NotNull String path) {
    return new FlixelJvmFile(path, new File(path), false, FlixelFileRoot.ABSOLUTE);
  }

  @Override
  public void zip(@NotNull FlixelFile path, @NotNull FlixelZipCallback callback) {
    if (!path.exists() || path.isDirectory()) {
      callback.onResult(new FlixelFile[0], null);
      return;
    }

    byte[] archiveBytes = path.readBytes();
    if (archiveBytes.length == 0) {
      callback.onResult(new FlixelFile[0], null);
      return;
    }

    // The callback stays outside of the try block, so an exception thrown by the game's own code is
    // never mistaken for a broken archive and never causes a second call.
    FlixelFile[] contents;
    Throwable error = null;
    try {
      contents = readEntries(archiveBytes, new FlixelMemoryArchive(path.getKey()));
    } catch (IOException | RuntimeException e) {
      contents = new FlixelFile[0];
      error = e;
    }
    callback.onResult(contents, error);
  }

  private static FlixelFile @NotNull [] readEntries(byte @NotNull [] archiveBytes,
      @NotNull FlixelMemoryArchive archive) throws IOException {
    FlixelFile[] entries = new FlixelFile[8];
    int count = 0;
    boolean foundEntry = false;
    byte[] buffer = new byte[8192];
    ByteArrayOutputStream out = new ByteArrayOutputStream(8192);

    try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archiveBytes))) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        foundEntry = true;
        String cleanName = sanitizeEntryName(entry.getName());
        if (cleanName == null || entry.isDirectory()) {
          zip.closeEntry();
          continue;
        }

        out.reset();
        int read;
        while ((read = zip.read(buffer)) != -1) {
          out.write(buffer, 0, read);
        }

        if (count == entries.length) {
          entries = Arrays.copyOf(entries, entries.length * 2);
        }
        entries[count++] = archive.add(cleanName, out.toByteArray());
        zip.closeEntry();
      }
    }
    if (!foundEntry && !isEmptyArchive(archiveBytes)) {
      throw new ZipException("Not a zip archive");
    }
    return Arrays.copyOf(entries, count);
  }

  /**
   * Checks for the end record that a valid archive without any entries starts with.
   *
   * <p>{@link ZipInputStream} reports no entries for both an empty archive and a file that is not an
   * archive at all, so this tells the two apart.
   *
   * @param bytes The whole archive.
   * @return {@code true} when the bytes are an archive with nothing inside.
   */
  private static boolean isEmptyArchive(byte @NotNull [] bytes) {
    return bytes.length >= 22 && bytes[0] == 'P' && bytes[1] == 'K' && bytes[2] == 5 && bytes[3] == 6;
  }

  @Nullable
  private static String sanitizeEntryName(@Nullable String rawName) {
    if (rawName == null || rawName.isEmpty()) {
      return null;
    }
    String normalized = rawName.replace('\\', '/');
    if (normalized.startsWith("/") || normalized.indexOf(':') >= 0) {
      return null;
    }

    String[] parts = normalized.split("/");
    String[] stack = new String[parts.length];
    int depth = 0;
    for (String part : parts) {
      if (part.isEmpty() || ".".equals(part)) {
        continue;
      }
      if ("..".equals(part)) {
        return null;
      }
      stack[depth++] = part;
    }
    if (depth == 0) {
      return null;
    }

    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < depth; i++) {
      if (i > 0) {
        sb.append('/');
      }
      sb.append(stack[i]);
    }
    return sb.toString();
  }

  @NotNull
  public File getLocalRoot() {
    return localRoot;
  }

  @NotNull
  public File getExternalRoot() {
    return externalRoot;
  }
}
