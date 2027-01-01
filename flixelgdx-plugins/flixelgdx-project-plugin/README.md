# FlixelGDX Project Plugin

Describe your game once, in a `project.toml` file, and let the build read it everywhere.

Without this plugin, the same facts (the title, the version, the window size) are typed into several build files and
the game's code, and they slowly drift apart. This plugin makes `project.toml` the single source of truth: it picks
the modules to build, sets the group and version, and generates a `Project` class so the game's `FlixelConfig` is
filled in from the file. The file can be written by hand or by tools.

## Usage

Apply the plugin in `settings.gradle.kts` (it is a settings plugin, not a project plugin):

```kotlin
// settings.gradle.kts
plugins {
  id("org.flixelgdx.project") version "<flixel-version>"
}
```

Then put a `project.toml` next to the settings file:

```toml
platforms = ["desktop", "html5", "android"]

[app]
title    = "My Game"
package  = "com.example.mygame"
company  = "My Studio"
version  = "0.1.0"
build    = 1                 # optional, raise it with every release
language = "java"            # or "kotlin"

[window]
width      = 640
height     = 360
framerate  = 60
vsync      = true
fullscreen = false

[render]                     # optional
resolution  = [0, 0]         # 0 means use the window size
scale       = 1.0
smooth      = true
transparent = false

[defines]                    # optional, your own constants
demo      = false
max_saves = 3
```

`platforms` (like the optional `modules`) is a top-level key, so it has to come before the first `[table]`. Tables and keys the plugin does not
know (such as an `[installed]` table that tools write) are ignored.

## The values

| Key                      | Required | Default                | Notes                                                                 |
|--------------------------|----------|------------------------|-------------------------------------------------------------------------------------------|
| `app.title`              | yes      |                        | Printable ASCII, see the naming rules below.                          |
| `app.company`            | yes      |                        | Same rules as the title.                                              |
| `app.version`            | yes      |                        | Letters, digits, `.`, `+` and `-`, and it starts with a digit.        |
| `app.package`            | yes      |                        | A lowercase Java package such as `com.example.mygame`.                |
| `app.build`              | no       | `1`                    | A whole number from 1 to 2100000000, see the build number below.      |
| `app.language`           | no       | `java`                 | `java` or `kotlin`.                                                   |
| `window.width`           | no       | `640`                  | Greater than 0.                                                       |
| `window.height`          | no       | `360`                  | Greater than 0.                                                       |
| `window.framerate`       | no       | `60`                   | Greater than 0.                                                       |
| `window.vsync`           | no       | `true`                 |                                                                       |
| `window.fullscreen`      | no       | `false`                |                                                                       |
| `render.resolution`      | no       | `[0, 0]`               | Two numbers, 0 or more. 0 means the window size. `false` turns the render resolution off. |
| `render.scale`           | no       | `1.0`                  | Greater than 0.                                                       |
| `render.smooth`          | no       | `true`                 | `false` for crisp nearest-neighbor stretching (pixel art).            |
| `render.transparent`     | no       | `false`                | Requests an alpha-capable framebuffer.                                |
| `platforms`              | no       | `["desktop"]`          | Any of `desktop`, `html5` and `android`, or a platform you registered. `ios` is not supported yet. |
| `modules`                | no       | `[]`                   | Other modules you registered, see your own platforms and modules below. |

The defaults are the ones of `FlixelConfig.Builder`, so leaving a value out behaves like never setting it.

### Naming rules for the title and company

These end up in folder names, executables and save paths on every operating system, so they must:

- use printable ASCII only (space through `~`),
- not be blank, and not start or end with a space or a dot,
- not contain any of `< > : " / \ | ? *`,
- not be a reserved Windows name (`CON`, `PRN`, `AUX`, `NUL`, `COM1` to `COM9`, `LPT1` to `LPT9`), in any letter case.

A value that breaks a rule fails the build with a message that names the field and the offending character.

