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

    TestContent content = assets.<TestContent>get("data/level.cfg").get();

    assertEquals(1, loader.loads);
    assertEquals(1, loader.finishes);
    assertTrue(assets.update());
    assertEquals(1, loader.finishes);
    assertSame(content, assets.<TestContent>get("data/level.cfg").get());
  }

  @Test
  void aQueuedLoadStillRunningIsWaitedForInsteadOfLoadedAgain() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.queue("data/level.cfg");

    assets.<TestContent>get("data/level.cfg").get();

    assertEquals(1, assets.waits);
    assertEquals(1, loader.loads);
    assertTrue(assets.update());
    assertEquals(1, loader.finishes);
  }

  @Test
  void anAssetThatWasNeverQueuedLoadsSynchronouslyOnce() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    FlixelAsset<TestContent> handle = assets.get("data/level.cfg");

    TestContent content = handle.get();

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
  void aFailedLoadIsNotRetriedSynchronously() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(1);
    assets.queue("data/level.cfg");
    assets.runQueued();
    assertTrue(assets.update());

    IllegalStateException thrown = assertThrows(IllegalStateException.class,
        () -> assets.<TestContent>get("data/level.cfg").get());

    assertEquals(1, loader.loads);
    assertEquals("Simulated failure for 'data/level.cfg'.", thrown.getCause().getMessage());
  }

  @Test
  void aLoadThatFailsWhileWaitedForThrowsWithItsCause() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(1);

    IllegalStateException thrown = assertThrows(IllegalStateException.class,
        () -> assets.<TestContent>get("data/level.cfg").get());

    assertEquals(1, loader.loads);
    assertSame(IllegalStateException.class, thrown.getCause().getClass());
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
    FlixelAsset<TestContent> handle = assets.get("data/level.cfg");
    TestContent content = handle.get();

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
    TestContent raw = new TestContent("hand");
    FlixelDefaultAsset<TestContent> handle = new FlixelDefaultAsset<>(assets, "made/by/hand.cfg");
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
}
