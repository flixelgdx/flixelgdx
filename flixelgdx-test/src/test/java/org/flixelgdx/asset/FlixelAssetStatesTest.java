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
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetStatesTest {

  @Test
  void anUnknownPathHasNoState() {
    DeferredAssets assets = new DeferredAssets();

    assertEquals(FlixelAssetState.NONE, assets.getState(asset("data/level.cfg")));
    assertNull(assets.getError(asset("data/level.cfg")));
  }

  @Test
  void anAssetMovesFromIdleToLoaded() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    assets.get(asset("data/level.cfg"));
    assertEquals(FlixelAssetState.IDLE, assets.getState(asset("data/level.cfg")));

    assets.queue(asset("data/level.cfg"));
    assertEquals(FlixelAssetState.QUEUED, assets.getState(asset("data/level.cfg")));

    assets.runQueued();
    assertEquals(FlixelAssetState.LOADING, assets.getState(asset("data/level.cfg")));

    assets.update();
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("data/level.cfg")));
  }

  @Test
  void aRegisteredHandleIsLoaded() {
    DeferredAssets assets = new DeferredAssets();
    FlixelDefaultAsset<TestContent> handle = new FlixelDefaultAsset<>(assets, "made/by/hand.cfg",
        new TestContent("hand"));

    assets.register(handle);

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("made/by/hand.cfg")));
  }

  @Test
  void aFailedLoadKeepsItsError() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(1);
    assets.queue(asset("data/level.cfg"));
    assets.runQueued();

    assertTrue(assets.update());

    assertEquals(FlixelAssetState.FAILED, assets.getState(asset("data/level.cfg")));
    FlixelAssetError error = assets.getError(asset("data/level.cfg"));
    assertNotNull(error);
    assertEquals("data/level.cfg", error.path());
    assertNull(error.causePath());
    assertEquals("Simulated failure for 'data/level.cfg'.", error.cause().getMessage());
    assertFalse(assets.isLoaded(asset("data/level.cfg")));
  }

  @Test
  void failedAssetsAreCountedAndListed() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(2);
    assets.queue(asset("data/a.cfg"));
    assets.queue(asset("data/b.cfg"));
    assets.queue(asset("data/c.cfg"));
    assets.runQueued();
    assets.update();
    FlixelArray<FlixelAssetError> errors = new FlixelArray<>();
    errors.add(new FlixelAssetError(asset("stale"), null, new RuntimeException()));

    assets.getErrors(errors);

    assertEquals(2, assets.getFailedCount());
    assertEquals(2, errors.getSize());
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("data/c.cfg")));
  }

  @Test
  void queuingAFailedAssetRetriesIt() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(1);
    assets.queue(asset("data/level.cfg"));
    assets.runQueued();
    assets.update();

    assets.queue(asset("data/level.cfg"));
    assertEquals(FlixelAssetState.QUEUED, assets.getState(asset("data/level.cfg")));
    assertNull(assets.getError(asset("data/level.cfg")));
    assets.runQueued();
    assets.update();

    assertEquals(2, loader.loads);
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("data/level.cfg")));
    assertEquals(0, assets.getFailedCount());
  }

  @Test
  void waitingForAFailedAssetThrowsItsCause() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(1);
    assets.queue(asset("data/level.cfg"));
    assets.runQueued();
    assets.update();
    Throwable cause = assets.getError(asset("data/level.cfg")).cause();

    IllegalStateException thrown = assertThrows(IllegalStateException.class,
        () -> assets.finishLoadingAsset(asset("data/level.cfg")));

    assertSame(cause, thrown.getCause());
  }

  @Test
  void aLoaderThatFailsToFinishMarksTheAssetFailed() {
    DeferredAssets assets = new DeferredAssets();
    assets.registerLoader(".cfg", new CountingLoader(0) {
      @Override
      public void finish(FlixelLoadContext ctx, FlixelDefaultAsset<TestContent> handle, String data) {
        throw new IllegalArgumentException("Bad data.");
      }
    });
    assets.queue(asset("data/level.cfg"));
    assets.runQueued();

    assets.update();

    assertEquals(FlixelAssetState.FAILED, assets.getState(asset("data/level.cfg")));
    assertEquals("Bad data.", assets.getError(asset("data/level.cfg")).cause().getMessage());
  }

  @Test
  void unloadingAFailedAssetForgetsIt() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(1);
    assets.queue(asset("data/level.cfg"));
    assets.runQueued();
    assets.update();

    assets.unload(asset("data/level.cfg"));

    assertEquals(FlixelAssetState.NONE, assets.getState(asset("data/level.cfg")));
    assertEquals(0, assets.getFailedCount());
  }

  @Test
  void theDiagnosticsIncludeEachState() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(1);
    assets.queue(asset("data/level.cfg"));
    assets.runQueued();
    assets.update();

    assertTrue(assets.getDiagnostics().contains("data/level.cfg state=FAILED"));
  }
}
