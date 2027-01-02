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
package org.flixelgdx.backend.html5.asset;

import org.flixelgdx.Flixel;
import org.flixelgdx.asset.FlixelAssetLoader;
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.asset.FlixelLoadContext;
import org.flixelgdx.backend.html5.file.FlixelHtml5File;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.graphics.FlixelGraphic;
import org.flixelgdx.graphics.FlixelImage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int8Array;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/// The web asset manager: the shared [FlixelAssetManager] pipeline, with images decoded asynchronously by the browser.
///
/// Browsers cannot decode images synchronously: `createImageBitmap` is always asynchronous, and there is no way to block
/// the JS main thread while a Promise resolves. So on web, an image load has one extra step before the usual two stages:
///
/// 1. When an image load is submitted, it either starts a decode Promise right away (if a decode slot is free), after a
///    `fetch` for files that are not in memory yet, or waits in a queue. At most {@value #MAX_CONCURRENT_DECODES}
///    fetch-and-decode operations run at the same time, keeping peak memory proportional to the slot count rather than
///    to the number of images queued at once.
/// 1. Each [#update(int)] polls the active decodes. When the browser signals that an image's Promise resolved (by
///    populating `window.__flixelDecodedImages`), stage one runs inline and reads the decoded pixels, the freed slot
///    goes to the next waiting image, and the shared pipeline finishes the image as usual. A failed fetch or decode ends
///    the load as failed.
///
/// Non-image assets (audio, text) run stage one inline, exactly like the shared pipeline does on any single-threaded
/// platform.
///
/// **Restriction: images cannot be waited for on web.** Blocking calls such as [#finishLoading()] and
/// [#finishLoadingAsset(FlixelFile)] throw [UnsupportedOperationException] while images are still being decoded, because
/// blocking the JS thread prevents the decode Promises from ever resolving. Use [#update()] in a loading-state game loop
/// instead, and always preload images through [#queue(FlixelFile)] and [#update()].
///
/// The decoded pixels are stored behind a `FLXI` header in `window.__flixelDecodedImages`, the same compact format the
/// web graphics backend unpacks through `Flixel.graphics.decodeImage(...)`. This keeps the pixel extraction path in one
/// place and means the only web-specific code is the Promise-polling loop in [#update(int)].
public class FlixelHtml5AssetManager extends FlixelAssetManager {

  /// Maximum number of fetch-and-decode operations that may run concurrently in the browser.
  private static final int MAX_CONCURRENT_DECODES = 6;

  private static final String[] IMAGE_EXTENSIONS = { ".png", ".jpg", ".jpeg", ".bmp", ".tga" };

  /// Image loads whose fetch-and-decode Promise is in flight.
  @NotNull
  private final FlixelArray<PendingLoad> activeDecodes = new FlixelArray<>();

  /// Image loads waiting for a decode slot to open, in the order they were submitted.
  @NotNull
  private final FlixelArray<PendingLoad> waitingDecodes = new FlixelArray<>();

  /// Creates the manager and replaces the default image loaders with web-aware ones that read pre-decoded pixels from
  /// the browser's decode cache rather than decoding them inline.
  public FlixelHtml5AssetManager() {
    WebImageLoader loader = new WebImageLoader();
    for (String ext : IMAGE_EXTENSIONS) {
      registerLoader(ext, loader);
    }
  }

  /// Advances the loading pipeline, first collecting images the browser has finished decoding.
  ///
  /// A decoded image runs stage one inline and its slot goes to the next waiting image. Then the shared pipeline
  /// finishes every load that is done.
  ///
  /// The budget limits only the finishing work, as in the shared pipeline; polling the decodes always happens.
  ///
  /// @param millis The most time to spend finishing assets in this call, in milliseconds.
  /// @return `true` when all queued loading, including image decodes, is finished.
  @Override
  public boolean update(int millis) {
    int i = 0;
    while (i < activeDecodes.getSize()) {
      PendingLoad task = activeDecodes.get(i);
      String key = task.getSourceFile().getKey();
      if (isImageDecodeReady(key)) {
        activeDecodes.removeIndex(i);
        task.run();
      } else if (isImageDecodeFailed(key)) {
        activeDecodes.removeIndex(i);
        failDecode(task);
      } else {
        i++;
      }
    }
    fillDecodeSlots();
    return super.update(millis);
  }

