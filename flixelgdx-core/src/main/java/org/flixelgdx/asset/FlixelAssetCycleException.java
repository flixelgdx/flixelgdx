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

import org.jetbrains.annotations.NotNull;

/// Thrown when assets depend on each other in a loop, such as `a.json -> b.xml -> a.json`.
///
/// A loop can never finish loading, because every asset in it waits for the next one. When a loader reports a dependency
/// that closes a loop, the asset that reported it fails with this exception as its cause (see
/// [FlixelAssetManager#getError(FlixelFile)]), and the other assets in the loop fail because of it. When a caller adds such
/// a dependency with [FlixelAssetManager#queue(FlixelFile, FlixelFile...)], this is thrown right away instead.
public class FlixelAssetCycleException extends IllegalStateException {

  @NotNull
  private final String[] chain;

  /// Creates the exception for the given loop.
  ///
  /// @param chain The keys of the assets in the loop (see `FlixelFile.getKey()`), in dependency order, starting and
  /// ending with the same key.
  public FlixelAssetCycleException(@NotNull String[] chain) {
    super("Assets depend on each other in a loop: " + String.join(" -> ", chain) + ".");
    this.chain = chain.clone();
  }

  /// Returns the keys of the assets in the loop, in dependency order, starting and ending with the same key.
  ///
  /// @return A copy of the loop; never `null`.
  @NotNull
  public String[] getChain() {
    return chain.clone();
  }
}
