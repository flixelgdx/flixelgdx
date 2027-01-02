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

import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.functional.FlixelDestroyable;
import org.jetbrains.annotations.NotNull;

/// Loads one kind of asset (images, sounds, text, or a custom type) for [FlixelAssetManager].
///
/// Every load runs in two stages, like a delivery: the box is packed in the warehouse, then unpacked at the door.
///
/// 1. [#load(FlixelLoadContext, FlixelFile)] reads and parses the file into plain data, such as decoded pixels,
///    audio bytes, or text. On platforms with threads this runs on a worker thread, so it must not touch the GPU or
///    any other system that only works on the main thread.
/// 1. [#finish(FlixelLoadContext, FlixelAsset, Object)] runs on the main thread and turns that data into the
///    finished content of the handle, for example by uploading pixels into a GPU texture.
///
/// The handle itself comes from [#createHandle(FlixelAssetManager, FlixelFile)]. It is created before anything is
/// loaded, so game code can hold on to it right away, and it keeps the finished content once [#finish] fills it in.
/// When the asset is unloaded, [#unload(FlixelAsset)] frees that content again.
///
/// A loader for a custom text-based config extension:
///
/// ```java
/// Flixel.assets.registerLoader(".cfg", new FlixelAssetLoader<FlixelDefaultAsset<String>, String>() {
///   @Override
///   public FlixelDefaultAsset<String> createHandle(FlixelAssetManager assets, FlixelFile file) {
///     return new FlixelDefaultAsset<>(assets, file);
///   }
///   @Override
///   public String load(FlixelLoadContext ctx, FlixelFile file) {
///     return file.readString(); // Worker thread: read and parse only.
///   }
///   @Override
///   public void finish(FlixelLoadContext ctx, FlixelDefaultAsset<String> handle, String data) {
///     handle.set(data); // Main thread: hand the content to the handle.
///   }
/// });
/// ```
///
/// The framework registers loaders for images (`.png`, `.jpg`, `.jpeg`, `.bmp`, `.tga`), audio (`.mp3`, `.ogg`,
/// `.wav`, `.flac`), and text (`.txt`, `.xml`, `.json`) by default. Platforms that support compressed textures
/// (Android) also register one for `.ktx2`.
///
/// @param <H> The handle type game code receives from [FlixelAssetManager#get(FlixelFile)], such as `FlixelGraphic`.
/// @param <D> The data [#load] produces and [#finish] consumes, such as decoded pixels.
public interface FlixelAssetLoader<H extends FlixelAsset<?>, D> {

  /// Creates the empty handle for `file`.
  ///
  /// Handles are created once per file and cached by the manager. A new handle holds no content yet; [#finish]
  /// fills it in once the asset has loaded.
  ///
  /// @param assets The owning asset manager.
  /// @param file The requested file. A custom handle should return it from [FlixelAsset#getFile()].
  /// @return A new handle; never `null`.
  @NotNull
  H createHandle(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file);

  /// Stage one: reads and parses the file into plain data.
  ///
  /// On platforms with threads this may run on a worker thread. Do not touch the GPU or any main-thread-only system
  /// here; decode into CPU-side data (byte arrays, strings, decoded images) and let [#finish] do main-thread work.
  ///
  /// @param ctx Describes the asset being loaded.
  /// @param file The file to read, which is [FlixelLoadContext#getSourceFile()].
  /// @return The parsed data; never `null`.
  /// @throws Exception If reading or parsing fails. The asset is then left without content.
  @NotNull
  D load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) throws Exception;

  /// Stage two: turns the data from [#load] into the handle's finished content, on the main thread.
  ///
  /// @param ctx Describes the asset being loaded.
  /// @param handle The handle to fill in, created earlier by [#createHandle].
  /// @param data The data [#load] produced.
  /// @throws Exception If finishing fails. The asset is then left without content.
  void finish(@NotNull FlixelLoadContext ctx, @NotNull H handle, @NotNull D data) throws Exception;

  /// Returns how much this asset counts toward loading progress, compared to other assets.
  ///
  /// The manager calls this on the main thread when the load is queued. The default is the file's size in bytes (at
  /// least `1`), so a long song moves a loading bar further than a small text file. Override it when the size is a poor
  /// measure of the work, for example when decoding takes far longer than reading.
  ///
  /// @param ctx Describes the asset being queued.
  /// @param file The resolved file that will be read.
  /// @return A positive weight.
  default long estimateWeight(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
    return Math.max(1L, file.length());
  }

  /// Frees the content of `handle` when its asset is unloaded.
  ///
  /// The default destroys the handle when it is [FlixelDestroyable], which is how the built-in handles release their
  /// textures and buffers. Override it when a custom handle needs something else.
  ///
  /// @param handle The handle being unloaded.
  default void unload(@NotNull H handle) {
    if (handle instanceof FlixelDestroyable destroyable) {
      destroyable.destroy();
    }
  }
}
