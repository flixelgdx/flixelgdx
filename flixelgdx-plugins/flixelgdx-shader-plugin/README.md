# FlixelGDX Shader Plugin

Catch your shader mistakes at build time, not when the game opens.

FlixelGDX shaders are written in **WGSL**, the WebGPU shading language, and nothing else. Every platform compiles
the same `.wgsl` text at run time, so the plugin has no cross-compiling to do. Its job is to be a proofreader: at
build time it compiles each shader with **Dawn** (the exact compiler the game uses), fails the build with
`file:line:column` messages when something is wrong, and copies the shaders into the game's resources so
`FlixelShader.load(name)` finds them on every platform.

## Usage

```groovy
plugins {
  id 'java'
  id 'org.flixelgdx.shaders' version '0.1.0-beta'
}
```

Put shaders in `src/main/shaders` (subfolders are kept) and load them by path without the extension:

```java
FlixelShader tint = FlixelShader.load("tint");     // src/main/shaders/tint.wgsl
FlixelShader wave = FlixelShader.load("fx/wave");  // src/main/shaders/fx/wave.wgsl
```

The `processShaders` task runs before `processResources`, so a normal `build` or `run` validates and bundles every
shader. Run `./gradlew processShaders` to check shaders on their own.

## The WGSL contract

A shader file does not declare the camera matrix, the texture or the sampler. The framework puts a *preamble* in
front of every shader before compiling it. The preamble is the file `META-INF/shaders/preambles/flixel.wgsl` in
`flixelgdx-core` (the same text the renderer uses; the plugin bundles it at its own build time), so these names are
always available:

| What | Where | Notes |
|------|-------|-------|
| `flixel` (`FlixelGlobals`) | `@group(0) @binding(0)` | `proj` (`mat4x4f`), `texSize` and `texelSize` (`vec2f`). |
| `flixelTexture` | `@group(0) @binding(1)` | `texture_2d<f32>` being drawn. |
| `flixelSampler` | `@group(0) @binding(2)` | Nearest or linear sampler. |
| Your uniform struct | `@group(1) @binding(0)` | Optional. Set its members from Java with `setUniform(...)`. |
| `FlixelVertexInput`, `FlixelVertexOutput` | | The vertex and the vertex-to-fragment structs. |
| Entry points | | `fs_main` is required. `vs_main` is optional (the default `flixel_vs` is used otherwise). |

`fs_main` returns straight (non-premultiplied) color, like the texture it samples. The framework premultiplies the
result itself before blending, so every blend mode treats transparent pixels correctly. For that to work, declare it
in the usual form, `@fragment fn fs_main(...) -> @location(0) vec4f`; a fragment stage that returns a struct is still
allowed, but its output is blended as straight color and the game logs a warning.

A complete shader that mixes the sprite toward a color, driven by a group 1 uniform struct:

```wgsl
struct Params {
  tint: vec4f,
  amount: f32,
}
@group(1) @binding(0) var<uniform> params: Params;

@fragment
fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
  let c = textureSample(flixelTexture, flixelSampler, in.uv) * in.color;
  return vec4f(mix(c.rgb, params.tint.rgb, params.amount), c.a);
}
```

```java
FlixelShader tint = FlixelShader.load("tint");
tint.setUniform("tint", FlixelColor.RED);
tint.setUniform("amount", 0.5f);
sprite.setShader(tint);
```

## What is checked

For every shader the plugin does what the renderer does when it creates a shader:

1. Joins the preamble and your file exactly like the framework does, and compiles the result as one module.
2. Builds a trial render pipeline with the preamble's bind group layouts (for the framework's preamble, group 0:
   globals, texture and sampler; group 1: one uniform buffer), its vertex layout and the entry points `fs_main` and
   `vs_main` (or `flixel_vs`). This catches what compiling alone cannot: a missing `fs_main`, or a group 1 binding
   that is not a uniform buffer.

