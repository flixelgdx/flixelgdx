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

import org.flixelgdx.Flixel;
import org.flixelgdx.asset.FlixelAsset;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.debug.FlixelDebugManager;
import org.flixelgdx.debug.FlixelDebugObjectIds;
import org.flixelgdx.debug.panels.FlixelDebugAssetsPanel;
import org.jetbrains.annotations.NotNull;

/**
 * The list of every loaded asset the debugger's Assets panel shows, and the viewers that know how to show each kind,
 * exposed as {@code Flixel.debug.assets}.
 *
 * <p>Think of the catalog of a museum. It lists every item in the building with what kind of item it is and how much
 * room it takes, and it keeps a list of experts (the {@linkplain FlixelDebugAssetViewer viewers}) to ask about each
 * item. Your game can hire its own experts for its own kinds of items.
 *
 * <h2>What is listed</h2>
 *
 * <p>Every asset that {@link Flixel#assets} tracks and that has finished loading: files loaded by path (pictures,
 * sounds, text, and anything a custom loader reads), graphics made in code such as {@code makeGraphic}, and handles
 * added with {@code Flixel.assets.register(...)}. Each entry has a stable id from {@link FlixelDebugManager#ids}, the
 * path, the kind and size from its viewer, and the reference count.
 *
 * <p>The list is rebuilt about once a second while the Assets panel is open (see {@link #update(float)}), reusing its
 * entries, and the {@linkplain #getRevision() revision} only changes when something in it changed.
 *
 * <h2>Viewers</h2>
 *
 * <p>Viewers are asked newest first, and the first one whose
 * {@link FlixelDebugAssetViewer#accepts(FlixelAsset, Object)} returns {@code true} shows the asset. When none does,
 * the {@linkplain #getFallback() fallback viewer} shows it. The debug manager registers the built-in viewers for
 * pictures ({@link FlixelDebugTextureViewer}), sounds ({@link FlixelDebugSoundViewer}), and text
 * ({@link FlixelDebugTextViewer}) first, so any viewer your game registers is asked before them. Register a viewer
 * for your own kind of asset like this:
 *
 * <pre>{@code
 * Flixel.debug.assets.register(new LevelViewer());
 *
 * // Jump the Assets panel to an asset, for example from a console command.
 * Flixel.debug.assets.select("levels/cave.level");
 * }</pre>
 *
 * @see FlixelDebugAssetViewer
 * @see FlixelDebugAssetsPanel
 */
public class FlixelDebugAssets {

  /** Seconds between rebuilds of the list. */
  public static final float REFRESH_INTERVAL = 1f;

  private long revision;
  private long signature;
  private long totalBytes;

  private float timer = REFRESH_INTERVAL;

  private final FlixelArray<FlixelDebugAssetViewer> viewers = new FlixelArray<>();
  private final FlixelArray<FlixelAsset<?>> scratch = new FlixelArray<>();
  private final FlixelArray<FlixelAsset<?>> previous = new FlixelArray<>();
  private final FlixelArray<Entry> entries = new FlixelArray<>();
  private final FlixelDebugObjectIds ids;
  private final FlixelDebugAssetViewer fallback;
  private int count;
  private int selectedId = -1;

  /**
   * Creates an empty list with the built-in fallback viewer and no other viewers.
   *
   * @param ids The registry that gives assets their ids.
   */
  public FlixelDebugAssets(@NotNull FlixelDebugObjectIds ids) {
    this(ids, new FlixelDebugFallbackViewer());
  }

  /**
   * Creates an empty list with no viewers except a fallback.
   *
   * @param ids The registry that gives assets their ids.
   * @param fallback The viewer for assets no registered viewer accepts. Its
   *   {@link FlixelDebugAssetViewer#accepts(FlixelAsset, Object)} is never called.
   */
  public FlixelDebugAssets(@NotNull FlixelDebugObjectIds ids, @NotNull FlixelDebugAssetViewer fallback) {
    this.ids = ids;
    this.fallback = fallback;
  }

  /**
   * Adds a viewer. It is asked before every viewer registered earlier, so it can take over assets a built-in viewer
   * would show.
   *
   * @param viewer The viewer to add.
   * @param <T> The viewer type, so the call can be chained.
   * @return The same viewer.
   * @throws IllegalArgumentException If the viewer is already registered.
   */
  @NotNull
  public <T extends FlixelDebugAssetViewer> T register(@NotNull T viewer) {
    if (viewers.contains(viewer, true)) {
      throw new IllegalArgumentException("The asset viewer " + viewer.getKind() + " is already registered.");
    }
    viewers.add(viewer);
    timer = REFRESH_INTERVAL; // Show the new kinds on the next update.
    return viewer;
  }

  /**
   * Removes a viewer. Its assets move to the next viewer that accepts them on the next rebuild.
   *
   * @param viewer The viewer to remove.
   * @return {@code true} if it was registered.
   */
  public boolean unregister(@NotNull FlixelDebugAssetViewer viewer) {
    boolean removed = viewers.removeValue(viewer, true);
    if (removed) {
      timer = REFRESH_INTERVAL;
    }
    return removed;
  }

