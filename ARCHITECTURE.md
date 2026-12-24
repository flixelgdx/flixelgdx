# Project Architecture and Structure

FlixelGDX is organized into multiple Gradle modules to separate the core framework logic from the platform-specific backends.

## Modules

The project is split into several modules, each serving a specific purpose.

### Base (Core + Platform Backends)

- **`flixelgdx-core`**: The heart of FlixelGDX. It contains the base framework classes (`FlixelGame`, `FlixelSprite`, `FlixelState`, etc.) and logic that is platform-independent. Every platform in the entire framework depends on this.
- **`flixelgdx-desktop`**: The desktop backend using the third release of the **[Lightweight Java Game Library](https://www.lwjgl.org/)** (SDL3 for windows and input, miniaudio for sound) and `flixelgdx-gpu` for drawing. It installs jwebgpu's FFM backend, which loads the Dawn library of the current platform, and creates the WebGPU surface from the SDL3 window's native handles (X11, Wayland, Win32 or a Metal layer).
- **`flixelgdx-html5`**: The backend for the web using [TeaVM](https://teavm.org) to transpile Java bytecode to JavaScript or WebAssembly, allowing games to run seamlessly in a browser. It draws with `flixelgdx-gpu` through jwebgpu's browser backend, so the browser needs WebGPU; there is no WebGL fallback.
- **`flixelgdx-android`**: The backend for Android mobile devices. It draws through `flixelgdx-gpu` and jwebgpu's JNI backend (Dawn on Vulkan), so a device needs **Android 8.0 (API 26) and Vulkan 1.1**, and the app must target the 64-bit ABIs `arm64-v8a` and `x86_64`. The game runs on a dedicated render thread (`flixel-render`) that owns the GPU; the UI thread only forwards surface and activity lifecycle callbacks to it.
- **`flixelgdx-ios`**: Planned backend for iOS mobile devices. Not supported yet. Currently only fail-fasts when attempted to be used.

### Plugins (inside [`flixelgdx-plugins`](flixelgdx-plugins/))

- **`flixelgdx-assets-plugin`**: Generates a type-safe `Assets` class from a game's `assets/` folder before the code compiles, with a nested class per folder and a path constant per file (for example `Assets.Shared.Sprites.PLAYER_PNG`).
- **`flixelgdx-basisu-plugin`**: Bundles Basis Universal binaries for each OS and applies `.ktx2` compression for every `.png` asset on Android. At runtime the Android backend transcodes each file to ASTC or ETC2 (whatever the GPU supports) through `FlixelKtx2` in `flixelgdx-gpu`, so textures stay compressed in GPU memory.
- **`flixelgdx-html5-plugin`**: Automates the workflow for web games. This includes copying assets and generating the HTML index file that boots the WebAssembly or JavaScript bundle, and more.
- **`flixelgdx-packagr-plugin`**: Automates deployment and packaging for desktop games, with default options for Windows, macOS and Linux on all architectures.
- **`flixelgdx-project-plugin`**: A settings plugin that reads a game's `project.toml` to include the right modules (the built-in platforms, plus any a game registers in the `game` block of its settings file), set the group and version, default the HTML5 and packagr plugins' names, and generate a `Project` class whose `config()` returns a filled-in `FlixelConfig.Builder`.
- **`flixelgdx-shader-plugin`**: Build-time shader validation. Compiles a game's `.wgsl` shaders with Dawn (a Null backend device in a forked Java 25 process, no GPU needed), fails the build with `file:line:column` errors, and copies the shaders to `build/generated/flixelgdx/shaders/shaders/<name>.wgsl`, which is added to the `main` resources.

Every plugin that generates files during a build writes them into its own folder under `build/generated/flixelgdx/` (`project`, `assets`, `shaders` and `basisu`), so all FlixelGDX output sits together in a game's build folder. New plugins should follow the same layout. The two exceptions are finished builds meant for shipping: the HTML5 web root, which is TeaVM's own output folder, and packagr's `build/packagr/`.

### Misc.

- **`flixelgdx-gpu`**: The one WebGPU renderer every platform shares. It implements core's graphics abstractions (sprite batch, textures, render targets, shaders, the global shader chain) on top of `jwebgpu-api` only, so it contains no desktop, Android or web types. Each platform supplies a jwebgpu backend, a surface for its window and a device, and hands them to `FlixelGpuGraphics`.
- **`flixelgdx-miniaudio`**: Holds the Java API and C source code for interacting with miniaudio. It doesn't hold any natives; other backends provide their own.
- **`flixelgdx-json-processor`**: Annotation processor for the framework's JSON annotation `@JsonSerializable`.
- **`flixelgdx-jvm`**: JVM-only code that desktop and Android share, kept out of core because core is also compiled for the browser. It only uses Java APIs that Android supports.
- **`flixelgdx-test`**: **Test-only** module. Holds JUnit tests for `flixelgdx-core`, `flixelgdx-gpu`, and `flixelgdx-jvm`. It depends on no platform backend, so tests run without a window, a GPU, or a disk. It is not published to Maven. Run every test with `./gradlew test`, locally and in CI.

## Rendering and shaders

Everything is drawn with [WebGPU](https://www.w3.org/TR/webgpu/) through [jwebgpu](https://github.com/stringdotjar/jwebgpu), the project's Java WebGPU bindings. jwebgpu comes from Maven Central (`io.github.stringdotjar:jwebgpu-*`), at the version in `gradle/libs.versions.toml`.

Shaders are written in **WGSL** only. A shader is one `.wgsl` file, and the framework puts a *preamble* in front of it. The renderer uses the text block constant `FlixelWgsl.PREAMBLE` in `flixelgdx-gpu`, so no platform reads it from a classpath at run time. The same text ships as the resource file `META-INF/shaders/preambles/flixel.wgsl` in `flixelgdx-core` for the shader plugin and libraries, and a unit test fails the build if the two ever differ:

| What                             | Where                                      | Notes                                                                                                             |
|----------------------------------|--------------------------------------------|-------------------------------------------------------------------------------------------------------------------|
| `FlixelGlobals` uniform `flixel` | `@group(0) @binding(0)`                    | `proj` (`mat4x4f`, world pixels to clip space), `texSize` and `texelSize` (`vec2f`). Bound with a dynamic offset. |
| Texture `flixelTexture`          | `@group(0) @binding(1)`                    | `texture_2d<f32>` of the sprite or render target being drawn.                                                     |
| Sampler `flixelSampler`          | `@group(0) @binding(2)`                    | Nearest or linear, following the texture's smooth setting.                                                        |
| The shader's own uniform struct  | `@group(1) @binding(0)`                    | Optional. Members are set from Java by name with `FlixelShader.setUniform(...)`.                                  |
| Vertex structs                   | `FlixelVertexInput`, `FlixelVertexOutput`  | A vertex is a `vec2f` position (world pixels), a `vec2f` uv and a `vec4f` color.                                  |
| Entry points                     | `fs_main` (required), `vs_main` (optional) | Without `vs_main` the preamble's `flixel_vs` is used.                                                             |

Textures hold straight (non-premultiplied) color and `fs_main` returns straight color, but blending only respects alpha in every blend mode when the color reaching the blender is premultiplied. So `FlixelWgsl.assemble(...)` turns `fs_main` into a plain function (blanking its `@fragment` and `@location` attributes, so lines and columns do not move) and adds the entry point `flixel_fs`, which calls it and premultiplies the result; `FlixelGpuBlend` uses the premultiplied formulas. Darken also needs transparent pixels to count as white, which `flixel_fs` does when the renderer sets the pipeline constant `flixel_darken`. The image decoders of every platform deliver the exact straight bytes of the file (the web decodes through a small WebGPU device of its own, since a 2D canvas premultiplies), so the same image blends the same everywhere.

The renderer lays out the shader's uniform struct once, when the shader is created, with a small WGSL layout parser (`FlixelWgslLayout`), so `setUniform("name", value)` writes into a CPU copy at the right byte offset and the copy is uploaded at most once per change.

The shader plugin bundles the same file and its contract, `flixel.properties` (entry points, bind groups and the vertex layout; a unit test keeps it in step with `FlixelWgsl`), assembles preamble plus shader exactly like `FlixelWgsl.assemble(...)`, and validates with a trial pipeline built from that contract. Libraries can ship more preambles as `META-INF/shaders/preambles/<name>.wgsl` plus `<name>.properties`; the plugin finds them on the game's class path and checks the shaders in `<sourceDir>/<name>/` against them. Its task `processShaders` exposes the output directory as a resource root, so other plugins (such as the HTML5 plugin) can consume it as a task output. See the [plugin README](flixelgdx-plugins/flixelgdx-shader-plugin/README.md).

A frame is recorded into a single command encoder owned by `FlixelGpuGraphics`. Code outside the renderer can record its own passes into that encoder with `beginExternalPass()` and `endExternalPass()`: begin flushes the batch, applies any pending clear and closes the renderer's pass, then returns the encoder; end makes the renderer's next draw reopen its pass with a load operation and rebind all state. While an external pass is open the renderer refuses to record (it throws) and `restartCommands()` does nothing, so the borrowed encoder is never submitted or swapped underneath the caller. `FlixelGpuRenderTarget.getGpuTexture()` is public so such a pass can draw into a render target's texture (always `RGBA8_UNORM`).

## Build System

FlixelGDX uses **Gradle** with **Kotlin DSL** as its build system. 

### Key Files and Folders

- **`build.gradle.kts`**: The root aggregator where the build system enters. It only registers the `javadocsAll` task, nothing else.
- **`settings.gradle.kts`**: Defines all the modules included in the project and, only when `-Pjwebgpu.dir=...`, `jwebgpu.dir` in `local.properties` or the `JWEBGPU_DIR` environment variable points at one, includes a local **jwebgpu** checkout as a composite build in place of the published jars. Note that `flixelgdx-android` is excluded by default unless
  `includeAndroid` is set to true in a `local.properties` file or passed as a command argument in the terminal via `PincludeAndroid=true`.
  Refer to the [COMPILING.md](COMPILING.md) file for more information.
- **`gradle.properties`**: Contains JVM settings for the build process, Maven publishing details and various other properties.
- **`build-logic/`**: Where the build system's main logic lies. It contains various build scripts for systems like Maven Central publishing and more.

### Dependency Management

Dependencies are managed in the `build.gradle.kts` file of each module. We use `api` and `implementation` configurations to control which dependencies are exposed to downstream projects.

## GitHub Integration

FlixelGDX's codebase has multiple GitHub configurations and templates, which can be found inside of [`.github/`](.github).
It holds the issue and pull request templates, Dependabot configurations, workflows, and more.
