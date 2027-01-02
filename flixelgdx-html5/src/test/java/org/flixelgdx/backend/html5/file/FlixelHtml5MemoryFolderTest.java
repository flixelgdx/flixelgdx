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
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelHtml5MemoryFolderTest {

  @Test
  void rebuildsNestedFolders() {
    FlixelFile root = folder("songs/readme.txt", "songs/rock/live/intro.ogg", "songs/rock/outro.ogg");

    assertTrue(root.exists());
    assertTrue(root.isDirectory());
    assertEquals("songs", root.getName());
    assertEquals("songs", root.getPath());
    assertArrayEquals(new String[] { "songs/readme.txt", "songs/rock" }, paths(root.list()));

    FlixelFile rock = root.list()[1];
    assertTrue(rock.isDirectory());
    assertEquals("rock", rock.getName());
    assertArrayEquals(new String[] { "songs/rock/live", "songs/rock/outro.ogg" }, paths(rock.list()));
    assertArrayEquals(new String[] { "songs/rock/live/intro.ogg" }, paths(rock.list()[0].list()));
  }

  @Test
  void filesKeepTheirNameAndContents() {
    FlixelFile file = folder("songs/rock/intro.ogg").list()[0].list()[0];

    assertFalse(file.isDirectory());
    assertEquals("intro.ogg", file.getName());
    assertEquals("songs/rock/intro.ogg", file.readString());
  }

  @Test
  void filesFindTheirNeighborsInThePickedFolder() {
    FlixelFile root = folder("mod/art/hero.xml", "mod/art/hero.png", "mod/icon.png");
    FlixelFile atlas = root.child("art/hero.xml");

    assertTrue(atlas.exists());
    assertSame(root.list()[0].list()[1], atlas.sibling("hero.png"));
    assertSame(root.list()[1], atlas.sibling("../icon.png"));
    assertSame(root.list()[1], root.list()[0].sibling("icon.png"));
    assertFalse(atlas.sibling("none.png").exists());
  }

  @Test
  void filesFromTwoPicksNeverShareAKey() {
    assertNotEquals(folder("mod/a.png").child("a.png").getKey(), folder("mod/a.png").child("a.png").getKey());
    assertFalse(new FlixelHtml5MemoryFile("a.png", new byte[0]).sibling("b.png").exists());
  }

  @Test
  void suffixFiltersDirectChildrenOnly() {
    FlixelFile root = folder("songs/a.ogg", "songs/b.txt", "songs/rock/c.ogg");
    assertArrayEquals(new String[] { "songs/a.ogg" }, paths(root.list(".ogg")));
  }

  @Test
  void changingTheListedArrayLeavesTheFolderAlone() {
    FlixelFile root = folder("songs/a.ogg");
    root.list()[0] = null;
    assertNotNull(root.list()[0]);
  }

  @Test
  void noFilesInsideAFolderGivesNull() {
    assertNull(FlixelHtml5MemoryFolder.fromFiles(new String[0], new byte[0][]));
    assertNull(FlixelHtml5MemoryFolder.fromFiles(new String[] { "loose.txt" }, new byte[1][0]));
  }

  private static FlixelFile folder(String... paths) {
    byte[][] data = new byte[paths.length][];
    for (int i = 0; i < paths.length; i++) {
      data[i] = paths[i].getBytes(StandardCharsets.UTF_8);
    }
    FlixelFile root = FlixelHtml5MemoryFolder.fromFiles(paths, data);
    assertNotNull(root);
    return root;
  }

  private static String[] paths(FlixelFile[] files) {
    String[] out = new String[files.length];
    for (int i = 0; i < files.length; i++) {
      out[i] = files[i].getPath();
    }
    return out;
  }
}