## What the plugin does

1. **Includes the modules.** `core` is always included, plus every listed platform and module. Each module's folder must
   exist, or the build fails and says where it was expected and what to edit. `android` is only included when an Android SDK is found
   (`sdk.dir` in `local.properties`, or the `ANDROID_HOME` or `ANDROID_SDK_ROOT` environment variable pointing to a
   folder). Otherwise it is skipped with a warning that explains how to point to one.
2. **Sets the project info.** Every project gets `group` set to the package and `version` set to the version, and a
   read-only `game` extension with the values:

   ```kotlin
   // android/build.gradle.kts
   android {
     defaultConfig {
       applicationId = game.packageName
       versionName = game.version
     }
   }
   ```

   | Property           | Value                                                                  |
   |-----------------------------------------------|--------------------------------------------------------------------------|
   | `game.title`       | `app.title`                                                            |
   | `game.packageName` | `app.package`                                                          |
   | `game.company`     | `app.company`                                                          |
   | `game.version`     | `app.version`                                                          |
   | `game.build`       | `app.build`                                                            |
   | `game.language`    | `app.language`                                                         |
   | `game.width`, `game.height`, `game.framerate` | The `[window]` numbers.                        |
   | `game.isVsync`, `game.isFullscreen` | The `[window]` switches. |
   | `game.platforms`   | `platforms`                                                            |
   | `game.modules`     | `modules`, which never includes the platforms.                         |
   | `game.profile`     | The selected profile, or an empty string, see profiles below.          |
   | `game.mode`        | The selected profile's `app.mode`, or an empty string.                  |
   | `game.defines`     | The `[defines]` table, looked up by key, such as `game.defines["demo"]`. |
   | `game.model`       | Every value, including the `[render]` ones.                            |

3. **Sets defaults for the other plugins.** The `org.flixelgdx.html5` plugin uses the title as its page title, and the
   `org.flixelgdx.packagr` plugin uses the title as its application name and (through `version`) the version.
   Anything set in a build file still wins. The plugin hands the values over as the project properties
   `flixel.project.title` and `flixel.project.version`, so those plugins do not depend on this one.
4. **Adds `bumpBuild` and `doctor` tasks** to the root project. `bumpBuild` raises the build number and the version,
   see the build number and checking your setup below.
5. **Generates a `Project` class** for the core module when it has the `java` plugin, before the code compiles.

## Your own platforms and modules: the `game` block

A larger game often outgrows `core` plus three launchers. It might support a console through its own backend, or ship a
level editor next to the game. The optional `game` block in the settings file teaches the build about such modules:

```kotlin
// settings.gradle.kts
plugins {
  id("org.flixelgdx.project") version "<flixel-version>"
}

game {
  core = ":game"                         // default ":core"
  platforms {
    register("switch") {
      dir = file("platforms/switch")     // default: the folder named after the ID
      requires("The Switch SDK was not found. Set SWITCH_SDK.") {
        providers.environmentVariable("SWITCH_SDK").isPresent
      }
      runTask = "deploy"                 // powers :switch:demo
      debugTask = "deployDebug"          // tells an IDE how to debug it
      packageTask = "bundleRom"          // powers :switch:demoPackage
    }
  }
  modules {
    register("engine") { runTask = "run" }
  }
}
```

```toml
# project.toml
platforms = ["desktop", "switch"]
modules   = ["engine"]
```

Think of a restaurant. The `game` block is the menu, `project.toml` is the order, and `requires` is the kitchen
checking its ingredients:

- **The settings file says what exists.** Registering something includes nothing yet.
- **`project.toml` says what this game wants.** Only listed IDs are included, and a profile can list different ones.
- **`requires` says whether this computer can build it.** If not, the module is skipped and the rest still builds.

