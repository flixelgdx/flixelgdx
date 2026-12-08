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
import org.flixelgdx.debug.ui.FlixelDebugPropertyGrid;
import org.flixelgdx.debug.ui.FlixelDebugUi;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.jetbrains.annotations.NotNull;

/**
 * Shows any asset that no other viewer accepts: its path, the type of its content, and its reference count.
 *
 * <p>{@link FlixelDebugAssets} uses it as the last resort, so every loaded asset shows something when selected. Its
 * kind is {@value #KIND}. Register a {@link FlixelDebugAssetViewer} of your own to show more about an asset type.
 */
public class FlixelDebugFallbackViewer implements FlixelDebugAssetViewer {

  /** The kind name of assets no other viewer accepts. */
  public static final String KIND = "Other";

  private final FlixelDebugPropertyGrid info = new FlixelDebugPropertyGrid();

  /** Creates the viewer. */
  public FlixelDebugFallbackViewer() {}

  /**
   * Accepts every asset, since it is the last resort.
   *
   * @param asset The asset handle.
   * @param content What the loaded asset holds.
   * @return Always {@code true}.
   */
  @Override
  public boolean accepts(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    return true;
  }

  @NotNull
  @Override
  public FlixelDebugWidget<?> createView() {
    return FlixelDebugUi.column(
        info,
        FlixelDebugUi.hint("Register a FlixelDebugAssetViewer with Flixel.debug.assets to show more about this kind of"
            + " asset."));
  }

  @Override
  public void show(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    info.beginSections();
    info.beginSection("Asset", true);
    info.row("Path", asset.getPath(), false);
    info.row("Content type", content.getClass().getName(), false);
    info.row("References", asset.getRefCount(), false);
    info.endSections();
  }

  @NotNull
  @Override
  public String getKind() {
    return KIND;
  }
}
