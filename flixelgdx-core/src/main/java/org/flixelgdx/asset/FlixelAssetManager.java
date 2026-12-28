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
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelMap;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.functional.FlixelDestroyable;
import org.flixelgdx.graphics.FlixelGraphic;
import org.flixelgdx.graphics.FlixelImage;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.util.FlixelString;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/// The asset manager every platform builds on, reached through [Flixel#assets].
///
/// This class holds the whole loading pipeline: the loader registry, one handle per asset path, reference counting, and
/// compressed-texture path resolution. Each platform extends it and only changes how work is scheduled. The desktop and
/// Android managers run stage one of each load on worker threads, the web manager waits for the browser to decode
/// images, and [FlixelNoopAssetManager] stands in before any backend starts. Everything else is shared, so a load
/// behaves the same way everywhere.
///
/// Assets are **lazy by design**: once loaded, an asset stays in memory until [#unload(String)] is called explicitly.
/// There is no automatic eviction on state switches. This keeps the lifecycle simple and predictable; you decide when
/// memory is freed.
///
/// **Basic workflow:**
///
/// ```java
/// // Loading state: queue assets.
/// Flixel.assets.queue("player.png");
/// Flixel.assets.queue("music/bg.mp3");
/// // Each frame until done.
/// Flixel.assets.update();
/// // Game state: get and retain a handle.
/// FlixelAsset<FlixelGraphic> graphic = Flixel.assets.get("player.png");
/// graphic.retain();
/// // Use the content.
/// sprite.loadGraphic(graphic.get());
/// // Release when done (for example, in destroy()).
/// graphic.release();
/// // Explicitly free the asset when no one needs it anymore.
/// Flixel.assets.unload("player.png");
/// ```
///
/// [#queue(String)] infers the asset type from the file extension using the loader registry ([#registerLoader]). On
/// platforms that support multithreading, queued assets load asynchronously on worker threads and finish (for example,
/// upload to the GPU) during [#update()] on the main thread. The finished content lives on the handle itself, so there
/// is exactly one place to look for an asset: the handle [#get(String)] returns.
///
/// Path keys are normalized (collapsed slashes, unified separators) through
/// [FlixelAssetPaths#normalizeAssetPath(String)], so duplicate slashes or backslashes do not cause mismatches on web
/// builds or other backends where paths are compared literally.
///
/// **Files, not strings.** Every read goes through the [Flixel#files] seam: the manager turns each path into a
/// [FlixelFile] with its file resolver (by default, `Flixel.files.internal(path)`). Games that must also run from inside
/// a packaged JAR should install a resolver that switches the root type, which is slightly more to write but keeps every
/// asset read consistent and safe:
///
/// ```java
/// // In your launcher, before the game starts:
/// Flixel.assets.setFileResolver(path -> {
///   FlixelFile onDisk = Flixel.files.internal(path);
///   return onDisk.exists() ? onDisk : Flixel.files.classpath(path);
/// });
/// ```
///
/// Default loaders registered by the constructor:
///
/// - Images (`.png`, `.jpg`, `.jpeg`, `.bmp`, `.tga`) decode on the worker and upload on the main thread, producing
///   [FlixelGraphic] handles.
/// - Text (`.txt`, `.xml`, `.json`) loads as [String] inside [FlixelDefaultAsset] handles.
///
/// Audio extensions are registered by the sound system once a sound factory is installed.
///
/// **Knowing what happened.** Every asset has a [FlixelAssetState] you can read with [#getState(String)]. A load that
/// fails is logged and marked [FlixelAssetState#FAILED]; [#getError(String)] returns the reason, and the asset stays
/// failed (asking its handle for content throws) until you queue it again:
///
/// ```java
/// if (Flixel.assets.update()) {
///   if (Flixel.assets.getFailedCount() > 0) {
///     Flixel.assets.getErrors(errors); // Show these on an error screen.
///   } else {
///     Flixel.switchState(PlayState::new);
///   }
/// }
/// ```
///
/// **Extending it.** A platform subclass overrides [#submitLoad(PendingLoad)] to run stage one of each load somewhere
/// else (such as a worker thread), [#waitForLoads()] to pause while blocking calls wait for that work, and
/// [#cancelLoad(PendingLoad)] to drop work for an asset that was unloaded before it finished.
public abstract class FlixelAssetManager implements FlixelManager {

