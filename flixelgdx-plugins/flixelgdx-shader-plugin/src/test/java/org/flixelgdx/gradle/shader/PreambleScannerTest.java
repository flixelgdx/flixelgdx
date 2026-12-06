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
package org.flixelgdx.gradle.shader;

import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreambleScannerTest {

  @TempDir
  Path dir;

  @Test
  void findsPreamblesInAFolder() throws IOException {
    Path folder = dir.resolve("resources");
    write(folder.resolve("META-INF/shaders/preambles/custom.wgsl"), "// custom\n");
    write(folder.resolve("META-INF/shaders/preambles/custom.properties"), "entry.fragment=fs_main\n");
    write(folder.resolve("META-INF/shaders/preambles/notes.txt"), "not a preamble");

    Map<String, PreambleScanner.Found> found = PreambleScanner.scan(List.of(folder.toFile()));

    assertEquals(List.of("custom"), List.copyOf(found.keySet()));
    assertEquals("// custom\n", found.get("custom").wgsl());
    assertEquals("entry.fragment=fs_main\n", found.get("custom").properties());
    assertTrue(found.get("custom").origin().endsWith("custom.wgsl"));
  }

  @Test
  void findsPreamblesInAJar() throws IOException {
    File jar = jar("lib.jar", "custom", "// from the jar\n");

    Map<String, PreambleScanner.Found> found = PreambleScanner.scan(List.of(jar));

    assertEquals("// from the jar\n", found.get("custom").wgsl());
    assertEquals("entry.fragment=fs_main\n", found.get("custom").properties());
    assertTrue(found.get("custom").origin().contains("lib.jar!/META-INF/shaders/preambles/custom.wgsl"));
  }

  @Test
  void theFirstCopyOfANameWins() throws IOException {
    File first = jar("first.jar", "custom", "// first\n");
    File second = jar("second.jar", "custom", "// second\n");

    assertEquals("// first\n", PreambleScanner.scan(List.of(first, second)).get("custom").wgsl());
    assertEquals("// second\n", PreambleScanner.scan(List.of(second, first)).get("custom").wgsl());
  }

  @Test
  void nestedFilesAndOtherEntriesAreIgnored() throws IOException {
    File jar = dir.resolve("other.jar").toFile();
    try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar.toPath()))) {
      entry(zip, "META-INF/shaders/preambles/sub/inner.wgsl", "// nested\n");
      entry(zip, "shaders/wave.wgsl", "// a shader\n");
    }

    assertTrue(PreambleScanner.scan(List.of(jar)).isEmpty());
  }

  @Test
  void missingFoldersAndOtherFilesAreSkipped() throws IOException {
    Path text = dir.resolve("readme.txt");
    write(text, "hello");

    assertTrue(PreambleScanner.scan(List.of(dir.resolve("missing").toFile(), text.toFile(), dir.toFile())).isEmpty());
  }

  @Test
  void aPreambleWithoutPropertiesFails() throws IOException {
    Path folder = dir.resolve("resources");
    write(folder.resolve("META-INF/shaders/preambles/lonely.wgsl"), "// lonely\n");
    File jar = dir.resolve("lonely.jar").toFile();
    try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar.toPath()))) {
      entry(zip, "META-INF/shaders/preambles/lonely.wgsl", "// lonely\n");
    }

    GradleException fromFolder =
        assertThrows(GradleException.class, () -> PreambleScanner.scan(List.of(folder.toFile())));
    GradleException fromJar = assertThrows(GradleException.class, () -> PreambleScanner.scan(List.of(jar)));
    assertTrue(fromFolder.getMessage().contains("lonely.properties"), fromFolder.getMessage());
    assertTrue(fromJar.getMessage().contains("lonely.properties"), fromJar.getMessage());
  }

  @Test
  void aBrokenJarFails() throws IOException {
    Path jar = dir.resolve("broken.jar");
    write(jar, "not a zip");

    assertThrows(GradleException.class, () -> PreambleScanner.scan(List.of(jar.toFile())));
  }

  private File jar(String name, String preamble, String text) throws IOException {
    File jar = dir.resolve(name).toFile();
    try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar.toPath()))) {
      entry(zip, "META-INF/shaders/preambles/" + preamble + ".wgsl", text);
      entry(zip, "META-INF/shaders/preambles/" + preamble + ".properties", "entry.fragment=fs_main\n");
    }
    return jar;
  }

  private static void entry(ZipOutputStream zip, String name, String text) throws IOException {
    zip.putNextEntry(new ZipEntry(name));
    zip.write(text.getBytes(StandardCharsets.UTF_8));
    zip.closeEntry();
  }

  private static void write(Path file, String text) throws IOException {
    Files.createDirectories(file.getParent());
    Files.writeString(file, text, StandardCharsets.UTF_8);
  }
}
