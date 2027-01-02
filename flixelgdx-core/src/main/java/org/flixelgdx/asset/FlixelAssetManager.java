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
import org.flixelgdx.file.FlixelFileRoot;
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
import java.util.Objects;

/// The asset manager every platform builds on, reached through [Flixel#assets].
///
/// This class holds the whole loading pipeline: the loader registry, one handle per file, reference counting, and
/// compressed-texture resolution. Each platform extends it and only changes how work is scheduled. The desktop and
/// Android managers run stage one of each load on worker threads, the web manager waits for the browser to decode
/// images, and [FlixelNoopAssetManager] stands in before any backend starts. Everything else is shared, so a load
/// behaves the same way everywhere.
///
/// Assets are **lazy by design**: once loaded, an asset stays in memory until [#unload(FlixelFile)] is called
/// explicitly. There is no automatic eviction on state switches. This keeps the lifecycle simple and predictable; you
/// decide when memory is freed.
///
/// **Basic workflow:**
///
/// ```java
/// FlixelFile player = Flixel.files.internal("player.png");
/// // Loading state: queue assets.
/// Flixel.assets.queue(player);
/// Flixel.assets.queue(Flixel.files.internal("music/bg.mp3"));
/// // Each frame until done.
/// Flixel.assets.update();
/// // Game state: get and retain a handle.
/// FlixelAsset<FlixelGraphic> graphic = Flixel.assets.get(player);
/// graphic.retain();
/// // Use the content.
/// sprite.loadGraphic(graphic.get());
/// // Release when done (for example, in destroy()).
/// graphic.release();
/// // Explicitly free the asset when no one needs it anymore.
/// Flixel.assets.unload(player);
/// ```
///
/// [#queue(FlixelFile)] infers the asset type from the file extension using the loader registry ([#registerLoader]). On
/// platforms that support multithreading, queued assets load asynchronously on worker threads and finish (for example,
/// upload to the GPU) during [#update()] on the main thread. The finished content lives on the handle itself, so there
/// is exactly one place to look for an asset: the handle [#get(FlixelFile)] returns.
///
/// **Files, not strings.** Every asset is named by a [FlixelFile], so it can come from anywhere [Flixel#files] can
/// reach: the bundled assets, a `mods` folder next to the game, or a file inside a zip archive. Assets are stored under
/// [FlixelFile#getKey()], which includes the root, so files with the same path in two places are two separate assets.
/// Two handles to the same file always give the same asset, even when one of them was written with doubled slashes or
/// backslashes.
///
/// ```java
/// Flixel.assets.queue(Flixel.files.internal("images/hero.png"));
/// Flixel.assets.queue(Flixel.files.local("mods/forest/images/boss.png"));
/// ```
///
/// **Replacing assets.** A [FlixelAssetFileResolver] can send a request to another file, which is how a mod replaces
/// the game's own art. See [#setFileResolver(FlixelAssetFileResolver)].
///
/// Default loaders registered by the constructor:
///
/// - Images (`.png`, `.jpg`, `.jpeg`, `.bmp`, `.tga`) decode on the worker and upload on the main thread, producing
///   [FlixelGraphic] handles.
/// - Text (`.txt`, `.xml`, `.json`) loads as [String] inside [FlixelDefaultAsset] handles.
///
/// Audio extensions are registered by the sound system once a sound factory is installed.
///
/// **Knowing what happened.** Every asset has a [FlixelAssetState] you can read with [#getState(FlixelFile)]. A load
/// that fails is logged and marked [FlixelAssetState#FAILED]; [#getError(FlixelFile)] returns the reason, and the asset
/// stays failed (asking its handle for content throws) until you queue it again:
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
/// **Dependencies.** Some assets need others: a sprite atlas needs its image, a level needs its tileset. A loader
/// reports what it needs from its `load(...)` stage with [FlixelLoadContext#depend(FlixelFile)], and a caller can add
/// more with [#queue(FlixelFile, FlixelFile...)]. Either way the manager queues the dependencies, lets every file be
/// read in parallel, and only runs an asset's `finish(...)` stage once all of its dependencies have loaded. It works
/// like cooking from a recipe: you can chop the vegetables while the oven preheats, but the tray only goes in once the
/// oven is ready. If a dependency fails, every asset that needs it fails too, and [FlixelAssetError#causeFile()] names
/// the dependency that started it. A dependency loop (`a.json -> b.xml -> a.json`) fails with a
/// [FlixelAssetCycleException].
///
/// ```java
/// // forest.json is only loaded once its music has loaded too.
/// Flixel.assets.queue(Flixel.files.internal("levels/forest.json"), Flixel.files.internal("music/forest.ogg"));
/// ```
///
/// An asset holds a reference to each of its dependencies (see [FlixelAsset#retain()]). Unloading the asset releases
/// them, and a dependency that was only loaded because something needed it (never queued or requested by you) is then
/// unloaded too once nothing else uses it. A dependency you queued or requested yourself stays until you unload it.
///
/// **Extending it.** A platform subclass overrides [#submitLoad(PendingLoad)] to run stage one of each load somewhere
/// else (such as a worker thread), [#waitForLoads()] to pause while blocking calls wait for that work, and
/// [#cancelLoad(PendingLoad)] to drop work for an asset that was unloaded before it finished.
public abstract class FlixelAssetManager implements FlixelManager {

  private static final String[] TEXTURE_EXTENSIONS = { ".png", ".jpg", ".jpeg", ".bmp", ".tga" };

  /// Created on first use, so loading this class never touches [Flixel] while it is still initializing.
  @Nullable
  private static FlixelLogger log;

  /// Total weight of the loads started in the current batch.
  private long queuedWeight;

  /// Weight of the loads in the current batch that already ended.
  private long finishedWeight;

  @NotNull
  private final FlixelMap<String, Entry> entries = new FlixelMap<>();

  @NotNull
  private final FlixelMap<String, FlixelAssetLoader<?, ?>> loaders = new FlixelMap<>();

  @NotNull
  private final FlixelMap<String, FlixelFile> textureFileCache = new FlixelMap<>();

  /// Loads handed to the platform whose stage one has not been collected yet.
  @NotNull
  private final FlixelArray<PendingLoad> pending = new FlixelArray<>();

  /// Loads whose stage one is done, waiting for their dependencies before they can finish.
  @NotNull
  private final FlixelArray<PendingLoad> waiting = new FlixelArray<>();

  @NotNull
  private final FlixelArray<FlixelAssetListener> listeners = new FlixelArray<>();

  /// Reused to call listeners, so a listener may add or remove listeners while it is being called.
  @NotNull
  private final FlixelArray<FlixelAssetListener> calling = new FlixelArray<>();

