# FlixelGDX HTML5 Plugin

One Gradle task turns a game into a playable web app.

This plugin sits on top of the `org.teavm` plugin and fills in everything TeaVM leaves out: it copies
game assets, generates an `index.html` that boots the game, handles the WebAssembly GC loader, builds
an asset preload manifest, copies compiled web shader variants, and provides a `run` task with an
embedded HTTP server so the game opens in a browser with a single command.

## Why it exists

TeaVM compiles Java to a JavaScript or WebAssembly bundle, but that bundle is only one piece of a
deployable web app. A browser also needs an `index.html` to load the bundle, the game's assets served
from a predictable path, a preload manifest so the web backend knows which files to fetch before the
game starts, and a functioning HTTP server that sets the correct MIME types (browsers refuse to
execute WebAssembly served as `text/plain`). Setting all of that up by hand on every project is
repetitive and error-prone. The plugin wires the whole chain together so a normal Gradle build
produces a complete, deployable web app.

## Applying the plugin

Apply it alongside `org.teavm` in the web module:

```kotlin
plugins {
  id("org.teavm") version "0.13.0"
  id("org.flixelgdx.html5") version "<flixel-version>"
}

teavm {
  all {
    mainClass = "com.mygame.web.WebLauncher"
  }
  js {
    addedToWebApp = true
    obfuscated = true
  }
  wasmGC {
    addedToWebApp = true
    obfuscated = true
  }
}
```

`org.teavm` must come before `org.flixelgdx.html5` so the plugin can find the TeaVM extension.

## Running the game

```
./gradlew :html5:run
```

This builds the web app, starts the dev server at `http://localhost:8080`, and opens that URL in
the default browser automatically. Use `debug` instead of `run` to open in debug mode:

```
./gradlew :html5:debug
```

The debug task starts the same server but appends `?flixel.mode=debug` to the URL, telling the
runtime to enable debug logging and diagnostics.

Press `Ctrl+C` in the terminal to stop the server.

## Packaging for deployment

```
./gradlew :html5:package
```

Produces a `<name>-html5.zip` archive in `dist/` at the project root, ready to upload to any
static web host or CDN. The archive is self-contained: unzip it and point a web server at the
resulting directory.

## Configuring the extension

```kotlin
import org.flixelgdx.gradle.html5.Html5Mode

html5 {
  // Title shown in the browser tab (default: "My FlixelGDX Game").
  title = "My Game"

  // ID of the <canvas> element the launcher binds to (default: "flixelgdx-canvas").
  canvasId = "game-canvas"

  // Runtime mode baked into the page as the default (default: none, which means release mode).
  // The ?flixel.mode= URL parameter overrides this at load time.
  mode = Html5Mode.DEBUG

  // Port the run/debug dev server listens on (default: 8080).
  devServerPort = 9000

  // Source directory for game assets (default: rootProject/assets/).
  assetsDir = file("../assets")

  // Ant-style glob patterns, relative to assetsDir, for assets to leave out of the web build
  // (default: none). See "Excluding assets" below.
  excludes = listOf("debug/**", "**/*.psd", "music/old_track.ogg")

  // Source directory for user-provided web resources (default: src/main/webapp/).
  // Files here are copied verbatim into the web output. An index.html here suppresses
  // auto-generation.
  webappDir = file("src/main/webapp")

  // Set to false to skip index.html auto-generation entirely (default: true).
  generateDefaultIndexHtml = true

  // Set to false to leave {{...}} tags in index.html unresolved (default: true).
  injectHtmlTags = true

  // Provide a hand-crafted index.html instead of the generated default.
  indexHtml = file("src/main/webapp/index.html")

  // Provide a favicon that is copied to the output and linked in the generated index.html.
  favicon = file("src/main/webapp/favicon.ico")
}
```

## JavaScript and WebAssembly

The generated `index.html` prefers the WebAssembly GC build for speed and falls back to the
JavaScript build automatically when the browser does not support WebAssembly GC. Enable whichever
targets you want in the `teavm` block; the plugin detects which are present and generates the
loader accordingly:

```kotlin
teavm {
  all { mainClass = "com.mygame.web.WebLauncher" }
  // JavaScript fallback
  js { 
    addedToWebApp = true 
  }
  // WebAssembly GC preferred target
  wasmGC { 
    addedToWebApp = true 
  }
}
```

