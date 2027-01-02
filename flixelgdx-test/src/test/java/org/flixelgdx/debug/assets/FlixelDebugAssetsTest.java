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
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.debug.FlixelDebugObjectIds;
import org.flixelgdx.debug.assets.AssetTestSupport.RecordingViewer;
import org.flixelgdx.debug.assets.AssetTestSupport.TestAsset;
import org.flixelgdx.debug.ui.FlixelDebugLabel;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.flixelgdx.logging.FlixelDefaultLogger;
import org.flixelgdx.logging.FlixelLogMode;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelDebugAssetsTest {

  private FlixelAssetManager manager;
  private FlixelDebugObjectIds ids;
  private FlixelDebugAssets assets;

  @BeforeEach
  void setUp() {
    FlixelDefaultLogger log = new FlixelDefaultLogger(FlixelLogMode.SIMPLE);
    log.setConsoleSink(null);
    Flixel.log = log;
    manager = new FlixelAssetManager() {
    };
    Flixel.assets = manager;
    ids = new FlixelDebugObjectIds();
    assets = new FlixelDebugAssets(ids);
  }

  private <T> TestAsset<T> add(String path, T content) {
    TestAsset<T> asset = new TestAsset<>(path, content);
    manager.register(asset);
    return asset;
  }

  private int indexOfPath(String path) {
    for (int i = 0; i < assets.getCount(); i++) {
      if (assets.getPath(i).equals(path)) {
        return i;
      }
    }
    return -1;
  }

  @Test
  void anEmptyManagerGivesAnEmptyList() {
    assets.refresh();
    assertEquals(0, assets.getCount());
    assertEquals(0L, assets.getTotalBytes());
    assertEquals(-1, assets.getSelectedId());
  }

  @Test
  void everyLoadedAssetIsListedWithItsViewersKindSizeAndReferences() {
    RecordingViewer text = assets.register(new RecordingViewer("Words", String.class));
    text.bytes = 12L;
    TestAsset<String> asset = add("data/intro.txt", "Hello there!");
    asset.refs = 3;

    assets.refresh();

    assertEquals(1, assets.getCount());
    assertEquals("data/intro.txt", assets.getPath(0));
    assertEquals("Words", assets.getKind(0));
    assertEquals(12L, assets.getBytes(0));
    assertEquals(3, assets.getRefCount(0));
    assertSame(asset, assets.getAsset(0));
    assertEquals("Hello there!", assets.getContent(0));
    assertSame(text, assets.getViewer(0));
    assertEquals(ids.idOf(asset), assets.getId(0));
    assertEquals(0, assets.indexOf(assets.getId(0)));
    assertEquals(12L, assets.getTotalBytes());
  }

  @Test
  void assetsStillLoadingAreNotListed() {
    add("a.txt", "a").loaded = false;
    add("b.txt", "b");
    assets.refresh();
    assertEquals(1, assets.getCount());
    assertEquals("b.txt", assets.getPath(0));
  }

  @Test
  void unknownSizesAreLeftOutOfTheTotal() {
    RecordingViewer known = assets.register(new RecordingViewer("Known", String.class));
    known.bytes = 40L;
    assets.register(new RecordingViewer("Unknown", Integer.class));
    add("a.txt", "a");
    add("b.num", 5);
    assets.refresh();
    assertEquals(-1L, assets.getBytes(indexOfPath("b.num")));
    assertEquals(40L, assets.getTotalBytes());
  }

  @Test
  void theNewestViewerThatAcceptsAnAssetShowsIt() {
    RecordingViewer older = assets.register(new RecordingViewer("Older", String.class));
    RecordingViewer newer = assets.register(new RecordingViewer("Newer", String.class));
    FlixelAsset<String> asset = add("a.txt", "a");
    assertSame(newer, assets.viewerFor(asset, "a"));
    assertEquals(2, assets.getViewerCount());
    assertSame(older, assets.getRegisteredViewer(0));
    assertSame(newer, assets.getRegisteredViewer(1));
  }

  @Test
  void anAssetNoViewerAcceptsGoesToTheFallbackWithoutAskingIt() {
    FlixelDebugAssetViewer fallback = new FlixelDebugAssetViewer() {
      @Override
      public boolean accepts(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
        throw new AssertionError("the fallback is never asked");
      }

      @NotNull
      @Override
      public FlixelDebugWidget<?> createView() {
        return new FlixelDebugLabel();
      }

      @Override
      public void show(@NotNull FlixelAsset<?> asset, @NotNull Object content) {}

      @NotNull
      @Override
      public String getKind() {
        return "Fallback";
      }
    };
    assets = new FlixelDebugAssets(ids, fallback);
    assets.register(new RecordingViewer("Text", String.class));
    add("level.bin", new int[] { 1, 2 });
    assets.refresh();
    assertSame(fallback, assets.getFallback());
    assertSame(fallback, assets.getViewer(0));
    assertEquals("Fallback", assets.getKind(0));
  }

  @Test
  void theDefaultFallbackIsTheBuiltInOne() {
    add("thing.bin", new Object());
    assets.refresh();
    assertEquals(FlixelDebugFallbackViewer.KIND, assets.getKind(0));
  }

  @Test
  void aViewerCanAcceptAssetsByPath() {
    assets.register(new RecordingViewer("Text", String.class));
    assets.register(new RecordingViewer("Csv", String.class) {
      @Override
      public boolean accepts(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
        return asset.getPath().endsWith(".csv");
      }
    });
    add("table.csv", "a,b");
    add("notes.txt", "hi");
    assets.refresh();
    assertEquals("Csv", assets.getKind(indexOfPath("table.csv")));
    assertEquals("Text", assets.getKind(indexOfPath("notes.txt")));
  }

  @Test
  void registeringAViewerTwiceThrows() {
    RecordingViewer viewer = assets.register(new RecordingViewer("Text", String.class));
    assertThrows(IllegalArgumentException.class, () -> assets.register(viewer));
  }

  @Test
  void anUnregisteredViewersAssetsMoveToTheNextViewer() {
    RecordingViewer text = assets.register(new RecordingViewer("Text", String.class));
    RecordingViewer special = assets.register(new RecordingViewer("Special", String.class));
    add("a.txt", "a");
    assets.refresh();
    assertEquals("Special", assets.getKind(0));

    assertTrue(assets.unregister(special));
    assertFalse(assets.unregister(special));
    assets.refresh();
    assertEquals("Text", assets.getKind(0));
    assertSame(text, assets.getViewer(0));
  }

  @Test
  void theRevisionOnlyChangesWhenTheListChanges() {
    TestAsset<String> asset = add("a.txt", "a");
    assets.refresh();
    long first = assets.getRevision();
    assets.refresh();
    assertEquals(first, assets.getRevision());
    asset.refs = 2;
    assets.refresh();
    assertNotEquals(first, assets.getRevision());
  }

  @Test
  void updateRebuildsAtMostOnceEveryInterval() {
    assets.update(0f);
    assertEquals(0, assets.getCount());
    add("a.txt", "a");
    assets.update(FlixelDebugAssets.REFRESH_INTERVAL / 2f);
    assertEquals(0, assets.getCount());
    assets.update(FlixelDebugAssets.REFRESH_INTERVAL / 2f + 0.01f);
    assertEquals(1, assets.getCount());
  }

  @Test
  void registeringAViewerRebuildsOnTheNextUpdate() {
    add("a.txt", "a");
    assets.update(0f);
    assertEquals(FlixelDebugFallbackViewer.KIND, assets.getKind(0));
    assets.register(new RecordingViewer("Text", String.class));
    assets.update(0f);
    assertEquals("Text", assets.getKind(0));
  }

  @Test
  void selectingByIdNeedsAListedIdOrMinusOne() {
    add("a.txt", "a");
    assets.refresh();
    int id = assets.getId(0);
    assertTrue(assets.select(id));
    assertEquals(id, assets.getSelectedId());
    assertFalse(assets.select(id + 1000));
    assertEquals(id, assets.getSelectedId());
    assertTrue(assets.select(-1));
    assertEquals(-1, assets.getSelectedId());
  }

  @Test
  void selectingByPathRebuildsTheListWhenThePathIsNew() {
    assets.refresh();
    add("fresh.txt", "new");
    assertTrue(assets.select("fresh.txt"));
    assertEquals(assets.getId(indexOfPath("fresh.txt")), assets.getSelectedId());
    assertFalse(assets.select("missing.txt"));
    assertEquals(-1, assets.indexOf(123456));
  }

  @Test
  void unloadingTheSelectedAssetClearsTheSelectionAndReleasesItsId() {
    TestAsset<String> asset = add("a.txt", "a");
    assertTrue(assets.select("a.txt"));
    manager.unload(asset("a.txt"));
    assets.refresh();
    assertEquals(0, assets.getCount());
    assertEquals(-1, assets.getSelectedId());
    assertEquals(FlixelDebugObjectIds.NONE, ids.peek(asset));
  }

  @Test
  void aContentThatFailsToLoadIsSkipped() {
    TestAsset<String> throwing = new TestAsset<>("throwing.txt", "y") {
      @NotNull
      @Override
      public String get() {
        throw new IllegalStateException("unloaded a moment ago");
      }
    };
    manager.register(throwing);
    assets.refresh();
    assertEquals(-1, indexOfPath("throwing.txt"));
  }

  @Test
  void resetEmptiesTheListAndForgetsTheSelectionButKeepsViewers() {
    assets.register(new RecordingViewer("Text", String.class));
    TestAsset<String> asset = add("a.txt", "a");
    assets.select("a.txt");
    long before = assets.getRevision();
    assets.reset();
    assertEquals(0, assets.getCount());
    assertEquals(-1, assets.getSelectedId());
    assertEquals(0L, assets.getTotalBytes());
    assertEquals(1, assets.getViewerCount());
    assertEquals(FlixelDebugObjectIds.NONE, ids.peek(asset));
    assertNotEquals(before, assets.getRevision());
  }
}
