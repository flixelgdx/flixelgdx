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
package org.flixelgdx.backend.html5.file;

import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelMemoryArchive;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import java.util.zip.ZipException;

/**
 * Unpacks a zip archive that is already in memory, with the same results as the JVM backends.
 *
 * <p>TeaVM ships its own {@code ZipInputStream}, but it is stricter than the one in the JDK: it
 * rejects every entry marked as needing a zip version above 2.0, and every data descriptor without
 * the optional signature. The same archive could then open on desktop and fail in the browser. This
 * class walks the entries itself, the way the JDK does, and only uses {@link Inflater} and
 * {@link CRC32}, which behave the same on both.
 *
 * <p>A zip archive is a row of entries, each made of a small header, a name, and the packed bytes.
 * Reading starts at the first byte and moves from one entry to the next until something that is not
 * an entry header shows up, which is normally the index at the end of the archive.
 */
public final class FlixelHtml5ZipReader {

  /** The size value that means "the real size is in the zip64 extra field". */
  private static final long ZIP64_MARKER = 0xFFFFFFFFL;

  private static final int ENTRY_SIGNATURE = 0x04034b50;
  private static final int DESCRIPTOR_SIGNATURE = 0x08074b50;
  private static final int END_SIGNATURE = 0x06054b50;
  private static final int ENTRY_HEADER_SIZE = 30;
  private static final int END_RECORD_SIZE = 22;
  private static final int FLAG_ENCRYPTED = 1;
  private static final int FLAG_DESCRIPTOR = 8;
  private static final int METHOD_STORED = 0;
  private static final int METHOD_DEFLATED = 8;
  private static final int ZIP64_EXTRA_ID = 1;

  private final byte @NotNull [] data;
  private final byte @NotNull [] buffer = new byte[8192];
  private final ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
  private final CRC32 crc = new CRC32();

  @NotNull
  private final FlixelMemoryArchive archive;

  private int pos;

  /**
   * Creates a reader over a whole archive.
   *
   * @param data The bytes of the archive; the array is kept, not copied.
   * @param key What identifies the archive, normally the {@link FlixelFile#getKey()} of its file.
   */
  public FlixelHtml5ZipReader(byte @NotNull [] data, @NotNull String key) {
    this.data = data;
    this.archive = new FlixelMemoryArchive(key);
  }

  /**
   * Unpacks every file in the archive. Call this only once per reader.
   *
   * @return The files in archive order, without folders and entries with unsafe names.
   * @throws IOException If the bytes are not a zip archive, or if the archive is damaged, encrypted,
   *     or uses a compression method other than stored or deflate.
   */
  public FlixelFile @NotNull [] read() throws IOException {
    if (data.length >= END_RECORD_SIZE && readInt(0) == END_SIGNATURE) {
      return new FlixelFile[0];
    }
    if (!atEntry()) {
      throw new ZipException("Not a zip archive");
    }

    FlixelFile[] entries = new FlixelFile[8];
    int count = 0;
    Inflater inflater = new Inflater(true);
    try {
      while (atEntry()) {
        FlixelFile file = readEntry(inflater);
        if (file == null) {
          continue;
        }
        if (count == entries.length) {
          entries = Arrays.copyOf(entries, entries.length * 2);
        }
        entries[count++] = file;
      }
    } finally {
      inflater.end();
    }
    return Arrays.copyOf(entries, count);
  }

  private boolean atEntry() {
    return data.length - pos >= ENTRY_HEADER_SIZE && readInt(pos) == ENTRY_SIGNATURE;
  }

