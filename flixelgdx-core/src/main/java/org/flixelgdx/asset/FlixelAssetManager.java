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
import org.flixelgdx.graphics.FlixelTexture;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.util.FlixelString;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/// The asset manager every platform builds on, reached through [Flixel#assets].
///
/// This class holds the whole loading pipeline: the loader registry, the content cache, the wrapper handles, reference
/// counting, and compressed-texture path resolution. Each platform extends it and only changes how work is scheduled.
/// The desktop and Android managers run stage one of each load on worker threads, the web manager waits for the browser
/// to decode images, and [FlixelNoopAssetManager] stands in before any backend starts. Everything else is shared, so a
/// load behaves the same way everywhere.
///
/// Assets are **lazy by design**: once loaded, an asset stays in memory until [#unload(String)] is called explicitly.
/// There is no automatic eviction on state switches. This keeps the lifecycle simple and predictable; you decide when
/// memory is freed.
///
/// **Basic workflow:**
///
/// ```java
/// // Loading state: queue assets.
/// Flixel.assets.load("player.png");
/// Flixel.assets.load("music/bg.mp3");
/// /// // Each frame until done.
/// Flixel.assets.update();
/// /// // Game state: get and retain a handle.
/// FlixelAsset<FlixelGraphic> graphic = Flixel.assets.get("player.png");
/// graphic.retain();
/// /// // Use the content.
/// sprite.loadGraphic(graphic.get());
/// /// // Release when done (for example, in destroy()).
/// graphic.release();
/// /// // Explicitly free the asset when no one needs it anymore.
/// Flixel.assets.unload("player.png");
/// ```
///
/// [#load(String)] infers the asset type from the file extension using the loader registry ([#registerLoader]). On
/// platforms that support multithreading, queued assets load asynchronously on worker threads and finish (for example,
/// upload to the GPU) during [#update()] on the main thread.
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
/// **Extending it.** A platform subclass overrides [#submitLoad(PendingLoad)] to run stage one of each load somewhere
/// else (such as a worker thread) and [#waitForLoads()] to pause while blocking calls wait for that work.
public abstract class FlixelAssetManager implements FlixelManager {

  private static final String[] TEXTURE_EXTENSIONS = { ".png", ".jpg", ".jpeg", ".bmp", ".tga" };

  /// Created on first use, so loading this class never touches [Flixel] while it is still initializing.
  @Nullable
  private static FlixelLogger log;

  @NotNull
  private final FlixelMap<String, FlixelAsset<?>> handles = new FlixelMap<>();

  @NotNull
  private final FlixelMap<String, Object> rawCache = new FlixelMap<>();

