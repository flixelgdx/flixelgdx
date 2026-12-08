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

import org.flixelgdx.asset.FlixelAsset;
import org.flixelgdx.debug.ui.FlixelDebugLabel;
import org.flixelgdx.debug.ui.FlixelDebugPropertyGrid;
import org.flixelgdx.debug.ui.FlixelDebugTextBox;
import org.flixelgdx.debug.ui.FlixelDebugUi;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.jetbrains.annotations.NotNull;

/**
 * Shows a loaded text file, such as {@code .txt}, {@code .json}, or {@code .xml}: its length, its line count, and the
 * text itself.
 *
 * <p>Its kind is {@value #KIND}. It accepts every asset whose content is a {@link CharSequence}. Only the first
 * {@value #MAX_CHARS} characters are shown, so a huge file does not flood the connection to the debugger app. The
 * size it reports is the number of characters, which matches the file size for plain ASCII text.
 */
public class FlixelDebugTextViewer implements FlixelDebugAssetViewer {

  /** The kind name of text files. */
  public static final String KIND = "Text";

  /** The most characters the view shows. */
  public static final int MAX_CHARS = 16384;

  private final FlixelDebugPropertyGrid info = new FlixelDebugPropertyGrid();
  private final FlixelDebugTextBox box = new FlixelDebugTextBox();
  private final FlixelDebugLabel cut = FlixelDebugUi.hint("");

  /** Creates the viewer. */
  public FlixelDebugTextViewer() {}

  @Override
  public boolean accepts(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    return content instanceof CharSequence;
  }

  @NotNull
  @Override
  public FlixelDebugWidget<?> createView() {
    box.setMultiline(true).setReadOnly(true).setGrow(1f).setName("text");
    cut.setName("cut");
    return FlixelDebugUi.column(info, cut, box);
  }

  @Override
  public void show(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    CharSequence text = (CharSequence) content;
    int length = text.length();
    info.beginSections();
    info.beginSection("Text", true);
    info.row("Characters", length, false);
    info.row("Lines", countLines(text), false);
    info.endSections();
    boolean shortened = length > MAX_CHARS;
    box.setText(shortened ? text.subSequence(0, MAX_CHARS) : text);
    cut.setText(shortened ? "Only the first " + MAX_CHARS + " characters are shown." : "");
    cut.setVisible(shortened);
  }

  @Override
  public void hide() {
    box.setText("");
  }

  /**
   * Counts the lines of a text. An empty text has no lines, and a final line break does not start a new line.
   *
   * @param text The text.
   * @return The number of lines.
   */
  public static int countLines(@NotNull CharSequence text) {
    int length = text.length();
    if (length == 0) {
      return 0;
    }
    int lines = 1;
    for (int i = 0; i < length; i++) {
      if (text.charAt(i) == '\n' && i < length - 1) {
        lines++;
      }
    }
    return lines;
  }

  /**
   * Returns the number of characters of the text.
   *
   * @param asset The asset handle.
   * @param content The text.
   * @return The length.
   */
  @Override
  public long getBytes(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    return ((CharSequence) content).length();
  }

  @NotNull
  @Override
  public String getKind() {
    return KIND;
  }
}