  /**
   * Finds the viewer that shows an asset: the newest registered viewer that accepts it, or the fallback.
   *
   * @param asset The asset handle.
   * @param content What the loaded asset holds.
   * @return The viewer; never {@code null}.
   */
  @NotNull
  public FlixelDebugAssetViewer viewerFor(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    for (int i = viewers.getSize() - 1; i >= 0; i--) {
      FlixelDebugAssetViewer viewer = viewers.get(i);
      if (viewer.accepts(asset, content)) {
        return viewer;
      }
    }
    return fallback;
  }

  /**
   * Rebuilds the list when {@link #REFRESH_INTERVAL} seconds have passed since the last rebuild. The Assets panel
   * calls this every frame while it is open.
   *
   * @param elapsed Real seconds since the last frame.
   */
  public void update(float elapsed) {
    timer += elapsed;
    if (timer >= REFRESH_INTERVAL) {
      refresh();
    }
  }

  /**
   * Rebuilds the list right now instead of waiting for the next refresh. Bumps the revision when anything in the list
   * changed.
   */
  public void refresh() {
    timer = 0f;
    savePrevious();
    collect();
    releaseRemoved();
    long next = computeSignature();
    if (next != signature) {
      signature = next;
      revision++;
    }
  }

  /**
   * Selects an asset by id, so the Assets panel shows it.
   *
   * @param id An id from the list, or {@code -1} to select nothing.
   * @return {@code true} if the id is in the list, or it is {@code -1}.
   */
  public boolean select(int id) {
    if (id != -1 && indexOf(id) < 0) {
      return false;
    }
    selectedId = id;
    return true;
  }

  /**
   * Selects an asset by path, so the Assets panel shows it. Rebuilds the list first when the path is not in it yet,
   * for example right after the asset finished loading.
   *
   * @param path The asset path, such as {@code "images/player.png"}.
   * @return {@code true} if a loaded asset has the path.
   */
  public boolean select(@NotNull String path) {
    int index = indexOfPath(path);
    if (index < 0) {
      refresh();
      index = indexOfPath(path);
      if (index < 0) {
        return false;
      }
    }
    selectedId = entries.get(index).id;
    return true;
  }

  /**
   * Finds the position of an asset in the list by its id.
   *
   * @param id The id.
   * @return The position from 0 to {@link #getCount()} minus 1, or {@code -1} when it is not listed.
   */
  public int indexOf(int id) {
    for (int i = 0; i < count; i++) {
      if (entries.get(i).id == id) {
        return i;
      }
    }
    return -1;
  }

  /**
   * Empties the list and forgets the selection, releasing every id. The viewers stay registered.
   */
  public void reset() {
    for (int i = 0; i < count; i++) {
      Entry entry = entries.get(i);
      if (entry.asset != null) {
        ids.release(entry.asset);
      }
      entry.clear();
    }
    count = 0;
    totalBytes = 0L;
    signature = 0L;
    selectedId = -1;
    timer = REFRESH_INTERVAL;
    revision++;
  }

  private int indexOfPath(String path) {
    for (int i = 0; i < count; i++) {
      if (entries.get(i).path.equals(path)) {
        return i;
      }
    }
    return -1;
  }

  private void savePrevious() {
    previous.clear();
    for (int i = 0; i < count; i++) {
      FlixelAsset<?> asset = entries.get(i).asset;
      if (asset != null) {
        previous.add(asset);
      }
    }
  }

  private void collect() {
    count = 0;
    totalBytes = 0L;
    Flixel.assets.getAssets(scratch);
    for (int i = 0, n = scratch.getSize(); i < n; i++) {
      FlixelAsset<?> asset = scratch.get(i);
      if (!asset.isLoaded()) {
        continue;
      }
      Object content;
      try {
        content = asset.get();
      } catch (RuntimeException e) {
        continue; // It was unloaded a moment ago.
      }
      Entry entry = entryAt(count);
      count++;
      FlixelDebugAssetViewer viewer = viewerFor(asset, content);
      entry.asset = asset;
      entry.content = content;
      entry.viewer = viewer;
      entry.id = ids.idOf(asset);
      entry.path = asset.getPath();
      entry.kind = viewer.getKind();
      entry.bytes = viewer.getBytes(asset, content);
      entry.refs = asset.getRefCount();
      if (entry.bytes > 0L) {
        totalBytes += entry.bytes;
      }
    }
    scratch.clear();
    if (selectedId != -1 && indexOf(selectedId) < 0) {
      selectedId = -1; // The selected asset was unloaded.
    }
  }

  private Entry entryAt(int index) {
    if (index < entries.getSize()) {
      return entries.get(index);
    }
    Entry entry = new Entry();
    entries.add(entry);
    return entry;
  }