  private static final String[] TEXTURE_EXTENSIONS = { ".png", ".jpg", ".jpeg", ".bmp", ".tga" };

  /// Created on first use, so loading this class never touches [Flixel] while it is still initializing.
  @Nullable
  private static FlixelLogger log;

  @NotNull
  private final FlixelMap<String, Entry> entries = new FlixelMap<>();

  @NotNull
  private final FlixelMap<String, FlixelAssetLoader<?, ?>> loaders = new FlixelMap<>();

  @NotNull
  private final FlixelMap<String, String> texturePathCache = new FlixelMap<>();

  @NotNull
  private final FlixelArray<PendingLoad> pending = new FlixelArray<>();

  @Nullable
  private FlixelAssetFileResolver fileResolver;

  private int syntheticCounter;
  private int queuedThisBatch;
  private int finishedThisBatch;

  private boolean compressedTextures;

  /// Creates a manager with the default image and text loaders registered.
  protected FlixelAssetManager() {
    ImageLoader imageLoader = new ImageLoader();
    for (String ext : TEXTURE_EXTENSIONS) {
      registerLoader(ext, imageLoader);
    }
    TextLoader textLoader = new TextLoader();
    registerLoader(".txt", textLoader);
    registerLoader(".xml", textLoader);
    registerLoader(".json", textLoader);
  }

  /// Queues an asset for loading, using the file extension to select a loader from the registry.
  ///
  /// Call [#update()] each frame (or [#finishLoading()] to block) until loading completes, then retrieve the handle with
  /// [#get(String)]. Queuing a path that is already loaded or already queued does nothing, and queuing a path whose load
  /// [failed][FlixelAssetState#FAILED] retries it.
  ///
  /// @param path Asset path (for example, `"images/player.png"`).
  /// @throws IllegalArgumentException if the path has no extension or no loader is registered for it.
  public void queue(@NotNull String path) {
    Entry entry = entryFor(FlixelAssetPaths.normalizeAssetPath(path));
    if (entry.loader != null && entry.load == null && !entry.handle.isLoaded()) {
      startLoad(entry);
    }
  }

  /// Returns the [FlixelAsset] handle for `path`, creating it if it does not exist.
  ///
  /// The handle's content is filled in once loading completes. Its [FlixelAsset#get()] (or the handle's own content
  /// getter, such as `FlixelGraphic.getTexture()`) loads the asset synchronously when it is not loaded yet, so call
  /// [#queue(String)] in a loading state first to avoid mid-frame stalls.
  ///
  /// Multiple calls with the same path return the same cached handle. Call [FlixelAsset#retain()] when you take
  /// ownership and [FlixelAsset#release()] when done, so the manager can track which assets are still in use.
  ///
  /// The return type is inferred from the loader registered for the path's extension. The cast is unchecked internally;
  /// passing the wrong type variable at the call site produces a [ClassCastException] at runtime when the inferred type
  /// does not match.
  ///
  /// @param path Asset path.
  /// @param <T> Expected content type (for example, `FlixelGraphic`).
  /// @return The cached or newly created handle; never `null`.
  /// @throws IllegalArgumentException if no loader is registered for the path's extension.
  @NotNull
  @SuppressWarnings("unchecked")
  public <T> FlixelAsset<T> get(@NotNull String path) {
    return (FlixelAsset<T>) entryFor(FlixelAssetPaths.normalizeAssetPath(path)).handle;
  }

  /// Returns the cached [FlixelAsset] handle for `path` without creating one.
  ///
  /// Use this for read-only checks, for example to see if a shared resource is already registered before creating it. It
  /// does not change the reference count.
  ///
  /// @param path Asset path.
  /// @return The cached handle, or `null` if none exists.
  @Nullable
  public FlixelAsset<?> peek(@NotNull String path) {
    Entry entry = entries.get(FlixelAssetPaths.normalizeAssetPath(path));
    return entry != null ? entry.handle : null;
  }