Omitting a target simply removes it from the loader. A JS-only build works without any changes;
so does a WASM-only build (the fallback path just never triggers).

## Custom index.html

If the generated page does not meet the game's needs, supply a custom one in two ways:

**Via `webappDir` (recommended).** Place an `index.html` in `src/main/webapp/`. The plugin copies
it into the web output and skips auto-generation. Other files in that directory (scripts,
stylesheets, extra images) are copied alongside it.

**Via `customIndexHtml`.** Point directly at a file anywhere on disk. The file is copied as
`index.html` regardless of where `webappDir` is. Any `{{...}}` tags it contains are resolved by the
last build step (`injectHtmlTags`), exactly like the default template: `{{TITLE}}`, `{{CANVAS_ID}}`,
`{{FAVICON}}`, `{{NATIVE_SCRIPTS}}`, `{{MODE_DEFAULT}}`, `{{WASM_ENABLED}}`, `{{JS_BUNDLE}}`,
`{{WASM_BUNDLE}}`, and `{{WASM_RUNTIME}}`. Unknown tags are left alone. Set `injectHtmlTags = false`
to opt out; the page (default template included) is then left exactly as written, and loading the
TeaVM bundle is the developer's responsibility.

## Asset manifest

The plugin writes `assets/assets.txt` into the web output, listing every file under the assets
directory one per line. The web backend reads this at startup and preloads all of them before the
game's `create()` method is called, so assets are available synchronously (matching the behavior of
the desktop and Android backends).

## Excluding assets

Some files in the assets directory are only useful during development, such as source art or debug
data. Leave them out of the web build with the `excludes` option. It takes Ant-style glob patterns
relative to `assetsDir`:

```kotlin
html5 {
  excludes = listOf(
    "debug/**",             // an entire folder
    "**/*.psd",             // a file extension, in any folder
    "music/old_track.ogg"   // a single file
  )
}
```

Excluded files are not copied into the web output and never appear in `assets/assets.txt`, so the
game does not preload them. Only the game's own assets are affected; framework resources and shaders
are always bundled. Changing the list re-runs `copyAssets` on the next build.

Desktop and Android do not need this option because Gradle already has a way to do it for each:

- **Desktop:** add an `exclude` inside the jar's `from` block in the game's `desktop/build.gradle.kts`:

  ```kotlin
  from(rootProject.file("assets")) {
    exclude("debug/**", "**/*.psd")
  }
  ```

- **Android:** use `ignoreAssetsPattern` in the `android` block. It matches file and folder names,
  not full paths:

  ```kotlin
  android {
    androidResources {
      ignoreAssetsPattern = "!debug:!*.psd"
    }
  }
  ```

## Framework resources

The plugin also runs `copyFrameworkResources`, which copies the framework's own classpath resources
into the web assets. These are resources the core runtime reads at startup through the classpath
file root - for example the packaged bitmap font (`org/flixelgdx/bitmap/lsans-15.*`) used as the
default font when no other font is registered. Without this step, any `FlixelText` object relying
on the default font would silently not render in the browser. This task runs automatically before
`generateAssetManifest`; no configuration is needed.

## Shaders

