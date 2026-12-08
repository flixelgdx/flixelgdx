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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetManagerSyncLoadTest {

  @Test
  void aFinishedQueuedLoadIsReusedInsteadOfLoadedAgain() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.load("data/level.cfg");
    assets.runQueued();

    Object raw = assets.loadRawSync("data/level.cfg");

    assertEquals(1, loader.loads);
    assertEquals(1, loader.finishes);
    assertSame(raw, assets.getRaw("data/level.cfg"));
    assertTrue(assets.update());
    assertEquals(1, loader.finishes);
    assertSame(raw, assets.getRaw("data/level.cfg"));
  }

  @Test
  void aQueuedLoadStillRunningIsWaitedForInsteadOfLoadedAgain() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.load("data/level.cfg");

    Object raw = assets.loadRawSync("data/level.cfg");

    assertEquals(1, assets.waits);
    assertEquals(1, loader.loads);
    assertSame(raw, assets.getRaw("data/level.cfg"));
    assertTrue(assets.update());
    assertEquals(1, loader.finishes);
  }

  @Test
  void theQueuedResultNoLongerReplacesASynchronousOne() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.load("data/level.cfg");
    Object raw = assets.loadRawSync("data/level.cfg");

    assets.update();

    assertSame(raw, assets.getRaw("data/level.cfg"));
    assertEquals(1, loader.created.getSize());
    assets.unload("data/level.cfg");
    assertTrue(((Raw) raw).destroyed);
  }

  @Test
  void aFailedQueuedLoadIsRetriedSynchronously() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(1);
    assets.load("data/level.cfg");
    assets.runQueued();

    Object raw = assets.loadRawSync("data/level.cfg");

    assertEquals(2, loader.loads);
    assertSame(raw, assets.getRaw("data/level.cfg"));
    assertTrue(assets.update());
  }

  @Test
  void aLoadThatKeepsFailingThrows() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(2);
    assets.load("data/level.cfg");
    assets.runQueued();

    assertThrows(IllegalStateException.class, () -> assets.loadRawSync("data/level.cfg"));
    assertEquals(2, loader.loads);
  }

  @Test
  void anAssetThatWasNeverQueuedLoadsSynchronouslyOnce() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);

    Object raw = assets.loadRawSync("data/level.cfg");

    assertSame(raw, assets.loadRawSync("data/level.cfg"));
    assertEquals(1, loader.loads);
    assertEquals(0, assets.waits);
  }

  @Test
  void finishingOneAssetLeavesTheOthersQueued() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.load("data/a.cfg");
    assets.load("data/b.cfg");

    assets.finishLoadingAsset("data/b.cfg");

    assertTrue(assets.isLoaded("data/b.cfg"));
    assertFalse(assets.isLoaded("data/a.cfg"));
    assertTrue(assets.update());
    assertTrue(assets.isLoaded("data/a.cfg"));
    assertEquals(2, loader.loads);
  }

  private static final class DeferredAssets extends FlixelBaseAssetManager {

    private final FlixelArray<PendingLoad> queued = new FlixelArray<>();

    private int waits;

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
  }

  private static final class CountingLoader implements FlixelAssetLoader<Object> {

    private final FlixelArray<Raw> created = new FlixelArray<>();

    private int failures;
    private int loads;
    private int finishes;

    CountingLoader(int failures) {
      this.failures = failures;
    }

    @NotNull
    @Override
    public Object loadRaw(@NotNull FlixelAssetManager assets, @NotNull String path, @NotNull FlixelFile file) {
      loads++;
      if (failures > 0) {
        failures--;
        throw new IllegalStateException("Simulated failure for '" + path + "'.");
      }
      return path;
    }

    @NotNull
    @Override
    public Object finishRaw(@NotNull FlixelAssetManager assets, @NotNull String path, @NotNull Object raw) {
      finishes++;
      Raw finished = new Raw();
      created.add(finished);
      return finished;
    }

    @NotNull
    @Override
    public FlixelAsset<Object> createHandle(@NotNull FlixelAssetManager assets, @NotNull String path) {
      return new FlixelDefaultAsset<>(assets, path);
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