  /// Registers a loader for a file extension, replacing any loader already registered for it.
  ///
  /// Example, adding a custom config extension that loads text:
  ///
  /// ```java
  /// Flixel.assets.registerLoader(".cfg", myConfigLoader);
  /// ```
  ///
  /// Handles that already exist keep the loader they were created with.
  ///
  /// @param extension File extension with or without a leading dot (for example, `".png"` or `"png"`).
  /// @param loader Creates handles for paths with this extension and loads their content.
  public void registerLoader(@NotNull String extension, @NotNull FlixelAssetLoader<?, ?> loader) {
    loaders.put(normalizeExtension(extension), loader);
  }

  /// Removes a previously registered loader for the given extension.
  ///
  /// @param extension Same form as [#registerLoader].
  public void unregisterLoader(@NotNull String extension) {
    loaders.remove(normalizeExtension(extension));
  }

  /// Registers a caller-constructed asset handle directly with the manager cache.
  ///
  /// Use this for assets created outside the normal loading pipeline, such as a texture built from a [FlixelImage]. The
  /// handle is keyed by [FlixelAsset#getPath()]. If a handle is already registered under that key, it is replaced. The
  /// manager never loads anything for a registered handle; unloading it destroys the handle when it is
  /// [FlixelDestroyable].
  ///
  /// @param asset The handle to register. Use [#allocateSyntheticKey()] when no natural path exists.
  public void register(@NotNull FlixelAsset<?> asset) {
    String key = asset.getPath();
    Entry previous = entries.get(key);
    if (previous != null && previous.load != null) {
      dropLoad(previous.load);
    }
    entries.put(key, new Entry(key, asset, null));
  }

  /// Allocates a unique synthetic key for caller-created assets that have no natural path.
  ///
  /// Use it with [#register(FlixelAsset)].
  ///
  /// @return A unique key string; never `null`.
  @NotNull
  public String allocateSyntheticKey() {
    return "flixel://synthetic/" + (syntheticCounter++);
  }

  /// Advances the loading pipeline: finishes assets whose background work completed (uploading textures, caching
  /// decoded audio) and, on single-threaded platforms, loads the next queued asset.
  ///
  /// Call it once per frame in a loading state.
  ///
  /// @return `true` when all queued loading is finished.
  public boolean update() {
    return update(Integer.MAX_VALUE);
  }

  /// Advances the loading pipeline for up to `millis` milliseconds.
  ///
  /// @param millis Maximum time to spend updating.
  /// @return `true` when all queued loading is finished.
  public boolean update(int millis) {
    long deadline = System.currentTimeMillis() + millis;
    int i = 0;
    while (i < pending.getSize()) {
      PendingLoad task = pending.get(i);
      if (!task.done) {
        i++;
        continue;
      }
      pending.removeIndex(i);
      finishTask(task);
      if (System.currentTimeMillis() >= deadline) {
        break;
      }
    }
    boolean finished = pending.isEmpty();
    if (finished) {
      queuedThisBatch = 0;
      finishedThisBatch = 0;
    }
    return finished;
  }

  /// Returns overall loading progress for the current batch, in `[0, 1]`.
  ///
  /// @return Progress fraction.
  public float getProgress() {
    if (queuedThisBatch == 0) {
      return 1f;
    }
    return Math.min(1f, finishedThisBatch / (float) queuedThisBatch);
  }

  /// Fills `out` with every [FlixelAsset] handle currently tracked in the manager cache, clearing any previous contents
  /// first.
  ///
  /// The order of handles is unspecified. Typical uses are iterating loaded assets to selectively unload them, or
  /// building a diagnostic view. Pass the same [FlixelArray] instance across calls to avoid allocating a new one each
  /// time.
  ///
  /// ```java
  /// FlixelArray<FlixelAsset<?>> assets = new FlixelArray<>();
  /// Flixel.assets.getAssets(assets);
  /// for (int i = 0; i < assets.getSize(); i++) {
  ///   FlixelAsset<?> asset = assets.get(i);
  ///   if (asset.getRefCount() == 0) {
  ///     Flixel.assets.unload(asset.getPath());
  ///   }
  /// }
  /// ```
  ///
  /// @param out The array to fill; cleared before populating.
  public void getAssets(@NotNull FlixelArray<FlixelAsset<?>> out) {
    out.clear();
    for (FlixelMap.Entry<String, Entry> entry : entries.entries()) {
      out.add(entry.value.handle);
    }
  }