Games write shaders in WGSL (`shaders/<name>.wgsl` in the game's resources) and load them with
`FlixelShader.load("<name>")`. A browser cannot read classpath resources, so the plugin runs
`copyShaders`, which copies every `shaders/**/*.wgsl` file from the game's resources and from the
JARs on the runtime classpath into the web assets tree. They preload like any other asset, and
the web renderer reads them from the preloaded cache. This works whether or not the shader plugin
is applied: the shader plugin's `processShaders` task writes its validated shaders to a resource root of the `main`
source set, so they are part of the resources and are picked up the same way.

The renderer's own shaders (the shader preamble and the built-in sprite shader) need no copying:
the web backend embeds them into the translated program when TeaVM builds the game.

## WebGPU is required

The web backend draws with WebGPU only; there is no WebGL fallback. A browser without WebGPU shows a
message in the page that explains this and lists the browsers that support it (Chrome and Edge 113 or
newer, Safari 26 or newer, Firefox 141 or newer on Windows). The page must also be opened over HTTPS or from
`localhost`, because browsers only expose WebGPU to secure contexts. Nothing in the plugin has to be configured for this;
a custom `index.html` is covered too, since the message is added to the page by the backend itself.

## Native scripts (JavaScript and WebAssembly)

Some libraries need pre-compiled JavaScript or WebAssembly files loaded into the browser before the
game bundle runs. A common example is a C library compiled with Emscripten: it produces a JavaScript
glue file and a `.wasm` binary that must both be present and the glue file must execute before any
Java code tries to call into it.

The plugin handles this automatically through the `META-INF/wasm/` convention. Any JAR on the
runtime classpath that contains files under `META-INF/wasm/` will have those files extracted to the
`native/` directory of the web output. Every `.js` file found there is then injected as a
`<script src="native/filename.js"></script>` tag into the generated `index.html`, placed in the
`<head>` before the game bundle loads. The scripts therefore execute and finish setting up before any
game code runs.

**Important:** the `<script>` tags replace the `{{NATIVE_SCRIPTS}}` tag, so a
[custom index.html](#custom-indexhtml) must contain that tag to get them. With `injectHtmlTags = false`,
load the scripts yourself using the same `native/` paths.

### How Emscripten companion files are resolved

Emscripten glue scripts locate their companion `.wasm` binary relative to the script's own URL. For 
example, when the glue file `stb_truetype_wasm.js` is loaded from `native/`, the browser resolves
`stb_truetype_wasm.wasm` as `native/stb_truetype_wasm.wasm`. Because both files are extracted to
the same `native/` directory, no extra configuration is needed, as they find each other automatically.

### Shipping native scripts in your own JAR

Place your files under `src/main/resources/META-INF/wasm/` in the module that produces the JAR:

```
my-library/
  src/
    main/
      resources/
        META-INF/
          wasm/
            my_module.js      <- Emscripten glue (or any JS that must run early)
            my_module.wasm    <- compiled WebAssembly binary
```

Gradle picks up everything in `src/main/resources/` as JAR resources automatically. When a game
project depends on your library, the plugin finds both files inside the JAR, extracts them to
`native/`, and injects a `<script>` tag for `my_module.js`.

If you use a different resources directory, register it explicitly in your `build.gradle.kts`:

```kotlin
sourceSets.main {
  resources.srcDir("src/main/emcc-output")
}
```

### Notes

- File names must be unique across all JARs on the classpath. If two JARs both contain a file with
  the same name under `META-INF/wasm/`, one will overwrite the other during extraction. Use a
  descriptive, library-specific prefix (e.g. `mylib_stb.js`) to avoid conflicts.
- Only `.js` files receive `<script>` tags. Other file types (`.wasm`, data files) are extracted to
  `native/` but not referenced directly by the page; they are typically loaded by the accompanying
  JS glue file.
- The extraction task (`extractNativeScripts`) runs before the TeaVM build so the scripts are in
  place before `index.html` is generated.

## Tasks registered

| Task                       | Group       | Description                                                                           |
|----------------------------|-------------|---------------------------------------------------------------------------------------|
| `copyAssets`               | build       | Copies game assets into the web output.                                               |
| `copyWebApp`               | build       | Copies user-provided web resources into the web output.                               |
| `copyShaders`              | build       | Copies the game's WGSL shaders (`shaders/**/*.wgsl`) into the web assets.             |
| `copyFrameworkResources`   | build       | Copies packaged framework classpath resources (e.g. the bitmap font) into web assets. |
| `extractNativeScripts`     | build       | Extracts `META-INF/wasm/**` from classpath JARs into `native/`.                       |
| `generateAssetManifest`    | build       | Writes `assets/assets.txt` for the web preloader.                                     |
| `generateIndexHtml`        | build       | Writes the default `index.html` (or copies your custom one).                          |
| `injectHtmlTags`           | build       | Runs last; replaces `{{...}}` tags in the output `index.html`.                        |
| `run`                      | application | Builds the web app and starts the dev server.                                         |
| `debug`                    | application | Same as `run`, but opens in debug mode.                                               |
| `package`                  | application | Zips the web output into `dist/<name>-html5.zip`.                                     |

`run`, `debug`, and `package` depend on every task above that writes into the web output, so they
always work on a complete app. `generateIndexHtml`, `copyWebApp`, and `injectHtmlTags` run after the TeaVM
build, in that order, so your own web resources (including a custom `index.html`) override anything
the plugin generated and still get their tags resolved.
