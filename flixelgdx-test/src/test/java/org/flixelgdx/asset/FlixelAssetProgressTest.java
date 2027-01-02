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
import org.flixelgdx.file.FlixelFile;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FlixelAssetProgressTest {

  @Test
  void progressFollowsFileSize() {
    DeferredAssets assets = sized();
    assets.install(0);
    write("small.cfg", 100);
    write("big.cfg", 300);
    assets.queue(asset("small.cfg"));
    assets.queue(asset("big.cfg"));

    assets.finishLoadingAsset(asset("small.cfg"));

    assertEquals(0.25f, assets.getProgress(), 1e-6f);
    assertEquals(100L, assets.getWeight(asset("small.cfg")));
    assertEquals(300L, assets.getWeight(asset("big.cfg")));
  }

  @Test
  void aMissingFileStillCounts() {
    DeferredAssets assets = sized();
    assets.install(0);

    assets.queue(asset("missing.cfg"));

    assertEquals(1L, assets.getWeight(asset("missing.cfg")));
    assertEquals(0L, assets.getWeight(asset("unknown.cfg")));
  }

  @Test
  void aLoaderCanEstimateItsOwnWeight() {
    DeferredAssets assets = sized();
    assets.registerLoader(".cfg", new CountingLoader(0) {
      @Override
      public long estimateWeight(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
        return ctx.getPath().startsWith("heavy") ? 9L : 1L;
      }
    });
    assets.queue(asset("heavy.cfg"));
    assets.queue(asset("light.cfg"));

    assets.finishLoadingAsset(asset("light.cfg"));

    assertEquals(0.1f, assets.getProgress(), 1e-6f);
  }

  @Test
  void aWeightThatCannotBeEstimatedCountsAsOne() {
    DeferredAssets assets = sized();
    assets.registerLoader(".cfg", new CountingLoader(0) {
      @Override
      public long estimateWeight(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
        if (ctx.getPath().startsWith("broken")) {
          throw new IllegalStateException("No size.");
        }
        return -5L;
      }
    });

    assets.queue(asset("broken.cfg"));
    assets.queue(asset("negative.cfg"));

    assertEquals(1L, assets.getWeight(asset("broken.cfg")));
    assertEquals(1L, assets.getWeight(asset("negative.cfg")));
  }

  @Test
  void aFinishedBatchStartsOver() {
    DeferredAssets assets = sized();
    assets.install(0);
    write("a.cfg", 10);
    write("b.cfg", 30);
    assets.queue(asset("a.cfg"));
    assets.finishLoading();
    assertEquals(1f, assets.getProgress());

    assets.queue(asset("b.cfg"));

    assertEquals(0f, assets.getProgress());
  }

  @Test
  void aGroupWeighsItsMembersToo() {
    DeferredAssets assets = sized();
    assets.install(0);
    write("small.cfg", 100);
    write("big.cfg", 300);
    FlixelAssetGroup group = new FlixelAssetGroup().add(asset("small.cfg")).add(asset("big.cfg"));
    assets.queue(group);

    assets.finishLoadingAsset(asset("big.cfg"));

    assertEquals(0.75f, group.getProgress(), 1e-6f);
  }

  private static DeferredAssets sized() {
    DeferredAssets assets = new DeferredAssets();
    assets.setFileResolver(file -> Flixel.files.absolute("/weights/" + file.getPath()));
    return assets;
  }

  private static void write(String path, int size) {
    Flixel.files.absolute("/weights/" + path).writeBytes(new byte[size]);
  }
}