  @NotNull
  private final FlixelMap<String, FlixelAssetLoader<?>> loaders = new FlixelMap<>();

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
    FlixelAssetLoader<FlixelGraphic> imageLoader = new ImageLoader();
    for (String ext : TEXTURE_EXTENSIONS) {
      registerLoader(ext, imageLoader);
    }
    FlixelAssetLoader<String> textLoader = new TextLoader();
    registerLoader(".txt", textLoader);
    registerLoader(".xml", textLoader);
    registerLoader(".json", textLoader);
  }

  /// Queues an asset for loading, using the file extension to select a loader from the registry.
  ///
  /// Call [#update()] each frame (or [#finishLoading()] to block) until loading completes, then retrieve the handle with
  /// [#get(String)]. Queuing a path that is already loaded or already queued does nothing.
  ///
  /// @param path Asset path (for example, `"images/player.png"`).
  /// @throws IllegalArgumentException if the path has no extension or no loader is registered for it.
  public void load(@NotNull String path) {
    String key = normalizeForLoad(path);
    if (rawCache.containsKey(key) || isQueued(key)) {
      return;
    }
    PendingLoad task = new PendingLoad(this, key, loaderFor(key), resolveFile(key));
    pending.add(task);
    queuedThisBatch++;
    submitLoad(task);
  }

  /// Returns the [FlixelAsset] handle for `path`, creating it if it does not exist.
  ///
  /// The handle's content is resolved lazily: [FlixelAsset#get()] fetches the data once loading completes, or triggers a
  /// synchronous load if needed. Call [#load(String)] in a loading state first to avoid mid-frame stalls.
  ///
  /// Multiple calls with the same path return the same cached handle. Call [FlixelAsset#retain()] when you take
  /// ownership and [FlixelAsset#release()] when done, so the manager can track which assets are still in use.
  ///
  /// The return type is inferred from the loader registered for the path's extension. The cast is unchecked internally;
  /// passing the wrong type variable at the call site produces a [ClassCastException] at runtime when the inferred type
  /// does not match.
  ///
  /// @param path Asset path.
  /// @param <T> Expected wrapper type (for example, [FlixelGraphic]).
  /// @return The cached or newly created handle; never `null`.
  /// @throws IllegalArgumentException if no loader is registered for the path's extension.
  @NotNull
  @SuppressWarnings("unchecked")
  public <T> FlixelAsset<T> get(@NotNull String path) {
    String key = FlixelAssetPaths.normalizeAssetPath(path);
    FlixelAsset<?> handle = handles.get(key);
    if (handle == null) {
      handle = loaderFor(key).createHandle(this, key);
      handles.put(key, handle);
    }
    return (FlixelAsset<T>) handle;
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
    return handles.get(FlixelAssetPaths.normalizeAssetPath(path));
  }

  /// Registers a loader for a file extension, replacing any loader already registered for it.
  ///
  /// Example, adding a custom config extension that loads text:
  ///
  /// ```java
  /// Flixel.assets.registerLoader(".cfg", myConfigLoader);
  /// ```
  ///
  /// @param extension File extension with or without a leading dot (for example, `".png"` or `"png"`).
  /// @param loader Loads content and creates handles for paths with this extension.
  /// @param <T> The wrapper type the loader produces.
  public <T> void registerLoader(@NotNull String extension, @NotNull FlixelAssetLoader<T> loader) {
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
  /// handle is keyed by [FlixelAsset#getPath()]. If a handle is already registered under that key, it is replaced.
  ///
  /// @param asset The handle to register. Use [#allocateSyntheticKey()] when no natural path exists.
  public void register(@NotNull FlixelAsset<?> asset) {
    handles.put(asset.getPath(), asset);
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
    for (int i = pending.getSize() - 1; i >= 0; i--) {
      PendingLoad task = pending.get(i);
      if (!task.done) {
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
    for (FlixelMap.Entry<String, FlixelAsset<?>> entry : handles.entries()) {
      out.add(entry.value);
    }
  }

  /// Returns whether the asset at `path` is ready, meaning its content is available without blocking.
  ///
  /// @param path Asset path.
  /// @return `true` if the asset is loaded and available.
  public boolean isLoaded(@NotNull String path) {
    String key = normalizeForLoad(path);
    return rawCache.containsKey(key);
  }

  /// Blocks until all queued assets finish loading.
  public void finishLoading() {
    while (!update()) {
      waitForLoads();
    }
  }

  /// Blocks until the specific asset at `path` finishes loading.
  ///
  /// Does nothing when `path` was never queued.
  ///
  /// @param path Asset path.
  public void finishLoadingAsset(@NotNull String path) {
    finishQueued(normalizeForLoad(path));
  }

  /// Unloads the asset at `path`, removing its handle from the cache and destroying GPU or native resources it holds.
  ///
  /// A texture's GPU memory is released right away, including in the browser, instead of waiting for garbage collection.
  /// If the asset's reference count is still above zero, a warning is logged and the unload still proceeds. Any code
  /// still holding the underlying resource after an unload observes a disposed object.
  ///
  /// @param path Asset key to unload.
  public void unload(@NotNull String path) {
    String key = FlixelAssetPaths.normalizeAssetPath(path);
    FlixelAsset<?> handle = handles.remove(key);
    if (handle != null) {
      int refs = handle.getRefCount();
      if (refs > 0) {
        log().warn("Unloading '{}' while it still has {} active reference(s).", key, refs);
      }
      evict(handle);
    } else {
      destroyRaw(rawCache.remove(key));
    }
  }

  /// Returns multi-line diagnostics: every cached handle with its path, reference count, and whether its content is
  /// loaded.
  ///
  /// @return Diagnostic string; never `null`.
  @NotNull
  public String getDiagnostics() {
    FlixelString out = new FlixelString(256);
    out.concat("Assets tracked: ").concat(handles.getSize()).concat('\n');
    for (FlixelMap.Entry<String, FlixelAsset<?>> entry : handles.entries()) {
      FlixelAsset<?> handle = entry.value;
      out.concat("  ").concat(entry.key)
          .concat(" refs=").concat(handle.getRefCount())
          .concat(" loaded=").concat(handle.isLoaded())
          .concat('\n');
    }
    return out.toString();
  }

  /// Unloads and removes all cached asset handles, regardless of their reference counts.
  public void clear() {
    for (FlixelMap.Entry<String, FlixelAsset<?>> entry : handles.entries()) {
      evict(entry.value);
    }
    handles.clear();
    for (FlixelMap.Entry<String, Object> entry : rawCache.entries()) {
      destroyRaw(entry.value);
    }
    rawCache.clear();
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

  /// Returns the finished raw content cached for `path`, or `null` when it has not been loaded yet.
  ///
  /// This is the storage half of the loader pipeline: wrapper handles such as [FlixelGraphic] call it to look up their
  /// content (a texture, a string, decoded audio) without knowing how it was produced.
  ///
  /// @param path Normalized asset path.
  /// @return The raw content, or `null` when not loaded.
  @Nullable
  public Object getRaw(@NotNull String path) {
    return rawCache.get(FlixelAssetPaths.normalizeAssetPath(path));
  }

  /// Loads the asset at `path` synchronously right now and returns its raw content.
  ///
  /// This is the mid-frame fallback used by wrapper handles when their content was never queued; it stalls the frame for
  /// as long as the load takes. Prefer [#load(String)] plus [#update()] in a loading state.
  ///
  /// When `path` was already queued with [#load(String)] but [#update()] has not finished it yet, that queued load is
  /// finished right away instead of a second one being started, so the asset is only ever loaded once.
  ///
  /// @param path Normalized asset path.
  /// @return The finished raw content; never `null`.
  /// @throws IllegalArgumentException if no loader is registered for the path's extension.
  /// @throws IllegalStateException if the loader fails to read or finish the asset.
  @NotNull
  public Object loadRawSync(@NotNull String path) {
    String key = FlixelAssetPaths.normalizeAssetPath(path);
    Object cached = rawCache.get(key);
    if (cached != null) {
      return cached;
    }
    // A queued load for the same path is finished instead of started again, so the asset is
    // never loaded twice and the queued result never replaces (and leaks) a synchronous one.
    if (isQueued(key)) {
      finishQueued(key);
      cached = rawCache.get(key);
      if (cached != null) {
        return cached;
      }
    }
    FlixelAssetLoader<?> loader = loaderFor(key);
    try {
      Object raw = loader.loadRaw(this, key, resolveFile(key));
      Object finished = loader.finishRaw(this, key, raw);
      rawCache.put(key, finished);
      return finished;
    } catch (Exception e) {
      throw new IllegalStateException("Failed to load asset '" + key + "'.", e);
    }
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

  /// Resolves `path` to the key actually loaded for a texture request, returning a `.ktx2` sibling instead of `path`
  /// when compressed textures are enabled and that sibling exists.
  ///
  /// Every part of the framework that needs to know whether a texture path has a compressed variant (loading, unloading,
  /// checking load state) goes through this method rather than re-implementing the check, so the compressed or plain
  /// decision is made in exactly one place. Results are cached, since a path's compressed-sibling status never changes
  /// at runtime.
  ///
  /// @param path Normalized asset path.
  /// @return The key to load for this texture.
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
  /// [PendingLoad#run()] to a worker.
  ///
  /// @param task The queued load to execute.
  protected void submitLoad(@NotNull PendingLoad task) {
    task.run();
  }

  /// Waits briefly for background loads to progress while blocking in [#finishLoading()] or
  /// [#finishLoadingAsset(String)].
  ///
  /// The default does nothing, because loads run inline. Threaded subclasses override this to yield or sleep.
  protected void waitForLoads() {}

  /// Waits for the queued load of `key` to finish stage one, then applies stage two.
  ///
  /// Does nothing when no load for `key` is queued.
  ///
  /// @param key The normalized key the load was queued under.
  private void finishQueued(@NotNull String key) {
    while (isQueued(key)) {
      for (int i = 0; i < pending.getSize(); i++) {
        PendingLoad task = pending.get(i);
        if (task.path.equals(key) && task.done) {
          pending.removeIndex(i);
          finishTask(task);
          return;
        }
      }
      waitForLoads();
    }
  }

  /// Applies stage two of a completed load and stores its result in the raw cache.
  private void finishTask(@NotNull PendingLoad task) {
    finishedThisBatch++;
    if (task.error != null) {
      log().error("Failed to load asset '{}'.", task.path, task.error);
      return;
    }
    Object raw = task.raw;
    if (raw == null) {
      return;
    }
    try {
      Object finished = task.loader.finishRaw(this, task.path, raw);
      rawCache.put(task.path, finished);
    } catch (Exception e) {
      log().error("Failed to finish asset '{}'.", task.path, e);
      return;
    }
    FlixelAsset<?> handle = handles.get(task.path);
    if (handle == null) {
      handle = task.loader.createHandle(this, task.path);
      handles.put(task.path, handle);
    }
  }

  /// Frees whatever the handle owns and its cached raw content.
  private void evict(@NotNull FlixelAsset<?> handle) {
    if (handle instanceof FlixelGraphic graphic) {
      if (graphic.isOwned()) {
        FlixelTexture owned = graphic.getOwnedTexture();
        if (owned != null) {
          owned.destroy();
        }
        return;
      }
      destroyRaw(rawCache.remove(graphic.getResolvedPath()));
      return;
    }
    destroyRaw(rawCache.remove(handle.getPath()));
  }

  /// Destroys GPU or native resources held by raw content.
  private void destroyRaw(@Nullable Object raw) {
    if (raw instanceof FlixelDestroyable destroyable) {
      destroyable.destroy();
    }
  }

  /// Normalizes a path and reroutes texture requests to their compressed sibling.
  @NotNull
  private String normalizeForLoad(@NotNull String path) {
    return resolveTexturePath(FlixelAssetPaths.normalizeAssetPath(path));
  }

  private boolean isQueued(@NotNull String key) {
    for (int i = 0; i < pending.getSize(); i++) {
      if (pending.get(i).path.equals(key)) {
        return true;
      }
    }
    return false;
  }

  @NotNull
  private FlixelAssetLoader<?> loaderFor(@NotNull String path) {
    int dot = path.lastIndexOf('.');
    if (dot < 0) {
      throw new IllegalArgumentException("Asset path '" + path + "' has no file extension.");
    }
    FlixelAssetLoader<?> loader = loaders.get(path.substring(dot).toLowerCase());
    if (loader == null) {
      throw new IllegalArgumentException("No asset loader registered for '" + path + "'.");
    }
    return loader;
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
    return handles.getSize();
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

  /// One queued load: the path, its loader, the resolved file, and the stage-one result.
  ///
  /// [#run()] executes stage one and may run on a worker thread; the result fields are volatile so the main thread sees
  /// them once [#done] flips.
  protected static final class PendingLoad {

    @NotNull
    final FlixelAssetManager owner;

    @NotNull
    final String path;

    @NotNull
    final FlixelAssetLoader<?> loader;

    @NotNull
    final FlixelFile file;

    @Nullable
    volatile Object raw;

    @Nullable
    volatile Throwable error;

    volatile boolean done;

    PendingLoad(@NotNull FlixelAssetManager owner, @NotNull String path, @NotNull FlixelAssetLoader<?> loader,
        @NotNull FlixelFile file) {
      this.owner = owner;
      this.path = path;
      this.loader = loader;
      this.file = file;
    }

    /// Executes stage one of the load, capturing the result or the failure.
    public void run() {
      try {
        raw = loader.loadRaw(owner, path, file);
      } catch (Throwable t) {
        error = t;
      }
      done = true;
    }
  }

  /// Decodes image files into GPU textures wrapped in [FlixelGraphic] handles.
  private static final class ImageLoader implements FlixelAssetLoader<FlixelGraphic> {

    @NotNull
    @Override
    public Object loadRaw(@NotNull FlixelAssetManager assets, @NotNull String path, @NotNull FlixelFile file) {
      byte[] bytes = file.readBytes();
      if (bytes.length == 0) {
        throw new IllegalStateException("Image file not found or empty: '" + path + "'.");
      }
      ByteBuffer encoded = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
      encoded.put(bytes).flip();
      FlixelImage image = Flixel.graphics.decodeImage(encoded);
      if (image == null) {
        throw new IllegalStateException("Could not decode image: '" + path + "'.");
      }
      return image;
    }

    @NotNull
    @Override
    public Object finishRaw(@NotNull FlixelAssetManager assets, @NotNull String path, @NotNull Object raw) {
      if (raw instanceof FlixelImage image) {
        return Flixel.graphics.createTexture(image);
      }
      return raw;
    }

    @NotNull
    @Override
    public FlixelAsset<FlixelGraphic> createHandle(@NotNull FlixelAssetManager assets, @NotNull String path) {
      return new FlixelGraphic(assets, path);
    }
  }

  /// Loads text files as plain strings wrapped in [FlixelDefaultAsset] handles.
  private static final class TextLoader implements FlixelAssetLoader<String> {

    @NotNull
    @Override
    public Object loadRaw(@NotNull FlixelAssetManager assets, @NotNull String path, @NotNull FlixelFile file) {
      return file.readString();
    }

    @NotNull
    @Override
    public FlixelAsset<String> createHandle(@NotNull FlixelAssetManager assets, @NotNull String path) {
      return new FlixelDefaultAsset<>(assets, path);
    }
  }
}