  /// Returns whether the asset at `path` is ready, meaning its content is available without blocking.
  ///
  /// @param path Asset path.
  /// @return `true` if the asset is loaded and available.
  public boolean isLoaded(@NotNull String path) {
    Entry entry = entries.get(FlixelAssetPaths.normalizeAssetPath(path));
    return entry != null && entry.handle.isLoaded();
  }

  /// Blocks until all queued assets finish loading.
  public void finishLoading() {
    while (!update()) {
      waitForLoads();
    }
  }

  /// Blocks until the asset at `path` finishes loading, queuing it first when it is not queued yet.
  ///
  /// This is the synchronous path handles use when their content is asked for before it has loaded. It stalls the frame
  /// for as long as the load takes, so prefer [#queue(String)] plus [#update()] in a loading state. Other queued assets
  /// are left queued.
  ///
  /// An asset that already [failed][FlixelAssetState#FAILED] is not retried here; queue it again with
  /// [#queue(String)] to retry it.
  ///
  /// @param path Asset path.
  /// @throws IllegalArgumentException if the path has no extension or no loader is registered for it.
  /// @throws IllegalStateException if the asset fails to load, or already failed; its cause is the original error.
  public void finishLoadingAsset(@NotNull String path) {
    Entry entry = entryFor(FlixelAssetPaths.normalizeAssetPath(path));
    throwIfFailed(entry);
    if (entry.loader == null || entry.handle.isLoaded()) {
      return;
    }
    if (entry.load == null) {
      startLoad(entry);
    }
    PendingLoad task = entry.load;
    while (task != null && entry.load == task) {
      if (task.done) {
        pending.removeValue(task, true);
        finishTask(task);
      } else {
        waitForLoads();
      }
    }
    throwIfFailed(entry);
  }

  /// Returns where the asset at `path` is in its loading lifecycle.
  ///
  /// @param path Asset path.
  /// @return The asset's state; [FlixelAssetState#NONE] when the manager does not know the path.
  @NotNull
  public FlixelAssetState getState(@NotNull String path) {
    Entry entry = entries.get(FlixelAssetPaths.normalizeAssetPath(path));
    if (entry == null) {
      return FlixelAssetState.NONE;
    }
    if (entry.error != null) {
      return FlixelAssetState.FAILED;
    }
    if (entry.handle.isLoaded()) {
      return FlixelAssetState.LOADED;
    }
    PendingLoad task = entry.load;
    if (task == null) {
      return FlixelAssetState.IDLE;
    }
    return task.started ? FlixelAssetState.LOADING : FlixelAssetState.QUEUED;
  }

  /// Returns why the asset at `path` failed to load.
  ///
  /// @param path Asset path.
  /// @return The error, or `null` when the asset has not failed (or the manager does not know the path).
  @Nullable
  public FlixelAssetError getError(@NotNull String path) {
    Entry entry = entries.get(FlixelAssetPaths.normalizeAssetPath(path));
    return entry != null ? entry.error : null;
  }

  /// Returns how many tracked assets are currently [failed][FlixelAssetState#FAILED].
  ///
  /// Check it once [#update()] returns `true` to tell a finished batch apart from a broken one.
  ///
  /// @return The number of failed assets.
  public int getFailedCount() {
    int count = 0;
    for (FlixelMap.Entry<String, Entry> entry : entries.entries()) {
      if (entry.value.error != null) {
        count++;
      }
    }
    return count;
  }