A platform is a device the game runs on. A module is anything else, such as an editor or a tool, and it never shows up in
`game.platforms`. An ID can only be one of the two. It becomes the name of the Gradle module (`switch` is `:switch`), so
it can only use letters, digits, `_` and `-`.

> [!NOTE]
> Registering a platform only tells the build about its module. The module still needs its own launcher and a
> FlixelGDX backend for the device, which you write yourself. See
> [Writing a new backend](../../handbook/internals/extending-the-framework.md#writing-a-new-backend).

| Setting                       | Default                       | Does                                                                  |
|-------------------------------|-------------------------------|-----------------------------------------------------------------------|
| `core`                        | `":core"`                     | The module with the game's shared code, see below.                    |
| `dir`                         | The folder named after the ID | Where the module is.                                                  |
| `requires(message) { ... }`   | none                          | What this computer needs. Can be used more than once, and all have to be met. |
| `runTask`                     | none                          | The module's own task that a profile's task runs, such as `:switch:demo`. |
| `debugTask`                   | none                          | The module's own task that starts it in debug mode. Only tools such as an IDE plugin read it, so it adds no profile task. `desktop` and `html5` use `debug`. |
| `packageTask`                 | none                          | The module's own task that a profile's `Package` task runs, such as `:switch:demoPackage`. |

The task settings are only names. The tasks themselves, and any logic of your own, belong in the module's build script.
When the module has no task with a name you set, the build prints a warning, which catches a misspelled one.

### Replacing `core`

`core = ":game"` makes `game` the core module **instead of** `core`. It is always included, it gets the generated
`Project` class, and `doctor` checks its Java toolchain. `core` is not included at all. `"game"` without the colon
means the same. The module has to sit directly next to the settings file, so a nested path such as `":shared:game"`
is rejected.

### Moving a built-in platform

`desktop`, `html5` and `android` are registered before your settings file runs, so they are changed with `named`
instead of `register`:

```kotlin
game {
  platforms {
    named("desktop") { dir = file("launchers/desktop") }
  }
}
```

> [!IMPORTANT]
> The modules are included after the whole settings file has run. A settings file that looks one up itself, such as
> `project(":desktop").projectDir = file("launchers/desktop")`, fails because `:desktop` does not exist yet. Set `dir`
> as shown above instead.

### Checking what a computer has

A condition is only asked when `project.toml` lists the ID. When it is `false`, the build prints a warning with your
message and leaves the module out, and `doctor` shows the same message as a problem. That is also how `android` works
without an Android SDK. A condition that throws an error fails the build and names the module.

Read environment variables, Gradle properties and files through `providers`. Gradle's configuration cache then notices
when they change, for example when someone installs the SDK.

### Two things named `game`

They share a name because both describe the game, but they are different objects:

- `game { ... }` in **`settings.gradle.kts`** is where you register modules (`GameSettings`).
- `game.title` in a module's **`build.gradle.kts`** only reads the values of `project.toml` (`ProjectExtension`).

### Registering a platform from a plugin

A backend can bring its own settings plugin, so games do not have to copy the block. It uses the same `game` extension,
and `withPlugin` makes the order in which the plugins are applied irrelevant:

```java
public class SwitchPlugin implements Plugin<Settings> {

  @Override
  public void apply(Settings settings) {
    settings.getPluginManager().withPlugin("org.flixelgdx.project", applied -> {
      GameSettings game = settings.getExtensions().getByType(GameSettings.class);
      game.getPlatforms().register("switch", platform -> {
        platform.requires("The Switch SDK was not found. Set SWITCH_SDK.",
            () -> settings.getProviders().environmentVariable("SWITCH_SDK").isPresent());
        platform.getRunTask().set("deploy");
      });
    });
  }
}
```

A game applies both plugins and lists `switch` in its `project.toml`. It can still change the entry with
`named("switch") { ... }`.

## The generated class

With the first `project.toml` above, the core module gets `com.example.mygame.Project`:

```java
public final class Project {
  public static final String TITLE = "My Game";
  public static final String COMPANY = "My Studio";
  public static final String VERSION = "0.1.0";
  public static final int BUILD = 1;
  public static final String PROFILE = "";   // the selected profile, see below
  public static final int WIDTH = 640;
  // HEIGHT, FRAMERATE, VSYNC and FULLSCREEN, plus RENDER_* values when there is a [render] table

  public static FlixelConfig.Builder config() { ... }
}
```

`config()` returns a builder that is already filled in, so a game can start with the file's values and tweak what it
needs:

```java
FlixelConfig config = Project.config().framerate(144).build();
```

The task is called `generateProjectClass`. It is cacheable and reruns only when `project.toml` changes. Its output
folder, `build/generated/flixelgdx/project`, is a Java source folder of the `main` source set, so
compiling (Java or Kotlin) always runs it first. The class is also written whenever an IDE reloads the Gradle
project, so `Project` resolves right after a sync without a build.

## Your own constants: `[defines]`

Most games have a few values that change between builds or that belong in one obvious place: a demo flag, a cheats
switch, a server address, the number of save slots. Put them in a `[defines]` table:

```toml
[defines]
demo          = false
enable_cheats = false
max_saves     = 3
gravity       = 980.0
leaderboard   = "https://scores.example.com/my-game"
```

and they become constants in a nested `Defines` class of `Project`:

```java
public static final class Defines {
  public static final boolean DEMO = false;
  public static final boolean ENABLE_CHEATS = false;
  public static final int MAX_SAVES = 3;
  public static final float GRAVITY = 980.0f;
  public static final String LEADERBOARD = "https://scores.example.com/my-game";
}
```

```java
import com.example.mygame.Project.Defines;

if (Defines.ENABLE_CHEATS && Flixel.keys.justPressed(FlixelKey.F1)) {
  player.health = 999;
}
```

Because they are compile-time constants, the compiler removes code behind a flag that is `false`. In the example, the
cheat code is not in the built game at all, so flags like these cost nothing at runtime.

| TOML value             | Java type                                      |
|------------------------|------------------------------------------------|
| `true` or `false`      | `boolean`                                      |
| A whole number         | `int`, or `long` when it does not fit an `int` |
| A decimal number       | `float`                                        |
| A string in quotes     | `String`                                       |

Arrays, nested tables and dates are not supported and fail the build with the key that is wrong. Keys turn into
UPPER_SNAKE_CASE with the same rules as the assets plugin: `max_saves`, `max-saves` and `maxSaves` all become
`MAX_SAVES`, and a key that starts with a digit gets a leading `_`. Two keys that turn into the same name fail the build.
The constants live in their own `Defines` class, so they can never clash with `Project`'s own constants.

Build scripts can read the same values, so a flag can change the build too:

```kotlin
// desktop/build.gradle.kts
if (game.defines["demo"] == true) {
  packagr { appName = "My Game Demo" }
}
```

Defines end up in the built game as plain text, so they are not a place for passwords or secret keys.

## Profiles

Often you want the same game with a few lines changed: windowed with cheats while you develop, or a demo with its own
title. A profile is a named set of overrides, written as a `[profile.<name>]` table. Think of the rest of the file as
a recipe and each profile as a sticky note that changes only the lines it mentions:

```toml
[app]
title = "My Game"

[window]
fullscreen = true

[defines]
demo          = false
enable_cheats = false

# Local development: debug mode, windowed, cheats on.
[profile.dev]
app.mode              = "debug"
window.fullscreen     = false
defines.enable_cheats = true

# The free demo: its own title, the demo flag on, and no Android build.
[profile.demo]
app.title    = "My Game Demo"
defines.demo = true
platforms    = ["desktop", "html5"]
```

Select one with the `flixel.profile` Gradle property:

```
./gradlew desktop:run -Pflixel.profile=dev
./gradlew desktop:packagr -Pflixel.profile=demo
./gradlew desktop:packagr                         # no profile: the file as written
```

Every profile also gets tasks in each platform module, and in each registered module that sets `runTask` or
`packageTask`: one named after the profile that starts the game, and ones
that package it, for builds such as a demo. They are listed under **profiles** in your IDE's Gradle tool window,
each profile's tasks next to each other:

| Module    | Starts the game (`demo` profile) | Packages the game (`demo` profile)                                   |
|-----------|----------------------------------|----------------------------------------------------------------------|
| `desktop` | `:desktop:demo` (`run`)          | `:desktop:demoPackage` (`packageAll`)                                |
| `html5`   | `:html5:demo` (`run`)            | `:html5:demoPackage` (`package`)                                     |
| `android` | `:android:demo` (`installDebug`) | `:android:demoPackage` (`assembleRelease`), `:android:demoBundle` (`bundleRelease`) |

```
./gradlew :desktop:playtest        # the same as ./gradlew :desktop:run -Pflixel.profile=playtest
./gradlew :desktop:demoPackage     # the same as ./gradlew :desktop:packageAll -Pflixel.profile=demo
```

The game starts in the mode the profile's `app.mode` asks for, never one the task picks, so a profile task always
means "this profile, as written". A packaging task warns when that mode is not `release`, since a package is usually
meant for players. For any other task, add `-Pflixel.profile=<name>`. The packaging tasks put the profile first
(`demoPackage`, not `packageDemo`), so they can never clash with packagr's own `package<Target>` tasks. How it works:
a profile is chosen once for a whole Gradle run, so the plugin looks at the task names you asked for before anything
else runs, selects that profile, and the profile task then runs the module's normal task.

- Use the module path (`:desktop:playtest`). A bare `./gradlew playtest` runs the task in every module that has it.
- One run can only use one profile, so `./gradlew :desktop:demo :desktop:playtest`, or a profile task together with
  a different `-Pflixel.profile`, fails with a message that says so.
- Run a profile task by its full name. A shortened one, such as `playt` for `playtest`, fails before the game
  starts, because the profile is picked from the exact name.
- A task is only added when the module has the task it runs (for example, no `demoPackage` on desktop without the
  packagr plugin).
- When a profile leaves a platform out of `platforms` (or a module out of `modules`), that module's task for it says so instead of failing with
  "project not found".
- A profile gets no task, with a warning, when its name is not a plain task name (letters, digits, `_` and `-`), when
  it is the name of a common task (such as `build`, `run`, `test` or `clean`). When the module already has a task
  with one of the names (for example a profile named `demo` and another named `demoPackage`), that one is kept. Use
  `-Pflixel.profile` for the other.

To use one by default on your own computer, put `flixel.profile=dev` in a `gradle.properties` that is not committed,
such as the one in your Gradle user home (`~/.gradle/gradle.properties`). Every other Gradle build ignores it, because
of the `flixel.` prefix.

- A profile can change any value in this README except `app.package`, because the game's code imports the generated
  `Project` class from that package. For a separate Android app ID, use `applicationIdSuffix` in the Android module.
- `app.mode` (`release`, `debug` or `test`) picks the runtime mode the game starts in, on every platform. It is the
  one key that **only a profile may set**: putting it anywhere else fails the build, so a build without a profile
  always starts in release mode and a debug build cannot be shipped by accident. The generated `Project.config()`
  passes it to `FlixelConfig.Builder.mode(...)`, and a launch setting still wins over it: `-Dflixel.mode` on
  desktop, `?flixel.mode=` in the page address, or the `flixel.mode` intent extra on Android. Without `app.mode`,
  each platform decides as before (release, or debug for a debuggable Android build).
- A profile can change defines the file already has (they keep their place) and add new ones (they come after the
  file's own).
- `Project.PROFILE` holds the selected profile's name, or an empty string, so the game can show it:

  ```java
  if (!Project.PROFILE.isEmpty()) {
    add(new FlixelText(4, 4, 0, "[" + Project.PROFILE + "]"));
  }
  ```

- Selecting a profile the file does not have fails the build and lists the ones it has. A mistake inside a profile
  only fails the build when that profile is selected, and the message names the profile's line, such as
  `profile.demo.window.width`.
- One Gradle run uses one profile for every module, so building the demo and the full game takes two runs. Android's
  own build types and flavors still work as usual alongside profiles.

## The build number

`app.version` is a label for people, such as `0.3.0`. Nothing compares it. `app.build` is a plain whole number that
goes up by one with every release, so it can be compared:

- **Android** uses it as the `versionCode`. Google Play rejects an upload whose code is not higher than the last one,
  and a phone refuses to install an APK over one with a higher code.
- **Game code** gets it as `Project.BUILD`, which is handy for upgrading old save files and for bug reports:

  ```java
  int savedBuild = Flixel.save.getInt("build", Project.BUILD);
  if (savedBuild < 10) {
    // Build 10 renamed "coins" to "gold", so older saves are fixed up once.
    Flixel.save.data.put("gold", Flixel.save.getInt("coins", 0));
    Flixel.save.data.remove("coins");
  }
  Flixel.save.data.put("build", Project.BUILD);
  ```

Read it in the Android module so it never drifts from the file:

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

Before a release, raise it with `bumpBuild`. The version people see usually changes along with it, so the task
also raises the last number of `app.version` by one:

```
$ ./gradlew bumpBuild
project.toml: app.build 14 -> 15
project.toml: app.version 0.3.0 -> 0.3.1
```

For a bigger step, such as a new minor or major version, give the new version with `--new-version` (Gradle already
uses `--version` for its own version):

```
$ ./gradlew bumpBuild --new-version=1.0.0
project.toml: app.build 15 -> 16
project.toml: app.version 0.3.1 -> 1.0.0
```

Only those two values change, so comments and spacing stay as they were. When the file has no `app.build` yet, the
task adds `build = 2` to the `[app]` table. A version that does not end in a number, such as `1.0-beta`, has no
obvious next value, so it is left alone unless `--new-version` is given. If a build script already has its own task named `bumpBuild`, that one is kept
and the plugin does not add its own.

## Checking your setup: `doctor`

Most "it does not build" problems come from the setup, not the game's code: a missing JDK, no Android SDK, a module
folder that was never created, or a typo in `project.toml`. `./gradlew doctor` checks them all at once and says how to
fix each problem it finds:

```
$ ./gradlew doctor

FlixelGDX project: My Game 0.3.0 (build 14)
Profile:  (none)
Modules:  core, desktop, html5

[ok] Gradle 9.2
[ok] Gradle runs on Java 25.0.1 (Eclipse Adoptium)
[!!] Java 25 toolchain: not found. Install JDK 25 (for example Eclipse Temurin), or let Gradle download one by
     adding the org.gradle.toolchains.foojay-resolver-convention plugin to the settings file.
[!!] Android SDK: not found, so the android module was skipped. Install Android Studio, then set sdk.dir in
     local.properties next to the settings file, or set the ANDROID_HOME environment variable.
[ok] assets folder found
[ok] project.toml: 4 defines, 2 profiles (dev, demo)

2 problems found.

Found a bug in FlixelGDX? Open a bug report and paste this whole report into its "Logs or Screenshots"
field: https://github.com/flixelgdx/flixelgdx/issues/new?template=bug_report.yml
```

- `[ok]` means a check passed, `[!!]` is a problem with how to fix it, and `[--]` is worth knowing but not a problem.
- **A broken `project.toml` is reported, not fatal.** Normally a mistake in the file stops every build before any task
  runs. When `doctor` is the only task requested, the plugin keeps going and the report shows the mistake instead.
- **Your own requirements are checked too.** Each unmet `requires` of a listed module is a problem with your message.
- **Every profile is checked**, even the ones that are not selected, because a mistake inside a profile otherwise only
  shows up when someone selects it.
- The Java toolchain line appears when the core module asks for one with `java { toolchain { ... } }`.
- The report never fails the build, so it can always be pasted into a bug report. Its last lines link to the
  [bug report form](https://github.com/flixelgdx/flixelgdx/issues/new?template=bug_report.yml), whose "Logs or
  Screenshots" field is the place for it. If a build script already has its
  own task named `doctor`, that one is kept and the plugin does not add its own.

## For tool authors: asking Gradle what a game has

An IDE plugin might want to offer a run button for every platform. It cannot get that list by reading files, because the
settings file is code: another plugin can register a platform, and a `requires` can decide that this computer cannot
build it. Think of asking the waiter what is on today instead of guessing from the recipe book. The plugin answers that
question through Gradle's [Tooling API](https://docs.gradle.org/current/userguide/tooling_api.html), which is what IDEs
already use to load a project:

```java
GradleConnector connector = GradleConnector.newConnector().forProjectDirectory(gameFolder);
try (ProjectConnection connection = connector.connect()) {
  FlixelProjectModel model = connection.getModel(FlixelProjectModel.class);
  System.out.println("Core module: " + model.getCore().getPath());
  for (FlixelRegisteredModule module : model.getModules()) {
    if (module.isIncluded()) {
      System.out.println(module.getPath() + " starts with " + module.getRunTask());
    } else if (module.isListed()) {
      System.out.println(module.getId() + " was skipped: " + module.getSkipReason());
    } else {
      System.out.println(module.getId() + " is registered, but project.toml does not list it");
    }
  }
}
```

The interfaces are in the package `org.flixelgdx.gradle.project.model`:

| Interface                | Tells you                                                                                     |
|--------------------------|-----------------------------------------------------------------------------------------------|
| `FlixelProjectModel`     | The core module, every registered platform and module, the selected profile and the profile names. |
| `FlixelModule`           | A module's ID, Gradle path and folder.                                                        |
| `FlixelRegisteredModule` | Also whether it is a platform, is built in, is listed and is included, why it was skipped, and its run, debug and package tasks. |

The run, debug and package tasks are the ones the settings file names, and can be `null` or empty. The build only
warns when the module does not have a task that was set there. The model follows the selected profile, so add `-Pflixel.profile=demo` to the arguments of the
request to see the lists of `demo`. A build that nobody asks for the model does no extra work.

**You can copy the interfaces.** Gradle finds the model by the interface's full name, not by its class file, so a tool
does not need this plugin on its class path. Keep the package and the names the same.

**Mind the Java version.** This plugin is compiled for Java 25. With `connection.getModel(...)`, as above, Gradle hands
your tool an object of one of the plugin's classes, so the tool itself has to run on Java 25 or newer. A tool on an older
Java, which many IDEs are, sends a small
[build action](https://docs.gradle.org/current/javadoc/org/gradle/tooling/BuildAction.html) instead. It runs inside
Gradle's own process and returns only plain values, and it uses copies of the interfaces compiled for the tool's Java:

```java
final class IncludedModules implements BuildAction<ArrayList<String>> {

  @Override
  public ArrayList<String> execute(BuildController controller) {
    ArrayList<String> paths = new ArrayList<>();
    FlixelProjectModel model = controller.findModel(FlixelProjectModel.class);
    if (model != null) {   // null when the build does not use this plugin
      for (FlixelRegisteredModule module : model.getModules()) {
        if (module.isIncluded()) {
          paths.add(module.getPath());
        }
      }
    }
    return paths;
  }
}
```

```java
List<String> paths = connection.action(new IncludedModules()).run();
```

Later versions of the plugin may add methods to the interfaces. When a game still uses an older version, calling a new
method throws Gradle's `UnsupportedMethodException`, and everything else keeps working.
