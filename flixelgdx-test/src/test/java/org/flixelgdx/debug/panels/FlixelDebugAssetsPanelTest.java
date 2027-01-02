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
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.debug.FlixelDebugManager;
import org.flixelgdx.debug.assets.AssetTestSupport.RecordingViewer;
import org.flixelgdx.debug.assets.AssetTestSupport.TestAsset;
import org.flixelgdx.debug.remote.FlixelDebugProtocol;
import org.flixelgdx.debug.ui.FlixelDebugPanel;
import org.flixelgdx.debug.ui.FlixelDebugTable;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.flixelgdx.debug.ui.UiTestSupport.Node;
import org.flixelgdx.logging.FlixelDefaultLogger;
import org.flixelgdx.logging.FlixelLogMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.flixelgdx.debug.assets.AssetTestSupport.find;
import static org.flixelgdx.debug.assets.AssetTestSupport.text;
import static org.flixelgdx.debug.ui.UiTestSupport.event;
import static org.flixelgdx.debug.ui.UiTestSupport.opened;
import static org.flixelgdx.debug.ui.UiTestSupport.tree;
import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelDebugAssetsPanelTest {

  private FlixelAssetManager files;
  private FlixelDebugManager manager;
  private FlixelDebugPanel panel;
  private RecordingViewer levels;

  @BeforeEach
  void setUp() {
    FlixelDefaultLogger log = new FlixelDefaultLogger(FlixelLogMode.SIMPLE);
    log.setConsoleSink(null);
    Flixel.log = log;
    files = new FlixelAssetManager() {
    };
    Flixel.assets = files;
    manager = new FlixelDebugManager();
    levels = manager.assets.register(new RecordingViewer("Level", int[].class));
    panel = manager.panels.get(FlixelDebugDefaultPanels.ASSETS);
    assertNotNull(panel);
    opened(panel);
  }

  private <T> TestAsset<T> add(String path, T content) {
    TestAsset<T> asset = new TestAsset<>(path, content);
    files.register(asset);
    return asset;
  }

  private void frame() {
    panel.update(0.016f);
  }

  private void rebuild() {
    manager.assets.refresh();
    frame();
  }

  private List<List<?>> rows() {
    Node table = find(tree(panel), "assets");
    assertNotNull(table);
    List<List<?>> out = new ArrayList<>();
    for (Object row : (List<?>) table.props().get(FlixelDebugProtocol.PROP_ITEMS)) {
      out.add((List<?>) ((List<?>) row).get(2));
    }
    return out;
  }

  private int idOf(String path) {
    return manager.assets.getId(indexOf(path));
  }

  private int indexOf(String path) {
    for (int i = 0; i < manager.assets.getCount(); i++) {
      if (manager.assets.getPath(i).equals(path)) {
        return i;
      }
    }
    throw new AssertionError(path);
  }

  private void select(String path) {
    event(panel, panel.find("assets"), FlixelDebugProtocol.EVENT_SELECT, (long) idOf(path));
    frame();
  }

  @Test
  void theTableListsEveryAssetWithItsKindPathSizeAndReferences() {
    TestAsset<String> intro = add("intro.txt", "Hello");
    intro.refs = 2;
    add("cave.level", new int[] { 1 });
    frame();

    Node root = tree(panel);
    assertEquals("2 assets", text(root.child(0).child(0)));
    assertEquals("5 B in known sizes", text(root.child(0).child(1)));
    List<List<?>> rows = rows();
    assertEquals(2, rows.size());
    List<?> text = rows.stream().filter(r -> r.get(2).equals("intro.txt")).findFirst().orElseThrow();
    assertEquals(idOf("intro.txt"), text.get(0));
    assertEquals("Text", text.get(1));
    assertEquals(List.of("5 B", 5.0), text.get(3));
    assertEquals(2, text.get(4));
    List<?> level = rows.stream().filter(r -> r.get(2).equals("cave.level")).findFirst().orElseThrow();
    assertEquals(List.of("", -1.0), level.get(3), "an unknown size shows as an empty cell");
  }

  @Test
  void sizesAreShownInBytesKilobytesOrMegabytes() {
    levels.bytes = 2048L;
    add("small.level", new int[0]);
    frame();
    assertEquals("2.0 KB", ((List<?>) rows().get(0).get(3)).get(0));
    levels.bytes = 3L * 1024L * 1024L;
    rebuild();
    assertEquals("3.00 MB", ((List<?>) rows().get(0).get(3)).get(0));
    assertEquals("3.00 MB in known sizes", text(tree(panel).child(0).child(1)));
  }

  @Test
  void theOneAssetCountIsSingular() {
    add("a.txt", "a");
    frame();
    assertEquals("1 asset", text(tree(panel).child(0).child(0)));
  }

  @Test
  void theKindFilterOffersEveryKindAndHidesOtherRows() {
    add("intro.txt", "Hello");
    add("cave.level", new int[] { 1 });
    frame();
    Node kind = find(tree(panel), "kind");
    assertNotNull(kind);
    assertEquals(List.of(FlixelDebugAssetsPanel.ALL_KINDS, "Level", "Text"),
        kind.props().get(FlixelDebugProtocol.PROP_ITEMS));

    event(panel, panel.find("kind"), FlixelDebugProtocol.EVENT_CHANGE, 1);
    frame();
    List<List<?>> rows = rows();
    assertEquals(1, rows.size());
    assertEquals("cave.level", rows.get(0).get(2));

    event(panel, panel.find("kind"), FlixelDebugProtocol.EVENT_CHANGE, 0);
    frame();
    assertEquals(2, rows().size());
  }

  @Test
  void theKindFilterGoesBackToAllKindsWhenItsKindIsGone() {
    add("intro.txt", "Hello");
    add("cave.level", new int[] { 1 });
    frame();
    event(panel, panel.find("kind"), FlixelDebugProtocol.EVENT_CHANGE, 1);
    frame();
    files.unload(asset("cave.level"));
    rebuild();
    Node kind = find(tree(panel), "kind");
    assertEquals(List.of(FlixelDebugAssetsPanel.ALL_KINDS, "Text"), kind.props().get(FlixelDebugProtocol.PROP_ITEMS));
    assertEquals(1, rows().size());
    assertEquals("intro.txt", rows().get(0).get(2));
  }

  @Test
  void selectingARowShowsTheAssetWithItsViewer() {
    levels.bytes = 3L;
    TestAsset<int[]> cave = add("cave.level", new int[] { 1, 2, 3 });
    cave.refs = 1;
    frame();
    assertEquals("Select an asset to see it.", text(find(tree(panel), "empty")));

    select("cave.level");

    assertEquals(List.of("show cave.level"), levels.calls);
    assertEquals(cave, levels.shownAsset);
    assertEquals(cave.content, levels.shownContent);
    Node root = tree(panel);
    assertEquals("cave.level", text(find(root, "title")));
    assertEquals("Level, 3 B, 1 reference", text(find(root, "subtitle")));
    assertNotNull(find(root, "view.Level"));
    assertNull(find(root, "empty"));
    assertEquals(idOf("cave.level"), manager.assets.getSelectedId());
  }

  @Test
  void aViewBuildsOnceAndIsReusedForEveryAssetOfItsViewer() {
    add("a.level", new int[0]);
    add("b.level", new int[0]).refs = 2;
    frame();
    select("a.level");
    select("b.level");
    assertEquals(1, levels.creates);
    assertEquals(List.of("show a.level", "hide", "show b.level"), levels.calls);
    assertEquals("Level, 2 references", text(find(tree(panel), "subtitle")));
  }

  @Test
  void movingToAnotherViewerHidesThePreviousOne() {
    add("a.level", new int[0]);
    add("notes.txt", "hi");
    frame();
    select("a.level");
    select("notes.txt");
    assertEquals(List.of("show a.level", "hide"), levels.calls);
    assertNotNull(find(tree(panel), "text"));
    assertNull(find(tree(panel), "view.Level"));
  }

  @Test
  void selectingFromCodeShowsTheAssetOnTheNextFrame() {
    add("a.level", new int[0]);
    frame();
    assertTrue(manager.assets.select("a.level"));
    frame();
    assertEquals(List.of("show a.level"), levels.calls);
    assertEquals(idOf("a.level"), ((FlixelDebugTable) panel.find("assets")).getSelected());
  }

  @Test
  void theShownViewerIsUpdatedEveryFrame() {
    add("a.level", new int[0]);
    frame();
    select("a.level");
    int before = levels.updates;
    frame();
    frame();
    assertEquals(before + 2, levels.updates);
  }

  @Test
  void clearingTheSelectionHidesTheViewer() {
    add("a.level", new int[0]);
    frame();
    select("a.level");
    event(panel, panel.find("assets"), FlixelDebugProtocol.EVENT_SELECT, (Object) null);
    frame();
    assertEquals(List.of("show a.level", "hide"), levels.calls);
    assertEquals(-1L, ((FlixelDebugTable) panel.find("assets")).getSelected());
    assertNotNull(find(tree(panel), "empty"));
  }

  @Test
  void aViewerThatFailsToShowLeavesAMessageAndThePanelKeepsWorking() {
    levels.failShow = true;
    add("bad.level", new int[0]);
    add("notes.txt", "hi");
    frame();
    select("bad.level");
    Node root = tree(panel);
    assertEquals("This asset could not be shown. See the logs for the reason.", text(find(root, "empty")));
    select("notes.txt");
    assertNotNull(find(tree(panel), "text"));
    assertEquals(List.of("show bad.level"), levels.calls, "a viewer whose show failed is not hidden");
  }

  @Test
  void aViewerThatFailsToHideDoesNotStopTheNextSelection() {
    RecordingViewer brittle = manager.assets.register(new RecordingViewer("Brittle", Long.class) {
      @Override
      public void hide() {
        super.hide();
        throw new IllegalStateException("cannot hide");
      }
    });
    add("a.num", 5L);
    add("b.level", new int[0]);
    frame();
    select("a.num");
    select("b.level");
    assertEquals(List.of("show a.num", "hide"), brittle.calls);
    assertEquals(List.of("show b.level"), levels.calls);
  }

  @Test
  void closingThePanelHidesTheViewerAndReopeningShowsItAgain() {
    add("a.level", new int[0]);
    frame();
    select("a.level");
    panel.setOpen(false);
    assertEquals(List.of("show a.level", "hide"), levels.calls);
    opened(panel);
    frame();
    assertEquals(List.of("show a.level", "hide", "show a.level"), levels.calls);
  }

  @Test
  void unloadingTheShownAssetHidesItsViewer() {
    add("a.level", new int[0]);
    frame();
    select("a.level");
    files.unload(asset("a.level"));
    rebuild();
    assertEquals(List.of("show a.level", "hide"), levels.calls);
    assertNotNull(find(tree(panel), "empty"));
  }

  @Test
  void theTextFilterIsTheTablesFilter() {
    FlixelDebugWidget<?> filter = panel.find("filter");
    assertNotNull(filter);
    assertEquals(filter, ((FlixelDebugTable) panel.find("assets")).getFilter());
  }
}