  private void releaseRemoved() {
    for (int i = 0, n = previous.getSize(); i < n; i++) {
      FlixelAsset<?> asset = previous.get(i);
      if (indexOfAsset(asset) < 0) {
        ids.release(asset);
      }
    }
    previous.clear();
    for (int i = count; i < entries.getSize(); i++) {
      entries.get(i).clear();
    }
  }

  private int indexOfAsset(FlixelAsset<?> asset) {
    for (int i = 0; i < count; i++) {
      if (entries.get(i).asset == asset) {
        return i;
      }
    }
    return -1;
  }

  private long computeSignature() {
    long hash = 1125899906842597L;
    for (int i = 0; i < count; i++) {
      Entry entry = entries.get(i);
      hash = 31L * hash + entry.id;
      hash = 31L * hash + entry.path.hashCode();
      hash = 31L * hash + entry.kind.hashCode();
      hash = 31L * hash + entry.bytes;
      hash = 31L * hash + entry.refs;
    }
    return hash;
  }

  /**
   * Returns the id of a listed asset, the one {@link #select(int)} takes.
   *
   * @param index A position from 0 to {@link #getCount()} minus 1.
   * @return The id.
   */
  public int getId(int index) {
    return entries.get(index).id;
  }

  /**
   * Returns the path of a listed asset, or {@code flixel://synthetic/N} for a graphic made in code.
   *
   * @param index A position from 0 to {@link #getCount()} minus 1.
   * @return The path.
   */
  @NotNull
  public String getPath(int index) {
    return entries.get(index).path;
  }

  /**
   * Returns the kind name of a listed asset, from its viewer's {@link FlixelDebugAssetViewer#getKind()}.
   *
   * @param index A position from 0 to {@link #getCount()} minus 1.
   * @return The kind name.
   */
  @NotNull
  public String getKind(int index) {
    return entries.get(index).kind;
  }

  /**
   * Returns the size of a listed asset in bytes.
   *
   * @param index A position from 0 to {@link #getCount()} minus 1.
   * @return The size, or {@code -1} when its viewer does not know it.
   */
  public long getBytes(int index) {
    return entries.get(index).bytes;
  }

  /**
   * Returns the reference count of a listed asset as of the last rebuild.
   *
   * @param index A position from 0 to {@link #getCount()} minus 1.
   * @return The reference count.
   */
  public int getRefCount(int index) {
    return entries.get(index).refs;
  }

  /**
   * Returns the handle of a listed asset.
   *
   * @param index A position from 0 to {@link #getCount()} minus 1.
   * @return The asset handle.
   */
  @NotNull
  public FlixelAsset<?> getAsset(int index) {
    return entries.get(index).asset;
  }

  /**
   * Returns what a listed asset held when the list was last rebuilt.
   *
   * @param index A position from 0 to {@link #getCount()} minus 1.
   * @return The content.
   */
  @NotNull
  public Object getContent(int index) {
    return entries.get(index).content;
  }

  /**
   * Returns the viewer that shows a listed asset.
   *
   * @param index A position from 0 to {@link #getCount()} minus 1.
   * @return The viewer.
   */
  @NotNull
  public FlixelDebugAssetViewer getViewer(int index) {
    return entries.get(index).viewer;
  }

  /**
   * Returns how many viewers are registered, not counting the fallback.
   *
   * @return The viewer count.
   */
  public int getViewerCount() {
    return viewers.getSize();
  }

  /**
   * Returns a registered viewer. Together with {@link #getViewerCount()} this walks the viewers in the order they
   * were registered.
   *
   * @param index A position from 0 to {@link #getViewerCount()} minus 1.
   * @return The viewer.
   */
  @NotNull
  public FlixelDebugAssetViewer getRegisteredViewer(int index) {
    return viewers.get(index);
  }

  /**
   * Returns a number that changes whenever the list changes, so a panel can skip rebuilding its table when nothing
   * happened.
   *
   * @return The revision.
   */
  public long getRevision() {
    return revision;
  }

  /**
   * Returns the sum of every known asset size in bytes. Assets whose viewer does not know their size are left out.
   *
   * @return The total as of the last rebuild.
   */
  public long getTotalBytes() {
    return totalBytes;
  }

  /**
   * Returns how many assets are in the list.
   *
   * @return The asset count as of the last rebuild.
   */
  public int getCount() {
    return count;
  }

  /**
   * Returns the viewer for assets no registered viewer accepts.
   *
   * @return The fallback viewer.
   */
  @NotNull
  public FlixelDebugAssetViewer getFallback() {
    return fallback;
  }

  /**
   * Returns the id of the selected asset.
   *
   * @return The id, or {@code -1} when nothing is selected.
   */
  public int getSelectedId() {
    return selectedId;
  }

  /** One listed asset. Entries are reused between rebuilds. */
  private static final class Entry {

    long bytes;
    FlixelAsset<?> asset;
    Object content;
    FlixelDebugAssetViewer viewer;
    String path = "";
    String kind = "";
    int id;
    int refs;

    void clear() {
      asset = null;
      content = null;
      viewer = null;
      path = "";
      kind = "";
    }
  }
}