  /// Fills `out` with the error of every currently failed asset, clearing any previous contents first.
  ///
  /// Pass the same [FlixelArray] instance across calls to avoid allocating a new one each time.
  ///
  /// @param out The array to fill; cleared before populating.
  public void getErrors(@NotNull FlixelArray<FlixelAssetError> out) {
    out.clear();
    for (FlixelMap.Entry<String, Entry> entry : entries.entries()) {
      FlixelAssetError error = entry.value.error;
      if (error != null) {
        out.add(error);
      }
    }
  }

  /// Unloads the asset at `path`, removing its handle from the cache and destroying the content it holds.
  ///
  /// A texture's GPU memory is released right away, including in the browser, instead of waiting for garbage collection.
  /// A load still in flight for the asset is dropped. If the asset's reference count is still above zero, a warning is
  /// logged and the unload still proceeds; code still holding the handle afterward gets an [IllegalStateException] when
  /// it asks for the content.
  ///
  /// @param path Asset key to unload.
  public void unload(@NotNull String path) {
    String key = FlixelAssetPaths.normalizeAssetPath(path);
    Entry entry = entries.remove(key);
    if (entry == null) {
      return;
    }
    int refs = entry.handle.getRefCount();
    if (refs > 0) {
      log().warn("Unloading '{}' while it still has {} active reference(s).", key, refs);
    }
    evict(entry);
  }

  /// Returns multi-line diagnostics: every cached handle with its path, state, reference count, and whether its content
  /// is loaded.
  ///
  /// @return Diagnostic string; never `null`.
  @NotNull
  public String getDiagnostics() {
    FlixelString out = new FlixelString(256);
    out.concat("Assets tracked: ").concat(entries.getSize()).concat('\n');
    for (FlixelMap.Entry<String, Entry> entry : entries.entries()) {
      FlixelAsset<?> handle = entry.value.handle;
      out.concat("  ").concat(entry.key)
          .concat(" state=").concat(getState(entry.key).name())
          .concat(" refs=").concat(handle.getRefCount())
          .concat(" loaded=").concat(handle.isLoaded())
          .concat('\n');
    }
    return out.toString();
  }

  /// Unloads and removes all cached asset handles, regardless of their reference counts.
  public void clear() {
    for (FlixelMap.Entry<String, Entry> entry : entries.entries()) {
      evict(entry.value);
    }
    entries.clear();
    for (int i = 0; i < pending.getSize(); i++) {
      cancelLoad(pending.get(i));
    }
    pending.clear();
    queuedThisBatch = 0;
    finishedThisBatch = 0;
  }

  /// Turns on compressed texture support when the game starts.
  ///
  /// This waits for the game's creation (rather than happening earlier) since compressed-texture support depends on the
  /// graphics backend, which is only guaranteed to be running by then.
  @Override
  public void create() {
    setCompressedTexturesEnabled(true);
  }

  /// Destroys every loaded asset when the game closes.
  @Override
  public void destroy() {
    clear();
    texturePathCache.clear();
  }

  @Override
  public int getOrder() {
    return ORDER_ASSETS;
  }

  @NotNull
  @Override
  public String getName() {
    return "flixel.assets";
  }

  /// Turns an asset path into the [FlixelFile] it will be read from, using the installed file resolver.
  ///
  /// @param path Normalized asset path.
  /// @return The file to read; never `null`, though it may not [exist][FlixelFile#exists()].
  @NotNull
  public FlixelFile resolveFile(@NotNull String path) {
    FlixelAssetFileResolver resolver = fileResolver;
    if (resolver != null) {
      return resolver.resolve(path);
    }
    return Flixel.files.internal(path);
  }

