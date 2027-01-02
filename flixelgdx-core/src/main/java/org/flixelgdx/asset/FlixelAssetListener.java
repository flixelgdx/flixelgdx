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

/// Hears about assets as they finish loading, fail, or are unloaded, through
/// [FlixelAssetManager#addListener(FlixelAssetListener)].
///
/// Every method has an empty default, so override only the ones you need. Calls always happen on the main thread, during
/// [FlixelAssetManager#update()], a blocking load, or an unload.
///
/// ```java
/// Flixel.assets.addListener(new FlixelAssetListener() {
///   public void onFailed(@NotNull FlixelAssetError error) {
///     Flixel.warn("Missing asset: {}", error.path());
///   }
/// });
/// ```
public interface FlixelAssetListener {

  /// Called when an asset finished loading and its content is ready.
  ///
  /// @param asset The asset's handle.
  default void onLoaded(@NotNull FlixelAsset<?> asset) {}

  /// Called when an asset failed to load, including when it failed because one of its dependencies did.
  ///
  /// @param error Why it failed.
  default void onFailed(@NotNull FlixelAssetError error) {}

  /// Called when an asset was unloaded, including dependencies that were unloaded along with it.
  ///
  /// @param asset The asset's handle. Its content is already gone, so only use it to see which asset it was.
  default void onUnloaded(@NotNull FlixelAsset<?> asset) {}
}
