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

import org.flixelgdx.backend.html5.file.FlixelHtml5Files;
import org.flixelgdx.backend.jvm.file.FlixelJvmFiles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Runs every case against both backends, so they cannot drift apart. */
class FlixelZipTest {

  static Stream<FlixelFiles> backends() {
    return Stream.of(new FlixelJvmFiles(new File("."), new File(".")) {
    }, new FlixelHtml5Files());
  }

  @ParameterizedTest
  @MethodSource("backends")
  void unpacksDeflatedAndStoredFiles(FlixelFiles files) throws IOException {
    byte[] big = new byte[100_000];
    for (int i = 0; i < big.length; i++) {
      big[i] = (byte) (i * 31 ^ i >> 7);
    }
    byte[] archive = zip(zip -> {
      put(zip, "images/", new byte[0]);
      put(zip, "images/big.bin", big);
      putStored(zip, "stored.txt", "plain".getBytes(StandardCharsets.UTF_8));
      put(zip, "empty.txt", new byte[0]);
      put(zip, "h\u00e9llo.txt", "h\u00e9".getBytes(StandardCharsets.UTF_8));
    });

    Result result = open(files, archive);
    assertNull(result.error);
    assertPaths(result, "images/big.bin", "stored.txt", "empty.txt", "h\u00e9llo.txt");
    assertArrayEquals(big, result.contents[0].readBytes());
    assertEquals("big.bin", result.contents[0].getName());
    assertEquals("plain", result.contents[1].readString());
    assertEquals(0L, result.contents[2].length());
    assertEquals("h\u00e9", result.contents[3].readString());
  }

  @ParameterizedTest
  @MethodSource("backends")
  void keepsEveryFileOfALargeArchive(FlixelFiles files) throws IOException {
    Result result = open(files, zip(zip -> {
      for (int i = 0; i < 50; i++) {
        put(zip, i + ".txt", String.valueOf(i).getBytes(StandardCharsets.UTF_8));
      }
    }));
    assertNull(result.error);
    assertEquals(50, result.contents.length);
    assertEquals("49", result.contents[49].readString());
  }

  @ParameterizedTest
  @MethodSource("backends")
  void skipsUnsafeNamesAndCleansTheRest(FlixelFiles files) throws IOException {
    byte[] x = { 1 };
    Result result = open(files, zip(zip -> {
      put(zip, "/etc/passwd", x);
      put(zip, "C:\\evil.txt", x);
      put(zip, "a/../../evil.txt", x);
      put(zip, "./", x);
      put(zip, "a\\b//./c.txt", x);
    }));
    assertNull(result.error);
    assertPaths(result, "a/b/c.txt");
  }

  @ParameterizedTest
  @MethodSource("backends")
  void missingEmptyAndFolderArchivesAreNotErrors(FlixelFiles files) throws IOException {
    FlixelFile folder = new FlixelFile() {
      @Override
      public boolean exists() {
        return true;
      }

      @Override
      public boolean isDirectory() {
        return true;
      }
    };
    assertEmpty(open(files, FlixelNoopFile.INSTANCE));
    assertEmpty(open(files, folder));
    assertEmpty(open(files, new byte[0]));
    assertEmpty(open(files, zip(_ -> {
    })));
  }

  @ParameterizedTest
  @MethodSource("backends")
  void badArchivesReportAnErrorAndNoFiles(FlixelFiles files) throws IOException {
    byte[] text = "hello hello hello hello".getBytes(StandardCharsets.UTF_8);
    byte[] stored = zip(zip -> {
      put(zip, "good.txt", text);
      putStored(zip, "b.txt", text);
    });
    byte[] single = zip(zip -> putStored(zip, "a.txt", text));
    byte[] deflated = zip(zip -> put(zip, "a.txt", text));

    assertFailed(files, "this is certainly not a zip archive".getBytes(StandardCharsets.UTF_8));
    assertFailed(files, new byte[] { 'P', 'K' });
    assertFailed(files, Arrays.copyOf(single, 40));
    assertFailed(files, Arrays.copyOf(single, 32));
    assertFailed(files, Arrays.copyOf(deflated, 40));
    assertFailed(files, with(single, 35, 'X'));
    assertFailed(files, with(single, 6, 1));
    assertFailed(files, with(single, 8, 12));
    assertFailed(files, with(single, 30, 0xFF));
    // The first deflate byte 0x07 selects a block type that does not exist.
    assertFailed(files, with(deflated, 35, 7));

    int second = indexOf(stored, "b.txt");
    assertFailed(files, with(stored, second + 5, 'X'));
    int descriptor = indexOf(deflated, "PK\u0007\b");
    assertFailed(files, with(deflated, descriptor + 4, deflated[descriptor + 4] + 1));
    assertFailed(files, Arrays.copyOf(deflated, descriptor + 6));
  }