  /// Resolves `path` to the file actually loaded for a texture request, returning a `.ktx2` sibling instead of `path`
  /// when compressed textures are enabled and that sibling exists.
  ///
  /// Every part of the framework that needs to know whether a texture path has a compressed variant goes through this
  /// method rather than re-implementing the check, so the compressed or plain decision is made in exactly one place.
  /// Results are cached, since a path's compressed-sibling status never changes at runtime.
  ///
  /// @param path Normalized asset path.
  /// @return The path to load for this texture.
  /// @see #setCompressedTexturesEnabled(boolean)
  @NotNull
  public String resolveTexturePath(@NotNull String path) {
    String key = FlixelAssetPaths.normalizeAssetPath(path);
    if (!compressedTextures) {
      return key;
    }
    String cached = texturePathCache.get(key);
    if (cached != null) {
      return cached;
    }
    String resolved = key;
    int dot = key.lastIndexOf('.');
    if (dot > 0 && isTextureExtension(key.substring(dot))) {
      String sibling = key.substring(0, dot) + ".ktx2";
      if (loaders.containsKey(".ktx2") && resolveFile(sibling).exists()) {
        resolved = sibling;
      }
    }
    texturePathCache.put(key, resolved);
    return resolved;
  }

  /// Turns transparent `.ktx2` sibling substitution on or off.
  ///
  /// It is turned on when the game starts (see [#create()]), and only has an effect once a loader is registered for
  /// `.ktx2`.
  ///
  /// @param enabled `true` to look for `.ktx2` siblings next to texture paths.
  public void setCompressedTexturesEnabled(boolean enabled) {
    if (compressedTextures != enabled) {
      texturePathCache.clear();
    }
    compressedTextures = enabled;
  }

  /// Runs stage one of a queued load.
  ///
  /// The default runs it inline, which suits single-threaded platforms. Subclasses with threads override this to hand
  /// [PendingLoad#run()] to a worker. Whoever runs the load must eventually call either [PendingLoad#run()] or
  /// [PendingLoad#fail(Throwable)], or the asset never finishes.
  ///
  /// @param task The queued load to execute.
  protected void submitLoad(@NotNull PendingLoad task) {
    task.run();
  }

  /// Waits briefly for background loads to progress while blocking in [#finishLoading()] or
  /// [#finishLoadingAsset(String)].
  ///
  /// The default does nothing, because loads run inline. Threaded subclasses override this to yield or sleep, and
  /// platforms that cannot wait at all (such as the web) throw instead.
  protected void waitForLoads() {}

  /// Called when a load that was handed to [#submitLoad(PendingLoad)] is dropped before it finished, because its asset
  /// was unloaded or the manager was cleared.
  ///
  /// The default does nothing. Subclasses that keep their own queue of work override this to forget the load. A dropped
  /// load may still run; its result is simply ignored.
  ///
  /// @param task The dropped load.
  protected void cancelLoad(@NotNull PendingLoad task) {}

  /// Returns the entry for `key`, creating it (and its empty handle) when it does not exist yet.
  @NotNull
  private Entry entryFor(@NotNull String key) {
    Entry entry = entries.get(key);
    if (entry == null) {
      FlixelAssetLoader<?, ?> loader = loaderFor(sourcePathFor(key));
      entry = new Entry(key, loader.createHandle(this, key), loader);
      entries.put(key, entry);
    }
    return entry;
  }

  /// Hands a new load for `entry` to the platform.
  private void startLoad(@NotNull Entry entry) {
    String source = sourcePathFor(entry.path);
    PendingLoad task = new PendingLoad(this, entry, source, resolveFile(source));
    entry.error = null;
    entry.load = task;
    pending.add(task);
    queuedThisBatch++;
    submitLoad(task);
  }

  /// Applies stage two of a completed load, filling in the handle's content.
  private void finishTask(@NotNull PendingLoad task) {
    finishedThisBatch++;
    Entry entry = task.entry;
    if (entry.load != task) {
      return;
    }
    entry.load = null;
    Throwable error = task.error;
    if (error != null) {
      fail(entry, error);
      return;
    }
    Object data = task.data;
    if (data == null) {
      fail(entry, new IllegalStateException("The loader returned no data for '" + entry.path + "'."));
      return;
    }
    try {
      finishContent(task, entry, data);
    } catch (Exception e) {
      fail(entry, e);
    }
  }

  /// Marks `entry` as failed and logs why.
  private void fail(@NotNull Entry entry, @NotNull Throwable cause) {
    entry.error = new FlixelAssetError(entry.path, null, cause);
    log().error("Failed to load asset '{}'.", entry.path, cause);
  }

