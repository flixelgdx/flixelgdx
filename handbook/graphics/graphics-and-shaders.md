# Graphics, Rendering, and Shaders

This guide explains how FlixelGDX draws a frame and what you can control: design size, render resolution, and render
scale; frame rate and vsync; blend modes and antialiasing; textures, images, and render targets; and custom WGSL
shaders on sprites, cameras, and the whole screen.

## Table of contents

1. [How a frame is drawn](#how-a-frame-is-drawn)
2. [Batching: why draw order affects speed](#batching-why-draw-order-affects-speed)
3. [Three sizes: design, render resolution, render scale](#three-sizes-design-render-resolution-render-scale)
4. [Crisp pixel art](#crisp-pixel-art)
5. [Frame rate and vsync](#frame-rate-and-vsync)
6. [Display modes and fullscreen](#display-modes-and-fullscreen)
7. [Blend modes](#blend-modes)
8. [Textures and images](#textures-and-images)
9. [Render targets: drawing off screen](#render-targets-drawing-off-screen)
10. [Shaders: what they are](#shaders-what-they-are)
11. [Writing a WGSL shader](#writing-a-wgsl-shader)
12. [Loading shaders and setting uniforms](#loading-shaders-and-setting-uniforms)
13. [Three places to put a shader](#three-places-to-put-a-shader)
14. [Animated shaders](#animated-shaders)
15. [Checking shaders at build time](#checking-shaders-at-build-time)
16. [Which GPU API is running?](#which-gpu-api-is-running)
17. [Recording your own GPU passes](#recording-your-own-gpu-passes)
18. [Render statistics](#render-statistics)
19. [Check your understanding](#check-your-understanding)

## How a frame is drawn

FlixelGDX draws everything with **WebGPU**, a modern graphics API that the framework uses on every platform. On
desktop, WebGPU in turn runs on Vulkan, Metal, or Direct3D 12, whichever your computer prefers; in the browser it uses
the browser's WebGPU; on Android it runs on Vulkan. One renderer, shared by every platform, means a shader or blend
mode looks the same everywhere.

You rarely touch the renderer directly. `Flixel.graphics` (a `FlixelGraphicsManager`) is the doorway when you need it,
and every sprite draws itself through a shared **batch** each frame. The exact order of a frame is described in
[The Game Loop](../foundations/game-loop.md).

## Batching: why draw order affects speed

Sending work to the GPU has a fixed cost per "draw call," no matter how much is drawn in it. The batch collects
sprites into as few draw calls as possible: as long as consecutive sprites use the same texture, blend mode, and
shader, they go out together.

Think of mailing letters: sending 100 letters in one box is far cheaper than 100 separate trips to the post office.
Every time the texture, blend mode, or shader changes, the current box is sealed and sent, and a new one starts.

So, for speed:

- Put many small images on one sheet (an atlas) so sprites share a texture.
- Keep sprites that share a texture, blend mode, or shader next to each other in draw order (for example, in one group).
- Particle emitters already do this for their particles.

See [Optimization](../debugging/optimization.md) and the render statistics at the end of this guide.

## Three sizes: design, render resolution, render scale

Three different "sizes" affect how your game looks. Picture a painting on a wall:

| Size                   | Analogy                    | What it controls                                                            | Set with |
|------------------------|----------------------------|-----------------------------------------------------------------------------|----------|
| **Design size**        | The picture                | How much of the world the camera shows, in game pixels. Your coordinates.   | `FlixelConfig.Builder.size(w, h)` |
| **Render resolution**  | The frame it hangs in      | The size the game is displayed at: the window size on desktop, or a fixed size stretched to fill fullscreen and the browser canvas. | `renderResolution(w, h)`, `Flixel.graphics.setRenderResolution(...)` |
| **Render scale**       | How finely it is painted   | How many pixels are drawn relative to the displayed size. `1` is one to one, `0.5` draws half as many and stretches (faster), above `1` supersamples (smoother). | `renderScale(s)`, `Flixel.graphics.setRenderScale(...)` |

By default the render resolution equals the design size, so a 640 by 360 game opens in a 640 by 360 window. To open a
bigger window for the same game, set a render resolution:

```java
new FlixelConfig.Builder("My Game")
    .size(640, 360)               // The world is 640 by 360 game pixels.
    .renderResolution(1280, 720)  // Displayed at 1280 by 720.
    .build();
```

On each platform, the render resolution behaves a little differently:

- **Desktop, windowed:** the window is that size.
- **Desktop, fullscreen:** the scene is drawn at that size and stretched to fill the monitor (with bars if the shape
  differs), like a monitor scaling a lower resolution.
- **Web:** the page decides the canvas size, so the scene is drawn at that size and stretched to fill the canvas.
- **Mobile:** ignored, since the screen is fixed. Use render scale instead.

Call `disableRenderResolution()` on the builder to draw fullscreen at the monitor's full native size instead.

Render scale is a performance and quality knob that works everywhere and never changes how much of the world is
visible. A "Graphics quality" option is often just this:

```java
Flixel.graphics.setRenderScale(0.75f); // Draw 75% of the pixels; good for weak phones.
```

Both can be changed at any time, for example from an options menu.

## Crisp pixel art

Pixel art looks best when every game pixel becomes a clean block of screen pixels. Three settings matter:

```java
new FlixelConfig.Builder("Pixel Game")
    .size(320, 180)
    .renderResolution(1280, 720, false) // false = nearest-neighbor when stretched, not blurry.
    .build();

// In create(), or globally:
Flixel.setAntialiasing(false);          // The default, but worth knowing.
Flixel.cameras.first().pixelPerfectRender = true; // Snap drawing to whole pixels.
```

Choose a render resolution that is a whole multiple of the design size (here, exactly 4 times) to avoid uneven
pixels.

## Frame rate and vsync

```java
new FlixelConfig.Builder("My Game").framerate(60).vsync(true).build();

Flixel.graphics.setTargetFps(144);   // Change the frame rate cap at runtime.
Flixel.graphics.setVSync(false);
int fps = Flixel.graphics.getFps();  // The measured frames per second.
```

**Vsync** waits for the monitor to finish showing one picture before sending the next. It prevents "tearing" (a
visible horizontal seam during fast motion) and saves power, at the cost of the frame rate following the monitor's
refresh rate. Because all motion uses `elapsed`, your game plays the same at 60, 120, or 144 frames per second.

## Display modes and fullscreen

```java
FlixelList<FlixelDisplayMode> modes = Flixel.graphics.getDisplayModes(); // For a resolution picker.
FlixelDisplayMode current = Flixel.graphics.getDisplayMode();

Flixel.window.setFullscreen(true);
Flixel.window.toggleFullscreen();
Flixel.window.setWindowed(1280, 720);
```

See [Window and Platform Services](../platform/window.md) for everything the window can do.

## Blend modes

A blend mode decides how a sprite's colors combine with what is already drawn behind it:

| Mode       | Effect                                                    | Good for                                   |
|------------|-----------------------------------------------------------|--------------------------------------------|
| `NORMAL`   | Draws over, respecting transparency.                      | Almost everything.                         |
| `ADD`      | Adds light. Overlaps get brighter.                        | Fire, lasers, glows, magic, sparks.        |
| `MULTIPLY` | Darkens by multiplying colors.                            | Shadows, tinted glass, darkness overlays.  |
| `SCREEN`   | Lightens, the opposite of multiply.                       | Soft light, haze.                          |
| `SUBTRACT` | Subtracts color.                                          | Dark magic, negative effects.              |
| `LIGHTEN`  | Keeps the lighter of the two colors.                      | Highlights.                                |
| `DARKEN`   | Keeps the darker of the two colors.                       | Silhouettes.                               |

```java
glow.setBlendMode(FlixelBlendMode.ADD);
```

Every blend mode respects transparency on every platform, so soft-edged images blend correctly.

## Textures and images

Two layers are involved in every image:

- `FlixelTexture`: the raw image on the GPU, owned by the backend.
- `FlixelGraphic`: the shareable, reference-counted handle your code holds. Ten sprites loading the same file share one
  graphic, and the texture is freed when the last one lets go.

`loadGraphic(...)` and `makeGraphic(...)` manage all of this for you. For pictures you build pixel by pixel (a
procedural map, a minimap, a noise texture), fill a `FlixelImage` on the CPU and upload it:

```java
FlixelImage img = new FlixelImage(64, 64);
img.fill(0xFF0000FF);                              // RGBA8888: opaque red.
FlixelTexture texture = Flixel.graphics.createTexture(img);
img.destroy();                                     // The CPU copy is no longer needed.
```

## Render targets: drawing off screen

A **render target** is an invisible canvas. Instead of drawing to the screen, the batch draws into it, and the result
becomes a texture you can draw or run through a shader. It is how you make effects such as a reflection, a
picture-in-picture, a paint layer that accumulates, or a minimap.

```java
FlixelRenderTarget target = Flixel.graphics.createRenderTarget(320, 180);

target.begin();
// ... draw sprites, cameras, and so on ...
target.end();

FlixelTexture result = target.getTexture();
```

Most games never need one directly: cameras with shaders and global shaders use render targets for you.

## Shaders: what they are

A **shader** is a tiny program that runs on the GPU for every pixel of whatever is being drawn, deciding its final
color. It runs on thousands of pixels at once, which is why it can do things that would be far too slow on the CPU:
turning the screen gray, making water ripple, adding a CRT scanline effect, glowing outlines.

Think of a pair of tinted glasses: everything you look at passes through them on the way to your eyes. A shader is a
pair of glasses for the GPU.

FlixelGDX shaders are written in **WGSL**, WebGPU's shading language, and the same file runs on every platform.

## Writing a WGSL shader

A shader is one `.wgsl` file. You do not declare the camera matrix, the texture, or the sampler yourself: the
framework adds a "preamble" in front of every shader with these names already defined.

| Name                                      | What it is                                                      |
|-------------------------------------------|-----------------------------------------------------------------|
| `flixelTexture`                           | The texture of the sprite or picture being drawn.               |
| `flixelSampler`                           | How the texture is sampled (nearest or linear).                 |
| `flixel.proj`, `flixel.texSize`, `flixel.texelSize` | The projection matrix, the texture size, and one pixel's size in texture space. |
| `FlixelVertexOutput`                      | What reaches your fragment function: `uv` (texture position) and `color` (the sprite's tint). |
| Your own uniform struct                   | Optional settings at `@group(1) @binding(0)`, set from Java by name. |

Your file must contain a fragment entry point named `fs_main`. A vertex entry point `vs_main` is optional. Here is a
shader that fades the picture toward gray, with an `amount` setting Java can change:

```wgsl
// shaders/gray.wgsl
struct Params {
  amount: f32,
}
@group(1) @binding(0) var<uniform> params: Params;

@fragment
fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
  let c = textureSample(flixelTexture, flixelSampler, in.uv) * in.color;
  let g = dot(c.rgb, vec3f(0.299, 0.587, 0.114));
  return vec4f(mix(c.rgb, vec3f(g), params.amount), c.a);
}
```

Return ordinary (straight, not premultiplied) color, like the texture you sampled. The framework premultiplies the
result before blending, so every blend mode treats transparency correctly.

## Loading shaders and setting uniforms

`FlixelShader.load(name)` loads `shaders/<name>.wgsl` from your assets or resources and compiles it:

```java
FlixelShader gray = FlixelShader.load("gray");
gray.setUniform("amount", 0.8f);
```

`setUniform(...)` accepts floats, ints, 2 to 4 float components, `FlixelVector`, `FlixelColor`, and `FlixelMatrix`,
matched by the member name in your uniform struct. Values are uploaded at most once per change.

If the file is missing or does not compile, `isCompiled()` returns `false`, an error is logged, and drawing falls back
to no shader instead of crashing. You can also compile from a string with `new FlixelShader(wgslSource)`.

## Three places to put a shader

| Where              | How                                          | Affects                                    | Example                       |
|--------------------|----------------------------------------------|--------------------------------------------|-------------------------------|
| One sprite         | `sprite.setShader(shader)`                   | Only that sprite.                          | A glowing outline on a pickup. |
| One camera         | `camera.setShader(shader)`                   | Everything that camera shows.              | Underwater wobble on the world, not the HUD. |
| The whole screen   | `Flixel.graphics.addGlobalShader(shader)`    | The combined picture of every camera.      | A CRT filter, a color grade.  |

```java
sprite.setShader(outline);
Flixel.cameras.first().setShader(underwater);
Flixel.graphics.addGlobalShader(crt);
Flixel.graphics.removeGlobalShader(crt);
```

Global shaders **chain**: each one reads the previous one's output, so you can stack a color grade and a CRT effect.
The game's global overlay is drawn after the chain and is never affected by it. Remember that a per-sprite shader
breaks batching for that sprite, so prefer camera or global shaders for effects that cover many sprites.

## Animated shaders

Effects that move (ripples, scrolling noise, pulsing glows) need a time value that changes every frame. Subclass
`FlixelShader`, track time in `update(...)`, and upload it in `applyUniforms()`:

```java
public class WaveShader extends FlixelShader {

  private float time;

  public WaveShader(String wgsl) {
    super(wgsl);
  }

  @Override
  public void update(float elapsed) {
    super.update(elapsed);
    time += elapsed;
  }

  @Override
  public void applyUniforms() {
    setUniform("time", time);
  }
}
```

`FlixelShader` is a `FlixelBasic`, so add it to your state (`add(wave)`) and the state updates it every frame and
destroys it with the state. A shader you create yourself and do not add should be destroyed with `destroy()` when you
are done, to free its GPU resources.

## Checking shaders at build time

Without help, a typo in a shader only shows up when the game runs. The FlixelGDX shader Gradle plugin compiles every
shader in `src/main/shaders` during the build, with the same compiler the game uses, and fails the build with
`file:line:column` messages. It then copies the shaders into your resources so `FlixelShader.load(...)` finds them on
every platform:

```kotlin
plugins {
  java
  id("org.flixelgdx.shaders") version "<flixel-version>"
}
```

```java
FlixelShader tint = FlixelShader.load("tint");    // src/main/shaders/tint.wgsl
FlixelShader wave = FlixelShader.load("fx/wave"); // src/main/shaders/fx/wave.wgsl
```

A library you depend on can bring its own preamble (its own set of predefined names). If it does, put the shaders
written for it in a folder with the preamble's name, such as `src/main/shaders/<name>/`, and the plugin checks them
against that preamble instead. The library's documentation tells you the name. Every other folder works as before.

See [Building and Shipping](../shipping/building-and-shipping.md).

## Which GPU API is running?

`Flixel.graphics.getApi()` returns a `FlixelGraphicsApi`, such as `VULKAN`, `WEBGPU`, or `NOOP` (headless, during
tests). WebGPU picks the best native API by itself, which is what almost every game wants.

```java
if (Flixel.graphics.getApi() == FlixelGraphicsApi.NOOP) {
  return; // Running headless, such as in a unit test. Skip GPU work.
}
```

### Forcing a graphics API

Some machines have a driver that is installed but broken, so a game may want to offer a "Graphics API" option in its
launcher or settings. Force one with `Flixel.graphics.setApi(...)`, **inside a boot callback**:

```java
public MyGame() {
  super(config, TitleState::new);
  Flixel.boot.afterStart(() -> Flixel.graphics.setApi(FlixelGraphicsApi.VULKAN));
}
```

`getApi()` reports the requested API until the graphics context exists, and the API that is really running after that.

The boot callback matters. The platform creates the graphics context right after the boot callbacks run (see
[The Boot Sequence](../internals/boot-sequence.md)), and the API cannot be changed once that context exists. Calling it later, such
as from `create()` or a state, does nothing except log a warning. A saved setting therefore takes effect on the next
launch, like in most commercial games.

| Platform | APIs you can force                                                              |
|----------|----------------------------------------------------------------------------------|
| Desktop  | `VULKAN`, `METAL`, `DIRECT3D11`, `DIRECT3D12`, `OPENGL`, `OPENGL_ES`, `NOOP`     |
| Android  | `VULKAN`, `OPENGL_ES`                                                           |
| Web      | None. The browser always chooses, so the forced API is ignored with a warning.  |

The machine must actually have the API you force, or the game cannot start the GPU. On Windows, the bundled WebGPU
library has no OpenGL support, so `OPENGL` and `OPENGL_ES` never work there; `DIRECT3D11` is the fallback to use.
Passing `WEBGPU` goes back to the automatic choice. On desktop, the `-Dflixel.render.backend=...` JVM flag (for example
`vulkan`) wins over the API forced in code, so a player can still rescue a game whose forced API does not work on their
machine.

#### OpenGL, OpenGL ES and Direct3D 11 run in compatibility mode

WebGPU comes in two sizes. **Core** is full WebGPU and runs on Vulkan, Metal and Direct3D 12. **Compatibility mode**
is a slightly smaller version that also runs on OpenGL, OpenGL ES and Direct3D 11. Think of core as a full kitchen
and compatibility mode as a good camping stove: it cooks every recipe FlixelGDX needs, just with fewer burners.

Those three APIs only exist in compatibility mode, so forcing one makes FlixelGDX ask for a compatibility adapter
automatically. You do not have to do anything else. If the adapter could run core anyway, the device is upgraded to
core. Otherwise it stays in compatibility mode, and FlixelGDX raises its texture size and uniform buffer limits to what
the hardware supports, because the compatibility defaults are lower (4096 pixel textures instead of 8192, and 16 KiB
of uniforms per shader instead of 64 KiB).

The built-in renderer stays within the compatibility rules, so sprites, blend modes, render targets and custom
shaders all work the same. Your own WGSL shaders must follow the rules too. The ones you are most likely to hit:

- No storage buffers or storage textures in vertex or fragment shaders (some hardware allows none at all).
- No `sample_mask` or `sample_index` built-ins.
- Very large textures may still be rejected on old hardware, so keep atlases at 4096 by 4096 or smaller if you target
  it.

Breaking a rule logs a WebGPU validation error rather than drawing something wrong silently.

## Recording your own GPU passes

This is an advanced topic: you need to know WebGPU, and most games never need it. Some rendering does not fit the sprite
batch: a custom post-processing step, a video frame conversion, or anything that needs its own pipeline or a depth
buffer. `FlixelGpuGraphics` lets your code borrow the frame's WebGPU command encoder, record its own render passes into
it, and hand it back, all in the same frame and in draw order:

```java
FlixelGpuGraphics gpu = (FlixelGpuGraphics) Flixel.graphics;
GpuCommandEncoder encoder = gpu.beginExternalPass(); // Flushes the batch and closes the renderer's pass.
// Record your passes with your own attachments, for example into target.getGpuTexture().getView().
gpu.endExternalPass(); // The renderer's next draw reopens its pass with a load, keeping what was drawn.
```

Call it while a frame is recorded: from a manager's `draw(batch)` ordered before `FlixelManager.ORDER_RENDER` (so
cameras can sample the result in the same frame), or from an object's `draw(batch)` inside a camera. Between the two
calls, do not draw through the batch, and end every pass you began. The `beginExternalPass()` Javadoc lists the full
rules.

## Render statistics

`Flixel.graphics.getStats()` reports what the last frame cost: `draws` (draw calls), `triangles`, `vertices`,
`passes`, `submits`, `textureBytes` (GPU memory used by textures), `cpuMs`, and `presentMs`. The debugger's stats and
performance panels show these live (see [Debugging](../debugging/debugging.md)). If `draws` is much higher than you expect, look
for texture, blend mode, or shader changes between sprites.

## Check your understanding

1. Your 320 by 180 pixel game looks blurry when fullscreen. Which two settings fix that?
2. You want a CRT effect on the game but not on a pause menu drawn by the global overlay. Where does the shader go?
3. Your shader's ripple never moves. What is missing?

(Answers: a render resolution with `smooth = false` (ideally a whole multiple of the design size) and antialiasing
off; a global shader, since the overlay is drawn after the global chain; the shader is not added to the state, so its
`update(...)` never runs, or `applyUniforms()` is not uploading the time.)

**Next:** [Window and Platform Services](../platform/window.md)
