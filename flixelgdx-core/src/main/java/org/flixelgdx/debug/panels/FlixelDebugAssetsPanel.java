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
package org.flixelgdx.debug.panels;

import org.flixelgdx.Flixel;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.debug.FlixelDebugManager;
import org.flixelgdx.debug.assets.FlixelDebugAssetViewer;
import org.flixelgdx.debug.assets.FlixelDebugAssets;
import org.flixelgdx.debug.remote.FlixelDebugMessageWriter;
import org.flixelgdx.debug.remote.FlixelDebugProtocol;
import org.flixelgdx.debug.ui.FlixelDebugDropdown;
import org.flixelgdx.debug.ui.FlixelDebugLabel;
import org.flixelgdx.debug.ui.FlixelDebugPanel;
import org.flixelgdx.debug.ui.FlixelDebugSplit;
import org.flixelgdx.debug.ui.FlixelDebugStack;
import org.flixelgdx.debug.ui.FlixelDebugTable;
import org.flixelgdx.debug.ui.FlixelDebugTextBox;
import org.flixelgdx.debug.ui.FlixelDebugUi;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.flixelgdx.util.FlixelString;
import org.jetbrains.annotations.NotNull;

/**
 * The built-in "Assets" panel: every loaded asset with its kind, size, and reference count, and a view of the selected
 * one.
 *
 * <p>The list comes from {@linkplain FlixelDebugManager#assets the asset list}, which rebuilds it about once a second
 * while the panel is open. The person can sort by any column, filter by name or by kind, and select an asset to see it
 * on the right. What the right side shows depends on the asset's
 * {@linkplain FlixelDebugAssetViewer viewer}, so a game can show its own kinds of assets by registering a viewer
 * instead of replacing this panel. A game can still replace the panel under the id
 * {@value FlixelDebugDefaultPanels#ASSETS}.
 */
public class FlixelDebugAssetsPanel extends FlixelDebugPanel {

  /** The first item of the kind filter, which shows every kind. */
  public static final String ALL_KINDS = "All kinds";

  private static final float BYTES_PER_KB = 1024f;
  private static final float BYTES_PER_MB = 1024f * 1024f;

  private long seenRevision = -1L;

  private final FlixelDebugAssets assets;
  private final FlixelDebugTable table = new FlixelDebugTable();
  private final FlixelDebugLabel count = value();
  private final FlixelDebugLabel memory = value();
  private final FlixelDebugDropdown kindFilter = new FlixelDebugDropdown();
  private final FlixelDebugStack detail = FlixelDebugUi.column();
  private final FlixelDebugLabel title = FlixelDebugUi.heading("");
  private final FlixelDebugLabel subtitle = FlixelDebugUi.hint("");
  private final FlixelDebugLabel empty = FlixelDebugUi.hint("Select an asset to see it.");
  private final FlixelArray<String> kinds = new FlixelArray<>();
  private final FlixelArray<String> nextKinds = new FlixelArray<>();
  private final FlixelArray<FlixelDebugAssetViewer> built = new FlixelArray<>();
  private final FlixelArray<FlixelDebugWidget<?>> views = new FlixelArray<>();
  private final FlixelString text = new FlixelString(64);
  private FlixelDebugAssetViewer current;
  private FlixelDebugWidget<?> currentView;
  private String kind;
  private int shownId = -2;

  /**
   * Creates the panel.
   *
   * @param manager The debug manager whose asset list the panel shows.
   */
  public FlixelDebugAssetsPanel(@NotNull FlixelDebugManager manager) {
    super(FlixelDebugDefaultPanels.ASSETS, "Assets");
    this.assets = manager.assets;
    setDock(FlixelDebugProtocol.DOCK_CENTER);

    FlixelDebugTextBox filter = FlixelDebugUi.textBox("Filter by name").setName("filter").setGrow(1f);
    int sortable = FlixelDebugProtocol.COLUMN_SORTABLE;
    int number = FlixelDebugProtocol.COLUMN_SORTABLE | FlixelDebugProtocol.COLUMN_RIGHT;
    table.column("Id", 56f, number)
        .column("Kind", 90f, sortable)
        .column("Path", 0f, sortable)
        .column("Size", 90f, number)
        .column("Refs", 56f, number)
        .setFilter(filter)
        .setSort(3)
        .setName("assets");
    table.onSelect(id -> assets.select((int) id));

    kindFilter.setItems(ALL_KINDS).setName("kind");
    kindFilter.onChange(this::pickKind);
    title.setWrap(true).setName("title");
    subtitle.setName("subtitle");
    empty.setName("empty");
    detail.insert(0, empty);

    FlixelDebugSplit split = new FlixelDebugSplit(true, table, FlixelDebugUi.scroll(detail));
    split.setRatio(0.55).setGrow(1f).setName("split");
    setContent(FlixelDebugUi.column(
        FlixelDebugUi.row(count, memory).setSpacing(16f),
        FlixelDebugUi.row(filter, kindFilter),
        split));
  }

  @Override
  public void update(float elapsed) {
    super.update(elapsed);
    assets.update(elapsed);
    long revision = assets.getRevision();
    if (revision != seenRevision) {
      seenRevision = revision;
      updateKinds();
      updateRows();
    }
    int selected = assets.getSelectedId();
    if (selected != shownId) {
      showSelected(selected);
    }
    if (current != null) {
      current.update(elapsed);
    }
  }

