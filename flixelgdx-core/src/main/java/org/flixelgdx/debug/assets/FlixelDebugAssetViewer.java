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
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.debug.ui.FlixelDebugUi;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.jetbrains.annotations.NotNull;

/**
 * Shows one kind of loaded asset in the debugger's Assets panel, such as textures, sounds, or a file format of your
 * own game.
 *
 * <p>Think of a museum. The Assets panel is the catalog that lists every item in the building, and each viewer is the
 * expert for one kind of item: the painting expert knows what to say about a painting, the music expert knows how to
 * play a recording. When the person picks an item in the catalog, the panel asks every expert in turn "is this
 * yours?" and hands it to the first one that says yes.
 *
 * <h2>How the panel uses a viewer</h2>
 *
 * <ol>
 *   <li>About once a second the panel lists every loaded asset of {@link FlixelAssetManager}. For each one it calls
 *       {@link #accepts(FlixelAsset, Object)} on the registered viewers, newest first, and uses the first that
 *       accepts it. Nothing claims an asset? Then the built-in fallback viewer shows its path and reference count.
 *       {@link #getKind()} and {@link #getBytes(FlixelAsset, Object)} fill the Kind and Size columns.</li>
 *   <li>The first time the person selects an asset of this viewer, the panel calls {@link #createView()} once and
 *       keeps the widget for good.</li>
 *   <li>Every time the person selects one of its assets, the panel calls
 *       {@link #show(FlixelAsset, Object)}, which fills the view with that asset.</li>
 *   <li>While the view is on screen, the panel calls {@link #update(float)} every frame.</li>
 *   <li>When the person selects something else, the asset is unloaded, or the panel closes, the panel calls
 *       {@link #hide()}.</li>
 * </ol>
 *
 * <p>The <em>content</em> passed to these methods is what the asset holds once loaded: the result of
 * {@link FlixelAsset#get()}, such as a {@code FlixelGraphic}, a {@code FlixelSoundSource}, a {@code String}, or the
 * object your own loader made. Assets that are still loading are not listed, so the content is never {@code null}.
 *
 * <p>Every method runs on the game's main thread. A viewer only reads the asset and shows it, so it must not unload
 * or release it.
 *
 * <h2>Example</h2>
 *
 * <p>A game that loads its levels from {@code .level} files with its own loader can show them like this:
 *
 * <pre>{@code
 * public final class LevelViewer implements FlixelDebugAssetViewer {
 *
 *   private final FlixelDebugPropertyGrid info = new FlixelDebugPropertyGrid();
 *
 *   @Override
 *   public boolean accepts(FlixelAsset<?> asset, Object content) {
 *     return content instanceof LevelData;
 *   }
 *
 *   @Override
 *   public FlixelDebugWidget<?> createView() {
 *     return info;
 *   }
 *
 *   @Override
 *   public void show(FlixelAsset<?> asset, Object content) {
 *     LevelData level = (LevelData) content;
 *     info.beginSections();
 *     info.beginSection("Level", true);
 *     info.row("Name", level.name, false);
 *     info.row("Enemies", level.enemyCount, false);
 *     info.endSections();
 *   }
 *
 *   @Override
 *   public long getBytes(FlixelAsset<?> asset, Object content) {
 *     return ((LevelData) content).tiles.length;
 *   }
 *
 *   @Override
 *   public String getKind() {
 *     return "Level";
 *   }
 * }
 *
 * // In your game's create().
 * Flixel.debug.assets.register(new LevelViewer());
 * }</pre>
 *
 * <p>Because viewers are checked newest first, registering a viewer that accepts an asset a built-in viewer also
 * accepts replaces the built-in one for that asset.
 *
 * @see FlixelDebugAssets
 * @see FlixelDebugUi
 */
public interface FlixelDebugAssetViewer {

  /**
   * Returns whether this viewer shows an asset.
   *
   * <p>Most viewers check the content type with {@code instanceof}. When the content is a shared type, such as a
   * {@code String} for every text file, a viewer can check the path too, for example
   * {@code asset.getPath().endsWith(".csv")}. This is called for every listed asset about once a second, so keep it
   * quick and do not allocate.
   *
   * @param asset The asset handle, which knows the path and reference count.
   * @param content What the loaded asset holds.
   * @return {@code true} if this viewer shows the asset.
   */
  boolean accepts(@NotNull FlixelAsset<?> asset, @NotNull Object content);

  /**
   * Builds the widget that shows this viewer's assets. The panel calls it once, the first time the person selects
   * one of them, and reuses the widget from then on.
   *
   * @return The root widget of the view, usually a column made with {@link FlixelDebugUi#column}.
   */
  @NotNull
  FlixelDebugWidget<?> createView();

  /**
   * Fills the view with an asset the person selected. Called on every selection, including a second selection of the
   * same asset, which works as a refresh.
   *
   * @param asset The asset handle.
   * @param content What the loaded asset holds.
   */
  void show(@NotNull FlixelAsset<?> asset, @NotNull Object content);

  /**
   * Called when the view stops showing the asset from the last {@link #show(FlixelAsset, Object)}: the person
   * selected another asset, the asset was unloaded, or the panel closed. Stop anything the view started, such as a
   * sound preview, and drop references to the asset so it can be freed.
   *
   * <p>The default does nothing.
   */
  default void hide() {}

  /**
   * Called every frame while the view shows an asset, for live values such as the playing time of a sound. It must
   * not allocate.
   *
   * <p>The default does nothing.
   *
   * @param elapsed Real seconds since the last frame.
   */
  default void update(float elapsed) {}

  /**
   * Returns how many bytes an asset takes in memory, for the Size column and the total at the top of the panel.
   *
   * <p>The default returns {@code -1}, which shows as an empty cell and is left out of the total.
   *
   * @param asset The asset handle.
   * @param content What the loaded asset holds.
   * @return The size in bytes, or {@code -1} when it is unknown.
   */
  default long getBytes(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    return -1L;
  }

  /**
   * Returns the name of the kind of asset this viewer shows, such as {@code "Texture"} or {@code "Level"}. The panel
   * shows it in the Kind column and offers it in the kind filter, so return the same text every time.
   *
   * @return The kind name.
   */
  @NotNull
  String getKind();
}