  /// Starts image loads in the browser and runs every other load inline.
  ///
  /// @param task The queued load to execute.
  @Override
  protected void submitLoad(@NotNull PendingLoad task) {
    if (!isImageExtension(task.getSourceFile().getPath())) {
      super.submitLoad(task);
      return;
    }
    waitingDecodes.add(task);
    fillDecodeSlots();
  }

  /// Throws, because the browser cannot make progress on image decodes while the JS thread waits.
  ///
  /// When no image is decoding there is nothing to wait for, since every other load runs inline.
  ///
  /// @throws UnsupportedOperationException if images are still being decoded.
  @Override
  protected void waitForLoads() {
    if (!activeDecodes.isEmpty() || !waitingDecodes.isEmpty()) {
      throw new UnsupportedOperationException(
          "Cannot wait for images on web while they are still being decoded: blocking the JS thread prevents decode "
              + "Promises from resolving. Use Flixel.assets.update() in a loading-state game loop instead.");
    }
  }

  /// Forgets a dropped image load and frees any pixels the browser already decoded for it.
  ///
  /// @param task The dropped load.
  @Override
  protected void cancelLoad(@NotNull PendingLoad task) {
    if (activeDecodes.removeValue(task, true) || waitingDecodes.removeValue(task, true)) {
      freeDecodedImageJs(task.getSourceFile().getKey());
      fillDecodeSlots();
    }
  }

  /// Moves waiting image loads into free decode slots and starts their decodes.
  private void fillDecodeSlots() {
    while (activeDecodes.getSize() < MAX_CONCURRENT_DECODES && !waitingDecodes.isEmpty()) {
      PendingLoad next = waitingDecodes.removeIndex(0);
      activeDecodes.add(next);
      startImageDecode(next.getSourceFile());
    }
  }

  /// Ends an image load whose fetch or decode failed in the browser.
  private static void failDecode(@NotNull PendingLoad task) {
    String key = task.getSourceFile().getKey();
    freeDecodedImageJs(key);
    task.fail(new IllegalStateException("Image '" + key + "' could not be loaded or decoded."));
  }

  private static boolean isImageExtension(@NotNull String path) {
    int dot = path.lastIndexOf('.');
    if (dot < 0) {
      return false;
    }
    String ext = path.substring(dot).toLowerCase();
    for (String imageExt : IMAGE_EXTENSIONS) {
      if (imageExt.equals(ext)) {
        return true;
      }
    }
    return false;
  }

  /// Starts decoding an image in the browser.
  ///
  /// Files the browser has a URL for (bundled assets and absolute URLs) are downloaded first. They are not preloaded
  /// into `window.__flixelAssets`, to avoid enormous up-front memory consumption. Every other file, such as one inside a
  /// zip archive or in browser storage, already has its bytes in memory, so those are decoded directly.
  ///
  /// Either way the exact decoder of [FlixelHtml5ImageBytes] is used, with the MIME type taken from the file extension
  /// (so the server's `Content-Type` header does not matter). The decoded RGBA pixels are stored as a compact
  /// FLXI-encoded `Uint8Array` in `window.__flixelDecodedImages`, under the file's key.
  ///
  /// [#isImageDecodeReady(String)] polls that map, and [WebImageLoader] reads the encoded result from it once the
  /// Promise has resolved.
  ///
  /// @param file The image file to decode.
  private static void startImageDecode(@NotNull FlixelFile file) {
    FlixelHtml5ImageBytes.install();
    String url = file instanceof FlixelHtml5File web ? web.getUrl() : null;
    Int8Array bytes = url == null ? Int8Array.copyFromJavaArray(file.readBytes()) : null;
    startImageDecodeJs(file.getKey(), file.getPath(), url, bytes);
  }

  @JSBody(params = { "key", "path", "url", "bytes" }, script = """
      if (!window.__flixelDecodedImages) { window.__flixelDecodedImages = {}; }
      var exts = { 'png': 'image/png', 'jpg': 'image/jpeg', 'jpeg': 'image/jpeg',
                   'bmp': 'image/bmp', 'tga': 'image/x-tga' };
      var ext = path.split('.').pop().toLowerCase();
      var mime = exts[ext] || 'image/png';
      var source = url == null
        ? Promise.resolve(bytes)
        : fetch(url).then(function(res) {
            if (!res.ok) { throw new Error('HTTP ' + res.status); }
            return res.arrayBuffer();
          });
      source
        .then(function(data) {
          if (!data.byteLength) { throw new Error('The file is missing or empty'); }
          return window.__flixelDecodeImage(data, mime);
        })
        .then(function(out) {
          window.__flixelDecodedImages[key] = out;
        })
        .catch(function(e) {
          console.error('[FlixelGDX] Failed to load or decode image "' + key + '":', e && e.message ? e.message : e);
          window.__flixelDecodedImages[key] = null;
        });
      """)
  private static native void startImageDecodeJs(String key, String path, @Nullable String url,
      @Nullable Int8Array bytes);