  @Override
  protected void onOpen() {
    seenRevision = -1L;
    shownId = -2;
  }

  @Override
  protected void onClose() {
    hideCurrent();
    shownId = -2;
  }

  private void pickKind(int index) {
    kind = index <= 0 || index > kinds.getSize() ? null : kinds.get(index - 1);
    seenRevision = -1L;
  }

  private void updateKinds() {
    nextKinds.clear();
    for (int i = 0, n = assets.getCount(); i < n; i++) {
      String name = assets.getKind(i);
      int at = 0;
      int size = nextKinds.getSize();
      while (at < size && nextKinds.get(at).compareTo(name) < 0) {
        at++;
      }
      if (at == size || !nextKinds.get(at).equals(name)) {
        nextKinds.insert(at, name);
      }
    }
    if (sameKinds()) {
      return;
    }
    kinds.clear();
    kinds.addAll(nextKinds);
    FlixelDebugMessageWriter writer = kindFilter.beginItems();
    writer.writeValue(ALL_KINDS);
    for (int i = 0, n = kinds.getSize(); i < n; i++) {
      writer.writeValue(kinds.get(i));
    }
    kindFilter.endItems(kinds.getSize() + 1);
    int index = kind == null ? -1 : kinds.indexOf(kind, false);
    if (index < 0) {
      kind = null;
    }
    kindFilter.setSelected(index + 1);
  }

  private boolean sameKinds() {
    int n = kinds.getSize();
    if (n != nextKinds.getSize()) {
      return false;
    }
    for (int i = 0; i < n; i++) {
      if (!kinds.get(i).equals(nextKinds.get(i))) {
        return false;
      }
    }
    return true;
  }

  private void updateRows() {
    int n = assets.getCount();
    count.setText(text.setLength(0).concat(n).concat(n == 1 ? " asset" : " assets"));
    text.setLength(0);
    appendSize(assets.getTotalBytes());
    memory.setText(text.concat(" in known sizes"));
    table.beginRows();
    for (int i = 0; i < n; i++) {
      if (kind != null && !kind.equals(assets.getKind(i))) {
        continue;
      }
      long bytes = assets.getBytes(i);
      text.setLength(0);
      if (bytes >= 0L) {
        appendSize(bytes);
      }
      table.row(assets.getId(i))
          .cell(assets.getId(i))
          .cell(assets.getKind(i))
          .cell(assets.getPath(i))
          .cell(text, (double) bytes)
          .cell(assets.getRefCount(i));
    }
    table.endRows();
  }

  private void showSelected(int id) {
    hideCurrent();
    shownId = id;
    int index = id == -1 ? -1 : assets.indexOf(id);
    if (index < 0) {
      setView(null);
      table.setSelected(-1L);
      return;
    }
    FlixelDebugAssetViewer viewer = assets.getViewer(index);
    setView(viewFor(viewer));
    title.setText(assets.getPath(index));
    text.setLength(0).concat(assets.getKind(index));
    long bytes = assets.getBytes(index);
    if (bytes >= 0L) {
      text.concat(", ");
      appendSize(bytes);
    }
    int refs = assets.getRefCount(index);
    subtitle.setText(text.concat(", ").concat(refs).concat(refs == 1 ? " reference" : " references"));
    table.setSelected(id);
    current = viewer;
    try {
      viewer.show(assets.getAsset(index), assets.getContent(index));
    } catch (RuntimeException e) {
      current = null;
      Flixel.log.tagged("Debugger/Assets").warn("The {} viewer could not show {}: {}", viewer.getKind(),
          assets.getPath(index), e.toString());
      setView(null);
      empty.setText("This asset could not be shown. See the logs for the reason.");
    }
  }

  private void hideCurrent() {
    if (current == null) {
      return;
    }
    FlixelDebugAssetViewer viewer = current;
    current = null;
    try {
      viewer.hide();
    } catch (RuntimeException e) {
      Flixel.log.tagged("Debugger/Assets").warn("The {} viewer failed to hide: {}", viewer.getKind(), e.toString());
    }
  }

  private FlixelDebugWidget<?> viewFor(FlixelDebugAssetViewer viewer) {
    int index = built.indexOf(viewer, true);
    if (index >= 0) {
      return views.get(index);
    }
    FlixelDebugWidget<?> view = viewer.createView();
    built.add(viewer);
    views.add(view);
    return view;
  }

  /** Puts a viewer's view on the right side, or the "select an asset" hint for {@code null}. */
  private void setView(FlixelDebugWidget<?> view) {
    empty.setText("Select an asset to see it.");
    if (view == currentView && detail.getChildCount() > 0) {
      return;
    }
    currentView = view;
    detail.clear();
    if (view == null) {
      detail.insert(0, empty);
    } else {
      detail.insert(0, title);
      detail.insert(1, subtitle);
      detail.insert(2, view);
    }
  }

  private void appendSize(long bytes) {
    if (bytes < 1024L) {
      text.concat(bytes).concat(" B");
    } else if (bytes < 1024L * 1024L) {
      text.concatFloatRounded(bytes / BYTES_PER_KB, 1).concat(" KB");
    } else {
      text.concatFloatRounded(bytes / BYTES_PER_MB, 2).concat(" MB");
    }
  }

  private static FlixelDebugLabel value() {
    return new FlixelDebugLabel().setStyle(FlixelDebugProtocol.STYLE_MONO);
  }
}