  /// Calls the loader's typed `finish(...)` stage. The loader created the handle and produced the data, so their types
  /// always match the loader's own type parameters.
  @SuppressWarnings("unchecked")
  private void finishContent(@NotNull PendingLoad task, @NotNull Entry entry, @NotNull Object data) throws Exception {
    ((FlixelAssetLoader<FlixelAsset<?>, Object>) entry.loader).finish(task, entry.handle, data);
  }

  /// Frees whatever the entry's handle holds, and drops any load still in flight for it.
  @SuppressWarnings("unchecked")
  private void evict(@NotNull Entry entry) {
    if (entry.load != null) {
      dropLoad(entry.load);
    }
    FlixelAssetLoader<?, ?> loader = entry.loader;
    if (loader != null) {
      ((FlixelAssetLoader<FlixelAsset<?>, Object>) loader).unload(entry.handle);
    } else if (entry.handle instanceof FlixelDestroyable destroyable) {
      destroyable.destroy();
    }
  }

  /// Removes a load from the pending list and tells the platform it was dropped.
  private void dropLoad(@NotNull PendingLoad task) {
    task.entry.load = null;
    if (pending.removeValue(task, true)) {
      finishedThisBatch++;
    }
    cancelLoad(task);
  }

  /// Returns the path of the file actually read for `key`, which differs only for textures with a compressed sibling.
  @NotNull
  private String sourcePathFor(@NotNull String key) {
    return resolveTexturePath(key);
  }

  @NotNull
  private FlixelAssetLoader<?, ?> loaderFor(@NotNull String path) {
    int dot = path.lastIndexOf('.');
    if (dot < 0) {
      throw new IllegalArgumentException("Asset path '" + path + "' has no file extension.");
    }
    FlixelAssetLoader<?, ?> loader = loaders.get(path.substring(dot).toLowerCase());
    if (loader == null) {
      throw new IllegalArgumentException("No asset loader registered for '" + path + "'.");
    }
    return loader;
  }

  /// Throws the stored failure of `entry`, if it has one.
  private static void throwIfFailed(@NotNull Entry entry) {
    FlixelAssetError error = entry.error;
    if (error != null) {
      throw new IllegalStateException("Asset '" + entry.path + "' failed to load.", error.cause());
    }
  }

  @NotNull
  private static FlixelLogger log() {
    FlixelLogger current = log;
    if (current == null) {
      current = Flixel.log.tagged("Assets");
      log = current;
    }
    return current;
  }

  private static boolean isTextureExtension(@NotNull String extension) {
    String lower = extension.toLowerCase();
    for (String ext : TEXTURE_EXTENSIONS) {
      if (ext.equals(lower)) {
        return true;
      }
    }
    return false;
  }

  @NotNull
  private static String normalizeExtension(@NotNull String extension) {
    String ext = extension.toLowerCase();
    return ext.startsWith(".") ? ext : "." + ext;
  }

  /// Returns the number of assets currently tracked in the manager cache.
  ///
  /// A steadily climbing count across state switches often means assets are being loaded without a matching
  /// [FlixelAsset#release()] or [#unload(String)] call.
  ///
  /// @return Number of cached handles.
  public int getLoadedAssetCount() {
    return entries.getSize();
  }

  /// Installs the function that turns asset paths into [FlixelFile]s.
  ///
  /// The default resolver reads from `Flixel.files.internal(path)`. Games that also run packaged (from a JAR or similar)
  /// should install a helper that switches the root type when the on-disk file is missing; see the class documentation
  /// for an example.
  ///
  /// @param resolver The resolver to install, or `null` to restore the default.
  public void setFileResolver(@Nullable FlixelAssetFileResolver resolver) {
    fileResolver = resolver;
  }

  public boolean isCompressedTexturesEnabled() {
    return compressedTextures;
  }

  /// One load in flight: the asset it is for, the file being read, and the result of stage one.
  ///
  /// It is also the [FlixelLoadContext] the loader receives. [#run()] executes stage one and may run on a worker thread;
  /// the result fields are volatile so the main thread sees them once the load is done.
  protected static final class PendingLoad implements FlixelLoadContext {

