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

import org.flixelgdx.Flixel;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelFileIdentityTest {

  @Test
  void openingByRootMatchesTheNamedMethods() {
    for (FlixelFileRoot root : FlixelFileRoot.values()) {
      FlixelFile file = Flixel.files.open(root, "a.txt");
      assertEquals(root, file.getRoot());
      assertEquals(root == FlixelFileRoot.OTHER ? "" : "a.txt", file.getPath());
    }
  }

  @Test
  void theKeyNamesTheRootExceptForInternalFiles() {
    assertEquals("a/b.txt", Flixel.files.internal("a//b.txt").getKey());
    assertEquals("classpath:a/b.txt", Flixel.files.classpath("a/b.txt").getKey());
    assertEquals("external:a/b.txt", Flixel.files.external("a/b.txt").getKey());
    assertEquals("local:a/b.txt", Flixel.files.local("a\\b.txt").getKey());
    assertEquals("absolute:/a/b.txt", Flixel.files.absolute("/a/b.txt").getKey());
  }

  @Test
  void aCustomFileCannotBeMistakenForAnInternalOne() {
    FlixelFile custom = new FlixelFile() {
      @Override
      public String getPath() {
        return "a.txt";
      }
    };

    assertEquals("other:a.txt", custom.getKey());
    assertFalse(custom.sibling("b.txt").exists());
  }

  @Test
  void aSiblingStaysInTheRoot() {
    FlixelFile file = Flixel.files.local("mods/forest/tiles.xml");

    assertEquals("local:mods/forest/tiles.png", file.sibling("tiles.png").getKey());
    assertEquals("local:mods/icons.png", file.sibling("../icons.png").getKey());
    assertEquals("local:readme.txt", file.sibling("/readme.txt").getKey());
    assertEquals("local:other.txt", file.withPath("other.txt").getKey());
  }

  @Test
  void aChildIsInsideTheFolder() {
    assertEquals("mods/forest/a/b.png", Flixel.files.local("mods/forest").child("a/b.png").getPath());
    assertEquals("mods/forest/b.png", Flixel.files.local("mods/forest/").child("/b.png").getPath());
    assertEquals("b.png", Flixel.files.local("").child("b.png").getPath());
    assertEquals("/mods/b.png", Flixel.files.absolute("/mods").child("b.png").getPath());
  }

  @Test
  void aPickedFolderIsSearchedByName() {
    FlixelFile image = new FlixelMemoryFile("mod/art/hero.png", new byte[0]);
    FlixelFile art = new PickedFolder("mod/art", image);
    FlixelFile mod = new PickedFolder("mod", art);

    assertSame(mod, FlixelFilePickerHelpers.find(mod, "mod"));
    assertSame(art, FlixelFilePickerHelpers.find(mod, "mod/art"));
    assertSame(image, FlixelFilePickerHelpers.find(mod, "mod//art/hero.png"));
    assertFalse(FlixelFilePickerHelpers.find(mod, "mod/art/none.png").exists());
    assertFalse(FlixelFilePickerHelpers.find(mod, "other/art/hero.png").exists());
  }

  @Test
  void aSiblingKeepsTheStepsOutOfTheRoot() {
    FlixelFile file = Flixel.files.local("../../shared/a.xml");

    assertEquals("../../shared/a.png", file.sibling("a.png").getPath());
    assertEquals("a.png", file.sibling("/a.png").getPath());
  }

  @Test
  void aSiblingOfAnAbsolutePathKeepsItsStart() {
    assertEquals("/mods/a.png", sibling("/mods/a.xml", "a.png"));
    assertEquals("/a.png", sibling("/mods/a.xml", "/a.png"));
    assertEquals("//server/mods/a.png", sibling("\\\\server\\mods\\a.xml", "a.png"));
    assertEquals("C:/mods/a.png", sibling("C:\\mods\\sub\\a.xml", "../a.png"));
    assertEquals("https://example.com/mods/a.png", sibling("https://example.com/mods/a.xml", "a.png"));
    assertEquals("https://example.com/a.png", sibling("https://example.com/mods/a.xml", "/a.png"));
  }

  @Test
  void filesInMemoryNeverShareAKey() {
    FlixelMemoryFile first = new FlixelMemoryFile("hero.png", new byte[1]);
    FlixelMemoryFile second = new FlixelMemoryFile("hero.png", new byte[1]);

    assertNotEquals(first.getKey(), second.getKey());
    assertFalse(first.withPath("hero.png").exists());
  }

  @Test
  void anArchiveLinksItsFiles() {
    FlixelMemoryArchive archive = new FlixelMemoryArchive("local:mod.zip");
    FlixelFile image = archive.add("images/hero.png", new byte[] { 1 });
    FlixelFile atlas = archive.add("images/hero.xml", new byte[] { 2 });

    assertEquals("local:mod.zip", archive.getKey());
    assertEquals("local:mod.zip!/images/hero.png", image.getKey());
    assertSame(image, atlas.sibling("hero.png"));
    assertSame(image, archive.get("/images\\hero.png"));
  }

  @Test
  void aFileMissingFromAnArchiveIsEmpty() {
    FlixelFile missing = new FlixelMemoryArchive("local:mod.zip").get("none.png");

    assertFalse(missing.exists());
    assertArrayEquals(new byte[0], missing.readBytes());
    assertEquals(0L, missing.length());
    assertEquals("none.png", missing.getPath());
  }

  @Test
  void addingAPathAgainReplacesTheFile() {
    FlixelMemoryArchive archive = new FlixelMemoryArchive("local:mod.zip");
    archive.add("a.txt", new byte[] { 1 });
    FlixelFile second = archive.add("a.txt", new byte[] { 2 });

    assertSame(second, archive.get("a.txt"));
    assertTrue(second.exists());
  }

  private record PickedFolder(String path, FlixelFile... children) implements FlixelFile {

    @NotNull
    @Override
    public String getPath() {
      return path;
    }

    @NotNull
    @Override
    public String getName() {
      return path.substring(path.lastIndexOf('/') + 1);
    }

    @Override
    public boolean exists() {
      return true;
    }

    @NotNull
    @Override
    public FlixelFile[] list() {
      return children;
    }
  }

  private static String sibling(String base, String relative) {
    return FlixelFilePaths.sibling(base, relative, true);
  }
}
