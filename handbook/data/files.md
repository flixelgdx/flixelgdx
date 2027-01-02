# Files: Finding, Reading, Writing, and Picking Them

This guide explains how your game works with files on every platform: where your files live, the five places a path can
start from, how to read, write, and list files, how to open zip archives, and how to let the player pick files of their
own. To load images and sounds once and share them, continue with [Assets](assets.md) afterward.

## Table of contents

1. [Files or assets?](#files-or-assets)
2. [Where your files live](#where-your-files-live)
3. [File handles](#file-handles)
4. [The five roots](#the-five-roots)
5. [Reading files](#reading-files)
6. [Writing and deleting files](#writing-and-deleting-files)
7. [Which place should I use?](#which-place-should-i-use)
8. [Listing a folder](#listing-a-folder)
9. [Opening zip archives](#opening-zip-archives)
10. [Letting the player choose files](#letting-the-player-choose-files)
11. [Files that only exist in memory](#files-that-only-exist-in-memory)
12. [Platform notes](#platform-notes)
13. [Naming rules that save headaches](#naming-rules-that-save-headaches)
14. [Check your understanding](#check-your-understanding)

## Files or assets?

There are two layers, and it helps to know which one you are talking to.

- **Files** (`Flixel.files`, `FlixelFile`): "where is this file, and give me its bytes or text." Cheap, simple, no
  caching. Think of a library card catalog: it tells you where a book is, and lets you read it.
- **Assets** (`Flixel.assets`, `FlixelAsset`): "load this image or sound into memory once, decode it, and share it."
  Think of a librarian who fetches the book, keeps it on the front desk, and lends it to everyone who asks, keeping
  count of who still has it.

Most of the time you do not touch either directly: `sprite.loadGraphic(Flixel.files.internal("images/player.png"))` and
`Flixel.sound.play(...)` go through the asset manager for you. Here is how to choose when you do:

| You want to                                                  | Use                                          |
|--------------------------------------------------------------|----------------------------------------------|
| Show an image or play a sound                                | A file handle, passed to the sprite or sound |
| Load things ahead of time, behind a loading screen           | [Assets](assets.md)                          |
| Read a small data file of your own, such as a level          | Files (this guide)                           |
| Save the player's progress or settings                       | [`Flixel.save`](saving.md)                   |
| Export a level or replay, or import one from the player      | [The file dialogs](#letting-the-player-choose-files) |

## Where your files live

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

Tired of typing paths as strings? The assets plugin (`org.flixelgdx.assets`) generates an `Assets` class with a constant
for every file, so `"images/player.png"` becomes `Assets.Images.PLAYER_PNG` and a typo becomes a compile error. See
[Project Tools](../foundations/project-tools.md#asset-paths-the-assets-plugin).

## File handles

`Flixel.files` hands out `FlixelFile` handles. A handle is just an address: creating one is cheap and does not touch the
disk until you ask it something. Like an address written on an envelope, it can also point at a house that does not
exist, which is why `exists()` is there.

```java
FlixelFile levelFile = Flixel.files.internal("data/level1.json");
if (levelFile.exists()) {
  String json = levelFile.readString();
}
```

| Method                                 | Returns                                                              |
|----------------------------------------|----------------------------------------------------------------------|
| `exists()`                             | Whether the file is there.                                           |
| `isDirectory()`                        | Whether it is a folder.                                              |
| `getPath()`                            | The path you asked for, such as `data/level1.json`.                  |
| `getName()`                            | The last part of the path, such as `level1.json`.                    |
| `getAbsolutePath()`                    | The full path on the device, where that makes sense.                 |
| `length()`                             | Its size in bytes, or 0 when it is missing.                          |
| `readString()` / `readBytes()`         | Its contents.                                                        |
| `writeString(...)` / `writeBytes(...)` | `true` when the contents were written. Only some roots allow it.     |
| `delete()`                             | `true` when the file was removed. Only some roots allow it.          |
| `list()` / `list(suffix)`              | The files and folders directly inside a folder.                      |
| `child(path)`                          | A file inside this folder, such as `child("images/hero.png")`.       |
| `sibling(path)`                        | A file by a path relative to this file's folder, such as `sibling("../icon.png")`. |
| `getRoot()`                            | Which root it came from, such as `INTERNAL` or `LOCAL`.              |
| `getKey()`                             | Text that identifies the file, root included, such as `local:mods/hero.png`. |

Use `getPath()` and `getName()` for your own logic, and keep `getAbsolutePath()` for messages. On the web and for some
Android files it is not a path on a disk at all. To tell whether two handles mean the same file, compare `getKey()`.

## The five roots

The **root** you pick says where a path starts:

| Root                              | Typical use                                                                    |
|-----------------------------------|--------------------------------------------------------------------------------|
| `Flixel.files.internal(path)`     | Images, sounds, fonts, and data that ship with the game. **95% of the time.**  |
| `Flixel.files.classpath(path)`    | Files packaged with code, such as window icons and shaders.                    |
| `Flixel.files.external(path)`     | Files the game writes for the player, such as screenshots or exports.          |
| `Flixel.files.local(path)`        | Developer tools, debug output, and a `mods` folder next to a desktop game.     |
| `Flixel.files.absolute(path)`     | Rare. A full operating system path, such as one the player typed.              |

The same root leads to a different place on each platform, because a phone and a browser have no "home folder" to share:

| Root        | Desktop                                                       | Web                                  | Android                                     |
|-------------|---------------------------------------------------------------|--------------------------------------|---------------------------------------------|
| `internal`  | The `assets/` folder, or the game's jar when it is packaged   | Files downloaded before the game starts | The assets inside the app                |
| `classpath` | Resources inside the jar                                      | The same downloaded files            | Resources inside the app                    |
| `external`  | The player's home folder                                      | The browser's `localStorage`         | The app's own folder on shared storage      |
| `local`     | The folder the game was started from                          | The browser's `localStorage`         | The app's private folder                    |
| `absolute`  | Any path the player may access                                | Not useful                           | Any path the app may access                 |

Treat `internal` and `classpath` as **read-only**. Writing to an internal file may appear to work while you develop on
desktop, because it is an ordinary file in your project then, but it fails in a packaged game, on the web, and on
Android.

On Android, both writable folders belong to the app, so the system deletes them when the player uninstalls the game.

## Reading files

```java
// Text, read as UTF-8.
String json = Flixel.files.internal("data/level1.json").readString();

// Raw bytes, for formats of your own.
byte[] raw = Flixel.files.internal("data/map.bin").readBytes();
```

Parsing JSON and XML is covered in [JSON and XML](data-serialization.md).

### A missing file is empty, not an error

Reading a file that is not there does not throw. You get an empty string or an empty array, so a typo in a path shows up
later as a confusing parsing error. Check `exists()` when a file might be missing, and say so clearly:

```java
FlixelFile file = Flixel.files.internal("data/level1.json");
if (!file.exists()) {
  Flixel.error("Missing level file: {}", file.getPath());
  return;
}
```

For files of your own that must never be missing, the
[assets plugin](../foundations/project-tools.md#asset-paths-the-assets-plugin) catches the typo while the game builds.

### Example: a level made of text

Small games often do not need a file format at all. Here each character is one tile:

```text
#########
#   o   #
# @   # #
#########
```

```java
String[] rows = Flixel.files.internal("data/level1.txt").readString().split("\n");
for (int y = 0; y < rows.length; y++) {
  for (int x = 0; x < rows[y].length(); x++) {
    switch (rows[y].charAt(x)) {
      case '#' -> addWall(x * 16, y * 16);
      case 'o' -> addCoin(x * 16, y * 16);
      case '@' -> player.setPosition(x * 16, y * 16);
      default -> {}
    }
  }
}
```

### Read once, then keep the result

Every read goes back to the file and creates a new string or array. Read in `create()` and keep the parsed result in a
field, never in `update(...)`. If several parts of the game need the same file, or reading it causes a hitch, let the
[asset manager](assets.md) load it in the background and share it.

## Writing and deleting files

Writing works in the `external`, `local`, and `absolute` roots. It replaces the whole file and creates any missing
folders on the way:

```java
FlixelFile out = Flixel.files.external("MyGame/export.txt");
if (!out.writeString("Hello!")) {
  Flixel.warn("Could not write {}", out.getAbsolutePath());
}
```

Write methods return `false` instead of throwing when the root or the platform does not allow it, so check the result.

There is no "append" method. To add to a file, read it, add your text, and write it back:

```java
FlixelFile notes = Flixel.files.local("debug/notes.txt");
notes.writeString(notes.readString() + "Reached level " + level + "\n");
```

That is fine for a note now and then. For a running log, use a [log file](../debugging/logging.md) instead.

`delete()` removes a file for good, without a recycle bin, so only delete files your game created itself.

Two things to keep in mind on the web, where these files live in the browser's `localStorage`: there is only room for a
few megabytes, and a file written with `writeBytes(...)` should be read with `readBytes()` (and text with
`readString()`), because the two are stored differently.

## Which place should I use?

| You have                                            | Put it in                                                            |
|-----------------------------------------------------|----------------------------------------------------------------------|
| Art, sounds, levels, fonts                          | `assets/`, read with `internal`                                      |
| Progress, settings, high scores                     | [`Flixel.save`](saving.md), which picks the right private place on every platform |
| A level or replay the player wants to share         | `Flixel.host.saveFile(...)`, so the player picks where it goes       |
| Mods                                                | A `mods` folder read with `local`, or a folder the player picks      |
| Debug output while you develop                      | `local`                                                              |

Avoid writing save files by hand. It looks simple, but you would have to find a good folder on every platform, and deal
with a game that closes halfway through a write. [Saving Progress](saving.md) covers how `Flixel.save` does it.

## Listing a folder

```java
FlixelFile[] levels = Flixel.files.internal("data/levels").list(".json");
for (int i = 0; i < levels.length; i++) {
  Flixel.info("Found level {}", levels[i].getName());
}
```

`list()` returns only what is directly inside the folder, in no particular order. To go deeper, call it again on every
child that is a folder:

```java
private void findSongs(FlixelFile folder, FlixelArray<FlixelFile> out) {
  FlixelFile[] children = folder.list();
  for (int i = 0; i < children.length; i++) {
    if (children[i].isDirectory()) {
      findSongs(children[i], out);
    } else if (children[i].getName().endsWith(".ogg")) {
      out.add(children[i]);
    }
  }
}
```

Listing creates an array, so do it once (for example when a level select screen opens), not every frame.

> **Watch out for packaged desktop games.** Once your assets are inside the game's jar, `internal(...)` can still read
> each file, but it cannot list a folder, so `list()` returns an empty array. A level select screen that works while you
> develop would then be empty for your players. Ship a small list instead, and read that:

```java
// assets/data/levels.txt holds one level name per line.
String[] names = Flixel.files.internal("data/levels.txt").readString().split("\n");
```

Listing works as expected for the `local`, `external`, and `absolute` roots on desktop and Android, for internal files
on the web and Android, and for folders the player picked. On the web, `local` and `external` cannot be listed.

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
- Every file can find the others: `contents[0].withPath("mod.json")` opens a file by its path in the archive, and
  `sibling(...)` opens one next to it. Because of that, keeping one file keeps the whole unpacked archive in memory.
- The files can be [loaded as assets](assets.md#loading-assets-from-other-places).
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

`pickFiles(...)` allows choosing several files. Check `supportsFilePicker()` first, and keep these rules in mind:

- **The answer comes later.** The dialog opens and your game keeps running. The listener is called on the main thread
  when the player is done, so it can safely touch sprites and states.
- **An empty array means "never mind."** That is what you get when the player cancels, so always check `files.length`.
- **Extensions are filters.** `"json"`, `".json"`, and `"*.json"` mean the same thing. When the player types a name
  without an extension in a save dialog, the first extension you passed is added.
- **Check what you get.** A player can pick any file, so do not assume that it holds what you expect.
- **On the web, ask from a click or key press.** The browser ignores file dialogs that open on their own, so call these
  from your button handling code. Browsers without a save dialog put the file in the downloads folder instead.

### Choosing a folder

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

Files from a picked folder can be [loaded as assets](assets.md#loading-assets-from-other-places), and `child(...)` and
`sibling(...)` work inside it on every platform.

## Files that only exist in memory

`FlixelMemoryFile` is a read-only file made from bytes you already have. Use it when some code wants a `FlixelFile` but
your data came from somewhere else, such as a download or a unit test:

```java
byte[] bytes = "{\"name\": \"Test\"}".getBytes(StandardCharsets.UTF_8);
FlixelFile fake = new FlixelMemoryFile("levels/test.json", bytes);
LevelData level = LevelData.load(fake); // Your own code cannot tell the difference.
```

This is a good reason to let your own loading code take a `FlixelFile` instead of a path: it then works with bundled
files, files from a zip, files the player picked, and files in a test.

Before the framework has started, and in tests without a platform, `Flixel.files` hands out empty stand-ins. Nothing
crashes, but every file looks missing, so read files in `create()` or later.

## Platform notes

- **Desktop:** internal files come from the `assets` folder (or from the jar in a packaged game), with the classpath as
  a fallback.
- **Web:** the build plugin writes a list of every asset (`assets/assets.txt`), and the browser downloads all of them
  before the game starts. File reads in game code are then instant memory lookups, never network requests. On the web,
  `readBytes()` on an image returns the encoded PNG or JPEG bytes, not decoded pixels; go through the asset
  [asset manager](assets.md) (or `loadGraphic`) for images, so the browser's decoder runs. Use the HTML5 plugin's
  `excludes` option to keep files that only matter on other platforms out of the download.
- **Android:** with the Basis Universal plugin, PNGs are compressed at build time and loaded as `.ktx2` automatically;
  your code still asks for `.png`. See
  [Building and Shipping](../shipping/building-and-shipping.md#compressed-textures-with-basis-universal).

## Naming rules that save headaches

- **Use lowercase file names.** The web and Android are case-sensitive even when your desktop is not, so
  `Player.png` and `player.png` are different files there. A game that works on Windows and breaks in the browser is
  almost always this.
- **Use forward slashes**, never backslashes, on every platform.
- **Avoid spaces and special characters.** They work, but they cause trouble in URLs and build tools.

## Check your understanding

1. A sprite loads fine on Windows but is missing in the browser. What is the first thing to check?
2. Where should you save the player's progress: `Flixel.files.internal(...)` or something else?
3. Your level parser complains about empty text, but it worked yesterday. What probably happened?
4. Your level select screen lists every level while you develop, but it is empty in the packaged desktop game. Why?

(Answers: the capitalization of the file name and path; something else, `Flixel.save`, because internal files are
read-only; the file was moved or renamed, and reading a missing file gives empty text instead of an error; `list()`
cannot look inside the game's jar, so ship a text file with the level names.)

**Next:** [Assets](assets.md)