  /// Reused by [#finishLoadingAsset(FlixelFile)] to hold the asset being waited for and everything it depends on.
  @NotNull
  private final FlixelArray<Entry> scope = new FlixelArray<>();

  /// Reused by the dependency-loop checks.
  @NotNull
  private final FlixelArray<Entry> search = new FlixelArray<>();

  @Nullable
  private FlixelAssetFileResolver fileResolver;

  private int syntheticCounter;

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
  /// [#get(FlixelFile)]. Queuing a file that is already loaded or already queued does nothing, and queuing a file whose
  /// load [failed][FlixelAssetState#FAILED] retries it.
  ///
  /// @param file The asset's file, from any root.
  /// @throws IllegalArgumentException if the file has no extension or no loader is registered for it.
  public void queue(@NotNull FlixelFile file) {
    Entry entry = explicitEntryFor(file);
    startIfNeeded(entry);
  }

  /// Queues every asset in `group`, which then tracks their progress and can be unloaded as one.
  ///
  /// The group holds a reference to each of its assets until [#unload(FlixelAssetGroup)]. Files added to the group
  /// afterward are queued right away. Queuing a group twice has no extra effect.
  ///
  /// ```java
  /// FlixelAssetGroup level = new FlixelAssetGroup("level1")
  ///     .add(Flixel.files.internal("levels/1.json"), Flixel.files.internal("music/level1.ogg"))
  ///     .add(Flixel.files.internal("tiles/grass.png"));
  /// Flixel.assets.queue(level);
  /// // Each frame:
  /// bar.setValue(level.getProgress());
  /// ```
  ///
  /// @param group The group to queue.
  /// @throws IllegalArgumentException if a file in the group has no extension or no loader is registered for it.
  /// @throws IllegalStateException if the group is already queued on another manager.
  /// @throws FlixelAssetCycleException if the group's dependencies form a loop.
  public void queue(@NotNull FlixelAssetGroup group) {
    FlixelAssetManager owner = group.assets;
    if (owner != null && owner != this) {
      throw new IllegalStateException("Group '" + group.getName() + "' is already queued on another asset manager.");
    }
    group.assets = this;
    for (int i = 0; i < group.files.getSize(); i++) {
      queueMember(group, i);
    }
  }

  /// Queues an asset with options that change how its loader loads it, such as `FlixelSoundParams`.
  ///
  /// An asset is loaded once, with one set of options. Queuing it again with equal options (or with none) does nothing
  /// extra. Different options are only accepted while the asset is not loaded and not loading; otherwise unload it
  /// first.
  ///
  /// ```java
  /// Flixel.assets.queue(Flixel.files.internal("music/credits.ogg"), FlixelSoundParams.LAZY);
  /// ```
  ///
  /// @param file The asset's file.
  /// @param params The options, or `null` for the loader's defaults.
  /// @throws IllegalArgumentException if the file has no extension or no loader is registered for it.
  /// @throws IllegalStateException if the asset is already loaded or loading with different options.
  public void queue(@NotNull FlixelFile file, @Nullable FlixelAssetParams params) {
    Entry entry = explicitEntryFor(file);
    if (!acceptParams(entry, params)) {
      throw new IllegalStateException(
          "Asset '" + entry.key + "' is already loaded or loading with different parameters. Unload it first.");
    }
    startIfNeeded(entry);
  }

  /// Queues an asset that needs other assets, which are queued too.
  ///
  /// The asset is only finished once every dependency has loaded, so code that uses it can rely on them being ready. Use
  /// this for relationships its loader cannot know about, such as level data that needs its music:
  ///
  /// ```java
  /// FlixelFile level = Flixel.files.internal("levels/forest.json");
  /// Flixel.assets.queue(level, level.sibling("/tiles/forest.png"), level.sibling("/music/forest.ogg"));
  /// ```
  ///
  /// Dependencies are added to the ones the asset already has (including those its loader reports). When the asset
  /// already loaded, its new dependencies are still queued, but they no longer delay it.
  ///
  /// @param file The asset's file.
  /// @param dependencies The files of the assets it needs.
  /// @throws IllegalArgumentException if a file has no extension or no loader is registered for it.
  /// @throws FlixelAssetCycleException if a dependency already needs `file`, directly or through other assets.
  public void queue(@NotNull FlixelFile file, @NotNull FlixelFile... dependencies) {
    Entry entry = explicitEntryFor(file);
    for (FlixelFile dependency : dependencies) {
      Entry child = entryFor(dependency);
      if (child == entry || reaches(child, entry)) {
        throw new FlixelAssetCycleException(cycleChain(entry, child));
      }
      link(entry, child);
    }
    startIfNeeded(entry);
  }

  /// Returns the [FlixelAsset] handle for `file`, creating it if it does not exist.
  ///
  /// The handle's content is filled in once loading completes. Its [FlixelAsset#get()] (or the handle's own content
  /// getter, such as `FlixelGraphic.getTexture()`) loads the asset synchronously when it is not loaded yet, so call
  /// [#queue(FlixelFile)] in a loading state first to avoid mid-frame stalls.
  ///
  /// Multiple calls with the same file return the same cached handle. Call [FlixelAsset#retain()] when you take
  /// ownership and [FlixelAsset#release()] when done, so the manager can track which assets are still in use.
  ///
  /// The return type is inferred from the loader registered for the file's extension. The cast is unchecked internally;
  /// passing the wrong type variable at the call site produces a [ClassCastException] at runtime when the inferred type
  /// does not match.
  ///
  /// @param file The asset's file.
  /// @param <T> Expected content type (for example, `FlixelGraphic`).
  /// @return The cached or newly created handle; never `null`.
  /// @throws IllegalArgumentException if no loader is registered for the file's extension.
  @NotNull
  @SuppressWarnings("unchecked")
  public <T> FlixelAsset<T> get(@NotNull FlixelFile file) {
    return (FlixelAsset<T>) explicitEntryFor(file).handle;
  }

