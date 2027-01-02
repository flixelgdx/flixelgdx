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

import org.flixelgdx.Flixel;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.audio.FlixelNoopSoundFactory;
import org.flixelgdx.audio.FlixelSound;
import org.flixelgdx.audio.FlixelSoundBuffer;
import org.flixelgdx.audio.FlixelSoundFactory;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.flixelgdx.audio.FlixelSoundParams;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.file.FlixelFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetParamsTest {

  private static final Level FULL = new Level(true);
  private static final Level PLAIN = new Level(false);

  @Test
  void theLoaderReceivesTheOptions() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);

    assets.queue(asset("a.cfg"), FULL);
    assets.finishLoading();

    assertSame(FULL, loader.lastParams);
    assertSame(FULL, assets.getParams(asset("a.cfg")));
  }

  @Test
  void anAssetQueuedWithoutOptionsHasNone() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);

    assets.queue(asset("a.cfg"));
    assets.finishLoading();

    assertNull(loader.lastParams);
    assertNull(assets.getParams(asset("a.cfg")));
    assertNull(assets.getParams(asset("unknown.cfg")));
  }

  @Test
  void equalOptionsOrNoOptionsAreAcceptedAgain() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.queue(asset("a.cfg"), FULL);
    assets.finishLoading();

    assets.queue(asset("a.cfg"), new Level(true));
    assets.queue(asset("a.cfg"));
    assets.queue(asset("a.cfg"), (FlixelAssetParams) null);

    assertEquals(1, loader.loads);
    assertSame(FULL, assets.getParams(asset("a.cfg")));
  }

  @Test
  void differentOptionsAreRejectedWhileLoadedOrLoading() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    assets.queue(asset("a.cfg"), FULL);

    assertThrows(IllegalStateException.class, () -> assets.queue(asset("a.cfg"), PLAIN));

    assets.finishLoading();
    assertThrows(IllegalStateException.class, () -> assets.queue(asset("a.cfg"), PLAIN));
  }

  @Test
  void differentOptionsAreAcceptedAfterAnUnload() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.queue(asset("a.cfg"), FULL);
    assets.finishLoading();
    assets.unload(asset("a.cfg"));

    assets.queue(asset("a.cfg"), PLAIN);
    assets.finishLoading();

    assertSame(PLAIN, loader.lastParams);
  }

  @Test
  void anIdleAssetTakesTheNewOptions() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    assets.get(asset("a.cfg"));

    assets.queue(asset("a.cfg"), PLAIN);
    assets.finishLoading();

    assertSame(PLAIN, loader.lastParams);
  }

  @Test
  void aReportedDependencyIsLoadedWithItsOptions() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader leaves = assets.install(0);
    assets.registerLoader(".map", new DependingLoader(new FlixelArray<>()) {
      @NotNull
      @Override
      public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
        ctx.depend(asset("tiles.cfg"), FULL);
        return ctx.getPath();
      }
    });

    assets.queue(asset("a.map"));
    assets.finishLoading();

    assertSame(FULL, leaves.lastParams);
    assertEquals(FlixelAssetState.LOADED, assets.getState(asset("a.map")));
  }

  @Test
  void aReportedDependencyWithConflictingOptionsFailsTheAsset() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    assets.queue(asset("tiles.cfg"), PLAIN);
    assets.finishLoading();
    assets.registerLoader(".map", new DependingLoader(new FlixelArray<>()) {
      @NotNull
      @Override
      public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
        ctx.depend(asset("tiles.cfg"), FULL);
        return ctx.getPath();
      }
    });

    assets.queue(asset("a.map"));
    assets.finishLoading();

    FlixelAssetError error = assets.getError(asset("a.map"));
    assertEquals("tiles.cfg", error.causePath());
    assertTrue(error.cause().getMessage().contains("different parameters"));
  }

  @Test
  void aGroupMemberCanHaveOptions() {
    DeferredAssets assets = new DeferredAssets();
    CountingLoader loader = assets.install(0);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("a.cfg"), FULL).add(asset("a.cfg"), PLAIN);

    assets.queue(group);
    assets.finishLoading();

    assertSame(FULL, loader.lastParams);
    assertEquals(1, group.getSize());
    assertTrue(group.isLoaded());
  }

  @Test
  void aLazySoundIsNotDecodedAhead() {
    RecordingFactory factory = new RecordingFactory();
    DeferredAssets assets = new DeferredAssets();
    assets.setFileResolver(file -> Flixel.files.absolute("/params/" + file.getPath()));
    Flixel.assets = assets;
    Flixel.sound = new FlixelDefaultSoundManager(factory);
    Flixel.files.absolute("/params/lazy.wav").writeBytes(new byte[] { 1, 2, 3 });
    Flixel.files.absolute("/params/eager.wav").writeBytes(new byte[] { 4, 5, 6 });

    assets.queue(asset("lazy.wav"), FlixelSoundParams.LAZY);
    assets.queue(asset("eager.wav"));
    assets.finishLoading();

    assertEquals(1, factory.prewarmed.getSize());
    assertEquals("absolute:/params/eager.wav", factory.prewarmed.get(0));
    assertTrue(assets.isLoaded(asset("lazy.wav")));
    assertTrue(FlixelSoundParams.PREWARMED.prewarm());
  }

  private record Level(boolean includeSecrets) implements FlixelAssetParams {
  }

  private static final class RecordingFactory implements FlixelSoundFactory {

    private final FlixelArray<String> prewarmed = new FlixelArray<>();

    @NotNull
    @Override
    public FlixelSound createSound(@NotNull FlixelSoundBuffer buffer, @Nullable FlixelSoundGroup group) {
      return FlixelNoopSoundFactory.INSTANCE.createSound(buffer, group);
    }

    @NotNull
    @Override
    public FlixelSoundGroup createGroup(@Nullable FlixelSoundGroup parent) {
      return FlixelNoopSoundFactory.INSTANCE.createGroup(parent);
    }

    @Override
    public void destroyEngine() {}

    @Override
    public void prewarm(@NotNull FlixelSoundBuffer buffer) {
      prewarmed.add(buffer.path());
    }
  }
}
