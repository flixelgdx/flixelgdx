# Project Tools: project.toml, Gradle Tasks, and Plugins

A FlixelGDX project comes with a toolbox: one file that describes your game, and commands that run it, check it, and
package it. This guide shows what is in that toolbox and when to reach for each tool. Knowing it well saves hours,
because most chores you would otherwise do by hand (or forget to do) are already a single command.

## Table of contents

1. [The toolbox at a glance](#the-toolbox-at-a-glance)
2. [Gradle in five minutes](#gradle-in-five-minutes)
3. [The tasks you will use](#the-tasks-you-will-use)
4. [project.toml: your game in one file](#projecttoml-your-game-in-one-file)
5. [Your own constants](#your-own-constants)
6. [Profiles](#profiles)
7. [Your own platforms and modules](#your-own-platforms-and-modules)
8. [Checking your setup with doctor](#checking-your-setup-with-doctor)
9. [Raising the version with bumpBuild](#raising-the-version-with-bumpbuild)
10. [The Gradle plugins](#the-gradle-plugins)
11. [Asset paths: the assets plugin](#asset-paths-the-assets-plugin)
12. [Shaders: the shader plugin](#shaders-the-shader-plugin)
13. [Libraries and versions](#libraries-and-versions)
14. [What the IntelliJ IDEA plugin adds](#what-the-intellij-idea-plugin-adds)
15. [When a build fails](#when-a-build-fails)
16. [Check your understanding](#check-your-understanding)

## The toolbox at a glance

Think of a restaurant. Your Java code is the recipe. `project.toml` is the card on the wall that says what the
restaurant is called and how big the plates are. Gradle is the kitchen that turns the recipe into a meal, and its tasks
are the orders you call out: "run it," "check it," "pack it to go."

| Tool                          | What it does                                                       | Where                          |
|-------------------------------|--------------------------------------------------------------------|--------------------------------|
| `project.toml`                | Describes your game once: title, version, window, platforms        | The root of your project       |
| The Gradle wrapper            | Downloads the right Gradle and runs tasks                          | `gradlew`, `gradlew.bat`       |
| The FlixelGDX Gradle plugins  | Add game-specific tasks and generated code                         | The `plugins` block of a module |
| The version catalog           | Lists every library and plugin with its version                    | `gradle/libs.versions.toml`    |
| The IntelliJ IDEA plugin      | Creates projects, adds platforms, and spots common mistakes        | Inside your editor             |
| The debugger app              | Shows what a running game is doing                                 | A [separate program](../debugging/debugging.md#getting-the-debugger-app) |

If you only remember three commands from this guide, make it these:

```bash
./gradlew :desktop:run
```

```bash
./gradlew doctor
```

```bash
./gradlew bumpBuild
```

The first plays your game, the second finds out why something does not build, and the third prepares a new release.

## Gradle in five minutes

**Gradle** is the program that builds your game. You ask it to run a **task**, and it works out which other tasks have
to run first. Ask it to run the game, and it compiles your code and generates missing files before it starts.

A task name has two parts, a bit like a street address. `:desktop:run` means "the `run` task of the `desktop` module." A
name without a module, such as `doctor` or `bumpBuild`, belongs to the whole project.

- **In a terminal**, type `./gradlew` and the task in your project folder. On Windows, use `gradlew.bat`.
- **In IntelliJ IDEA**, open the **Gradle** tool window on the right side and double-click a task.

You do not have to remember them all. Gradle can list them, grouped and with a description:

```bash
./gradlew tasks
```

```bash
./gradlew :desktop:tasks
```

Some habits and options that help:

| You want to                                        | Use                                                                  |
|----------------------------------------------------|----------------------------------------------------------------------|
| See more about an error                            | Add `--stacktrace`                                                   |
| Pass a setting to the build                        | `-Pname=value`, such as `-Pflixel.profile=dev`                       |
| See what a task would do without doing it          | Add `--dry-run`                                                      |
| Start over when something looks stuck              | `./gradlew clean`, then build again                                  |
| Build without an internet connection               | Add `--offline` (everything must have been downloaded once)          |

The first build is slow because Gradle downloads Java, the framework, and itself. Later builds only redo what changed.

## The tasks you will use

These are the tasks of a project made with the IntelliJ IDEA plugin. Tasks marked with a plugin only exist when that
plugin is applied to the module (see [The Gradle plugins](#the-gradle-plugins)).

**While you make the game:**

| Task                          | What it does                                                                                 |
|-------------------------------|----------------------------------------------------------------------------------------------|
| `:desktop:run`                | Starts the game in a window.                                                                 |
| `:desktop:debug`              | The same in debug mode, ready for the [debugger app](../debugging/debugging.md).             |
| `:html5:run`                  | Builds the web version, serves it at `http://localhost:8080`, and opens the browser.         |
| `:html5:debug`                | The same in debug mode.                                                                      |
| `:android:installDebug`       | Installs the game on a connected phone or emulator. Open it from the app list.               |
| `:desktop:<profile>`          | Starts the game with one of your [profiles](#profiles), such as `:desktop:playtest`.         |
| `doctor`                      | Checks your project and computer, and says how to fix what is wrong.                         |

**When you ship it:**

| Task                          | What it does                                                                                 |
|-------------------------------|----------------------------------------------------------------------------------------------|
| `bumpBuild`                   | Raises the build number and the version in `project.toml`.                                   |
| `:desktop:packageAll`         | Makes a ready-to-play package for every system you chose (packagr plugin).                   |
| `:desktop:packageWindowsX64`  | The same for one system. There is one task per target (packagr plugin).                      |
| `:desktop:jar`                | Makes one runnable jar with your game, its libraries, and its assets. Players need Java.     |
| `:html5:package`              | Makes a zip for any web host.                                                                |
| `:android:assembleRelease`    | Makes an `.apk` for players.                                                                 |
| `:android:bundleRelease`      | Makes an `.aab` for Google Play.                                                             |
| `:desktop:<profile>Package`   | Packages the game with a profile, such as `:desktop:demoPackage` (packagr plugin on desktop). |

**Work that happens by itself.** These run as part of the tasks above, so you rarely type them. Knowing their names
helps when one shows up in an error:

| Task                          | What it does                                                                                 |
|-------------------------------|----------------------------------------------------------------------------------------------|
| `generateProjectClass`        | Writes the `Project` class from `project.toml` (project plugin).                             |
| `generateAssetsClass`         | Writes the `Assets` class from your `assets` folder (assets plugin).                         |
| `processShaders`              | Checks your shaders and copies them into the game (shaders plugin).                          |
| `compressBasisuTextures`      | Compresses textures for Android (basisu plugin).                                             |
| `generateAssetManifest`       | Lists every asset the web version has to download (html5 plugin).                            |

[Building and Shipping](../shipping/building-and-shipping.md) covers the shipping tasks in detail.

## project.toml: your game in one file

A game's name, version, and window size tend to get typed into several build files and the game's code, and then drift
apart. The project plugin is a *settings* plugin that reads one file, `project.toml`, next to `settings.gradle.kts`. The
file can be written by hand or by tools.

```kotlin
// settings.gradle.kts
plugins {
  id("org.flixelgdx.project") version "<flixel-version>"
}
```

```toml
# project.toml
platforms = ["desktop", "html5", "android"]

[app]
title   = "My Game"
package = "com.example.mygame"
company = "My Studio"
version = "0.1.0"

[window]
width  = 640
height = 360
```

From that file the plugin includes `core` and the listed platform modules (`android` only when an Android SDK is
found, otherwise it warns and skips it), sets `group` and `version` on every project, and makes the HTML5 plugin's page
title and packagr's application name default to the title. It also generates a `Project` class in `core`, so the game
can start from the file's values:

```java
FlixelConfig config = Project.config().build();
```

An invalid title, company or version fails the build with a message naming the field and the character that is wrong.
Build scripts read the same values through the `game` extension. In the Android module, that keeps the app ID and
version in step with the file:

```kotlin
// android/build.gradle.kts
android {
  defaultConfig {
    applicationId = game.packageName
    versionCode = game.build
    versionName = game.version
  }
}
```

`versionCode` comes from `app.build`, the build number (see
[Versioning your game](../shipping/building-and-shipping.md#versioning-your-game)).

These are the values you will change most. Leaving one out uses the default:

| Key                                     | Default        | What it sets                                                              |
|-----------------------------------------|----------------|---------------------------------------------------------------------------|
| `app.title`, `app.company`              | Required       | The names players see. They also decide where saves are stored.          |
| `app.version`                           | Required       | The version players see, such as `0.1.0`.                                 |
| `app.package`                           | Required       | The Java package of your code.                                            |
| `app.build`                             | `1`            | A number that goes up with every release.                                 |
| `window.width`, `window.height`         | `640`, `360`   | The [design size](../graphics/graphics-and-shaders.md#three-sizes-design-render-resolution-render-scale) of the game. |
| `window.framerate`, `window.vsync`      | `60`, `true`   | How often the game draws.                                                 |
| `window.fullscreen`                     | `false`        | Whether the game starts in fullscreen.                                    |
| `render.resolution`, `render.scale`     | `[0, 0]`, `1.0` | The size the game is displayed at, and its sharpness.                     |
| `render.smooth`                         | `true`         | `false` keeps pixel art crisp when it is stretched.                       |
| `platforms`                             | `["desktop"]`  | Where the game runs: `desktop`, `html5`, and `android`.                   |

Keep `platforms` above the first `[table]`. In TOML, a line belongs to the table above it, so further down it would be
read as part of `[render]` or `[window]` and have no effect.

In your code, the same values are constants:

```java
versionText.setText(Project.TITLE + " " + Project.VERSION + " (build " + Project.BUILD + ")");
```

The `Project` class is rewritten on every change, so never edit it by hand. If your editor does not know it yet, reload
the Gradle project. The [plugin README](../../flixelgdx-plugins/flixelgdx-project-plugin/README.md) lists every key and
the naming rules.

## Your own constants

A `[defines]` table holds values of your own, such as a demo flag or the number of save slots. Each one becomes a
constant in `Project.Defines`:

```toml
[defines]
demo          = false
enable_cheats = false
max_saves     = 3
```

```java
if (Project.Defines.ENABLE_CHEATS && Flixel.keys.justPressed(FlixelKey.F1)) {
  player.health = 999;
}
```

They are compile-time constants, so code behind a flag that is `false` is removed by the compiler and never ships.
Build scripts read them too, as `game.defines["demo"]`. They end up in the game as plain text, so do not put passwords
or secret keys in them.

## Profiles

A profile changes a few values for one build, like a sticky note on a recipe. Write it as a `[profile.<name>]` table
and pick it with the `flixel.profile` property:

```toml
[profile.dev]
app.mode              = "debug"
window.fullscreen     = false
defines.enable_cheats = true

[profile.demo]
app.title    = "My Game Demo"
defines.demo = true
platforms    = ["desktop", "html5"]
```

```bash
./gradlew :desktop:dev
./gradlew :desktop:demo
./gradlew :desktop:demoPackage
```

Every profile gets tasks in each platform module (and in your own modules that set `runTask` or `packageTask`), listed under **profiles** in your IDE's Gradle tool window:

- `:desktop:playtest`, `:html5:playtest` and `:android:playtest` start the game with that profile, the same as
  `./gradlew :desktop:run -Pflixel.profile=playtest`.
- `:desktop:demoPackage`, `:html5:demoPackage`, `:android:demoPackage` (an `.apk`) and `:android:demoBundle` (an
  `.aab` for Google Play) package the game with it, which is how you build a demo next to the full game.

The game always starts in the mode the profile's `app.mode` asks for, and a packaging task warns when that is not
`release`. For any other task, add `-Pflixel.profile`. Run profile tasks by their full name, and one profile per
Gradle run.

Without the property the file is used as written. A profile can change everything except `app.package`, and
`Project.PROFILE` holds the name of the selected one (an empty string when none is selected).

`app.mode` (`release`, `debug` or `test`) picks the mode the game starts in on every platform, and it can **only** be
set inside a profile. That way a build without a profile always starts in release mode, and a debug build cannot
reach players by accident. Think of it as a thermostat's default temperature: a launch setting such as
`-Dflixel.mode` or `?flixel.mode=` can still turn the dial for one run.

## Your own platforms and modules

A game is not limited to `core` and the built-in launchers. An optional `game` block in the settings file registers
more modules, and `project.toml` lists the ones this game wants, like a menu and an order:

```kotlin
// settings.gradle.kts
game {
  platforms {
    register("switch") {
      dir = file("platforms/switch")
      requires("The Switch SDK was not found. Set SWITCH_SDK.") {
        providers.environmentVariable("SWITCH_SDK").isPresent
      }
    }
  }
  modules {
    register("engine") { runTask = "run" }
  }
}
```

```toml
platforms = ["desktop", "switch"]
modules   = ["engine"]
```

When a requirement is not met, that module is skipped with a warning and the rest of the game still builds. The block
can also replace `core` (`core = ":game"`) and move a built-in platform to another folder. A custom platform still needs
its own launcher and backend code, see
[Writing a new backend](../internals/extending-the-framework.md#writing-a-new-backend). The
[plugin README](../../flixelgdx-plugins/flixelgdx-project-plugin/README.md#your-own-platforms-and-modules-the-game-block)
covers every setting.

This block is not the `game` extension that build scripts read values from. They only share the name.

## Checking your setup with doctor

When something does not build and the reason is unclear, this is the first thing to run:

```bash
./gradlew doctor
```

It checks Gradle, your JDK and Java toolchain, the Android SDK, the module folders, `project.toml` and every profile,
and says how to fix each problem:

```text
FlixelGDX project: My Game 0.3.0 (build 14)
Profile:  (none)
Modules:  core, desktop, html5

[ok] Gradle 9.2
[ok] Gradle runs on Java 25.0.1 (Eclipse Adoptium)
[!!] Android SDK: not found, so the android module was skipped. Install Android Studio, then set sdk.dir in
     local.properties next to the settings file, or set the ANDROID_HOME environment variable.
[ok] assets folder found
[ok] project.toml: 4 defines, 2 profiles (dev, demo)

1 problem found.
```

Read it like a car inspection: `[ok]` passed, `[!!]` needs fixing, and `[--]` is good to know but not a problem.

`doctor` even reports a broken `project.toml`, which otherwise stops every build before it starts. It only looks and
never changes anything. The report ends with a link to the FlixelGDX
[bug report form](https://github.com/flixelgdx/flixelgdx/issues/new?template=bug_report.yml): if the problem turns out
to be a bug, paste the whole report into its "Logs or Screenshots" field.

## Raising the version with bumpBuild

Every build you give to players needs a higher build number, and forgetting it is easy. `bumpBuild` edits `project.toml`
for you and leaves your comments and spacing alone:

```text
$ ./gradlew bumpBuild
project.toml: app.build 14 -> 15
project.toml: app.version 0.3.0 -> 0.3.1
```

For a bigger step, name the new version:

```bash
./gradlew bumpBuild --new-version=1.0.0
```

[Versioning your game](../shipping/building-and-shipping.md#versioning-your-game) explains what the two numbers mean and
when to raise them.

## The Gradle plugins

Each FlixelGDX Gradle plugin adds one skill to your build:

| Plugin id                | Applies to     | Does                                                                         |
|--------------------------|----------------|------------------------------------------------------------------------------|
| `org.flixelgdx.packagr`  | Desktop module | Builds a double-clickable package per operating system, with its own trimmed Java runtime. |
| `org.flixelgdx.html5`    | Web module     | Copies assets, generates the page, runs a dev server, and zips a deployable web app. |
| `org.flixelgdx.shaders`  | Core module    | Checks WGSL shaders at build time and bundles them into resources.           |
| `org.flixelgdx.assets`   | Core module    | Generates a type-safe `Assets` class with a path constant for every asset.   |
| `org.flixelgdx.project`  | Settings file  | Reads `project.toml` for the modules, title, version, window settings, constants and profiles, and adds the `bumpBuild` and `doctor` tasks. |
| `org.flixelgdx.basisu`   | Android module | Compresses PNGs into KTX2/Basis Universal textures at build time.            |

New projects already have the `project` plugin, and the `html5` plugin when you chose the web. The others are up to you.
A good order to add them in: `assets` right away, `shaders` with your first custom shader, `packagr` when you want to
send a desktop build to someone, and `basisu` when textures use too much memory on phones.

### Adding a plugin to your project

Projects made with the IntelliJ IDEA plugin keep every version in the catalog, so adding a plugin takes two steps.
First, add it to `gradle/libs.versions.toml` and to the `buildsrc` bundle, next to what is already there:

```toml
[libraries]
flixelgdx-packagr-plugin = { module = "org.flixelgdx:flixelgdx-packagr-plugin", version.ref = "flixelgdx" }

[bundles]
buildsrc = ["flixelgdx-html5-plugin", "teavm-gradle-plugin", "flixelgdx-packagr-plugin"]
```

Then apply it in the module that uses it, without a version:

```kotlin
// desktop/build.gradle.kts
plugins {
  id("org.flixelgdx.packagr")
}
```

The libraries are named `flixelgdx-assets-plugin`, `flixelgdx-shader-plugin`, `flixelgdx-packagr-plugin`,
`flixelgdx-html5-plugin`, and `flixelgdx-basisu-plugin`. In a project without the catalog, skip the first step and write
the version in the `plugins` block instead, as the examples below do.

## Asset paths: the assets plugin

Asset paths are plain strings, so a typo or a renamed file only shows up when the game fails to load it. The assets
plugin turns the `assets/` folder into a generated `Assets` class: each folder is a nested class in PascalCase and each
file is an UPPER_SNAKE_CASE constant holding its path. A missing file then becomes a compile error, and your IDE can
autocomplete every path.

```kotlin
// core/build.gradle.kts
plugins {
  java
  id("org.flixelgdx.assets") version "<flixel-version>"
}

assetsClass {
  packageName = "com.mygame"
}
```

```java
Flixel.assets.queue(Flixel.files.internal(Assets.Shared.Sprites.PLAYER_PNG)); // assets/shared/sprites/player.png
```

The class is generated before the code compiles and whenever the IDE reloads the Gradle project. See the
[plugin README](../../flixelgdx-plugins/flixelgdx-assets-plugin/README.md) for the naming rules and settings.

## Shaders: the shader plugin

Without help, a typo in a shader only shows up when the game runs on a player's machine. The shader plugin compiles
every `.wgsl` file in `src/main/shaders` during the build, with the same WebGPU compiler the game uses, and fails the
build with `file:line:column` errors. It needs no GPU. It then copies the shaders into the game's resources, so
`FlixelShader.load(name)` finds them on every platform:

```kotlin
// core/build.gradle.kts
plugins {
  java
  id("org.flixelgdx.shaders") version "<flixel-version>"
}
```

```java
FlixelShader tint = FlixelShader.load("tint");    // src/main/shaders/tint.wgsl
FlixelShader wave = FlixelShader.load("fx/wave"); // src/main/shaders/fx/wave.wgsl
```

Its `processShaders` task runs before resources are processed, so every normal build checks shaders. Run it alone with
`./gradlew processShaders`. See [Graphics and Shaders](../graphics/graphics-and-shaders.md) for writing shaders.

## Libraries and versions

`gradle/libs.versions.toml` is the shopping list of your project: every library and Gradle plugin, with its version, in
one place. [Getting Started](getting-started.md#dependencies) shows how to add a library.

To move to a newer FlixelGDX by hand, change two numbers so that they stay the same: `flixelgdx` under `[versions]` in
the catalog, and the version of `org.flixelgdx.project` in `settings.gradle.kts`. In IntelliJ IDEA,
**Tools > FlixelGDX > Upgrade...** changes both.

## What the IntelliJ IDEA plugin adds

The [IntelliJ IDEA plugin](getting-started.md#installing-the-plugin) is more than the project wizard. Look for the
**FlixelGDX** menu under **Tools**, or right-click in the project view:

| Action                  | What it does                                                                                 |
|-------------------------|----------------------------------------------------------------------------------------------|
| **Add Platform...**     | Adds desktop, web, or Android to a game you already started, with its module and launcher.   |
| **Remove Platform...**  | Turns a platform off, and can delete its folder.                                             |
| **Install Debugger...** | Downloads the debugger app.                                                                  |
| **Open Debugger**       | Starts it.                                                                                   |
| **Upgrade...**          | Moves the project to the latest framework release.                                           |

While you type, it also warns about four mistakes that are hard to notice until players do: creating objects in code
that runs every frame, standard Java collections, reflection, and Java features that Android or the web do not have.
Many of them come with a quick fix (press **Alt+Enter**). You can find them under **Editor > Inspections > FlixelGDX**.

For shaders, there is syntax highlighting, **File > New > WGSL Shader**, and three shortcuts that expand when you press
**Tab**: `flxfrag`, `flxsample`, and `flxuniform`.

Another editor works too. You then edit `project.toml` and the build files yourself, and everything in the rest of this
guide stays the same.

## When a build fails

Read the error from the top: the first `What went wrong` is usually the real one. Then check this list:

| What you see                                               | What to do                                                                |
|------------------------------------------------------------|---------------------------------------------------------------------------|
| Something about Java, the Android SDK, or a missing module | Run `./gradlew doctor`.                                                    |
| A message that names a key such as `app.title`             | Fix that line in `project.toml`. The message says what is wrong with it.  |
| `Project` or `Assets` cannot be found in the editor        | Reload the Gradle project, or build once.                                 |
| A task "not found"                                         | Check the module name, and that the [plugin](#the-gradle-plugins) that adds the task is applied. |
| An error with a `.wgsl` file and a line number             | A mistake in a shader. Fix it at that line.                               |
| The wrong profile, or two profiles in one run              | Run one profile task at a time, by its full name.                         |
| Settings passed with `-D` do nothing in the game           | `-D` reaches Gradle, not the game. See [Settings and properties](../shipping/building-and-shipping.md#settings-and-properties). |

## Check your understanding

1. You changed `width` in `project.toml`, but where in your Java code do you have to change it too?
2. A friend downloads your project and it does not build on their computer. What is the first command they should run?
3. You type `./gradlew :desktop:packageAll` in a new project and Gradle says the task does not exist. Why?
4. You want cheats while you develop, but never in the game you ship. Which two features of `project.toml` help?

(Answers: nowhere, because the generated `Project` class carries it into your code; `./gradlew doctor`; the packagr
plugin is not applied yet, so add it to the `desktop` module; a constant in `[defines]` that is `false`, and a profile
that sets it to `true`.)

**Next:** [The Game Loop](game-loop.md)
