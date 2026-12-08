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
package org.flixelgdx.debug.assets;

import org.flixelgdx.debug.assets.AssetTestSupport.TestAsset;
import org.flixelgdx.debug.remote.FlixelDebugProtocol;
import org.flixelgdx.debug.ui.FlixelDebugPanel;
import org.flixelgdx.debug.ui.UiTestSupport;
import org.flixelgdx.debug.ui.UiTestSupport.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.flixelgdx.debug.assets.AssetTestSupport.find;
import static org.flixelgdx.debug.assets.AssetTestSupport.rows;
import static org.flixelgdx.debug.assets.AssetTestSupport.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelDebugTextViewerTest {

  private FlixelDebugTextViewer viewer;
  private FlixelDebugPanel panel;

  @BeforeEach
  void setUp() {
    viewer = new FlixelDebugTextViewer();
    panel = new FlixelDebugPanel("test", "Test", viewer.createView());
  }

  private Node tree() {
    return UiTestSupport.tree(panel);
  }

  @Test
  void itAcceptsAnyCharSequence() {
    TestAsset<String> asset = new TestAsset<>("a.json", "{}");
    assertTrue(viewer.accepts(asset, "{}"));
    assertTrue(viewer.accepts(asset, new StringBuilder("x")));
    assertFalse(viewer.accepts(asset, 5));
    assertEquals(FlixelDebugTextViewer.KIND, viewer.getKind());
  }

  @Test
  void theSizeIsTheNumberOfCharacters() {
    assertEquals(5L, viewer.getBytes(new TestAsset<>("a.txt", "hello"), "hello"));
  }

  @Test
  void showingATextListsItsLengthAndLinesAndShowsIt() {
    String text = "{\n  \"a\": 1\n}\n";
    viewer.show(new TestAsset<>("a.json", text), text);
    Node root = tree();
    Map<String, Object> rows = rows(root);
    assertEquals(text.length(), rows.get("Characters"));
    assertEquals(3, rows.get("Lines"));
    assertEquals(text, text(find(root, "text")));
    assertEquals(Boolean.FALSE, find(root, "cut").props().get(FlixelDebugProtocol.PROP_VISIBLE));
  }

  @Test
  void aLongTextIsCutAndSaysSo() {
    String text = "x".repeat(FlixelDebugTextViewer.MAX_CHARS + 10);
    viewer.show(new TestAsset<>("big.txt", text), text);
    Node root = tree();
    assertEquals(FlixelDebugTextViewer.MAX_CHARS, text(find(root, "text")).length());
    assertEquals("Only the first " + FlixelDebugTextViewer.MAX_CHARS + " characters are shown.",
        text(find(root, "cut")));
    assertEquals(FlixelDebugTextViewer.MAX_CHARS + 10, rows(root).get("Characters"));
  }

  @Test
  void hidingEmptiesTheTextBox() {
    viewer.show(new TestAsset<>("a.txt", "hello"), "hello");
    viewer.hide();
    assertEquals("", text(find(tree(), "text")));
  }

  @Test
  void linesAreCountedWithoutATrailingBreak() {
    assertEquals(0, FlixelDebugTextViewer.countLines(""));
    assertEquals(1, FlixelDebugTextViewer.countLines("one"));
    assertEquals(1, FlixelDebugTextViewer.countLines("one\n"));
    assertEquals(2, FlixelDebugTextViewer.countLines("one\ntwo"));
    assertEquals(3, FlixelDebugTextViewer.countLines("\n\n\n"));
    assertEquals(2, FlixelDebugTextViewer.countLines("one\r\ntwo\r\n"));
  }
}