  /// Returns whether the browser has finished decoding the image at `key`.
  ///
  /// @param key The key of the image file to check.
  /// @return `true` if the FLXI-encoded pixels are ready in `window.__flixelDecodedImages`.
  @JSBody(params = "key", script = """
      return !!(window.__flixelDecodedImages && window.__flixelDecodedImages[key]);
      """)
  private static native boolean isImageDecodeReady(String key);

  /// Returns whether the decode attempt for `key` has failed.
  ///
  /// A `null` sentinel is written to `window.__flixelDecodedImages[key]` by the `startImageDecodeJs` catch block when a
  /// fetch or bitmap decode error occurs. This distinguishes a failed decode (key present, value `null`) from a decode
  /// still in flight (key absent).
  ///
  /// @param key The key of the image file to check.
  /// @return `true` if the decode failed and the image should be skipped.
  @JSBody(params = "key", script = """
      return !!(window.__flixelDecodedImages && window.__flixelDecodedImages[key] === null);
      """)
  private static native boolean isImageDecodeFailed(String key);

  /// Returns the FLXI-encoded pixel bytes for a decoded image.
  ///
  /// @param key The key of the image file.
  /// @return The FLXI bytes, or `null` if the decode has not completed.
  @JSBody(params = "key", script = """
      var d = window.__flixelDecodedImages && window.__flixelDecodedImages[key];
      return d ? new Int8Array(d.buffer, d.byteOffset, d.byteLength) : null;
      """)
  private static native Int8Array getDecodedImageBytes(String key);

  /// Removes the FLXI-encoded pixel bytes for the image at `key` from the browser's decode cache, releasing the
  /// CPU-side memory. Call this after the pixels have been uploaded to the GPU.
  ///
  /// @param key The key of the image file to free.
  @JSBody(params = "key", script = "if (window.__flixelDecodedImages) { delete window.__flixelDecodedImages[key]; }")
  private static native void freeDecodedImageJs(String key);

  /// Returns the number of image decodes currently running in the browser.
  ///
  /// @return The number of active decodes, at most {@value #MAX_CONCURRENT_DECODES}.
  public int getActiveDecodeCount() {
    return activeDecodes.getSize();
  }

  /// Returns the number of image loads waiting for a free decode slot.
  ///
  /// @return The number of waiting decodes.
  public int getWaitingDecodeCount() {
    return waitingDecodes.getSize();
  }

  /// Loads images on web by reading pre-decoded FLXI pixels from the browser decode cache.
  ///
  /// [FlixelHtml5AssetManager] only runs this loader's stage one after the image's decode Promise has resolved and the
  /// FLXI-encoded result is stored in `window.__flixelDecodedImages`. Stage two uploads the pixels and frees the
  /// CPU-side copy.
  private static final class WebImageLoader implements FlixelAssetLoader<FlixelGraphic, FlixelImage> {

    @NotNull
    @Override
    public FlixelGraphic createHandle(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
      return new FlixelGraphic(assets, file);
    }

    @NotNull
    @Override
    public FlixelImage load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
      String key = file.getKey();
      Int8Array flxiBytes = getDecodedImageBytes(key);
      if (flxiBytes == null) {
        throw new UnsupportedOperationException(
            "Image '" + key + "' has not been decoded yet. On web, images must be loaded through "
                + "Flixel.assets.queue() and Flixel.assets.update(), not through blocking load calls.");
      }
      byte[] bytes = flxiBytes.copyToJavaArray();
      ByteBuffer encoded = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder());
      FlixelImage image = Flixel.graphics.decodeImage(encoded);
      if (image == null) {
        throw new IllegalStateException("Failed to unpack decoded image: '" + key + "'.");
      }
      return image;
    }

    @Override
    public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelGraphic handle, @NotNull FlixelImage data) {
      handle.setTexture(Flixel.graphics.createTexture(data));
      // The pixels are now on the GPU, so the CPU-side FLXI bytes are no longer needed.
      freeDecodedImageJs(ctx.getSourceFile().getKey());
    }
  }
}
