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
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetDependenciesTest {

  private final FlixelArray<String> finished = new FlixelArray<>();

  @Test
  void aDependencyALoaderReportsIsLoadedFirst() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    DependingLoader maps = maps(assets).needs("world/forest.map", "world/tiles.cfg");

    assets.queue(asset("world/forest.map"));
    assets.runQueued();
    assertFalse(assets.update());
    assertEquals(FlixelAssetState.WAITING, assets.getState(asset("world/forest.map")));
    assertEquals(FlixelAssetState.QUEUED, assets.getState(asset("world/tiles.cfg")));

    assets.runQueued();
    assertTrue(assets.update());

    assertEquals("world/tiles.cfg", finished.get(0));
    assertEquals("world/forest.map", finished.get(1));
    assertSame(assets.<TestContent>get(asset("world/tiles.cfg")).get(), maps.seen.get(0));
  }

  @Test
  void aDependencyTheCallerAddsDelaysTheAsset() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);

    assets.queue(asset("data/level.cfg"), asset("data/music.cfg"));
    assets.runQueued();
    assets.update();

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("data/level.cfg")));
    assertEquals("data/music.cfg", finished.get(0));
    assertEquals("data/level.cfg", finished.get(1));
  }

  @Test
  void anAssetWaitsForEveryDependency() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "x.cfg", "y.cfg");
    assets.queue(asset("a.map"));
    assets.runQueued();
    assets.update();
    assets.queued.get(0).run();
    assets.queued.removeIndex(0);

    assertFalse(assets.update());
    assertEquals(FlixelAssetState.WAITING, assets.getState(asset("a.map")));

    assets.runQueued();
    assertTrue(assets.update());
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("a.map")));
  }

  @Test
  void aFailedDependencyFailsEveryAssetThatNeedsIt() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(1);
    maps(assets).needs("a.map", "b.map").needs("b.map", "broken.cfg");

    assets.queue(asset("a.map"));
    assets.finishLoading();

    assertEquals(FlixelAssetState.FAILED, assets.getState(asset("broken.cfg")));
    assertEquals("broken.cfg", assets.getError(asset("b.map")).causePath());
    assertEquals("b.map", assets.getError(asset("a.map")).causePath());
    assertSame(assets.getError(asset("broken.cfg")).cause(), assets.getError(asset("a.map")).cause());
    assertEquals(3, assets.getFailedCount());
  }

  @Test
  void aLoopOfDependenciesFailsWithTheLoop() {
    DeferredAssets assets = new DeferredAssets();
    maps(assets).needs("a.map", "b.map").needs("b.map", "a.map");

    assets.queue(asset("a.map"));
    assets.finishLoading();

    FlixelAssetError error = assets.getError(asset("b.map"));
    assertNotNull(error);
    FlixelAssetCycleException cycle = assertInstanceOf(FlixelAssetCycleException.class, error.cause());
    assertArrayEquals(new String[] { "b.map", "a.map", "b.map" }, cycle.getChain());
    assertTrue(cycle.getMessage().contains("b.map -> a.map -> b.map"));
    assertEquals("b.map", assets.getError(asset("a.map")).causePath());
  }

  @Test
  void anAssetThatNeedsItselfFails() {
    DeferredAssets assets = new DeferredAssets();
    maps(assets).needs("a.map", "a.map");

    assets.queue(asset("a.map"));
    assets.finishLoading();

    assertInstanceOf(FlixelAssetCycleException.class, assets.getError(asset("a.map")).cause());
  }

  @Test
  void aLoopTheCallerAddsIsRejectedRightAway() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    assets.queue(asset("a.cfg"), asset("b.cfg"));

    FlixelAssetCycleException thrown = assertThrows(FlixelAssetCycleException.class,
        () -> assets.queue(asset("b.cfg"), asset("a.cfg")));

    assertArrayEquals(new String[] { "b.cfg", "a.cfg", "b.cfg" }, thrown.getChain());
    assertThrows(FlixelAssetCycleException.class, () -> assets.queue(asset("c.cfg"), asset("c.cfg")));
    FlixelArray<FlixelFile> deps = new FlixelArray<>();
    assets.getDependencies(asset("b.cfg"), deps);
    assertTrue(deps.isEmpty());
  }

  @Test
  void aCallerDependencyWithoutALoaderIsRejected() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);

    assertThrows(IllegalArgumentException.class, () -> assets.queue(asset("a.cfg"), asset("b.unknown")));
  }

  @Test
  void aReportedDependencyWithoutALoaderFailsTheAsset() {
    DeferredAssets assets = new DeferredAssets();
    maps(assets).needs("a.map", "b.unknown");

    assets.queue(asset("a.map"));
    assets.finishLoading();

    FlixelAssetError error = assets.getError(asset("a.map"));
    assertEquals("b.unknown", error.causePath());
    assertInstanceOf(IllegalArgumentException.class, error.cause());
  }

  @Test
  void anAssetHoldsAReferenceToEachDependency() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg");

    assets.queue(asset("a.map"));
    assets.finishLoading();

    assertEquals(1, assets.peek(asset("tiles.cfg")).getRefCount());
    FlixelArray<FlixelFile> deps = new FlixelArray<>();
    assets.getDependencies(asset("a.map"), deps);
    assertEquals(1, deps.getSize());
    assertEquals("tiles.cfg", deps.get(0).getPath());
    assertTrue(assets.getDiagnostics().contains("a.map state=LOADED refs=0 deps=1"));
  }

  @Test
  void unloadingAnAssetUnloadsDependenciesNothingElseNeeds() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg");
    assets.queue(asset("a.map"));
    assets.finishLoading();
    FlixelArray<FlixelAsset<?>> handles = new FlixelArray<>();
    assets.getAssets(handles);
    TestContent tiles = findContent(handles, "tiles.cfg");

    assets.unload(asset("a.map"));

    assertEquals(FlixelAssetState.NONE, assets.getState(asset("tiles.cfg")));
    assertTrue(tiles.destroyed);
    assertEquals(0, assets.getLoadedAssetCount());
  }

  @Test
  void askingForADependencyMakesTheGameItsOwner() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg");
    assets.queue(asset("a.map"));
    assets.finishLoading();
    assets.get(asset("tiles.cfg"));

    assets.unload(asset("a.map"));

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("tiles.cfg")));
  }

  @Test
  void aDependencyTheGameAlsoAskedForStays() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg");
    assets.queue(asset("tiles.cfg"));
    assets.queue(asset("a.map"));
    assets.finishLoading();

    assets.unload(asset("a.map"));

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("tiles.cfg")));
    assertEquals(0, assets.get(asset("tiles.cfg")).getRefCount());
  }

  @Test
  void aSharedDependencyStaysUntilTheLastUserIsUnloaded() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg").needs("b.map", "tiles.cfg");
    assets.queue(asset("a.map"));
    assets.queue(asset("b.map"));
    assets.finishLoading();
    assertEquals(2, assets.peek(asset("tiles.cfg")).getRefCount());

    assets.unload(asset("a.map"));
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("tiles.cfg")));

    assets.unload(asset("b.map"));
    assertEquals(FlixelAssetState.NONE, assets.getState(asset("tiles.cfg")));
  }

  @Test
  void aRetainedDependencyIsNotUnloadedWithItsParent() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg");
    assets.queue(asset("a.map"));
    assets.finishLoading();
    assets.peek(asset("tiles.cfg")).retain();

    assets.unload(asset("a.map"));

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("tiles.cfg")));
  }

  @Test
  void unloadingADependencyWhileItsParentWaitsFailsTheParent() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg");
    assets.queue(asset("a.map"));
    assets.runQueued();
    assets.update();

    assets.unload(asset("tiles.cfg"));
    assets.update();

    assertEquals(FlixelAssetState.FAILED, assets.getState(asset("a.map")));
    assertEquals("tiles.cfg", assets.getError(asset("a.map")).causePath());
  }

  @Test
  void waitingForAnAssetAlsoLoadsItsDependenciesButNothingElse() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg");
    assets.queue(asset("other.cfg"));

    assets.<TestContent>get(asset("a.map")).get();

    assertTrue(assets.isLoaded(asset("tiles.cfg")));
    assertFalse(assets.isLoaded(asset("other.cfg")));
    assertTrue(assets.update());
    assertTrue(assets.isLoaded(asset("other.cfg")));
  }

  @Test
  void addingADependencyToALoadedAssetQueuesItWithoutDelayingIt() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    assets.queue(asset("a.cfg"));
    assets.finishLoading();

    assets.queue(asset("a.cfg"), asset("b.cfg"));

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("a.cfg")));
    assertEquals(FlixelAssetState.QUEUED, assets.getState(asset("b.cfg")));
    assets.finishLoading();
    assertTrue(assets.isLoaded(asset("b.cfg")));
  }

  @Test
  void aFailedDependencyIsRetriedWhenSomethingNewNeedsIt() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader leaves = assets.install(1);
    leaves.finished = finished;
    assets.queue(asset("tiles.cfg"));
    assets.finishLoading();
    assertEquals(FlixelAssetState.FAILED, assets.getState(asset("tiles.cfg")));

    assets.queue(asset("a.cfg"), asset("tiles.cfg"));
    assets.finishLoading();

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("a.cfg")));
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("tiles.cfg")));
    assertEquals(3, leaves.loads);
  }

  @Test
  void progressCountsDependenciesOnceTheyAreQueued() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    maps(assets).needs("a.map", "tiles.cfg");
    assets.queue(asset("a.map"));
    assets.runQueued();
    assets.update();

    assertEquals(0f, assets.getProgress());

    assets.runQueued();
    assertTrue(assets.update());
    assertEquals(1f, assets.getProgress());
  }

  @Test
  void dependingOutsideTheLoadStageIsRejected() {
    DeferredAssets assets = new DeferredAssets();
    assets.registerLoader(".map", new DependingLoader(finished) {
      @Override
      public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelDefaultAsset<TestContent> handle,
          @NotNull String data) {
        ctx.depend(asset("late.cfg"));
      }
    });

    assets.queue(asset("a.map"));
    assets.finishLoading();

    assertInstanceOf(IllegalStateException.class, assets.getError(asset("a.map")).cause());
  }

  @Test
  void readingADependencyOutsideTheFinishStageIsRejected() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    assets.registerLoader(".map", new DependingLoader(finished) {
      @NotNull
      @Override
      public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
        ctx.depend(asset("tiles.cfg"));
        ctx.dependency(asset("tiles.cfg"));
        return "";
      }
    });

    assets.queue(asset("a.map"));
    assets.finishLoading();

    assertInstanceOf(IllegalStateException.class, assets.getError(asset("a.map")).cause());
  }

  @Test
  void readingSomethingThatIsNotADependencyIsRejected() {
    DeferredAssets assets = new DeferredAssets();
    leaves(assets);
    assets.registerLoader(".map", new DependingLoader(finished) {
      @Override
      public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelDefaultAsset<TestContent> handle,
          @NotNull String data) {
        ctx.dependency(asset("stranger.cfg"));
      }
    });

    assets.queue(asset("a.map"));
    assets.finishLoading();

    assertTrue(assets.getError(asset("a.map")).cause().getMessage().contains("is not a dependency"));
  }

  @Test
  void theContextResolvesPathsNextToTheAsset() {
    DeferredAssets assets = new DeferredAssets();
    FlixelArray<String> resolved = new FlixelArray<>();
    assets.registerLoader(".map", new DependingLoader(finished) {
      @NotNull
      @Override
      public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
        resolved.add(ctx.resolveSibling("forest.png").getKey());
        return "";
      }
    });

    assets.get(asset("world/forest.map")).get();

    assertEquals("world/forest.png", resolved.get(0));
  }

  @Test
  void anUnknownAssetHasNoDependencies() {
    DeferredAssets assets = new DeferredAssets();
    FlixelArray<FlixelFile> deps = new FlixelArray<>();
    deps.add(asset("stale"));

    assets.getDependencies(asset("nothing.cfg"), deps);

    assertTrue(deps.isEmpty());
    assertNull(assets.getError(asset("nothing.cfg")));
  }

  private void leaves(DeferredAssets assets) {
    assets.install(0).finished = finished;
  }

  private DependingLoader maps(DeferredAssets assets) {
    DependingLoader loader = new DependingLoader(finished);
    assets.registerLoader(".map", loader);
    return loader;
  }

  private static TestContent findContent(FlixelArray<FlixelAsset<?>> handles, String path) {
    for (int i = 0; i < handles.getSize(); i++) {
      if (handles.get(i).getPath().equals(path)) {
        return (TestContent) handles.get(i).get();
      }
    }
    throw new AssertionError(path);
  }
}
