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

class CountingLoader implements FlixelAssetLoader<FlixelDefaultAsset<TestContent>, String> {

  FlixelAssetManager lastAssets;
  String lastPath;
  String lastSource;

  FlixelArray<String> finished;
  FlixelAssetParams lastParams;

  int failures;
  int loads;
  int finishes;

  CountingLoader(int failures) {
    this.failures = failures;
  }

  @NotNull
  @Override
  public FlixelDefaultAsset<TestContent> createHandle(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
    return new FlixelDefaultAsset<>(assets, file);
  }

  @NotNull
  @Override
  public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
    loads++;
    lastAssets = ctx.getAssets();
    lastPath = ctx.getPath();
    lastSource = ctx.getSourceFile().getPath();
    lastParams = ctx.getParams();
    if (failures > 0) {
      failures--;
      throw new IllegalStateException("Simulated failure for '" + ctx.getPath() + "'.");
    }
    return ctx.getPath();
  }

  @Override
  public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelDefaultAsset<TestContent> handle,
      @NotNull String data) {
    finishes++;
    if (finished != null) {
      finished.add(data);
    }
    handle.set(new TestContent(data));
  }
}