Line numbers are mapped back to **your file** (the preamble's lines are subtracted), so editors and terminals can
jump straight to the problem. A failing build looks like this:

```
> Task :processShaders FAILED
* What went wrong:
Execution failed for task ':processShaders'.
> Found 2 shader errors:
  /game/src/main/shaders/broken.wgsl:5:3: error: expected ';' for variable declaration
    return vec4f(x);
    ^
  /game/src/main/shaders/nofs.wgsl: error: Entry point "fs_main" doesn't exist in the shader module.
```

Findings about a whole shader (such as a missing entry point) have no line and read
`<file>: error: <message>`. Warnings are printed and do not fail the build. The uniform struct's members are not
type-checked against `setUniform(...)` calls here; the renderer lays the struct out when the shader is created.

## More preambles

A library built on the framework can ship its own preamble, for shaders that need other names or another vertex
layout. It is a pair of resource files in the library's jar:

```
META-INF/shaders/preambles/<name>.wgsl        the WGSL text put in front of the shader
META-INF/shaders/preambles/<name>.properties  what the plugin needs to build the matching pipeline
```

The properties file describes the entry points, the library's bind group and the vertex layout. The framework's own
`flixel.properties` is a complete, commented example:

```properties
entry.fragment=fs_main
entry.vertex=vs_main
entry.defaultVertex=flixel_vs
framework.group=0
framework.binding.0=uniform 80 vertex fragment
framework.binding.1=texture_2d fragment
framework.binding.2=sampler fragment
shader.group=1
shader.binding=0
vertex.attributes=position:float32x2,uv:float32x2,color:unorm8x4
vertex.stride=20
```

- A binding is `<kind> [min size] [stages]`. The kind is `uniform`, `storage`, `read_only_storage`, `texture_2d`,
  `texture_2d_array`, `texture_cube`, `texture_3d`, `texture_depth_2d`, `sampler`, `sampler_non_filtering` or
  `sampler_comparison`. The number is the smallest buffer size in bytes, and the stages are `vertex` and/or
  `fragment` (both when none is given).
- Vertex attributes are `<name>:<format>` in shader location order (location 0 first), packed one after another in
  one vertex buffer. `vertex.stride` is optional and defaults to the packed size.

The plugin looks for preambles in the module's own resource folders and then on its runtime class path, so adding
the library as a dependency is enough. A shader in `<sourceDir>/<name>/` is checked against the preamble `<name>`.
Every other shader uses the framework's preamble, `flixel`, including shaders in a folder that matches no preamble,
so existing folders keep working. The output paths are the same either way. When two jars ship a preamble with the
same name, the first one on the class path wins. A `flixel` preamble on the class path (the framework's own core jar
has one) replaces the copy bundled with the plugin, because it belongs to the framework version the game really uses.

## How validation runs

The check calls Dawn through Java's foreign function API, so it runs in a **forked Java 25 process** (Gradle's
worker API with process isolation, started with `--enable-native-access=ALL-UNNAMED`), using the Java 25 toolchain
of the build. The process creates one Dawn device on the **Null backend**, a fake GPU that compiles and validates
but never draws, so **no graphics card or display is needed** and it works on CI. One device is shared by all
shaders of a run.

The jwebgpu libraries it needs (`jwebgpu-api`, `jwebgpu-ffm` and the `jwebgpu-natives-<os>-<arch>` jar of the
machine running the build) come from a dedicated `shaderValidator` configuration of the plugin, so they never reach
your game's own class path. They are resolved from Maven Central, so the build needs `mavenCentral()` in its
repositories, and their version defaults to the one the framework is built with.

## Settings

All optional:

```groovy
shaders {
  sourceDir = layout.projectDirectory.dir('assets/shaders')  // default: src/main/shaders
  validate = true                                            // false only copies the files
  jwebgpuVersion = '0.1.0'                                   // default: the framework's jwebgpu version
}
```

## Output contract

Other plugins may rely on this.

- The task is `processShaders` (type `ProcessShadersTask`, group `shaders`).
- Its output directory, `ProcessShadersTask.getOutputDir()`, defaults to `build/generated/flixelgdx/shaders`. It is a
  **resource root**: a source file `<sourceDir>/<name>.wgsl` is written to
  `build/generated/flixelgdx/shaders/shaders/<name>.wgsl`, with subfolders kept.
- The directory is added to the `main` source set's resources, so the files end up on the class path as
  `shaders/<name>.wgsl`, which is where `FlixelShader.load(name)` looks.
- To serve the shaders as files (for example the web build), take the task's `outputDir` (or the files under its
  `shaders` folder) as an input of your task instead of hard-coding the path. That also wires the task dependency.
- The output only ever holds shaders that passed validation: it is emptied at the start of each run.
- The task is cacheable and incremental: it is up to date while the shaders, the preambles, the settings and the
  plugin are unchanged, and skipped (`NO-SOURCE`) when there are no `.wgsl` files.

## Developing the plugin

The plugin's `generateShaderContract` task bundles `flixel.wgsl` and `flixel.properties` from
`flixelgdx-core/src/main/resources/META-INF/shaders/preambles/` as the plugin's built-in preamble. This keeps one
source of truth: change the contract in `flixelgdx-core` and the plugin follows on its next build. A unit test in
`flixelgdx-test` checks that `flixel.properties` agrees with the constants of `FlixelWgsl`.

`./gradlew :flixelgdx-plugins:flixelgdx-shader-plugin:test` runs the helper tests and the Gradle TestKit builds. The
TestKit builds download jwebgpu from Maven Central; they are skipped on a machine jwebgpu has no Dawn library for.
