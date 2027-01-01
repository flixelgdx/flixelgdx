# Building and Shipping: Packaging for Desktop, Web, and Android

Making a game is half the work; getting it to players is the other half. This guide turns a project into something
players can run: native desktop packages, a web app you can upload, and an Android build with compressed textures. It
also covers versioning and a checklist to go through before each release. The tools you use every day, such as
`project.toml`, profiles, and the plugins for assets and shaders, are in
[Project Tools](../foundations/project-tools.md).

## Table of contents

1. [Before you ship: release mode](#before-you-ship-release-mode)
2. [Desktop: native packages with packagr](#desktop-native-packages-with-packagr)
3. [Web: the HTML5 plugin](#web-the-html5-plugin)
4. [Android: building and compressing textures](#android-building-and-compressing-textures)
5. [Keeping files out of a build](#keeping-files-out-of-a-build)
6. [Versioning your game](#versioning-your-game)
7. [Settings and properties](#settings-and-properties)
8. [Release checklist](#release-checklist)
9. [Check your understanding](#check-your-understanding)

## Before you ship: release mode

Release mode is the default, so a packaged or deployed game runs in release mode unless something explicitly asks for
debug mode. Debug tasks (`:desktop:debug`, `:html5:debug`) and debuggable Android builds are for development only. There
is nothing to remove from your code: debugger calls cost nothing in release mode (see
[Debugging](../debugging/debugging.md)).

## Desktop: native packages with packagr

New projects do not have packagr yet, so
[add the plugin](../foundations/project-tools.md#adding-a-plugin-to-your-project) to the desktop module first.

A Java game normally needs players to install Java and run a command. packagr removes both: each package is a folder
with a native launcher (named after your game), a trimmed Java runtime, and your game's jar.

```kotlin
// desktop/build.gradle.kts
plugins {
  java
  id("org.flixelgdx.packagr") version "<flixel-version>"
}

packagr {
  mainClass = "com.mygame.DesktopLauncher"
  appName = "MyGame"
  jvmArg("-Xmx1G")
  targets {
    linuxX64()
    linuxArm64()
    windowsX64()
    windowsArm64()
    macosArm64()
  }
}
```

```bash
./gradlew packageAll
```

```bash
./gradlew packageWindowsX64
```

Each target lands in `build/packagr/<target>/`, and a zip of it goes into the root project's `dist/` folder, ready to
upload to a store or website:

```
build/packagr/<target>/
  MyGame           The launcher (MyGame.exe on Windows).
  packagr.cfg      Launch settings the launcher reads.
  MyGame.jar       Your self-contained game jar.
  jre/             The trimmed Java runtime.
```

Good to know:

- **The launcher runs the game in its own process**, so it shows up under your game's name in the task manager.
- **The runtime is trimmed** with `jlink` from an Eclipse Temurin JDK, downloaded once and cached in
  `~/.flixelgdx/jdks`. Change the version with `jdkVersion` and the modules with `jlinkModules`.
- **Only matching natives are bundled**, so a Windows package carries no Linux or macOS libraries.
- **You can package every platform from one machine**, for example Windows packages from Linux.
- **macOS packages target Apple Silicon** (`macosArm64()`); there is no Intel macOS target.
- **The game jar must be self-contained** (dependencies, natives, and assets inside it). Generated projects already
  build it that way.

## Web: the HTML5 plugin

The web module applies TeaVM (which compiles Java to JavaScript or WebAssembly) and the FlixelGDX HTML5 plugin, which
does everything else a browser needs: the HTML page, asset copying, the asset preload list, a dev server with the right
file types, and packaging.

```kotlin
// html5/build.gradle.kts
plugins {
  id("org.teavm") version "0.13.0"
  id("org.flixelgdx.html5") version "<flixel-version>"
}

teavm {
  all {
    mainClass = "com.mygame.web.WebLauncher"
  }
  js {
    addedToWebApp = true   // The JavaScript fallback.
    obfuscated = true
  }
  wasmGC {
    addedToWebApp = true   // The faster WebAssembly build, preferred when the browser supports it.
    obfuscated = true
  }
}

html5 {
  title = "My Game"           // The browser tab title.
  favicon = file("src/main/webapp/favicon.ico")
  excludes = listOf("debug/**", "**/*.psd")
}
```

`org.teavm` must be applied before `org.flixelgdx.html5`.

| Task                    | Does                                                                         |
|-------------------------|------------------------------------------------------------------------------|
| `./gradlew :html5:run`  | Builds, serves at `http://localhost:8080`, and opens the browser.            |
| `./gradlew :html5:debug`| The same, with `?flixel.mode=debug` added to the address.                    |
| `./gradlew :html5:package` | Builds `dist/<name>-html5.zip`, ready for any static web host.            |

To deploy, unzip the package on any static host (itch.io, GitHub Pages, your own server). Make sure the host serves
`.wasm` files with the `application/wasm` type; most do.

Other options worth knowing:

| Option                     | Meaning                                                                    |
|----------------------------|----------------------------------------------------------------------------|
| `canvasId`                 | The id of the `<canvas>` element (default `flixelgdx-canvas`).             |
| `mode`                     | A runtime mode baked into the page as the default. The address parameter still overrides it. |
| `devServerPort`            | The dev server's port (default 8080).                                      |
| `assetsDir`                | Where assets come from (default: the root `assets/` folder).               |
| `webappDir`                | Extra web files copied as-is. An `index.html` here replaces the generated one. |
| `generateDefaultIndexHtml`, `indexHtml`, `injectHtmlTags` | Control the page. A custom page can use tags such as `{{TITLE}}` and `{{CANVAS_ID}}`, which the plugin fills in. |

## Android: building and compressing textures

Android builds use the standard Android Gradle plugin:

```bash
./gradlew :android:installDebug
```

```bash
./gradlew :android:assembleRelease
```

A release build must be signed with your own key before a store accepts it; follow the Android documentation for
creating and configuring a signing key. Remember the framework's requirements: API 26, Vulkan 1.1, and the 64-bit
ABIs `arm64-v8a` and `x86_64`.

### Compressed textures with Basis Universal

A 1024 by 1024 PNG that is 1 MB on disk becomes 4 MB of video memory once decoded. The Basis Universal plugin
compresses PNGs at build time into `.ktx2` files that stay compressed in GPU memory; at runtime the Android backend
picks the best format the device supports (ASTC or ETC2). Your code keeps asking for `.png` paths.

```kotlin
// android/build.gradle.kts
plugins {
  id("com.android.application")
  id("org.flixelgdx.basisu") version "<flixel-version>"
}

basisu {
  excludes = listOf("ui/icons/app-icon.png", "fonts/**") // Keep these as plain PNGs.
  // useUastc = true      // Higher quality, larger files, for art where exact color matters.
  // generateMipmaps = true
}
```

Compression is off by default. Turn it on for a build, or permanently in `gradle.properties`:

```bash
./gradlew :android:assembleRelease -PenableBasisuCompression=true
```

```properties
enableBasisuCompression=true
```

Notes: the default mode (ETC1S) is lossy, so colors can shift slightly; textures you change pixel by pixel at runtime
cannot be compressed and should be excluded; and desktop and web builds keep using the plain PNGs.

## Keeping files out of a build

Source art, debug data, and platform-specific files do not belong in every build:

- **Web:** `html5 { excludes = [...] }`. Excluded files are not copied or preloaded.
- **Desktop:** add an `exclude` to the `from(rootProject.file('assets'))` block of the desktop jar task.
- **Android:** use `ignoreAssetsPattern` in the `android` block, or the Basis Universal `excludes` for compression only.

## Versioning your game

A game has two version values in `project.toml`, and they answer different questions:

- **`version`** (such as `1.2.0`) is the name players see. Change it when the update deserves a new name.
- **`build`** (such as `14`) is a plain whole number that only ever goes up. Android and Google Play compare it to
  tell a newer build from an older one: Google Play rejects an upload whose number is not higher than the last one,
  and a phone refuses to install a build over one with a higher number.

Raise `build` for **every build you give to players**, not only for big releases:

| What you ship                                              | `version` | `build` |
|------------------------------------------------------------|-----------|---------|
| A major update (1.0.0 to 2.0.0)                            | changes   | +1      |
| A small fix (1.2.0 to 1.2.1)                               | changes   | +1      |
| The same version again, for example to fix a bad package   | same      | +1      |
| A test or beta upload to a store                           | either    | +1      |
| Builds you only run on your own computer                   | same      | no need |

Run `./gradlew bumpBuild` right before you build something that leaves your computer. It raises the number by one,
raises the last number of `version` too (`0.3.0` becomes `0.3.1`), and keeps the rest of the file as it was. For a
bigger step, give the new version yourself with `./gradlew bumpBuild --new-version=1.0.0`. Desktop and web do not check the number, but using one number for every
platform keeps save files and bug reports consistent.

Both values reach the game through the generated `Project` class, and `Project.config()` puts the version into the
config, so it is available at runtime (for a title screen, crash reports, or save migration):

```java
Flixel.info("Starting {} {} (build {})", Flixel.config.getTitle(), Flixel.config.getVersion(), Project.BUILD);
```

Store the build number in save files too, so a future update can recognize and convert old saves:

```java
int savedBuild = Flixel.save.getInt("build", Project.BUILD);
if (savedBuild < 10) {
  // Build 10 renamed "coins" to "gold", so older saves are fixed up once.
  Flixel.save.data.put("gold", Flixel.save.getInt("coins", 0));
  Flixel.save.data.remove("coins");
}
Flixel.save.data.put("build", Project.BUILD);
```

Note that the company and title also decide where saves are stored, so do not change them after release, or players'
saves will seem to disappear.

## Settings and properties

FlixelGDX reads a few named settings, all starting with `flixel.`, so they never clash with other tools. Some are read
by the Gradle plugins while the game is built, and some by the game itself while it runs.

### Build settings (Gradle properties)

Pass these to Gradle with `-P` (`./gradlew build -Pflixel.profile=dev`), or put them in a `gradle.properties` file.
The one next to `settings.gradle.kts` is shared with everyone who builds the game; the one in your Gradle user home
(`~/.gradle/gradle.properties`) is only yours.

| Property                  | Values           | Does                                                                         |
|---------------------------|------------------|------------------------------------------------------------------------------|
| `flixel.profile`          | A profile name   | Applies that `[profile.<name>]` table of `project.toml`. A profile task such as `:desktop:playtest` selects its profile without it. See [Profiles](../foundations/project-tools.md#profiles). |
| `enableBasisuCompression` | `true`, `false`  | Compresses Android textures with Basis Universal. See [Compressed textures](#compressed-textures-with-basis-universal). |

The project plugin also sets `flixel.project.title` and `flixel.project.version` on every Gradle project, so the
HTML5 and packagr plugins can default to the game's title and version without depending on it. Read them if a
build script of your own needs them, but set the values in `project.toml`, not here.

### Runtime settings

The game reads these when it starts. How to pass one depends on the platform:

| Setting                 | Platforms                | Values                                                               | Does |
|-------------------------|--------------------------|----------------------------------------------------------------------|------|
| `flixel.mode`           | Desktop, web, Android    | `release`, `debug`, `test`                                           | Picks the runtime mode for one launch. It wins over a profile's `app.mode`, which wins over the platform's choice (release, or debug for a debuggable Android build). See [Debugging](../debugging/debugging.md). |
| `flixel.debugHost`      | Desktop, web, Android    | `host` or `host:port` (default `127.0.0.1:6510`)                     | Where the game looks for the remote debugger app in debug mode. |
| `flixel.render.backend` | Desktop                  | `auto` (default), `vulkan`, `metal`, `direct3d11`, `direct3d12`, `opengl`, `opengles`, `noop` | Forces the graphics API WebGPU uses. Useful when a machine's preferred driver misbehaves. It wins over an API forced in code with `Flixel.graphics.setApi(...)`; `auto` defers to the code. An unknown value logs a warning and is ignored. |
| `flixel.render.stats`   | Desktop                  | `log` (or `true`)                                                    | Logs renderer statistics (frame times, memory, pipelines, textures) once a second. |
| `flixel.log.color`      | Desktop                  | `false`                                                              | Turns off colored console logs. Setting the `NO_COLOR` environment variable does the same. |

Ways to pass them:

| Where                          | How                                                                           |
|--------------------------------|-------------------------------------------------------------------------------|
| A packaged or plain desktop jar | `java -Dflixel.render.backend=opengl -jar mygame.jar`                        |
| Every packagr package          | `packagr { jvmArg("-Dflixel.render.backend=opengl") }` in the desktop build file |
| The `:desktop:run` task        | `tasks.named<JavaExec>("run") { systemProperty("flixel.render.stats", "log") }` in `desktop/build.gradle.kts` |
| The web                        | Add it to the page address: `?flixel.mode=debug&flixel.debugHost=192.168.1.20:6510` |
| Android                        | An intent extra: `adb shell am start -n <package>/<activity> -e flixel.mode debug` |

Note that `./gradlew :desktop:run -Dflixel.mode=debug` does **not** reach the game: `-D` on the Gradle command line
sets the property for Gradle itself, not for the game it starts. Use the `:desktop:debug` task or `systemProperty`
instead.

## Release checklist

- [ ] The game runs in release mode (no debug flags in the shipped launch command).
- [ ] The game was tested on every platform you ship, including a real mid-range phone for Android.
- [ ] The web build was tested in the browsers your players use, with WebGPU.
- [ ] Asset names are lowercase, with forward slashes.
- [ ] Progress is saved when it changes and on `gameSuspended`, not only on quit.
- [ ] Source art and debug files are excluded from builds.
- [ ] `project.toml` has the final title, company, and version.
- [ ] `./gradlew bumpBuild` raised the build number for this release.
- [ ] `./gradlew doctor` reports no problems on the machine that builds the release.
- [ ] The release is built without a development profile (no `flixel.profile=dev` left in `gradle.properties`).
- [ ] Desktop packages were built for every target, and each one was started at least once.
- [ ] Android release builds are signed; textures are compressed if memory matters.

## Check your understanding

1. Why do players not need Java installed to run a packagr package?
2. After an update, every player's save seems gone. What might you have changed?
3. You fixed one typo and want to upload the fix to Google Play. Do you need to raise `build`?

(Answers: each package bundles a trimmed Java runtime and a native launcher; the company or title in `FlixelConfig`,
which decide where saves are stored; yes, every build given to players needs a higher build number, however small the
change.)

**Next:** [Architecture](../internals/architecture.md)
