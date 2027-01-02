# Assets: Loading, Sharing, and Making Your Own

An **asset** is a file the game loads into memory once and then shares, such as an image, a sound, or a level. This
guide covers the asset manager behind `Flixel.assets`: loading everything behind a loading screen, what to do when
something fails, and when memory is freed. The second half teaches it your own file formats, files that belong together,
and mods. For plain reading and writing, see [Files](files.md).

## Table of contents

1. [The asset manager](#the-asset-manager)
2. [What the asset manager loads by default](#what-the-asset-manager-loads-by-default)
3. [Building a loading screen](#building-a-loading-screen)
4. [When something fails to load](#when-something-fails-to-load)
5. [Loading options](#loading-options)
6. [Getting a loaded asset](#getting-a-loaded-asset)
7. [Reference counting and unloading](#reference-counting-and-unloading)
8. [Do you need a loader of your own?](#do-you-need-a-loader-of-your-own)
9. [Writing a loader](#writing-a-loader)
10. [Giving your loader options](#giving-your-loader-options)
11. [Assets that need other assets](#assets-that-need-other-assets)
12. [Mod support: redirecting asset paths](#mod-support-redirecting-asset-paths)
13. [Showing your assets in the debugger](#showing-your-assets-in-the-debugger)
14. [Check your understanding](#check-your-understanding)

## The asset manager

`Flixel.assets` loads files into memory once and shares them. Its job is to answer two questions: "is it loaded yet?"
and "who is still using it?"

Loading a big image or a long song the first time it is needed can cause a visible hitch in the middle of gameplay. The
asset manager lets you **preload** instead: queue everything at the start, load it a little at a time behind a loading
screen, then play without hitches. On platforms with threads, the slow part (reading and decoding) runs in the
background, and only the final step (uploading a texture to the GPU) happens on the main thread.

| Method                              | Purpose                                                            |
|-------------------------------------|--------------------------------------------------------------------|
| `queue(path)`                       | Queue an asset for loading. Does not wait.                         |
| `update()`                          | Make progress on the queue. Returns `true` when everything is ready. |
| `update(millis)`                    | Like `update()`, but finishes assets for at most `millis` ms.      |
| `getProgress()`                     | From 0 to 1, weighted by file size, for a loading bar.             |
| `isLoaded(path)`                    | Whether one asset is ready.                                        |
| `finishLoading()`                   | Block until the whole queue is loaded.                             |
| `finishLoadingAsset(path)`          | Block until one asset is loaded.                                   |
| `get(path)`                         | The asset's handle (a `FlixelAsset`).                              |
| `unload(path)`                      | Remove an asset and free its memory.                               |
| `getState(path)`                    | Where one asset is: queued, loading, loaded, failed, and so on.    |
| `getError(path)`                    | Why one asset failed to load, or `null`.                           |
| `getFailedCount()`                  | How many assets failed to load.                                    |
| `getDiagnostics()`                  | A text report of every cached asset, for debugging.                |

## What the asset manager loads by default

| Extensions                                  | Handle content       |
|---------------------------------------------|----------------------|
| `.png`, `.jpg`, `.jpeg`, `.bmp`, `.tga`     | `FlixelGraphic` (a GPU texture) |
| `.mp3`, `.ogg`, `.wav`, `.flac`             | `FlixelSoundSource`  |
| `.txt`, `.xml`, `.json`                     | `String`             |
| `.ktx2` (Android only)                      | A compressed texture |

## Building a loading screen

```java
public class LoadingState extends FlixelState {

  private FlixelBar bar;

  @Override
  public void create() {
    super.create();
    Flixel.assets.queue("images/player.png");
    Flixel.assets.queue("images/tiles.png");
    Flixel.assets.queue("music/theme.ogg");
    Flixel.assets.queue("sounds/explosion.ogg");

    bar = new FlixelBar(170f, 170f, 300f, 12f).setRange(0f, 1f);
    bar.setTrack(Flixel.assets::getProgress);
    add(bar);
  }

  @Override
  public void update(float elapsed) {
    super.update(elapsed);
    // Spend at most 10 ms per frame loading, so the bar keeps animating.
    if (Flixel.assets.update(10)) {
      Flixel.switchState(MenuState::new);
    }
  }
}
```

`getProgress()` weighs each asset by its file size, so one long song moves the bar about as far as it takes to load,
instead of counting the same as a tiny text file.

The number you pass to `update(millis)` is a limit, not a delay. Files load on background workers at full speed
either way; the budget only caps how long one frame spends on the main-thread part, such as uploading textures. With
small assets, everything finishes well within the budget and `update(10)` behaves exactly like `update()`. With many
large textures becoming ready at once, the budget spreads their uploads over several frames, so the loading screen
keeps animating instead of freezing for a moment. A budget of `0` finishes exactly one asset per call, which is handy
for watching the order things load in.

Make the loading state your game's first state, and every later `loadGraphic(...)` finds its image already in memory.

### Loading a whole level at once with a group

When a set of assets belongs together (everything one level needs), put it in a `FlixelAssetGroup`. Queue the group
like a single asset, keep it in a field, and ask the group itself how far along it is:

```java
private final FlixelAssetGroup forest = new FlixelAssetGroup("forest")
    .add("levels/forest.json", "music/forest.ogg") // A member can have dependencies too.
    .add("tiles/forest.png")
    .add("sounds/birds.ogg");

@Override
public void create() {
  super.create();
  Flixel.assets.queue(forest);
  bar = new FlixelBar(170f, 170f, 300f, 12f).setRange(0f, 1f);
  bar.setTrack(forest::getProgress);
  add(bar);
}

@Override
public void update(float elapsed) {
  super.update(elapsed);
  Flixel.assets.update(10);
  if (forest.isDone()) {
    Flixel.switchState(ForestState::new);
  }
}
```

The group holds a reference to each of its assets. When you leave the level for good, `Flixel.assets.unload(forest)`
frees every asset in it that nothing else still uses, so two groups can share a texture without one pulling it out
from under the other.

## When something fails to load

A missing or broken file does not crash the loading screen. The asset manager logs the problem, marks the asset as
failed, and moves on, so `update()` still returns `true` once the whole queue has been tried. Check for failures
before switching states:

```java
if (Flixel.assets.update(10)) {
  if (Flixel.assets.getFailedCount() > 0) {
    FlixelArray<FlixelAssetError> errors = new FlixelArray<>();
    Flixel.assets.getErrors(errors);
    for (FlixelAssetError error : errors) {
      Flixel.error("Could not load {}: {}", error.path(), error.cause().getMessage());
    }
    return;
  }
  Flixel.switchState(MenuState::new);
}
```

A failed asset stays failed: asking its handle for content throws an `IllegalStateException` whose cause is the
original error, instead of quietly trying (and stalling) again in the middle of gameplay. To try again, for example
after the player picks "Retry", queue it once more with `Flixel.assets.queue(path)`.

To hear about failures (or finished loads, or unloads) as they happen instead of checking afterward, add a
listener. Override only the methods you need:

```java
Flixel.assets.addListener(new FlixelAssetListener() {
  @Override
  public void onFailed(@NotNull FlixelAssetError error) {
    Flixel.warn("Missing asset: {}", error.path());
  }
});
```

## Loading options

Some loaders accept options that change how one asset is loaded. Pass them as the second argument to `queue(...)`:

```java
// A long track that is rarely played: do not decode it ahead of time.
Flixel.assets.queue("music/credits.ogg", FlixelSoundParams.LAZY);
```

An asset is loaded once, with one set of options. Queuing it again with the same options (or none) is fine, but
different options throw while it is loaded or loading, because two parts of the game would otherwise expect two
different versions of the same file. Unload it first if you really need to reload it differently. Custom loaders can
define their own options by implementing `FlixelAssetParams`, preferably as a `record`, and reading `ctx.getParams()`
(see [Giving your loader options](#giving-your-loader-options)).

When one file needs others to be ready first, such as a level that needs its tileset, list them when you queue it:
`Flixel.assets.queue("levels/forest.json", "tiles/forest.png")`. See
[Assets that need other assets](#assets-that-need-other-assets).

## Getting a loaded asset

`get(path)` returns a `FlixelAsset<T>` handle, where `T` depends on the file type: `FlixelGraphic` for images,
`FlixelSoundSource` for audio, and `String` for text files. Call `get()` on the handle for the content:

```java
FlixelAsset<FlixelGraphic> asset = Flixel.assets.get("images/player.png");
sprite.loadGraphic(asset.get());
```

Multiple calls with the same path return the same handle. If you ask for the wrong type
(`FlixelAsset<String>` for a PNG), you get a `ClassCastException` when you use it.

## Reference counting and unloading

Loaded assets stay in memory until you unload them. Nothing is thrown away automatically when you switch states, so you
stay in control of when memory is freed (and a level you return to does not have to load again).

To make unloading safe, every asset counts its users:

- `retain()` says "I am using this." The count goes up.
- `release()` says "I am done." The count goes down.

Sprites do this for you when they load a graphic and when they are destroyed. When you hold an asset yourself, follow
the same rule:

```java
private FlixelAsset<FlixelGraphic> bossArt;

@Override
public void create() {
  super.create();
  bossArt = Flixel.assets.get("images/boss.png");
  bossArt.retain();
}

@Override
public void destroy() {
  bossArt.release();
  super.destroy();
}
```

When you want the memory back (for example, after the last level that uses a huge background), call
`Flixel.assets.unload(path)`. It frees GPU memory immediately. If the count is still above zero, it logs a warning and
unloads anyway, so anything still holding the old handle gets an `IllegalStateException` ("was unloaded") the next
time it asks for the content, instead of the asset quietly loading again; that warning is a sign of a missing
`release()`.

Custom file formats (a level format, a dialog script) can be taught to the asset manager with `registerLoader(...)`,
which the next sections cover.

## Do you need a loader of your own?

A **loader** is a small class that turns one kind of file into something your game can use. Think of a translator: the
file speaks one language, your game speaks another, and the loader sits in between.

You do not need one for every data file. Text files are already assets, so a small JSON file can be loaded and parsed in
a couple of lines (see [JSON and XML](data-serialization.md)). A loader is worth writing when:

- Parsing is slow enough to cause a hitch. A loader can do it in the background, behind your loading screen.
- Many places use the same file. A loader parses it once, and everyone shares the result.
- The file needs other files, such as a level that needs its tileset.

## Writing a loader

Extend `FlixelAssetLoader` and register it for a file extension. A loader has two type parameters: the handle game code
receives, and the plain data it passes between its two loading stages. Loading has two stages so platforms with threads
can do the slow part in the background:

1. `load(...)` reads and parses the file into plain data. It may run on a worker thread, so it must not touch the GPU
   or other main-thread-only systems.
2. `finish(...)` runs on the main thread and hands the finished content to the handle, for example by uploading pixels
   to the GPU first.

`createHandle(...)` builds the empty handle game code receives from `Flixel.assets.get(...)`. The handle keeps the
content once `finish(...)` fills it in, and `unload(...)` frees it again (by default, by destroying the handle when it
can be destroyed).

```java
// A level format: JSON text parsed into a LevelData object.
Flixel.assets.registerLoader(".level", new FlixelAssetLoader<FlixelDefaultAsset<LevelData>, LevelData>() {
  @Override
  public FlixelDefaultAsset<LevelData> createHandle(FlixelAssetManager assets, String path) {
    return new FlixelDefaultAsset<>(assets, path);
  }

  @Override
  public LevelData load(FlixelLoadContext ctx, FlixelFile file) {
    return LevelDataJsonSerializer.fromJson(FlixelJson.parse(file.readString()));
  }

  @Override
  public void finish(FlixelLoadContext ctx, FlixelDefaultAsset<LevelData> handle, LevelData data) {
    handle.set(data);
  }
});

// Then it works like any other asset:
Flixel.assets.queue("levels/forest.level");
LevelData forest = Flixel.assets.<LevelData>get("levels/forest.level").get();
```

## Giving your loader options

Some callers want the same file loaded differently, the way `FlixelSoundParams.LAZY` changes how a sound loads (see
[Loading options](#loading-options)). To offer options of your own, define a `record` that implements
`FlixelAssetParams` and read it from the context. Fall back to a default when no options were given:

```java
public record LevelParams(boolean includeSecrets) implements FlixelAssetParams {}

@Override
public LevelData load(FlixelLoadContext ctx, FlixelFile file) {
  boolean secrets = ctx.getParams() instanceof LevelParams params && params.includeSecrets();
  return LevelData.parse(file.readString(), secrets);
}

// Elsewhere:
Flixel.assets.queue("levels/forest.level", new LevelParams(true));
```

## Assets that need other assets

Some files are useless on their own: a sprite atlas needs its image, and a level needs its tileset and music. The asset
manager can track these **dependencies** so you never load them in the wrong order.

There are two ways to declare one: when you queue the asset, or from inside its loader.

### Declaring dependencies when you queue

List them after the asset's own path:

```java
// forest.json is not finished until its tileset and music have loaded too.
Flixel.assets.queue("levels/forest.json", "tiles/forest.png", "music/forest.ogg");
```

### Declaring dependencies in a loader

A file often names another file it needs, such as an atlas that names its image. Report it from `load(...)` with
`ctx.depend(...)`, and pick it up in `finish(...)` with `ctx.dependency(...)`. The manager queues the image, keeps your
worker parsing in the meantime, and only calls `finish(...)` once the image has loaded:

```java
@Override
public AtlasData load(FlixelLoadContext ctx, FlixelFile file) {
  AtlasData data = AtlasData.parse(file.readString());
  // "forest.png" next to "tiles/forest.atlas" becomes "tiles/forest.png".
  data.imagePath = ctx.resolveSibling(data.imageName);
  ctx.depend(data.imagePath);
  return data;
}

@Override
public void finish(FlixelLoadContext ctx, FlixelDefaultAsset<Atlas> handle, AtlasData data) {
  FlixelGraphic image = ctx.dependency(data.imagePath); // Always loaded by now.
  handle.set(new Atlas(data, image));
}
```

If the image fails to load, the atlas fails too, and unloading the atlas also unloads the image when nothing else uses
it.

### How dependencies behave

Either way, every file still reads in parallel. Only the last step of an asset (its `finish(...)`, such as a GPU
upload) waits for its dependencies, a bit like starting to chop vegetables while the oven preheats. A few rules keep
this predictable:

- **Failures travel upward.** If `tiles/forest.png` is missing, `levels/forest.json` fails too, and its error's
  `causePath()` names the image.
- **Loops are caught.** If two assets end up needing each other, they fail with a `FlixelAssetCycleException` that
  spells out the loop (`a.json -> b.xml -> a.json`). Adding a loop yourself with `queue(...)` throws it right away.
- **Owners keep their dependencies alive.** An asset holds a reference to each of its dependencies. When you unload
  it, dependencies that were only loaded because of it, and that nothing else uses, are unloaded too. Anything you
  queued or asked for yourself stays until you unload it.

`Flixel.assets.getDependencies(path, out)` lists what an asset needs, and `getState(path)` reports `WAITING` while an
asset's own file is read but its dependencies are still loading.

## Mod support: redirecting asset paths

Every asset read in the framework asks a **file resolver** which file a path refers to. Replace it to let players
override assets with their own, for example from a `mods` folder next to the game:

```java
Flixel.assets.setFileResolver(path -> {
  FlixelFile modded = Flixel.files.local("mods/" + path);
  if (modded.exists()) {
    return modded; // A player's replacement wins.
  }
  return Flixel.files.internal(path);
});
```

Because every load goes through the resolver, sprites, sounds, and data all pick up mods without other code changes.

If your mods come as `.zip` archives, unpack them with [`Flixel.files.zip(...)`](files.md#opening-zip-archives). To let
the player pick a mod folder, use the [folder picker](files.md#choosing-a-folder).

## Showing your assets in the debugger

Assets from your own loaders are listed in the debugger's Assets panel automatically. To show more than their path and
type, such as a preview of a level, write a viewer. See
[Extending the Debugger](../debugging/debugger-extending.md#your-assets-in-the-assets-panel).

## Check your understanding

1. Your loading bar freezes while loading, then jumps to 100%. What should you change?
2. You unload a texture and the log warns that something still uses it. What is probably missing?
3. Your custom asset loader uploads a texture inside `load(...)` and crashes on desktop. Why?
4. How can players override a sprite's image without you changing any loading code?
5. `levels/forest.json` fails to load, but the file is fine. Where do you look next?

(Answers: call `Flixel.assets.update(millis)` with a small budget every frame instead of `finishLoading()`; a
`release()` for an asset you retained; `load(...)` may run on a worker thread, and GPU work must happen on the main
thread, in `finish(...)`; with a custom file resolver on `Flixel.assets` that checks a mods folder first; at its
dependencies, because a missing dependency makes the asset fail too, and the error's `causePath()` names the file that
caused it.)

**Next:** [Saving Progress](saving.md)