  /** Reads the entry at the current position and moves past it, returning null when it is skipped. */
  @Nullable
  private FlixelFile readEntry(@NotNull Inflater inflater) throws IOException {
    int flags = readShort(pos + 6);
    int method = readShort(pos + 8);
    long expectedCrc = readUnsignedInt(pos + 14);
    long packedSize = readUnsignedInt(pos + 18);
    long size = readUnsignedInt(pos + 22);
    int nameLength = readShort(pos + 26);
    int extraLength = readShort(pos + 28);
    boolean hasDescriptor = (flags & FLAG_DESCRIPTOR) != 0;
    pos += ENTRY_HEADER_SIZE;

    require((long) nameLength + extraLength);
    // A fresh decoder reports malformed names as an IOException instead of replacing characters.
    String name = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data, pos, nameLength)).toString();
    pos += nameLength;
    int extraStart = pos;
    pos += extraLength;

    if ((flags & FLAG_ENCRYPTED) != 0) {
      throw new ZipException("Encrypted zip entries are not supported: " + name);
    }
    if (!hasDescriptor && (size == ZIP64_MARKER || packedSize == ZIP64_MARKER)) {
      int field = findZip64Sizes(extraStart, pos);
      if (field >= 0) {
        size = readLong(field);
        packedSize = readLong(field + 8);
      }
    }

    out.reset();
    crc.reset();
    long actualPackedSize;
    if (method == METHOD_DEFLATED) {
      actualPackedSize = inflate(inflater);
    } else if (method == METHOD_STORED && !hasDescriptor) {
      require(size);
      out.write(data, pos, (int) size);
      crc.update(data, pos, (int) size);
      actualPackedSize = size;
    } else {
      throw new ZipException("Unsupported zip entry format: " + name);
    }
    pos += (int) actualPackedSize;

    if (hasDescriptor) {
      readDescriptor(name, actualPackedSize);
    } else if (packedSize != actualPackedSize || size != out.size() || expectedCrc != crc.getValue()) {
      throw new ZipException("Damaged zip entry: " + name);
    }

    String cleanName = sanitizeEntryName(name);
    if (cleanName == null || name.endsWith("/")) {
      return null;
    }
    return archive.add(cleanName, out.toByteArray());
  }

  /** Unpacks deflated bytes from the current position into the output, returning the packed size. */
  private long inflate(@NotNull Inflater inflater) throws IOException {
    inflater.reset();
    inflater.setInput(data, pos, data.length - pos);
    try {
      while (!inflater.finished()) {
        int count = inflater.inflate(buffer, 0, buffer.length);
        if (count == 0 && !inflater.finished() && (inflater.needsInput() || inflater.needsDictionary())) {
          throw new EOFException("Unexpected end of zip data");
        }
        out.write(buffer, 0, count);
        crc.update(buffer, 0, count);
      }
    } catch (DataFormatException e) {
      throw new ZipException("Damaged zip data: " + e.getMessage());
    }
    return inflater.getBytesRead();
  }

  /**
   * Checks and skips the record that follows an entry whose sizes were unknown when it was written.
   *
   * <p>The signature is optional, and the sizes take 4 bytes each, or 8 bytes each in zip64 archives.
   */
  private void readDescriptor(@NotNull String name, long packedSize) throws IOException {
    require(12);
    if (readInt(pos) == DESCRIPTOR_SIGNATURE) {
      pos += 4;
      require(12);
    }
    if (readUnsignedInt(pos) == crc.getValue()) {
      if (readUnsignedInt(pos + 4) == packedSize && readUnsignedInt(pos + 8) == out.size()) {
        pos += 12;
        return;
      }
      if (data.length - pos >= 20 && readLong(pos + 4) == packedSize && readLong(pos + 12) == out.size()) {
        pos += 20;
        return;
      }
    }
    throw new ZipException("Damaged zip entry: " + name);
  }

  private int findZip64Sizes(int start, int end) {
    int offset = start;
    while (offset + 4 <= end) {
      int length = readShort(offset + 2);
      if (readShort(offset) == ZIP64_EXTRA_ID && length >= 16 && offset + 4 + length <= end) {
        return offset + 4;
      }
      offset += 4 + length;
    }
    return -1;
  }

  private void require(long count) throws IOException {
    if (count < 0 || count > data.length - pos) {
      throw new EOFException("Unexpected end of zip data");
    }
  }

  private int readShort(int offset) {
    return (data[offset] & 0xFF) | (data[offset + 1] & 0xFF) << 8;
  }

  private int readInt(int offset) {
    return readShort(offset) | readShort(offset + 2) << 16;
  }

  private long readUnsignedInt(int offset) {
    return readInt(offset) & 0xFFFFFFFFL;
  }

  private long readLong(int offset) {
    return readUnsignedInt(offset) | (long) readInt(offset + 4) << 32;
  }

  /** Cleans an entry name with the same rules as the JVM backends, returning null when it is unsafe. */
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
}
