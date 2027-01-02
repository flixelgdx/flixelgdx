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
12. [Loading assets from other places](#loading-assets-from-other-places)
13. [Mod support: redirecting assets](#mod-support-redirecting-assets)
14. [Showing your assets in the debugger](#showing-your-assets-in-the-debugger)
15. [Check your understanding](#check-your-understanding)

## The asset manager

`Flixel.assets` loads files into memory once and shares them. Its job is to answer two questions: "is it loaded yet?"
and "who is still using it?" You name an asset with a [file handle](files.md#file-handles), the same kind
`loadGraphic(...)` and `Flixel.sound.play(...)` take.

Loading a big image or a long song the first time it is needed can cause a visible hitch in the middle of gameplay. The
asset manager lets you **preload** instead: queue everything at the start, load it a little at a time behind a loading
screen, then play without hitches. On platforms with threads, the slow part (reading and decoding) runs in the
background, and only the final step (uploading a texture to the GPU) happens on the main thread.

| Method                              | Purpose                                                            |
|-------------------------------------|--------------------------------------------------------------------|
| `queue(file)`                       | Queue an asset for loading. Does not wait.                         |
| `update()`                          | Make progress on the queue. Returns `true` when everything is ready. |
| `update(millis)`                    | Like `update()`, but finishes assets for at most `millis` ms.      |
| `getProgress()`                     | From 0 to 1, weighted by file size, for a loading bar.             |
| `isLoaded(file)`                    | Whether one asset is ready.                                        |
| `finishLoading()`                   | Block until the whole queue is loaded.                             |
| `finishLoadingAsset(file)`          | Block until one asset is loaded.                                   |
| `get(file)`                         | The asset's handle (a `FlixelAsset`).                              |
| `unload(file)`                      | Remove an asset and free its memory.                               |
| `getState(file)`                    | Where one asset is: queued, loading, loaded, failed, and so on.    |
| `getError(file)`                    | Why one asset failed to load, or `null`.                           |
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
    Flixel.assets.queue(Flixel.files.internal("images/player.png"));
    Flixel.assets.queue(Flixel.files.internal("images/tiles.png"));
    Flixel.assets.queue(Flixel.files.internal("music/theme.ogg"));
    Flixel.assets.queue(Flixel.files.internal("sounds/explosion.ogg"));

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
    // A member can have dependencies too.
    .add(Flixel.files.internal("levels/forest.json"), Flixel.files.internal("music/forest.ogg"))
    .add(Flixel.files.internal("tiles/forest.png"))
    .add(Flixel.files.internal("sounds/birds.ogg"));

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
after the player picks "Retry", queue it once more with `Flixel.assets.queue(error.file())`.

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
Flixel.assets.queue(Flixel.files.internal("music/credits.ogg"), FlixelSoundParams.LAZY);
```

An asset is loaded once, with one set of options. Queuing it again with the same options (or none) is fine, but
different options throw while it is loaded or loading, because two parts of the game would otherwise expect two
different versions of the same file. Unload it first if you really need to reload it differently. Custom loaders can
define their own options by implementing `FlixelAssetParams`, preferably as a `record`, and reading `ctx.getParams()`
(see [Giving your loader options](#giving-your-loader-options)).

When one file needs others to be ready first, such as a level that needs its tileset, list them after it when you queue it. See
[Assets that need other assets](#assets-that-need-other-assets).

## Getting a loaded asset

`get(file)` returns a `FlixelAsset<T>` handle, where `T` depends on the file type: `FlixelGraphic` for images,
`FlixelSoundSource` for audio, and `String` for text files. Call `get()` on the handle for the content:

```java
FlixelAsset<FlixelGraphic> asset = Flixel.assets.get(Flixel.files.internal("images/player.png"));
sprite.loadGraphic(asset.get());
```

Multiple calls with the same file return the same handle. If you ask for the wrong type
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
  bossArt = Flixel.assets.get(Flixel.files.internal("images/boss.png"));
  bossArt.retain();
}

@Override
public void destroy() {
  bossArt.release();
  super.destroy();
}
```

When you want the memory back (for example, after the last level that uses a huge background), call
`Flixel.assets.unload(file)`. It frees GPU memory immediately. If the count is still above zero, it logs a warning and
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
  public FlixelDefaultAsset<LevelData> createHandle(FlixelAssetManager assets, FlixelFile file) {
    return new FlixelDefaultAsset<>(assets, file);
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
Flixel.assets.queue(Flixel.files.internal("levels/forest.level"));
LevelData forest = Flixel.assets.<LevelData>get(Flixel.files.internal("levels/forest.level")).get();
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
Flixel.assets.queue(Flixel.files.internal("levels/forest.level"), new LevelParams(true));
```

## Assets that need other assets

Some files are useless on their own: a sprite atlas needs its image, and a level needs its tileset and music. The asset
manager can track these **dependencies** so you never load them in the wrong order.

There are two ways to declare one: when you queue the asset, or from inside its loader.

### Declaring dependencies when you queue

List them after the asset's own file:

```java
// forest.json is not finished until its tileset and music have loaded too.
Flixel.assets.queue(
    Flixel.files.internal("levels/forest.json"),
    Flixel.files.internal("tiles/forest.png"),
    Flixel.files.internal("music/forest.ogg"));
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
  data.imageFile = ctx.resolveSibling(data.imageName);
  ctx.depend(data.imageFile);
  return data;
}

@Override
public void finish(FlixelLoadContext ctx, FlixelDefaultAsset<Atlas> handle, AtlasData data) {
  FlixelGraphic image = ctx.dependency(data.imageFile); // Always loaded by now.
  handle.set(new Atlas(data, image));
}
```

If the image fails to load, the atlas fails too, and unloading the atlas also unloads the image when nothing else uses
it.

Use `ctx.resolveSibling(...)` instead of building paths yourself. It looks next to the file that was really read, so an
atlas inside a mod finds the mod's own image, and it falls back to the game's image when the mod has none.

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

`Flixel.assets.getDependencies(file, out)` lists what an asset needs, and `getState(file)` reports `WAITING` while an
asset's own file is read but its dependencies are still loading.

## Loading assets from other places

The asset manager follows the root of the handle you give it, so assets do not have to live in `assets/`:

```java
sprite.loadGraphic(Flixel.files.local("mods/forest/boss.png"));             // Next to the game.
Flixel.sound.play(Flixel.files.external("MyGame/recording.wav"));           // The player's own folder.
Flixel.assets.queue(Flixel.files.absolute("/home/ada/levels/castle.json")); // A full path.
```

Files from a [zip archive](files.md#opening-zip-archives) and files or folders
[the player picked](files.md#letting-the-player-choose-files) work the same way. A few things to know:

- **The root is part of the identity.** `internal("hero.png")` and `local("hero.png")` are two assets, and so are
  `images/hero.png` in two different zip archives. Load, check, and unload an asset with a handle from the same root.
- **Outside files are cached too.** A file that changes on disk keeps its old content until you unload the asset. This
  also counts for sounds, so unload one-time sounds (such as a preview of a picked file) when you are done with them.
- **The web has no folders to read.** There, `local(...)` and `external(...)` are small entries in the browser's storage,
  so mods usually arrive as a zip archive or a picked folder. As with every image on the web, queue those images and
  wait for them.

## Mod support: redirecting assets

A mod usually does two things: it adds new files, and it replaces some of the game's own. Adding files needs nothing
special; load them from the mod as shown above.

To replace files, install a **file resolver**. It sees every request and may answer with another file:

```java
FlixelFile mod = Flixel.files.local("mods/forest");
Flixel.assets.setFileResolver(file -> {
  if (file.getRoot() != FlixelFileRoot.INTERNAL) {
    return file; // Only the game's own files can be replaced.
  }
  FlixelFile modded = mod.child(file.getPath());
  return modded.exists() ? modded : file; // A player's replacement wins.
});
```

It works like mail forwarding. The game still asks for `internal("images/player.png")`, and that is still the asset's
name everywhere, but the picture comes from `mods/forest/images/player.png` when the mod has one.

- **Mods beat compressed textures.** The resolver runs before the search for a `.ktx2` file, so a mod's `player.png`
  wins over the game's own `player.ktx2`.
- **Switching mods means reloading.** The resolver runs when an asset starts loading. After changing mods, unload the
  affected assets and load them again.
- **The resolver may run on a worker thread,** so keep it short and do not change shared state in it.

Images, sounds, text, shaders, fonts, and the data files of Sparrow and Adobe Animate atlases all go through the
resolver. Files you read yourself do not; wrap them in `Flixel.assets.resolveFile(file)` to let mods replace them.

If your mods come as `.zip` archives, unpack them with [`Flixel.files.zip(...)`](files.md#opening-zip-archives) and use
`contents[0].withPath(file.getPath())` to look up a path in the same archive. To let the player pick a mod folder, use
the [folder picker](files.md#choosing-a-folder); the folder it gives you can take the place of `mod` above. Looking
inside a picked folder is slow on Android, so copy or index large mods first.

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