  @ParameterizedTest
  @MethodSource("backends")
  void acceptsArchivesFromNewerAndUnusualTools(FlixelFiles files) throws IOException {
    byte[] text = "hello".getBytes(StandardCharsets.UTF_8);
    byte[] deflated = zip(zip -> {
      put(zip, "a.txt", text);
      put(zip, "b.txt", text);
    });

    // Version 4.5 is what many tools write, even for small archives.
    Result newer = open(files, with(deflated, 4, 45));
    assertNull(newer.error);
    assertPaths(newer, "a.txt", "b.txt");

    // The signature in front of a data descriptor is optional.
    int descriptor = indexOf(deflated, "PK\u0007\b");
    byte[] unsigned = new byte[deflated.length - 4];
    System.arraycopy(deflated, 0, unsigned, 0, descriptor);
    System.arraycopy(deflated, descriptor + 4, unsigned, descriptor, unsigned.length - descriptor);
    Result noSignature = open(files, unsigned);
    assertNull(noSignature.error);
    assertPaths(noSignature, "a.txt", "b.txt");
    assertEquals("hello", noSignature.contents[1].readString());
  }

  @ParameterizedTest
  @MethodSource("backends")
  void readsZip64Sizes(FlixelFiles files) throws IOException {
    byte[] text = "hello".getBytes(StandardCharsets.UTF_8);
    byte[] plain = zip(zip -> putStored(zip, "a.txt", text));
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.write(plain, 0, 18);
    out.write(new byte[] { -1, -1, -1, -1, -1, -1, -1, -1, 5, 0, 20, 0 });
    out.write(plain, 30, 5);
    out.write(new byte[] { 1, 0, 16, 0, 5, 0, 0, 0, 0, 0, 0, 0, 5, 0, 0, 0, 0, 0, 0, 0 });
    out.write(plain, 35, plain.length - 35);
    Result result = open(files, out.toByteArray());
    assertNull(result.error);
    assertPaths(result, "a.txt");
    assertEquals("hello", result.contents[0].readString());
  }

  @ParameterizedTest
  @MethodSource("backends")
  void anExceptionFromTheCallbackDoesNotCallItAgain(FlixelFiles files) throws IOException {
    FlixelFile archive = new FlixelMemoryFile("a.zip", zip(zip -> put(zip, "a.txt", new byte[1])));
    int[] calls = { 0 };
    IllegalStateException bug = new IllegalStateException("bug in the game");
    IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> files.zip(archive, (_, _) -> {
      calls[0]++;
      throw bug;
    }));
    assertSame(bug, thrown);
    assertEquals(1, calls[0]);
  }

  @Test
  void theDefaultReportsAnEmptyArchive() throws IOException {
    assertEmpty(open(FlixelNoopFiles.INSTANCE, zip(zip -> put(zip, "a.txt", new byte[1]))));
  }

  @Test
  void memoryFilesAreReadOnlyCopies() {
    byte[] source = "h\u00e9".getBytes(StandardCharsets.UTF_8);
    FlixelMemoryFile file = new FlixelMemoryFile("/dir\\a.txt", source);
    source[0] = 'X';
    file.readBytes()[0] = 'X';
    assertEquals("dir/a.txt", file.getPath());
    assertEquals("dir/a.txt", file.getAbsolutePath());
    assertEquals("a.txt", file.getName());
    assertEquals("a.txt", new FlixelMemoryFile("a.txt", source).getName());
    assertEquals(true, file.exists());
    assertEquals(3L, file.length());
    assertEquals("h\u00e9", file.readString());
    assertEquals("h\u00e9", file.readString(null));
    assertEquals("h\u00e9", file.readString("no-such-charset"));
    assertEquals("h\u00c3\u00a9", file.readString("ISO-8859-1"));
    assertEquals(false, file.writeString("x"));
    assertEquals(false, file.delete());
  }

  private static Result open(FlixelFiles files, byte[] archive) {
    return open(files, new FlixelMemoryFile("archive.mod", archive));
  }

  private static Result open(FlixelFiles files, FlixelFile archive) {
    Result result = new Result();
    files.zip(archive, (contents, error) -> {
      result.calls++;
      result.contents = contents;
      result.error = error;
    });
    assertEquals(1, result.calls, "the callback runs exactly once");
    return result;
  }

  private static void assertEmpty(Result result) {
    assertNull(result.error);
    assertEquals(0, result.contents.length);
  }

  private static void assertFailed(FlixelFiles files, byte[] archive) {
    Result result = open(files, archive);
    assertNotNull(result.error);
    assertEquals(0, result.contents.length);
  }

  private static void assertPaths(Result result, String... paths) {
    assertArrayEquals(paths, Arrays.stream(result.contents).map(FlixelFile::getPath).toArray(String[]::new));
  }

  private static byte[] with(byte[] archive, int offset, int value) {
    byte[] out = archive.clone();
    out[offset] = (byte) value;
    return out;
  }

  private static int indexOf(byte[] archive, String text) {
    return new String(archive, StandardCharsets.ISO_8859_1).indexOf(text);
  }

  private static byte[] zip(ZipContent content) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(out)) {
      content.write(zip);
    }
    return out.toByteArray();
  }

  private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
    zip.putNextEntry(new ZipEntry(name));
    zip.write(data);
    zip.closeEntry();
  }

  private static void putStored(ZipOutputStream zip, String name, byte[] data) throws IOException {
    CRC32 crc = new CRC32();
    crc.update(data);
    ZipEntry entry = new ZipEntry(name);
    entry.setMethod(ZipEntry.STORED);
    entry.setSize(data.length);
    entry.setCrc(crc.getValue());
    zip.putNextEntry(entry);
    zip.write(data);
    zip.closeEntry();
  }

  private static final class Result {
    private FlixelFile[] contents;
    private Throwable error;
    private int calls;
  }

  private interface ZipContent {
    void write(ZipOutputStream zip) throws IOException;
  }
}
