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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FlixelFileListTest {

  private final FlixelFile hero = new FlixelMemoryFile("art/hero.png", new byte[0]);
  private final FlixelFile song = new FlixelMemoryFile("art/song.ogg", new byte[0]);
  private final FlixelFile enemy = new FlixelMemoryFile("art/enemy.png", new byte[0]);

  @Test
  void suffixKeepsOnlyMatchingChildren() {
    assertArrayEquals(new FlixelFile[] { hero, enemy }, new Folder(hero, song, enemy).list(".png"));
  }

  @Test
  void suffixMatchingEverythingKeepsEveryChild() {
    assertArrayEquals(new FlixelFile[] { hero, enemy }, new Folder(hero, enemy).list("png"));
  }

  @Test
  void suffixMatchingNothingGivesEmptyArray() {
    assertEquals(0, new Folder(hero, song).list(".json").length);
  }

  @Test
  void handleWithoutChildrenGivesEmptyArray() {
    assertEquals(0, hero.list(".png").length);
  }

  private record Folder(FlixelFile... children) implements FlixelFile {

    @Override
    @NotNull
    public FlixelFile[] list() {
      return children;
    }
  }
}
