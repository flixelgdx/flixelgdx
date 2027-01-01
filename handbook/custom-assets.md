# Custom Assets: Your Own File Formats, Dependencies, and Mods

The asset manager already knows images, sounds, and text. This guide shows how to go further: teach it your own file
formats, tell it which files belong together so they load in the right order, and let players swap your files for their
own. It builds on [Files and Assets](files-and-assets.md), so read that one first.

## Table of contents

1. [Do you need a loader?](#do-you-need-a-loader)
2. [Writing a loader](#writing-a-loader)
3. [Giving your loader options](#giving-your-loader-options)
4. [Assets that need other assets](#assets-that-need-other-assets)
5. [Mod support: redirecting asset paths](#mod-support-redirecting-asset-paths)
6. [Showing your assets in the debugger](#showing-your-assets-in-the-debugger)
7. [Check your understanding](#check-your-understanding)

## Do you need a loader?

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
[Loading options](files-and-assets.md#loading-options)). To offer options of your own, define a `record` that implements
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

If your mods come as `.zip` archives, unpack them with
[`Flixel.files.zip(...)`](files-and-assets.md#opening-zip-archives). To let the player pick a mod folder, use the
[folder picker](files-and-assets.md#letting-the-player-choose-files).

## Showing your assets in the debugger

Assets from your own loaders are listed in the debugger's Assets panel automatically. To show more than their path and
type, such as a preview of a level, write a viewer. See
[Extending the Debugger](debugger-extending.md#your-assets-in-the-assets-panel).

## Check your understanding

1. Your custom asset loader uploads a texture inside `load(...)` and crashes on desktop. Why?
2. How can players override a sprite's image without you changing any loading code?
3. `levels/forest.json` fails to load, but the file is fine. Where do you look next?

(Answers: `load(...)` may run on a worker thread, and GPU work must happen on the main thread, in `finish(...)`; with a
custom file resolver on `Flixel.assets` that checks a mods folder first; at its dependencies, because a missing
dependency makes the asset fail too, and the error's `causePath()` names the file that caused it.)

**Next:** [Saving Progress](saving.md)
