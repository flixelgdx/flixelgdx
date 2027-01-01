# Files and Assets: Loading, Caching, and Loading Screens

This guide explains how your game finds and reads files on every platform, the five file roots, where your assets should
live, how to let the player pick files, how the asset manager loads and caches images, sounds, and data, how to build a
loading screen, and how reference counting decides when memory is freed. For your own file formats, files that depend on
each other, and mods, continue with [Custom Assets](custom-assets.md).

## Table of contents

1. [Two layers: files and assets](#two-layers-files-and-assets)
2. [Where assets live](#where-assets-live)
3. [File handles](#file-handles)
4. [The five roots](#the-five-roots)
5. [Reading and writing files](#reading-and-writing-files)
6. [Listing a folder](#listing-a-folder)
7. [Opening zip archives](#opening-zip-archives)
8. [Letting the player choose files](#letting-the-player-choose-files)
9. [The asset manager](#the-asset-manager)
10. [Building a loading screen](#building-a-loading-screen)
11. [When something fails to load](#when-something-fails-to-load)
12. [Loading options](#loading-options)
13. [Getting a loaded asset](#getting-a-loaded-asset)
14. [Reference counting and unloading](#reference-counting-and-unloading)
15. [What the asset manager loads by default](#what-the-asset-manager-loads-by-default)
16. [Platform notes](#platform-notes)
17. [Naming rules that save headaches](#naming-rules-that-save-headaches)
18. [Check your understanding](#check-your-understanding)

## Two layers: files and assets

There are two layers, and it helps to know which one you are talking to.

- **Files** (`Flixel.files`, `FlixelFile`): "where is this file, and give me its bytes or text." Cheap, simple, no
  caching. Think of a library card catalog: it tells you where a book is, and lets you read it.
- **Assets** (`Flixel.assets`, `FlixelAsset`): "load this image or sound into memory once, decode it, and share it."
  Think of a librarian who fetches the book, keeps it on the front desk, and lends it to everyone who asks, keeping
  count of who still has it.

Most of the time you do not touch either directly: `sprite.loadGraphic(Flixel.files.internal("images/player.png"))`
and `Flixel.sound.play(...)` go through the asset manager for you. You reach for them when you read your own data files
or want to preload things on a loading screen.

## Where assets live

Generated projects have one `assets/` folder at the root, shared by every platform. Put images, sounds, fonts, and data
files there, in any folder structure you like:

```
assets/
  images/
    player.png
    tiles.png
  sounds/
    jump.ogg
  music/
    theme.ogg
  fonts/
    Nunito.ttf
  data/
    level1.json
```

Paths are always relative to `assets/` and always use forward slashes: `"images/player.png"`.

Tired of typing paths as strings? The assets plugin (`org.flixelgdx.assets`) generates an `Assets` class with a
constant for every file, so `"images/player.png"` becomes `Assets.Images.PLAYER_PNG` and a typo becomes a compile
error. See [Building and Shipping](building-and-shipping.md#asset-paths-the-assets-plugin).

## File handles

`Flixel.files` hands out `FlixelFile` handles. A handle is just an address: creating one is cheap and does not touch
the disk until you read from it.

```java
FlixelFile levelFile = Flixel.files.internal("data/level1.json");
if (levelFile.exists()) {
  String json = levelFile.readString();
}
```

| Method                          | Returns                                              |
|---------------------------------|------------------------------------------------------|
| `exists()`                      | Whether the file is there.                           |
| `isDirectory()`                 | Whether it is a folder.                              |
| `getPath()` / `getName()`       | Its path, and its name without the folders.          |
| `getAbsolutePath()`             | The full path on the device, where that makes sense. |
| `length()`                      | Its size in bytes.                                   |
| `readString()` / `readBytes()`  | Its contents.                                        |
| `writeString(...)` / `writeBytes(...)` | Write contents, where the root is writable.   |
| `delete()`                      | Delete it, where the root is writable.               |
| `list()` / `list(suffix)`       | The files in a folder.                               |

## The five roots

The root you pick says where to look:

| Root                              | Location                                                         | Typical use                                 |
|-----------------------------------|------------------------------------------------------------------|---------------------------------------------|
| `Flixel.files.internal(path)`     | Your `assets/` folder, bundled with the game.                    | Images, sounds, fonts, data. **95% of the time.** |
| `Flixel.files.classpath(path)`    | Resources on the Java classpath (inside your jar).               | Files packaged with code, such as window icons and shaders. |
| `Flixel.files.external(path)`     | The player's home directory.                                     | Screenshots or exports the player should find. |
| `Flixel.files.local(path)`        | The folder the game was started from.                            | Developer tools and debug output.           |
| `Flixel.files.absolute(path)`     | A full operating system path.                                    | Rare. Paths the player chose themselves.    |

Internal files are read-only on every platform. For save data, do not write files by hand; use
[`Flixel.save`](saving.md), which picks the right private location on every platform (including the browser, which
has no file system).

## Reading and writing files

```java
// Read bundled data.
String json = Flixel.files.internal("data/level1.json").readString();
byte[] raw = Flixel.files.internal("data/map.bin").readBytes();

// Write a screenshot or an export (desktop).
FlixelFile out = Flixel.files.external("MyGame/export.txt");
boolean ok = out.writeString("Hello!");
```

Write methods return `false` when the platform or root does not allow writing, so check the result. Parsing JSON and
XML is covered in [JSON and XML](data-serialization.md).

## Listing a folder

```java
FlixelFile[] levels = Flixel.files.internal("data/levels").list(".json");
for (int i = 0; i < levels.length; i++) {
  Flixel.info("Found level {}", levels[i].getName());
}
```

Listing creates an array, so do it once (for example when a level select screen opens), not every frame.

## Opening zip archives

`Flixel.files.zip(...)` unpacks a `.zip` archive into memory and hands you the files inside. It is handy for mods and
downloadable level packs, and works the same on desktop, Android, and the web.

```java
FlixelFile archive = Flixel.files.internal("mods/my_mod.zip");
Flixel.files.zip(archive, (contents, error) -> {
  if (error != null) {
    Flixel.error("Could not open the mod: {}", error.getMessage());
    return;
  }
  for (FlixelFile file : contents) {
    Flixel.info("Found {}", file.getPath()); // For example, images/hero.png.
  }
});
```

The files arrive through a **callback** because some platforms may need to finish the work later. The callback runs
exactly once, so put the code that needs the files inside it rather than after the `zip(...)` call.

| Archive                                                   | `contents`     | `error`      |
|-----------------------------------------------------------|----------------|--------------|
| A readable archive                                        | Its files      | `null`       |
| Missing, a folder, or zero bytes long                     | Empty          | `null`       |
| Not a zip, damaged, encrypted, or an unusual compression  | Empty          | What went wrong |

A few things to know:

- The archive can have any extension, so `my_mod.mod` works too.
- Folders are not listed on their own. They are part of each file's `getPath()`.
- The files are read-only and keep working after the callback ends.
- Files with unsafe names (such as `../../secrets.txt`) are skipped, so a mod cannot point outside its archive.
- Everything is unpacked at once, so open archives on a loading screen, and be careful with huge ones.

## Letting the player choose files

The host can show the operating system's file dialogs, which is the right way to import and export player-made content
(levels, replays, screenshots):

```java
// Let the player pick a level file.
Flixel.host.pickFile(files -> {
  if (files.length > 0) {
    loadCustomLevel(files[0].readString());
  }
}, "json");

// Let the player save an export.
Flixel.host.saveFile(levelJson, "my-level.json", saved -> Flixel.info("Saved: {}", saved));
```

`pickFiles(...)` allows choosing several files. The extensions after the listener filter what the dialog shows. On the
web, the browser only opens a file dialog in response to a click or key press, so call these from your button
handling code. Check `supportsFilePicker()` first.

To let the player choose a whole folder, such as a mod folder or a song library, use `pickFolder(...)`:

```java
if (Flixel.host.supportsFolderPicker()) {
  Flixel.host.pickFolder(folders -> {
    if (folders.length > 0) {
      FlixelFile[] songs = folders[0].list(".ogg");
      for (int i = 0; i < songs.length; i++) {
        importSong(songs[i]);
      }
    }
  });
}
```

`list()` only returns what is directly inside the folder. Call it again on any child whose `isDirectory()` is `true`
to go deeper. The folder picker works on desktop, Android, and most browsers. Where `supportsFolderPicker()` returns
`false`, offer `pickFiles(...)` instead.

On Android and the web, the chosen folder is read-only. On Android, looking inside it can be slow, so call `list()` while
loading rather than every frame. On the web, every file in the folder is read into memory before your listener runs, so
only ask for small folders there. The browser also leaves out empty subfolders.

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
(see [Custom Assets](custom-assets.md#giving-your-loader-options)).

When one file needs others to be ready first, such as a level that needs its tileset, list them when you queue it:
`Flixel.assets.queue("levels/forest.json", "tiles/forest.png")`. See
[Assets that need other assets](custom-assets.md#assets-that-need-other-assets).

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

Custom file formats (a level format, a dialog script) can be taught to the asset manager with `registerLoader(...)`. See
[Custom Assets](custom-assets.md).

## What the asset manager loads by default

| Extensions                                  | Handle content       |
|---------------------------------------------|----------------------|
| `.png`, `.jpg`, `.jpeg`, `.bmp`, `.tga`     | `FlixelGraphic` (a GPU texture) |
| `.mp3`, `.ogg`, `.wav`, `.flac`             | `FlixelSoundSource`  |
| `.txt`, `.xml`, `.json`                     | `String`             |
| `.ktx2` (Android only)                      | A compressed texture |

## Platform notes

- **Desktop:** internal files come from the `assets` folder (or from the jar in a packaged game), with the classpath as
  a fallback.
- **Web:** the build plugin writes a list of every asset (`assets/assets.txt`), and the browser downloads all of them
  before the game starts. File reads in game code are then instant memory lookups, never network requests. On the
  web, `readBytes()` on an image returns the encoded PNG or JPEG bytes, not decoded pixels; go through the asset
  manager (or `loadGraphic`) for images, so the browser's decoder runs. Use the HTML5 plugin's `excludes` option to keep
  files that only matter on other platforms out of the download.
- **Android:** with the Basis Universal plugin, PNGs are compressed at build time and loaded as `.ktx2` automatically;
  your code still asks for `.png`. See [Building and Shipping](building-and-shipping.md).

## Naming rules that save headaches

- **Use lowercase file names.** The web and Android are case-sensitive even when your desktop is not, so
  `Player.png` and `player.png` are different files there. A game that works on Windows and breaks in the browser is
  almost always this.
- **Use forward slashes**, never backslashes, on every platform.
- **Avoid spaces and special characters.** They work, but they cause trouble in URLs and build tools.

## Check your understanding

1. A sprite loads fine on Windows but is missing in the browser. What is the first thing to check?
2. Where should you save the player's progress: `Flixel.files.internal(...)` or something else?
3. Your loading bar freezes while loading, then jumps to 100%. What should you change?

(Answers: the capitalization of the file name and path; something else, `Flixel.save`, because internal files are
read-only; call `Flixel.assets.update(millis)` with a small budget every frame instead of `finishLoading()`.)

**Next:** [Custom Assets](custom-assets.md)
