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

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.functional.FlixelDestroyable;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetManagerSyncLoadTest {

  @Test
  void aFinishedQueuedLoadIsReusedInsteadOfLoadedAgain() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.queue("data/level.cfg");
    assets.runQueued();

    Raw content = assets.<Raw>get("data/level.cfg").get();

    assertEquals(1, loader.loads);
    assertEquals(1, loader.finishes);
    assertTrue(assets.update());
    assertEquals(1, loader.finishes);
    assertSame(content, assets.<Raw>get("data/level.cfg").get());
  }

  @Test
  void aQueuedLoadStillRunningIsWaitedForInsteadOfLoadedAgain() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.queue("data/level.cfg");

    assets.<Raw>get("data/level.cfg").get();

    assertEquals(1, assets.waits);
    assertEquals(1, loader.loads);
    assertTrue(assets.update());
    assertEquals(1, loader.finishes);
  }

  @Test
  void anAssetThatWasNeverQueuedLoadsSynchronouslyOnce() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    FlixelAsset<Raw> handle = assets.get("data/level.cfg");

    Raw content = handle.get();

    assertSame(content, handle.get());
    assertEquals(1, loader.loads);
    assertTrue(handle.isLoaded());
  }

  @Test
  void queuingAnAssetThatIsAlreadyLoadedDoesNothing() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.get("data/level.cfg").get();

    assets.queue("data/level.cfg");
    assets.runQueued();

    assertEquals(1, loader.loads);
    assertTrue(assets.update());
  }

  @Test
  void queuingTheSamePathTwiceLoadsItOnce() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);

    assets.queue("data/level.cfg");
    assets.queue("data//level.cfg");
    assets.runQueued();
    assets.update();

    assertEquals(1, loader.loads);
    assertTrue(assets.isLoaded("data/level.cfg"));
  }

  @Test
  void aFailedQueuedLoadIsRetriedSynchronously() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(1);
    assets.queue("data/level.cfg");
    assets.runQueued();
    assertTrue(assets.update());
    assertFalse(assets.isLoaded("data/level.cfg"));

    assets.<Raw>get("data/level.cfg").get();

    assertEquals(2, loader.loads);
    assertTrue(assets.isLoaded("data/level.cfg"));
  }

  @Test
  void aLoadThatKeepsFailingThrows() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(2);
    assets.queue("data/level.cfg");
    assets.runQueued();
    assets.update();

    assertThrows(IllegalStateException.class, () -> assets.<Raw>get("data/level.cfg").get());
    assertEquals(2, loader.loads);
  }

  @Test
  void finishingOneAssetLeavesTheOthersQueued() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.queue("data/a.cfg");
    assets.queue("data/b.cfg");

    assets.finishLoadingAsset("data/b.cfg");

    assertTrue(assets.isLoaded("data/b.cfg"));
    assertFalse(assets.isLoaded("data/a.cfg"));
    assertTrue(assets.update());
    assertTrue(assets.isLoaded("data/a.cfg"));
    assertEquals(2, loader.loads);
  }

  @Test
  void unloadingDestroysTheContentAndTheOldHandleStopsLoading() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    FlixelAsset<Raw> handle = assets.get("data/level.cfg");
    Raw content = handle.get();

    assets.unload("data/level.cfg");

    assertTrue(content.destroyed);
    assertFalse(handle.isLoaded());
    assertThrows(IllegalStateException.class, handle::get);
    assertEquals(1, loader.loads);
    assertNull(assets.peek("data/level.cfg"));
  }

  @Test
  void unloadingAnAssetStillLoadingDropsTheLoad() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.queue("data/level.cfg");

    assets.unload("data/level.cfg");
    assets.runQueued();

    assertTrue(assets.update());
    assertEquals(1, assets.cancels);
    assertEquals(0, loader.finishes);
    assertEquals(1f, assets.getProgress());
  }

  @Test
  void clearingDropsEveryLoadStillRunning() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    assets.queue("data/a.cfg");
    assets.queue("data/b.cfg");

    assets.clear();

    assertEquals(2, assets.cancels);
    assertTrue(assets.update());
    assertEquals(0, assets.getLoadedAssetCount());
  }

  @Test
  void progressCountsFinishedLoadsInTheBatch() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    assets.queue("data/a.cfg");
    assets.queue("data/b.cfg");
    assertEquals(0f, assets.getProgress());

    assets.finishLoadingAsset("data/a.cfg");

    assertEquals(0.5f, assets.getProgress());
    assertTrue(assets.update());
    assertEquals(1f, assets.getProgress());
  }

  @Test
  void aRegisteredHandleIsDestroyedWhenUnloaded() {
    DeferredAssets assets = new DeferredAssets();
    Raw raw = new Raw();
    FlixelDefaultAsset<Raw> handle = new FlixelDefaultAsset<>(assets, "made/by/hand.cfg");
    handle.set(raw);
    assets.register(handle);

    assets.finishLoadingAsset("made/by/hand.cfg");
    assets.unload("made/by/hand.cfg");

    assertTrue(raw.destroyed);
    assertEquals(0, assets.getLoadedAssetCount());
  }

  @Test
  void aPathWithoutALoaderIsRejected() {
    DeferredAssets assets = new DeferredAssets();

    assertThrows(IllegalArgumentException.class, () -> assets.queue("data/level.unknown"));
    assertThrows(IllegalArgumentException.class, () -> assets.queue("data/no-extension"));
  }

  @Test
  void theContextDescribesTheAssetBeingLoaded() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);

    assets.get("data/level.cfg").get();

    assertEquals("data/level.cfg", loader.lastPath);
    assertEquals("data/level.cfg", loader.lastSource);
    assertSame(assets, loader.lastAssets);
  }

  private static final class DeferredAssets extends FlixelAssetManager {

    private final FlixelArray<PendingLoad> queued = new FlixelArray<>();

    private int waits;
    private int cancels;

    CountingLoader install(int failures) {
      CountingLoader loader = new CountingLoader(failures);
      registerLoader(".cfg", loader);
      return loader;
    }

    void runQueued() {
      for (int i = 0; i < queued.getSize(); i++) {
        queued.get(i).run();
      }
      queued.clear();
    }

    @Override
    protected void submitLoad(@NotNull PendingLoad task) {
      queued.add(task);
    }

    @Override
    protected void waitForLoads() {
      waits++;
      runQueued();
    }

    @Override
    protected void cancelLoad(@NotNull PendingLoad task) {
      cancels++;
    }
  }

  private static final class CountingLoader implements FlixelAssetLoader<FlixelDefaultAsset<Raw>, String> {

    private FlixelAssetManager lastAssets;
    private String lastPath;
    private String lastSource;

    private int failures;
    private int loads;
    private int finishes;

    CountingLoader(int failures) {
      this.failures = failures;
    }

    @NotNull
    @Override
    public FlixelDefaultAsset<Raw> createHandle(@NotNull FlixelAssetManager assets, @NotNull String path) {
      return new FlixelDefaultAsset<>(assets, path);
    }

    @NotNull
    @Override
    public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
      loads++;
      lastAssets = ctx.getAssets();
      lastPath = ctx.getPath();
      lastSource = ctx.getSourcePath();
      if (failures > 0) {
        failures--;
        throw new IllegalStateException("Simulated failure for '" + ctx.getPath() + "'.");
      }
      return ctx.getPath();
    }

    @Override
    public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelDefaultAsset<Raw> handle, @NotNull String data) {
      finishes++;
      handle.set(new Raw());
    }
  }

  private static final class Raw implements FlixelDestroyable {

    private boolean destroyed;

    @Override
    public void destroy() {
      destroyed = true;
    }
  }
}
