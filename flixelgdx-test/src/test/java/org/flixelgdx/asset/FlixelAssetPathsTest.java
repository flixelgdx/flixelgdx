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
package org.flixelgdx.asset;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FlixelAssetPathsTest {

  @Test
  void aSiblingLivesInTheSameFolder() {
    assertEquals("tiles/forest.png", FlixelAssetPaths.resolveSibling("tiles/forest.xml", "forest.png"));
    assertEquals("tiles/sub/a.png", FlixelAssetPaths.resolveSibling("tiles/forest.xml", "sub/a.png"));
  }

  @Test
  void anAssetAtTheRootResolvesToTheRoot() {
    assertEquals("forest.png", FlixelAssetPaths.resolveSibling("forest.xml", "forest.png"));
  }

  @Test
  void dotSegmentsAreResolved() {
    assertEquals("ui/icons.png", FlixelAssetPaths.resolveSibling("tiles/forest.xml", "../ui/icons.png"));
    assertEquals("tiles/a.png", FlixelAssetPaths.resolveSibling("tiles/forest.xml", "./a.png"));
    assertEquals("a.png", FlixelAssetPaths.resolveSibling("tiles/forest.xml", "../../../a.png"));
  }

  @Test
  void aLeadingSlashStartsAtTheRoot() {
    assertEquals("music/theme.ogg", FlixelAssetPaths.resolveSibling("tiles/forest.xml", "/music/theme.ogg"));
  }

  @Test
  void separatorsAreNormalized() {
    assertEquals("tiles/sub/a.png", FlixelAssetPaths.resolveSibling("tiles\\forest.xml", "sub//a.png"));
  }

  @Test
  void normalizingCollapsesSlashesAndBackslashes() {
    assertEquals("ui/main/bg.png", FlixelAssetPaths.normalizeAssetPath("ui//main\\bg.png"));
    assertEquals("", FlixelAssetPaths.normalizeAssetPath(""));
  }
}
