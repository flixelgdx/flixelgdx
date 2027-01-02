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
package org.flixelgdx.backend.jvm.asset;

import org.flixelgdx.Flixel;
import org.flixelgdx.asset.FlixelAssetState;
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelJvmAssetManagerTest {

  @Test
  void theDefaultPoolIsCappedByTheCores() {
    FlixelJvmAssetManager assets = new FlixelJvmAssetManager();
    try {
      int expected = Math.min(FlixelJvmAssetManager.DEFAULT_WORKERS, Runtime.getRuntime().availableProcessors());
      assertEquals(expected, assets.getWorkerCount());
    } finally {
      assets.destroy();
    }
  }

  @Test
  void aPoolNeedsAtLeastOneWorker() {
    assertThrows(IllegalArgumentException.class, () -> new FlixelJvmAssetManager(0));
  }

  @Test
  void queuedFilesLoadOnTheWorkers() {
    FlixelJvmAssetManager assets = new FlixelJvmAssetManager(3);
    try {
      assets.setFileResolver(file -> Flixel.files.absolute("/jvm-assets/" + file.getPath()));
      for (int i = 0; i < 6; i++) {
        Flixel.files.absolute("/jvm-assets/note" + i + ".txt").writeString("note " + i);
        assets.queue(asset("note" + i + ".txt"));
      }

      assets.finishLoading();

      for (int i = 0; i < 6; i++) {
        assertEquals(FlixelAssetState.LOADED, assets.getState(asset("note" + i + ".txt")));
        assertEquals("note " + i, assets.<String>get(asset("note" + i + ".txt")).get());
      }
      assertEquals(3, assets.getWorkerCount());
      assertTrue(assets.update());
    } finally {
      assets.destroy();
    }
  }
}