    @NotNull
    private final FlixelAssetManager owner;

    @NotNull
    private final Entry entry;

    @NotNull
    private final String sourcePath;

    @NotNull
    private final FlixelFile file;

    @Nullable
    private volatile Object data;

    @Nullable
    private volatile Throwable error;

    private volatile boolean started;
    private volatile boolean done;

    PendingLoad(@NotNull FlixelAssetManager owner, @NotNull Entry entry, @NotNull String sourcePath,
        @NotNull FlixelFile file) {
      this.owner = owner;
      this.entry = entry;
      this.sourcePath = sourcePath;
      this.file = file;
    }

    /// Executes stage one of the load, capturing the result or the failure.
    public void run() {
      started = true;
      FlixelAssetLoader<?, ?> loader = entry.loader;
      try {
        if (loader == null) {
          throw new IllegalStateException("Asset '" + entry.path + "' has no loader.");
        }
        data = loader.load(this, file);
      } catch (Throwable t) {
        error = t;
      }
      done = true;
    }

    /// Ends the load with a failure instead of running stage one.
    ///
    /// Platforms call this when the work they do before stage one (such as a browser fetch) fails.
    ///
    /// @param cause Why the load failed.
    public void fail(@NotNull Throwable cause) {
      error = cause;
      done = true;
    }

    @NotNull
    @Override
    public String getPath() {
      return entry.path;
    }

    @NotNull
    @Override
    public String getSourcePath() {
      return sourcePath;
    }

    @NotNull
    @Override
    public FlixelAssetManager getAssets() {
      return owner;
    }

    public boolean isDone() {
      return done;
    }
  }

  /// One tracked asset: its handle, the loader that fills the handle in, and the load in flight for it, if any.
  private static final class Entry {

    @NotNull
    final String path;

    @NotNull
    final FlixelAsset<?> handle;

    /// `null` for handles added with [FlixelAssetManager#register(FlixelAsset)], which are never loaded.
    @Nullable
    final FlixelAssetLoader<?, ?> loader;

    @Nullable
    PendingLoad load;

    /// The reason the last load failed, or `null` when it has not failed.
    @Nullable
    FlixelAssetError error;

    Entry(@NotNull String path, @NotNull FlixelAsset<?> handle, @Nullable FlixelAssetLoader<?, ?> loader) {
      this.path = path;
      this.handle = handle;
      this.loader = loader;
    }
  }

  /// Decodes image files into GPU textures held by [FlixelGraphic] handles.
  private static final class ImageLoader implements FlixelAssetLoader<FlixelGraphic, FlixelImage> {

    @NotNull
    @Override
    public FlixelGraphic createHandle(@NotNull FlixelAssetManager assets, @NotNull String path) {
      return new FlixelGraphic(assets, path);
    }

    @NotNull
    @Override
    public FlixelImage load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
      byte[] bytes = file.readBytes();
      if (bytes.length == 0) {
        throw new IllegalStateException("Image file not found or empty: '" + ctx.getSourcePath() + "'.");
      }
      ByteBuffer encoded = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
      encoded.put(bytes).flip();
      FlixelImage image = Flixel.graphics.decodeImage(encoded);
      if (image == null) {
        throw new IllegalStateException("Could not decode image: '" + ctx.getSourcePath() + "'.");
      }
      return image;
    }

    @Override
    public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelGraphic handle, @NotNull FlixelImage data) {
      handle.setTexture(Flixel.graphics.createTexture(data));
    }
  }

  /// Loads text files as plain strings held by [FlixelDefaultAsset] handles.
  private static final class TextLoader implements FlixelAssetLoader<FlixelDefaultAsset<String>, String> {

    @NotNull
    @Override
    public FlixelDefaultAsset<String> createHandle(@NotNull FlixelAssetManager assets, @NotNull String path) {
      return new FlixelDefaultAsset<>(assets, path);
    }

    @NotNull
    @Override
    public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
      return file.readString();
    }

    @Override
    public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelDefaultAsset<String> handle,
        @NotNull String data) {
      handle.set(data);
    }
  }
}
