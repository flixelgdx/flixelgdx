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
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetGroupTest {

  @Test
  void aGroupTracksItsMembersWhileTheyLoad() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup("forest").add(asset("a.cfg")).add(asset("b.cfg"));
    assertFalse(group.isQueued());
    assertEquals(0f, group.getProgress());
    assertFalse(group.isDone());

    assets.queue(group);
    assertTrue(group.isQueued());
    assertEquals(0f, group.getProgress());

    assets.finishLoadingAsset(asset("a.cfg"));
    assertEquals(0.5f, group.getProgress());
    assertFalse(group.isDone());

    assets.finishLoading();
    assertEquals(1f, group.getProgress());
    assertTrue(group.isDone());
    assertTrue(group.isLoaded());
  }

  @Test
  void aGroupHoldsAReferenceToEachMember() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.cfg"));

    assets.queue(group);
    assets.queue(group);

    assertEquals(1, assets.peek(asset("a.cfg")).getRefCount());
  }

  @Test
  void addingToAQueuedGroupQueuesTheAsset() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup();
    assets.queue(group);

    group.add(asset("late.cfg"));

    assertEquals(FlixelAssetState.QUEUED, assets.getState(asset("late.cfg")));
    assertEquals(1, assets.peek(asset("late.cfg")).getRefCount());
  }

  @Test
  void addingTheSamePathTwiceKeepsOneMember() {
    FlixelAssetGroup group =
        new FlixelAssetGroup().add(asset("data/a.cfg")).add(asset("data//a.cfg")).add(asset("data\\a.cfg"));

    assertEquals(1, group.getSize());
    assertTrue(group.contains(asset("data/a.cfg")));
    assertFalse(group.contains(asset("data/b.cfg")));
    assertEquals("data/a.cfg", group.getFile(0).getPath());
  }

  @Test
  void aMemberCanBeAddedWithDependencies() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("level.cfg"), asset("music.cfg"));

    assets.queue(group);
    assets.finishLoading();

    FlixelArray<FlixelFile> deps = new FlixelArray<>();
    assets.getDependencies(asset("level.cfg"), deps);
    assertEquals("music.cfg", deps.get(0).getPath());
    assertEquals(1, group.getSize());
  }

  @Test
  void failedMembersAreReported() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(1);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.cfg")).add(asset("b.cfg"));

    assets.queue(group);
    assets.finishLoading();

    assertTrue(group.isDone());
    assertFalse(group.isLoaded());
    assertEquals(1, group.getFailedCount());
    FlixelArray<FlixelAssetError> errors = new FlixelArray<>();
    group.getErrors(errors);
    assertEquals("a.cfg", errors.get(0).path());
  }

  @Test
  void unloadingAGroupFreesItsMembers() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.cfg"));
    assets.queue(group);
    assets.finishLoading();
    TestContent content = assets.<TestContent>get(asset("a.cfg")).get();

    assets.unload(group);

    assertTrue(content.destroyed);
    assertEquals(FlixelAssetState.NONE, assets.getState(asset("a.cfg")));
    assertFalse(group.isQueued());
  }

  @Test
  void anAssetTwoGroupsShareStaysUntilBothAreUnloaded() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup forest = new FlixelAssetGroup("forest").add(asset("shared.cfg")).add(asset("trees.cfg"));
    FlixelAssetGroup cave = new FlixelAssetGroup("cave").add(asset("shared.cfg"));
    assets.queue(forest);
    assets.queue(cave);
    assets.finishLoading();

    assets.unload(forest);
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("shared.cfg")));
    assertEquals(FlixelAssetState.NONE, assets.getState(asset("trees.cfg")));

    assets.unload(cave);
    assertEquals(FlixelAssetState.NONE, assets.getState(asset("shared.cfg")));
  }

  @Test
  void aMemberAnotherAssetNeedsUnloadsWithThatAsset() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup shared = new FlixelAssetGroup().add(asset("music.cfg"));
    FlixelAssetGroup level = new FlixelAssetGroup().add(asset("level.cfg"), asset("music.cfg"));
    assets.queue(shared);
    assets.queue(level);
    assets.finishLoading();

    assets.unload(shared);
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("music.cfg")));

    assets.unload(level);
    assertEquals(FlixelAssetState.NONE, assets.getState(asset("level.cfg")));
    assertEquals(FlixelAssetState.NONE, assets.getState(asset("music.cfg")));
  }

  @Test
  void anAssetSomethingElseRetainsStays() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.cfg"));
    assets.queue(group);
    assets.finishLoading();
    assets.peek(asset("a.cfg")).retain();

    assets.unload(group);

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("a.cfg")));
  }

  @Test
  void anAssetUnloadedByHandIsSkipped() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.cfg"));
    assets.queue(group);
    assets.finishLoading();
    assets.unload(asset("a.cfg"));
    assets.queue(asset("a.cfg"));
    assets.finishLoading();

    assets.unload(group);

    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("a.cfg")));
  }

  @Test
  void aGroupCanBeQueuedAgainAfterItWasUnloaded() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.cfg"));
    assets.queue(group);
    assets.finishLoading();
    assets.unload(group);

    assets.queue(group);
    assets.finishLoading();

    assertTrue(group.isLoaded());
    assertEquals(2, loader.loads);
  }

  @Test
  void aGroupBelongsToOneManager() {
    DeferredAssets first = new DeferredAssets();
    DeferredAssets second = new DeferredAssets();
    first.install(0);
    second.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.cfg"));
    first.queue(group);

    assertThrows(IllegalStateException.class, () -> second.queue(group));
    second.unload(group);
    assertTrue(group.isQueued());
  }

  @Test
  void anEmptyGroupIsAlwaysDone() {
    FlixelAssetGroup group = new FlixelAssetGroup();

    assertEquals(1f, group.getProgress());
    assertTrue(group.isDone());
    assertTrue(group.isLoaded());
    assertEquals(0, group.getFailedCount());
    assertEquals("group", group.getName());
  }

  @Test
  void anUnqueuedGroupReportsNothing() {
    FlixelAssetGroup group = new FlixelAssetGroup("idle").add(asset("a.cfg"));
    FlixelArray<FlixelAssetError> errors = new FlixelArray<>();
    errors.add(new FlixelAssetError(asset("stale"), null, new RuntimeException()));

    group.getErrors(errors);

    assertTrue(errors.isEmpty());
    assertFalse(group.isLoaded());
    assertEquals(0, group.getFailedCount());
  }

  @Test
  void theNoopManagerIgnoresGroups() {
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.png"));

    FlixelNoopAssetManager.INSTANCE.queue(group);
    FlixelNoopAssetManager.INSTANCE.unload(group);
    FlixelNoopAssetManager.INSTANCE.queue(asset("a.json"), asset("b.png"));

    assertFalse(group.isQueued());
    assertSame(null, FlixelNoopAssetManager.INSTANCE.peek(asset("a.json")));
  }
}
