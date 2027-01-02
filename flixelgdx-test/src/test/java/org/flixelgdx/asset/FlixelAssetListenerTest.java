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
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetListenerTest {

  @Test
  void aListenerHearsAboutLoadedAssets() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    Recorder recorder = new Recorder();
    assets.addListener(recorder);

    assets.queue(asset("a.cfg"));
    assets.finishLoading();

    assertEquals(1, recorder.events.getSize());
    assertEquals("loaded a.cfg", recorder.events.get(0));
  }

  @Test
  void aListenerHearsAboutFailuresIncludingDependents() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(1);
    Recorder recorder = new Recorder();
    assets.addListener(recorder);

    assets.queue(asset("level.cfg"), asset("music.cfg"));
    assets.finishLoading();

    assertEquals("failed music.cfg", recorder.events.get(0));
    assertEquals("failed level.cfg because of music.cfg", recorder.events.get(1));
  }

  @Test
  void aListenerHearsAboutUnloadsIncludingDependencies() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    assets.queue(asset("level.cfg"), asset("music.cfg"));
    assets.finishLoading();
    Recorder recorder = new Recorder();
    assets.addListener(recorder);

    assets.unload(asset("level.cfg"));

    assertEquals("unloaded level.cfg", recorder.events.get(0));
    assertEquals("unloaded music.cfg", recorder.events.get(1));
  }

  @Test
  void aListenerAddedTwiceIsCalledOnce() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    Recorder recorder = new Recorder();
    assets.addListener(recorder);
    assets.addListener(recorder);

    assets.get(asset("a.cfg")).get();

    assertEquals(1, recorder.events.getSize());
  }

  @Test
  void aRemovedListenerHearsNothing() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    Recorder recorder = new Recorder();
    assets.addListener(recorder);
    assets.removeListener(recorder);

    assets.get(asset("a.cfg")).get();

    assertTrue(recorder.events.isEmpty());
  }

  @Test
  void aListenerCanRemoveItselfWhileItIsCalled() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    Recorder later = new Recorder();
    FlixelAssetListener once = new FlixelAssetListener() {
      @Override
      public void onLoaded(@NotNull FlixelAsset<?> asset) {
        assets.removeListener(this);
      }
    };
    assets.addListener(once);
    assets.addListener(later);

    assets.get(asset("a.cfg")).get();
    assets.get(asset("b.cfg")).get();

    assertEquals(2, later.events.getSize());
  }

  @Test
  void aListenerThatThrowsDoesNotStopLoading() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(0);
    Recorder recorder = new Recorder();
    assets.addListener(new FlixelAssetListener() {
      @Override
      public void onLoaded(@NotNull FlixelAsset<?> asset) {
        throw new IllegalStateException("Broken listener.");
      }
    });
    assets.addListener(recorder);

    assets.queue(asset("a.cfg"));
    assets.finishLoading();

    assertTrue(assets.isLoaded(asset("a.cfg")));
    assertEquals(1, recorder.events.getSize());
  }

  @Test
  void theDefaultMethodsDoNothing() {
    DeferredAssets assets = new DeferredAssets();
    assets.install(1);
    assets.addListener(new FlixelAssetListener() {
    });

    assets.queue(asset("a.cfg"));
    assets.queue(asset("b.cfg"));
    assets.finishLoading();
    assets.unload(asset("b.cfg"));

    assertEquals(FlixelAssetState.FAILED, assets.getState(asset("a.cfg")));
  }

  private static final class Recorder implements FlixelAssetListener {

    private final FlixelArray<String> events = new FlixelArray<>();

    @Override
    public void onLoaded(@NotNull FlixelAsset<?> asset) {
      events.add("loaded " + asset.getPath());
    }

    @Override
    public void onFailed(@NotNull FlixelAssetError error) {
      String cause = error.causePath();
      events.add("failed " + error.path() + (cause != null ? " because of " + cause : ""));
    }

    @Override
    public void onUnloaded(@NotNull FlixelAsset<?> asset) {
      events.add("unloaded " + asset.getPath());
    }
  }
}
