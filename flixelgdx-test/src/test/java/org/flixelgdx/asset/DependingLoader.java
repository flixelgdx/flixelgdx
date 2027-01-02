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
import org.flixelgdx.collections.FlixelMap;
import org.flixelgdx.file.FlixelFile;
import org.jetbrains.annotations.NotNull;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;

class DependingLoader implements FlixelAssetLoader<FlixelDefaultAsset<TestContent>, String> {

  final FlixelMap<String, String[]> dependencies = new FlixelMap<>();
  final FlixelArray<String> finished;
  final FlixelArray<Object> seen = new FlixelArray<>();

  DependingLoader(FlixelArray<String> finished) {
    this.finished = finished;
  }

  DependingLoader needs(String path, String... paths) {
    dependencies.put(path, paths);
    return this;
  }

  @NotNull
  @Override
  public FlixelDefaultAsset<TestContent> createHandle(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
    return new FlixelDefaultAsset<>(assets, file);
  }

  @NotNull
  @Override
  public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
    String[] paths = dependencies.get(ctx.getPath());
    if (paths != null) {
      for (String path : paths) {
        ctx.depend(asset(path));
      }
    }
    return ctx.getPath();
  }

  @Override
  public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelDefaultAsset<TestContent> handle,
      @NotNull String data) {
    String[] paths = dependencies.get(ctx.getPath());
    if (paths != null) {
      for (String path : paths) {
        seen.add(ctx.dependency(asset(path)));
      }
    }
    finished.add(data);
    handle.set(new TestContent(data));
  }
}