  /// Returns the cached [FlixelAsset] handle for `file` without creating one.
  ///
  /// Use this for read-only checks, for example to see if a shared resource is already registered before creating it. It
  /// does not change the reference count.
  ///
  /// @param file The asset's file.
  /// @return The cached handle, or `null` if none exists.
  @Nullable
  public FlixelAsset<?> peek(@NotNull FlixelFile file) {
    Entry entry = entries.get(file.getKey());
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
  /// @param loader Creates handles for files with this extension and loads their content.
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
  /// handle is keyed by [FlixelAsset#getKey()]. If a handle is already registered under that key, it is replaced. The
  /// manager never loads anything for a registered handle; unloading it destroys the handle when it is
  /// [FlixelDestroyable].
  ///
  /// @param asset The handle to register. Use [#allocateSyntheticKey()] when no natural path exists.
  public void register(@NotNull FlixelAsset<?> asset) {
    String key = asset.getKey();
    Entry previous = entries.get(key);
    if (previous != null && previous.load != null) {
      dropLoad(previous.load);
    }
    Entry entry = new Entry(key, asset.getFile(), asset, null, "");
    entry.explicit = true;
    entries.put(key, entry);
  }

  /// Returns the handle that was added with [#register(FlixelAsset)] under `key`.
  ///
  /// Use it to share one generated asset, by checking whether it is there before creating it. Assets loaded from a file
  /// are looked up with [#peek(FlixelFile)] instead.
  ///
  /// @param key The registered handle's [FlixelAsset#getKey()].
  /// @return The handle, or `null` if none is registered under that key.
  @Nullable
  public FlixelAsset<?> getRegistered(@NotNull String key) {
    Entry entry = entries.get(key);
    return entry != null && entry.loader == null ? entry.handle : null;
  }

  /// Returns whether a loader is registered for the kind of file `file` is, judged by its extension.
  ///
  /// @param file The file to check. It does not need to exist.
  /// @return `true` if [#queue(FlixelFile)] accepts the file.
  public boolean hasLoader(@NotNull FlixelFile file) {
    return loaders.containsKey(extensionOf(resolveFile(file).getPath()));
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

  /// Advances the loading pipeline with no time limit: collects loads whose background work completed, queues the
  /// dependencies they report, and finishes every asset whose dependencies are ready (uploading textures, caching
  /// decoded audio).
  ///
  /// This never waits for background work that is still running, so it is safe to call once per frame. When a lot of
  /// assets can become ready at once, prefer [#update(int)] with a small budget so a single frame does not stall.
  ///
  /// @return `true` when all queued loading is finished.
  public boolean update() {
    return update(Integer.MAX_VALUE);
  }

  /// Advances the loading pipeline like [#update()], but stops finishing assets once about `millis` milliseconds have
  /// passed.
  ///
  /// The budget is a limit, not a delay: it never makes loading slower than it needs to be. It only covers the work this
  /// call does on the main thread, such as uploading textures. Reading and decoding files happens on background workers
  /// (where the platform has them) at full speed, whatever budget you pass.
  ///
  /// Think of the workers as a dishwasher and this method as putting the clean dishes away. The budget says "put dishes
  /// away for at most 8 ms, then get back to drawing the frame". With only a few small dishes, everything is put away
  /// long before the time runs out, and the call behaves exactly like [#update()]. The budget only starts to matter when
  /// many large assets become ready at once: it spreads their uploads over several frames, so a loading screen keeps
  /// animating smoothly.
  ///
  /// ```java
  /// // Inside a loading state's update(elapsed), after super.update(elapsed):
  /// if (Flixel.assets.update(8)) {
  ///   Flixel.switchState(PlayState::new);
  /// }
  /// ```
  ///
  /// The clock is checked after each finished asset, so:
  ///
  /// - Every call finishes at least one ready asset, even with a budget of `0`. Use that to step through loading one
  ///   asset at a time.
  /// - One asset that takes longer than the whole budget (a huge texture, for example) still finishes in one go.
  ///
  /// @param millis The most time to spend finishing assets in this call, in milliseconds. `0` finishes exactly one ready
  ///          asset.
  /// @return `true` when all queued loading is finished.
  public boolean update(int millis) {
    step(null, System.currentTimeMillis() + millis);
    boolean finished = pending.isEmpty() && waiting.isEmpty();
    if (finished) {
      queuedWeight = 0L;
      finishedWeight = 0L;
    }
    return finished;
  }

  /// Returns overall loading progress for the current batch, in `[0, 1]`.
  ///
  /// Each asset counts by its [weight][#getWeight(FlixelFile)], which is its file size by default, so a long song moves
  /// the value further than a small text file. An asset counts as done once it is loaded or has failed. Dependencies
  /// count once they are queued, so the value can briefly step back while loaders report them. A batch ends when
  /// [#update()] returns `true`; the next queued asset starts a new one.
  ///
  /// @return Progress fraction; `1` when nothing is loading.
  public float getProgress() {
    if (queuedWeight <= 0L) {
      return 1f;
    }
    return Math.min(1f, (float) ((double) finishedWeight / queuedWeight));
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
  ///     Flixel.assets.unload(asset);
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

  /// Returns whether the asset at `file` is ready, meaning its content is available without blocking.
  ///
  /// @param file The asset's file.
  /// @return `true` if the asset is loaded and available.
  public boolean isLoaded(@NotNull FlixelFile file) {
    Entry entry = entries.get(file.getKey());
    return entry != null && entry.handle.isLoaded();
  }

  /// Blocks until all queued assets finish loading.
  public void finishLoading() {
    while (!update()) {
      waitForLoads();
    }
  }

  /// Blocks until the asset at `file` finishes loading, queuing it first when it is not queued yet.
  ///
  /// This is the synchronous path handles use when their content is asked for before it has loaded. It stalls the frame
  /// for as long as the load takes, so prefer [#queue(FlixelFile)] plus [#update()] in a loading state. Only the asset
  /// and the dependencies it needs are finished; other queued assets are left queued.
  ///
  /// An asset that already [failed][FlixelAssetState#FAILED] is not retried here; queue it again with
  /// [#queue(FlixelFile)] to retry it.
  ///
  /// @param file The asset's file.
  /// @throws IllegalArgumentException if the file has no extension or no loader is registered for it.
  /// @throws IllegalStateException if the asset fails to load, or already failed; its cause is the original error.
  public void finishLoadingAsset(@NotNull FlixelFile file) {
    Entry entry = explicitEntryFor(file);
    throwIfFailed(entry);
    if (entry.loader == null || entry.handle.isLoaded()) {
      return;
    }
    startIfNeeded(entry);
    while (entry.load != null && entries.get(entry.key) == entry) {
      if (!step(entry, Long.MAX_VALUE)) {
        waitForLoads();
      }
    }
    throwIfFailed(entry);
  }

  /// Returns where the asset at `file` is in its loading lifecycle.
  ///
  /// @param file The asset's file.
  /// @return The asset's state; [FlixelAssetState#NONE] when the manager does not know the file.
  @NotNull
  public FlixelAssetState getState(@NotNull FlixelFile file) {
    return stateOf(file.getKey());
  }

  /// Returns the state of the asset stored under `key`.
  @NotNull
  FlixelAssetState stateOf(@NotNull String key) {
    Entry entry = entries.get(key);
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
    if (task.linked) {
      return FlixelAssetState.WAITING;
    }
    return task.started ? FlixelAssetState.LOADING : FlixelAssetState.QUEUED;
  }

  /// Returns how much the asset at `file` counts toward loading progress, as estimated by its loader when it was last
  /// queued (see [FlixelAssetLoader#estimateWeight(FlixelLoadContext, FlixelFile)]).
  ///
  /// @param file The asset's file.
  /// @return The weight, or `0` when the asset was never queued (or the manager does not know the file).
  public long getWeight(@NotNull FlixelFile file) {
    return weightOf(file.getKey());
  }

  /// Returns the weight of the asset stored under `key`.
  long weightOf(@NotNull String key) {
    Entry entry = entries.get(key);
    return entry != null ? entry.weight : 0L;
  }

  /// Returns the options the asset at `file` was queued with.
  ///
  /// @param file The asset's file.
  /// @return The options, or `null` when it was queued without any (or the manager does not know the file).
  @Nullable
  public FlixelAssetParams getParams(@NotNull FlixelFile file) {
    Entry entry = entries.get(file.getKey());
    return entry != null ? entry.params : null;
  }

  /// Returns why the asset at `file` failed to load.
  ///
  /// @param file The asset's file.
  /// @return The error, or `null` when the asset has not failed (or the manager does not know the file).
  @Nullable
  public FlixelAssetError getError(@NotNull FlixelFile file) {
    return errorOf(file.getKey());
  }

  /// Returns the error of the asset stored under `key`, or `null` when it has none.
  @Nullable
  FlixelAssetError errorOf(@NotNull String key) {
    Entry entry = entries.get(key);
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

  /// Fills `out` with the files of the assets `file` depends on, clearing any previous contents first.
  ///
  /// This includes dependencies its loader reported and ones added with [#queue(FlixelFile, FlixelFile...)].
  /// Loader-reported dependencies appear once the asset's stage one has run.
  ///
  /// @param file The asset's file.
  /// @param out The array to fill; cleared before populating.
  public void getDependencies(@NotNull FlixelFile file, @NotNull FlixelArray<FlixelFile> out) {
    out.clear();
    Entry entry = entries.get(file.getKey());
    if (entry == null || entry.children == null) {
      return;
    }
    for (int i = 0; i < entry.children.getSize(); i++) {
      FlixelFile child = entry.children.get(i).file;
      if (child != null) {
        out.add(child);
      }
    }
  }

  /// Unloads the asset at `file`, removing its handle from the cache and destroying the content it holds.
  ///
  /// A texture's GPU memory is released right away, including in the browser, instead of waiting for garbage collection.
  /// A load still in flight for the asset is dropped. If the asset's reference count is still above zero (which includes
  /// other assets that depend on it), a warning is logged and the unload still proceeds; code still holding the handle
  /// afterward gets an [IllegalStateException] when it asks for the content.
  ///
  /// The asset's own dependencies are released. Each one that was only loaded because something depended on it, and that
  /// nothing else uses anymore, is unloaded as well.
  ///
  /// @param file The file of the asset to unload.
  public void unload(@NotNull FlixelFile file) {
    unloadKey(file.getKey());
  }

  /// Unloads the asset `asset` is the handle of, with the same rules as [#unload(FlixelFile)].
  ///
  /// This also works for assets added with [#register(FlixelAsset)], which may have no file.
  ///
  /// @param asset The handle to unload. A handle this manager no longer tracks is ignored.
  public void unload(@NotNull FlixelAsset<?> asset) {
    Entry entry = entries.get(asset.getKey());
    if (entry != null && entry.handle == asset) {
      unloadKey(entry.key);
    }
  }

  /// Releases every asset in `group` and unloads each one that nothing else still uses.
  ///
  /// An asset that another group, another asset's dependencies, or your own [FlixelAsset#retain()] still holds stays
  /// loaded. When only other assets still need it, it is handed over to them and unloads along with the last of them.
  /// Afterward the group is no longer queued; queue it again to reload it.
  ///
  /// @param group The group to unload.
  public void unload(@NotNull FlixelAssetGroup group) {
    if (group.assets != this) {
      return;
    }
    for (int i = 0; i < group.files.getSize(); i++) {
      FlixelAsset<?> handle = group.held.get(i);
      if (handle == null) {
        continue;
      }
      group.held.set(i, null);
      handle.release();
      Entry entry = entries.get(group.keys.get(i));
      if (entry == null || entry.handle != handle) {
        continue;
      }
      int parents = Math.max(0, entry.parents);
      if (handle.getRefCount() > parents) {
        continue;
      }
      if (parents == 0) {
        unloadKey(entry.key);
      } else {
        entry.explicit = false;
      }
    }
    group.assets = null;
  }

  private void unloadKey(@NotNull String key) {
    Entry entry = entries.remove(key);
    if (entry == null) {
      return;
    }
    int refs = entry.handle.getRefCount();
    if (refs > 0) {
      log().warn("Unloading '{}' while it still has {} active reference(s).", key, refs);
    }
    evict(entry);
    notify(Event.UNLOADED, entry);
    releaseChildren(entry);
  }

  /// Adds a listener that hears about assets as they load, fail, and unload.
  ///
  /// Adding the same listener twice has no extra effect. A listener that throws is logged and does not stop loading.
  ///
  /// @param listener The listener to add.
  public void addListener(@NotNull FlixelAssetListener listener) {
    if (!listeners.contains(listener, true)) {
      listeners.add(listener);
    }
  }

  /// Removes a listener added with [#addListener(FlixelAssetListener)].
  ///
  /// It is safe to call this from inside the listener itself.
  ///
  /// @param listener The listener to remove.
  public void removeListener(@NotNull FlixelAssetListener listener) {
    listeners.removeValue(listener, true);
  }

  /// Returns multi-line diagnostics: every cached handle with its path, state, reference count, number of dependencies,
  /// and whether its content is loaded.
  ///
  /// @return Diagnostic string; never `null`.
  @NotNull
  public String getDiagnostics() {
    FlixelString out = new FlixelString(256);
    out.concat("Assets tracked: ").concat(entries.getSize()).concat('\n');
    for (FlixelMap.Entry<String, Entry> entry : entries.entries()) {
      FlixelAsset<?> handle = entry.value.handle;
      FlixelArray<Entry> children = entry.value.children;
      out.concat("  ").concat(entry.key)
          .concat(" state=").concat(stateOf(entry.key).name())
          .concat(" refs=").concat(handle.getRefCount())
          .concat(" deps=").concat(children != null ? children.getSize() : 0)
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
    waiting.clear();
    queuedWeight = 0L;
    finishedWeight = 0L;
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
    textureFileCache.clear();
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

  /// Returns the file that is really read when `file` is asked for, using the installed file resolver.
  ///
  /// Code that reads files itself, without loading them as assets, calls this so mods can replace those files too.
  ///
  /// @param file The requested file.
  /// @return The file to read; `file` itself when no resolver is installed or the resolver leaves it alone.
  @NotNull
  public FlixelFile resolveFile(@NotNull FlixelFile file) {
    FlixelAssetFileResolver resolver = fileResolver;
    return resolver != null ? resolver.resolve(file) : file;
  }

  /// Returns the file actually loaded for a texture request: the file [#resolveFile(FlixelFile)] picks, or the `.ktx2`
  /// file next to it when compressed textures are enabled and that file exists.
  ///
  /// The resolver always goes first, so a mod's `hero.png` wins over the game's own `hero.ktx2`.
  ///
  /// Every part of the framework that needs to know whether a texture has a compressed variant goes through this method
  /// rather than re-implementing the check, so the compressed or plain decision is made in exactly one place. The
  /// answer is remembered for bundled files, since those never change while the game runs.
  ///
  /// @param file The requested file.
  /// @return The file to load for this texture.
  /// @see #setCompressedTexturesEnabled(boolean)
  @NotNull
  public FlixelFile resolveTextureFile(@NotNull FlixelFile file) {
    FlixelFile source = resolveFile(file);
    if (!compressedTextures || !loaders.containsKey(".ktx2")) {
      return source;
    }
    String path = source.getPath();
    String extension = extensionOf(path);
    if (!isTextureExtension(extension)) {
      return source;
    }
    boolean bundled = source.getRoot() == FlixelFileRoot.INTERNAL;
    String key = bundled ? source.getKey() : "";
    FlixelFile cached = bundled ? textureFileCache.get(key) : null;
    if (cached != null) {
      return cached;
    }
    FlixelFile compressed = source.withPath(path.substring(0, path.length() - extension.length()) + ".ktx2");
    FlixelFile resolved = compressed.exists() ? compressed : source;
    if (bundled) {
      textureFileCache.put(key, resolved);
    }
    return resolved;
  }

  /// Returns the file the content of an asset was read from.
  ///
  /// This is remembered from the last load, so it stays right after the file resolver changes. For an asset that was
  /// never loaded, it is the file [#resolveTextureFile(FlixelFile)] would pick now.
  ///
  /// @param file The asset's file.
  /// @return The file that was read, or would be read.
  @NotNull
  public FlixelFile getSourceFile(@NotNull FlixelFile file) {
    Entry entry = entries.get(file.getKey());
    return entry != null && entry.source != null ? entry.source : resolveTextureFile(file);
  }

  /// Turns transparent `.ktx2` sibling substitution on or off.
  ///
  /// It is turned on when the game starts (see [#create()]), and only has an effect once a loader is registered for
  /// `.ktx2`.
  ///
  /// @param enabled `true` to look for `.ktx2` files next to requested textures.
  public void setCompressedTexturesEnabled(boolean enabled) {
    if (compressedTextures != enabled) {
      textureFileCache.clear();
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
  /// [#finishLoadingAsset(FlixelFile)].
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

  /// Queues the member of `group` at `index` and holds a reference to it for the group.
  void queueMember(@NotNull FlixelAssetGroup group, int index) {
    FlixelFile file = group.files.get(index);
    FlixelFile[] dependencies = group.dependencies.get(index);
    FlixelAssetParams params = group.params.get(index);
    if (params != null) {
      queue(file, params);
    }
    if (dependencies != null) {
      queue(file, dependencies);
    } else if (params == null) {
      queue(file);
    }
    if (group.held.get(index) == null) {
      group.held.set(index, entries.get(group.keys.get(index)).handle.retain());
    }
  }

  /// Returns the entry for `file`, creating it (and its empty handle) when it does not exist yet.
  @NotNull
  private Entry entryFor(@NotNull FlixelFile file) {
    String key = file.getKey();
    Entry entry = entries.get(key);
    if (entry == null) {
      FlixelFile source = resolveTextureFile(file);
      FlixelAssetLoader<?, ?> loader = loaderFor(source);
      entry = new Entry(key, file, loader.createHandle(this, file), loader, extensionOf(source.getPath()));
      entries.put(key, entry);
    } else if (entry.file == null) {
      entry.file = file;
    }
    return entry;
  }

  /// Returns the entry for a file the game asked for directly, marking it as owned by the game.
  @NotNull
  private Entry explicitEntryFor(@NotNull FlixelFile file) {
    Entry entry = entryFor(file);
    entry.explicit = true;
    return entry;
  }

  /// Starts a load for `entry` unless it is loaded, already loading, or has no loader.
  private void startIfNeeded(@NotNull Entry entry) {
    if (entry.loader != null && entry.load == null && !entry.handle.isLoaded()) {
      startLoad(entry);
    }
  }

  /// Hands a new load for `entry` to the platform.
  private void startLoad(@NotNull Entry entry) {
    FlixelFile file = Objects.requireNonNull(entry.file);
    FlixelFile source = resolveTextureFile(file);
    String extension = extensionOf(source.getPath());
    if (!extension.equals(entry.extension)) {
      // The resolver now picks another kind of file, such as a mod's .png instead of the game's .ktx2.
      entry.loader = loaderFor(source);
      entry.extension = extension;
    }
    PendingLoad task = new PendingLoad(this, entry, file, source);
    entry.error = null;
    entry.source = source;
    entry.load = task;
    entry.weight = estimateWeight(task);
    task.weight = entry.weight;
    pending.add(task);
    queuedWeight += task.weight;
    submitLoad(task);
  }

  /// Collects finished stage-one work and finishes every asset whose dependencies are ready.
  ///
  /// With a `root`, only that asset and its dependencies are touched, so a synchronous load never does work (such as GPU
  /// uploads) for unrelated assets.
  ///
  /// @return `true` when anything moved forward.
  private boolean step(@Nullable Entry root, long deadline) {
    boolean changed = false;
    if (root != null) {
      collectScope(root);
    }
    int i = 0;
    while (i < pending.getSize()) {
      PendingLoad task = pending.get(i);
      if (!task.done || (root != null && !scope.contains(task.entry, true))) {
        i++;
        continue;
      }
      pending.removeIndex(i);
      collect(task);
      changed = true;
      if (root != null) {
        collectScope(root);
      }
    }
    boolean progressed = true;
    while (progressed) {
      progressed = false;
      int j = 0;
      while (j < waiting.getSize()) {
        PendingLoad task = waiting.get(j);
        if ((root != null && !scope.contains(task.entry, true)) || !resolve(task)) {
          j++;
          continue;
        }
        waiting.removeIndex(j);
        progressed = true;
        changed = true;
        if (System.currentTimeMillis() >= deadline) {
          return true;
        }
      }
    }
    return changed;
  }

  /// Takes a load whose stage one is done, links the dependencies its loader reported, and moves it to the
  /// waiting list.
  private void collect(@NotNull PendingLoad task) {
    Entry entry = task.entry;
    if (entry.load != task) {
      return;
    }
    task.linked = true;
    FlixelArray<FlixelFile> found = task.found;
    FlixelArray<FlixelAssetParams> foundParams = task.foundParams;
    if (task.error == null && found != null && foundParams != null) {
      for (int i = 0; i < found.getSize(); i++) {
        if (!dependOn(entry, found.get(i), foundParams.get(i))) {
          break;
        }
      }
    }
    waiting.add(task);
  }

  /// Adds a dependency a loader reported, failing `parent` instead of throwing when it cannot be added.
  ///
  /// @return `false` when `parent` failed.
  private boolean dependOn(@NotNull Entry parent, @NotNull FlixelFile file, @Nullable FlixelAssetParams params) {
    Entry child;
    try {
      child = entryFor(file);
    } catch (IllegalArgumentException e) {
      fail(parent, file, e);
      return false;
    }
    if (child == parent || reaches(child, parent)) {
      fail(parent, file, new FlixelAssetCycleException(cycleChain(parent, child)));
      return false;
    }
    if (!acceptParams(child, params)) {
      failBecauseOf(parent, child, "is already loaded or loading with different parameters");
      return false;
    }
    link(parent, child);
    return true;
  }

  /// Gives `entry` the options it is about to be loaded with.
  ///
  /// @return `false` when `entry` is already loaded or loading with different options.
  private static boolean acceptParams(@NotNull Entry entry, @Nullable FlixelAssetParams params) {
    if (params == null || Objects.equals(entry.params, params)) {
      return true;
    }
    if (entry.load != null || entry.handle.isLoaded()) {
      return false;
    }
    entry.params = params;
    return true;
  }

  /// Records that `parent` needs `child`, and makes sure `child` is loading.
  private void link(@NotNull Entry parent, @NotNull Entry child) {
    FlixelArray<Entry> children = parent.children;
    if (children == null) {
      children = new FlixelArray<>();
      parent.children = children;
    } else if (children.contains(child, true)) {
      return;
    }
    children.add(child);
    child.parents++;
    child.handle.retain();
    startIfNeeded(child);
  }

  /// Tries to end a waiting load: fails it when a dependency failed, finishes it when all of them are loaded, and
  /// otherwise leaves it waiting.
  ///
  /// @return `true` when the load ended, either way.
  private boolean resolve(@NotNull PendingLoad task) {
    Entry entry = task.entry;
    if (entry.load != task) {
      return true;
    }
    if (entry.error == null && task.error != null) {
      fail(entry, null, task.error);
    }
    FlixelArray<Entry> children = entry.children;
    if (entry.error == null && children != null) {
      for (int i = 0; i < children.getSize(); i++) {
        Entry child = children.get(i);
        if (entries.get(child.key) != child) {
          failBecauseOf(entry, child, "was unloaded");
        } else if (child.error != null) {
          fail(entry, child.file, child.error.cause());
        } else if (child.loader == null && !child.handle.isLoaded()) {
          failBecauseOf(entry, child, "has no content");
        }
        if (entry.error != null) {
          break;
        }
      }
      if (entry.error == null) {
        for (int i = 0; i < children.getSize(); i++) {
          if (!children.get(i).handle.isLoaded()) {
            return false;
          }
        }
      }
    }
    if (entry.error == null) {
      finishTask(task);
    }
    entry.load = null;
    if (entry.error == null) {
      notify(Event.LOADED, entry);
    }
    finishedWeight += task.weight;
    return true;
  }

  /// Applies stage two of a load whose dependencies are ready, filling in the handle's content.
  private void finishTask(@NotNull PendingLoad task) {
    Entry entry = task.entry;
    Object data = task.data;
    if (data == null) {
      fail(entry, null, new IllegalStateException("The loader returned no data for '" + entry.key + "'."));
      return;
    }
    task.finishing = true;
    try {
      finishContent(task, entry, data);
    } catch (Exception e) {
      fail(entry, null, e);
    } finally {
      task.finishing = false;
    }
  }

  /// Marks `entry` as failed and logs why.
  private void fail(@NotNull Entry entry, @Nullable FlixelFile causeFile, @NotNull Throwable cause) {
    entry.error = new FlixelAssetError(Objects.requireNonNull(entry.file), causeFile, cause);
    notify(Event.FAILED, entry);
    if (causeFile == null) {
      log().error("Failed to load asset '{}'.", entry.key, cause);
    } else {
      log().error("Failed to load asset '{}' because of '{}'.", entry.key, causeFile.getKey(), cause);
    }
  }

  /// Calls every listener for one event, logging (instead of passing on) anything a listener throws.
  private void notify(@NotNull Event event, @NotNull Entry entry) {
    if (listeners.isEmpty()) {
      return;
    }
    calling.clear();
    calling.addAll(listeners);
    for (int i = 0; i < calling.getSize(); i++) {
      FlixelAssetListener listener = calling.get(i);
      try {
        switch (event) {
          case LOADED -> listener.onLoaded(entry.handle);
          case FAILED -> listener.onFailed(Objects.requireNonNull(entry.error));
          case UNLOADED -> listener.onUnloaded(entry.handle);
        }
      } catch (RuntimeException e) {
        log().error("An asset listener failed while handling '{}'.", entry.key, e);
      }
    }
    calling.clear();
  }

  /// Fails `entry` because one of its dependencies can never be ready.
  private void failBecauseOf(@NotNull Entry entry, @NotNull Entry child, @NotNull String reason) {
    fail(entry, child.file, new IllegalStateException("Dependency '" + child.key + "' " + reason + "."));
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

  /// Releases the dependencies of an unloaded entry, unloading each one that only existed for something else and that
  /// nothing uses anymore.
  private void releaseChildren(@NotNull Entry entry) {
    FlixelArray<Entry> children = entry.children;
    if (children == null) {
      return;
    }
    for (int i = 0; i < children.getSize(); i++) {
      Entry child = children.get(i);
      child.handle.release();
      child.parents--;
      if (!child.explicit && child.parents <= 0 && child.handle.getRefCount() == 0
          && entries.get(child.key) == child) {
        entries.remove(child.key);
        evict(child);
        notify(Event.UNLOADED, child);
        releaseChildren(child);
      }
    }
  }

  /// Removes a load from the pending or waiting list and tells the platform it was dropped.
  private void dropLoad(@NotNull PendingLoad task) {
    task.entry.load = null;
    if (pending.removeValue(task, true) || waiting.removeValue(task, true)) {
      finishedWeight += task.weight;
    }
    cancelLoad(task);
  }

  /// Fills [#scope] with `root` and everything it depends on.
  private void collectScope(@NotNull Entry root) {
    scope.clear();
    scope.add(root);
    for (int i = 0; i < scope.getSize(); i++) {
      FlixelArray<Entry> children = scope.get(i).children;
      if (children == null) {
        continue;
      }
      for (int j = 0; j < children.getSize(); j++) {
        Entry child = children.get(j);
        if (!scope.contains(child, true)) {
          scope.add(child);
        }
      }
    }
  }

  /// Returns whether `target` can be reached from `from` by following dependencies.
  private boolean reaches(@NotNull Entry from, @NotNull Entry target) {
    search.clear();
    search.add(from);
    for (int i = 0; i < search.getSize(); i++) {
      Entry current = search.get(i);
      if (current == target) {
        return true;
      }
      FlixelArray<Entry> children = current.children;
      if (children == null) {
        continue;
      }
      for (int j = 0; j < children.getSize(); j++) {
        Entry child = children.get(j);
        if (!search.contains(child, true)) {
          search.add(child);
        }
      }
    }
    return false;
  }

  /// Returns the loop that adding the dependency `parent -> child` would close, starting and ending at `parent`.
  @NotNull
  private String[] cycleChain(@NotNull Entry parent, @NotNull Entry child) {
    FlixelArray<Entry> path = new FlixelArray<>();
    findPath(child, parent, path);
    String[] chain = new String[path.getSize() + 1];
    chain[0] = parent.key;
    for (int i = 0; i < path.getSize(); i++) {
      chain[i + 1] = path.get(i).key;
    }
    return chain;
  }

  /// Fills `file` with one route of dependencies from `from` to `target`, both included.
  ///
  /// The dependency graph has no loops yet when this runs, so the search always ends.
  private static boolean findPath(@NotNull Entry from, @NotNull Entry target, @NotNull FlixelArray<Entry> path) {
    path.add(from);
    if (from == target) {
      return true;
    }
    FlixelArray<Entry> children = from.children;
    if (children != null) {
      for (int i = 0; i < children.getSize(); i++) {
        if (findPath(children.get(i), target, path)) {
          return true;
        }
      }
    }
    path.pop();
    return false;
  }

  @NotNull
  private FlixelAssetLoader<?, ?> loaderFor(@NotNull FlixelFile file) {
    String extension = extensionOf(file.getPath());
    if (extension.isEmpty()) {
      throw new IllegalArgumentException("Asset '" + file.getKey() + "' has no file extension.");
    }
    FlixelAssetLoader<?, ?> loader = loaders.get(extension);
    if (loader == null) {
      throw new IllegalArgumentException("No asset loader registered for '" + file.getKey() + "'.");
    }
    return loader;
  }

  /// Returns the lowercase extension of the last part of `file`, including its dot, or an empty string.
  @NotNull
  private static String extensionOf(@NotNull String path) {
    int dot = path.lastIndexOf('.');
    int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
    return dot > slash ? path.substring(dot).toLowerCase() : "";
  }

  /// Asks the loader how much a new load counts toward progress, falling back to `1` when it cannot tell.
  private static long estimateWeight(@NotNull PendingLoad task) {
    FlixelAssetLoader<?, ?> loader = task.entry.loader;
    if (loader == null) {
      return 1L;
    }
    try {
      return Math.max(1L, loader.estimateWeight(task, task.source));
    } catch (RuntimeException e) {
      return 1L;
    }
  }

  /// Throws the stored failure of `entry`, if it has one.
  private static void throwIfFailed(@NotNull Entry entry) {
    FlixelAssetError error = entry.error;
    if (error != null) {
      throw new IllegalStateException("Asset '" + entry.key + "' failed to load.", error.cause());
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
    for (String ext : TEXTURE_EXTENSIONS) {
      if (ext.equals(extension)) {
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
  /// [FlixelAsset#release()] or [#unload(FlixelFile)] call.
  ///
  /// @return Number of cached handles.
  public int getLoadedAssetCount() {
    return entries.getSize();
  }

  /// Installs a function that can send asset requests to another file, such as a mod's version of an image.
  ///
  /// The asset keeps the identity it was requested with; only its content comes from the other file. So the game keeps
  /// asking for `internal("images/hero.png")` and never needs to know a mod is active:
  ///
  /// ```java
  /// Flixel.assets.setFileResolver(file -> {
  ///   if (file.getRoot() != FlixelFileRoot.INTERNAL) {
  ///     return file; // Only the game's own files can be replaced.
  ///   }
  ///   FlixelFile modded = Flixel.files.local("mods/forest/" + file.getPath());
  ///   return modded.exists() ? modded : file;
  /// });
  /// ```
  ///
  /// The function runs when an asset starts loading. Assets that are already loaded stay as they are, so after
  /// switching mods, unload the affected assets and load them again.
  ///
  /// @param resolver The resolver to install, or `null` to always read the requested file.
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

    /// How much this load counts toward progress; main thread only.
    private long weight;

    @NotNull
    private final FlixelAssetManager owner;

    @NotNull
    private final Entry entry;

    /// The file the asset was requested with.
    @NotNull
    private final FlixelFile file;

    /// The file that is really read, which differs from [#file] for replaced and compressed files.
    @NotNull
    private final FlixelFile source;

    @Nullable
    private final FlixelAssetParams params;

    /// Dependencies reported during stage one. Only the thread running stage one writes it, and the main thread reads
    /// it after [#done] flips.
    @Nullable
    private FlixelArray<FlixelFile> found;

    /// The options of each dependency in [#found], parallel to it.
    @Nullable
    private FlixelArray<FlixelAssetParams> foundParams;

    @Nullable
    private volatile Object data;

    @Nullable
    private volatile Throwable error;

    private volatile boolean started;
    private volatile boolean done;

    /// Main thread only: stage one was collected and the load is waiting for its dependencies.
    private boolean linked;

    /// Main thread only: stage two is running.
    private boolean finishing;

    PendingLoad(@NotNull FlixelAssetManager owner, @NotNull Entry entry, @NotNull FlixelFile file,
        @NotNull FlixelFile source) {
      this.owner = owner;
      this.entry = entry;
      this.file = file;
      this.source = source;
      this.params = entry.params;
    }

    /// Executes stage one of the load, capturing the result or the failure.
    public void run() {
      started = true;
      FlixelAssetLoader<?, ?> loader = entry.loader;
      try {
        if (loader == null) {
          throw new IllegalStateException("Asset '" + entry.key + "' has no loader.");
        }
        data = loader.load(this, source);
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

    @Override
    public void depend(@NotNull FlixelFile dependency) {
      depend(dependency, null);
    }

    @Override
    public void depend(@NotNull FlixelFile dependency, @Nullable FlixelAssetParams dependencyParams) {
      if (!started || done) {
        throw new IllegalStateException("depend(...) can only be called from a loader's load(...) stage.");
      }
      FlixelArray<FlixelFile> list = found;
      FlixelArray<FlixelAssetParams> listParams = foundParams;
      if (list == null || listParams == null) {
        list = new FlixelArray<>();
        listParams = new FlixelArray<>();
        found = list;
        foundParams = listParams;
      }
      list.add(dependency);
      listParams.add(dependencyParams);
    }

    @NotNull
    @Override
    @SuppressWarnings("unchecked")
    public <T> T dependency(@NotNull FlixelFile dependency) {
      if (!finishing) {
        throw new IllegalStateException("dependency(...) can only be called from a loader's finish(...) stage.");
      }
      String key = dependency.getKey();
      FlixelArray<Entry> children = entry.children;
      if (children != null) {
        for (int i = 0; i < children.getSize(); i++) {
          Entry child = children.get(i);
          if (child.key.equals(key)) {
            return (T) child.handle.get();
          }
        }
      }
      throw new IllegalStateException("'" + key + "' is not a dependency of '" + entry.key + "'.");
    }

    @NotNull
    @Override
    public FlixelFile resolveSibling(@NotNull String relative) {
      FlixelFile wanted = file.sibling(relative);
      FlixelFile beside = source.sibling(relative);
      if (!beside.getKey().equals(wanted.getKey())) {
        // The file was replaced. Its neighbors win, unless the resolver already leads the normal request there.
        boolean ownNeighbor = isReadable(beside)
            && !owner.resolveFile(wanted).getKey().equals(beside.getKey());
        return ownNeighbor ? beside : wanted;
      }
      if (wanted.getRoot() == FlixelFileRoot.INTERNAL || wanted.getRoot() == FlixelFileRoot.ABSOLUTE
          || isReadable(wanted)) {
        return wanted;
      }
      FlixelFile bundled = Flixel.files.internal(FlixelAssetPaths.resolveSibling(file.getPath(), relative));
      return wanted.getPath().isEmpty() || isReadable(bundled) ? bundled : wanted;
    }

    /// Returns whether `candidate` can be loaded, either as it is or as a compressed texture.
    ///
    /// This runs on worker threads, so it must not touch the manager's texture cache.
    private boolean isReadable(@NotNull FlixelFile candidate) {
      if (candidate.exists()) {
        return true;
      }
      String path = candidate.getPath();
      String extension = extensionOf(path);
      return owner.compressedTextures && isTextureExtension(extension)
          && candidate.withPath(path.substring(0, path.length() - extension.length()) + ".ktx2").exists();
    }

    @NotNull
    @Override
    public FlixelFile getFile() {
      return file;
    }

    @NotNull
    @Override
    public FlixelFile getSourceFile() {
      return source;
    }

    @NotNull
    @Override
    public FlixelAssetManager getAssets() {
      return owner;
    }

    @Nullable
    @Override
    public FlixelAssetParams getParams() {
      return params;
    }

    public boolean isDone() {
      return done;
    }
  }

  /// One tracked asset: its handle, the loader that fills the handle in, its dependencies, and the load in flight for
  /// it, if any.
  private static final class Entry {

    /// How much the last load of this asset counted toward progress.
    long weight;

    @NotNull
    final String key;

    @NotNull
    final FlixelAsset<?> handle;

    /// The file the asset was requested with, or `null` for registered handles nobody asked for by file.
    @Nullable
    FlixelFile file;

    /// The file the last load reads or has read, or `null` before the first one.
    @Nullable
    FlixelFile source;

    /// `null` for handles added with [FlixelAssetManager#register(FlixelAsset)], which are never loaded.
    @Nullable
    FlixelAssetLoader<?, ?> loader;

    /// The extension [#loader] was picked for.
    @NotNull
    String extension;

    @Nullable
    PendingLoad load;

    /// The reason the last load failed, or `null` when it has not failed.
    @Nullable
    FlixelAssetError error;

    /// The options the asset is loaded with, or `null` for the loader's defaults.
    @Nullable
    FlixelAssetParams params;

    /// The assets this one needs, or `null` when it has none.
    @Nullable
    FlixelArray<Entry> children;

    /// How many assets depend on this one.
    int parents;

    /// Whether the game asked for this asset itself, rather than only through another asset's dependencies.
    boolean explicit;

    Entry(@NotNull String key, @Nullable FlixelFile file, @NotNull FlixelAsset<?> handle,
        @Nullable FlixelAssetLoader<?, ?> loader, @NotNull String extension) {
      this.key = key;
      this.file = file;
      this.handle = handle;
      this.loader = loader;
      this.extension = extension;
    }
  }

  /// Decodes image files into GPU textures held by [FlixelGraphic] handles.
  private static final class ImageLoader implements FlixelAssetLoader<FlixelGraphic, FlixelImage> {

    @NotNull
    @Override
    public FlixelGraphic createHandle(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
      return new FlixelGraphic(assets, file);
    }

    @NotNull
    @Override
    public FlixelImage load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
      byte[] bytes = file.readBytes();
      if (bytes.length == 0) {
        throw new IllegalStateException("Image file not found or empty: '" + file.getKey() + "'.");
      }
      ByteBuffer encoded = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
      encoded.put(bytes).flip();
      FlixelImage image = Flixel.graphics.decodeImage(encoded);
      if (image == null) {
        throw new IllegalStateException("Could not decode image: '" + file.getKey() + "'.");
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
    public FlixelDefaultAsset<String> createHandle(@NotNull FlixelAssetManager assets, @NotNull FlixelFile file) {
      return new FlixelDefaultAsset<>(assets, file);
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

  /// The kinds of events [FlixelAssetListener] hears about.
  private enum Event {
    LOADED,
    FAILED,
    UNLOADED
  }
}
