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

final class DeferredAssets extends FlixelAssetManager {

  final FlixelArray<PendingLoad> queued = new FlixelArray<>();

  int waits;
  int cancels;

  CountingLoader install(int failures) {
    CountingLoader loader = new CountingLoader(failures);
    registerLoader(".cfg", loader);
    return loader;
  }

  void runQueued() {
    while (!queued.isEmpty()) {
      queued.removeIndex(0).run();
    }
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
    queued.removeValue(task, true);
  }
}
