# Extending the Framework: Custom Services, Loaders, and Backends

FlixelGDX is built from replaceable pieces. This guide shows the extension points, from small (a custom asset type, a
log destination, a save location, a mod folder) to large (a new platform backend), and explains when and where to
plug each one in.

## Table of contents

1. [Extend, do not fork](#extend-do-not-fork)
2. [When to plug things in](#when-to-plug-things-in)
3. [Writing your own manager](#writing-your-own-manager)
4. [Custom asset types](#custom-asset-types)
5. [Mod support: redirecting asset paths](#mod-support-redirecting-asset-paths)
6. [Custom save storage](#custom-save-storage)
7. [Custom log destinations](#custom-log-destinations)
8. [Replacing a platform service](#replacing-a-platform-service)
9. [Gamepad mappings and custom bindings](#gamepad-mappings-and-custom-bindings)
10. [Camera scaling for every camera](#camera-scaling-for-every-camera)
11. [Custom eases and tween types](#custom-eases-and-tween-types)
12. [Your own class hierarchy in states and groups](#your-own-class-hierarchy-in-states-and-groups)
13. [Debugger extensions](#debugger-extensions)
14. [Headless runs for tests and tools](#headless-runs-for-tests-and-tools)
15. [Recording your own GPU passes](#recording-your-own-gpu-passes)
16. [Writing a new backend](#writing-a-new-backend)
17. [Contributing to FlixelGDX itself](#contributing-to-flixelgdx-itself)
18. [Check your understanding](#check-your-understanding)

## Extend, do not fork

Copying the framework's source to change one behavior means you stop receiving fixes and features. Every global
service in FlixelGDX is an interface with a replaceable implementation (see [Architecture](architecture.md)), so you
can almost always plug in your own piece instead. Think of a power strip: you do not rewire the house to add a lamp;
you plug the lamp into a socket that was designed for it.

## When to plug things in

Timing matters, because some pieces must be in place before anything uses them:

| Moment                                      | Use it for                                                                |
|---------------------------------------------|---------------------------------------------------------------------------|
| `Flixel.boot.beforeStart(...)`              | Replacing platform services (files, save handler, sound factory) before the core managers are created. |
| `Flixel.boot.afterStart(...)`               | Configuring core managers (input, sound, logging, debugger) before the window opens. |
| `Flixel.boot.onReady(...)`                  | Global setup that needs the window or the GPU, before the first state is created. |
| `Flixel.boot.onFirstFrame(...)`             | Work that waits until the player sees the game, such as closing a splash screen. |
| `Flixel.boot.onFailure(...)`                | Telling the player, or a crash reporter, that the game could not start and in which step. |
| Your game's or first state's `create()`     | Anything that needs the GPU or the window: loaders that upload textures, shaders. |

If your extension needs to follow the game's lifecycle (update every frame, draw on top of a camera, save when the
app is suspended, clean up when the game closes), register a manager in `Flixel.managers` from an `afterStart(...)`
callback instead of asking users to subclass `FlixelGame`. See [Writing your own manager](#writing-your-own-manager).

Register boot callbacks before the game starts, for example in your game class's constructor. See
[The Boot Sequence](boot-sequence.md#hooking-into-startup-boot-callbacks).

## Writing your own manager

When your extension has to follow the whole game (update every frame, draw on top of a camera, save when the app is
suspended, clean up when the game closes), make it a **manager** instead of asking users to subclass `FlixelGame` or to
wire up several signals. It is exactly how the framework's own systems (input, sound, cameras, the renderer) plug in,
so yours gets the same hooks, in the same predictable order. This section is a quick reference for extension authors;
the [Managers](managers.md) guide covers every hook, the built-in managers, pausing, and state switches in depth.

Implement `FlixelManager` and override only the hooks you need; every hook has an empty default:

```java
public final class NetworkManager implements FlixelManager {

  @Override
  public void create() {
    // The window, the GPU, the assets, and input are ready here.
  }

  @Override
  public void update(float elapsed) {
    // Runs every frame before the state updates, so the state sees this frame's messages.
  }

  @Override
  public void onSuspended() {
    // The platform may stop the game soon: flush anything important.
  }

  @Override
  public void destroy() {
    // Close connections. Runs before the built-in managers are destroyed.
  }

  @Override
  public boolean isPausable() {
    return false; // Keep talking to the server while the game is paused.
  }

  @NotNull
  @Override
  public String getName() {
    return "mylibrary.network"; // Its section in platform profilers. Return a constant.
  }
}
```

Register it from an `afterStart(...)` boot callback, so it is in place before the game is created:

```java
Flixel.boot.afterStart(() -> Flixel.managers.add(new NetworkManager()));
```

A manager added to a running game is created right away, and one removed from a running game is destroyed right away,
so adding one later (for example from a state) also works.

### Choosing where it runs

`getOrder()` decides where your manager runs: lower orders first, and `destroy()` in reverse. The default,
`ORDER_DEFAULT`, runs after every built-in manager, so it already sees this frame's input, tweens, and timers. The
built-in orders are spaced apart, so you can slip in between two of them:

```java
@Override
public int getOrder() {
  // After the input actions update, but before the debugger takes the input it owns.
  return FlixelManager.ORDER_ACTIONS + 50;
}
```

The order is read once, when the manager is added. The full table of built-in orders is in
[Managers](managers.md#the-built-in-managers).

### Picking the right hook

| You want to...                                           | Use                                    |
|----------------------------------------------------------|----------------------------------------|
| Reset per-frame data before anything else looks at it    | `beginFrame()` (runs even while paused) |
| Run logic every frame before the state                   | `update(...)`                          |
| React to where things ended up after the state           | `postUpdate(...)`                      |
| Draw in the world, inside each camera                    | `drawCamera(camera, batch)` (batch already begun) |
| Draw a HUD at fixed screen coordinates                   | Add it to `Flixel.overlay`             |
| Draw on the finished window picture                      | `draw(batch)` or `postDraw(batch)`     |
| Clear something that belonged to the old state           | `onStateSwitch(data)`                  |
| Save before the platform may stop the game               | `onSuspended()`                        |

### Replacing a built-in manager

The built-in managers live in fields such as `Flixel.sound`, and the registry reads the field every time a hook runs.
To swap one, assign the field (usually in an `afterStart(...)` callback); the new object gets every hook from then on.
`Flixel.sound` is typed as the `FlixelSoundManager` interface, so extend `FlixelDefaultSoundManager` or implement the
interface:

```java
Flixel.boot.afterStart(() -> Flixel.sound = new MySoundManager(FlixelDefaultSoundManager.defaultFactory));
```

Do the same for your own replaceable singletons with `Flixel.managers.add(() -> MyLibrary.instance, order)`, which
registers a slot that always reaches the current `MyLibrary.instance`.

## Custom asset types

Teach the asset manager a new file type with a `FlixelAssetLoader`, registered per file extension. A loader has two
type parameters: the handle game code receives, and the plain data it passes between its two loading stages. Loading
has two stages so platforms with threads can do the slow part in the background:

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

### Loader options

To let callers configure your loader, define a `record` that implements `FlixelAssetParams` and read it from the
context. Fall back to a default when no options were given:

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

### Loaders that need other assets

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

## Custom save storage

Give one save object its own `FlixelSaveHandler` (read, write, delete, exists), or change the default for every new
save object by setting `FlixelSave.defaultHandler` in a `beforeStart` callback:

```java
Flixel.boot.beforeStart(() -> FlixelSave.defaultHandler = new CloudSyncSaveHandler());
```

A save with a custom handler skips the company-name check. See [Saving Progress](saving.md#custom-storage-cloud-saves-and-tests).

## Custom log destinations

Add a `FlixelLogSink` to send log entries anywhere (a crash reporter, an in-game console, analytics), or replace the
console or file sink entirely:

```java
Flixel.boot.afterStart(() -> {
  Flixel.log.addSink(new CrashReporterSink());       // In addition to the console.
  // Flixel.log.setConsoleSink(new MyConsoleSink()); // Instead of the platform's console output.
});
```

Remember that the entry passed to `write(...)` is reused for every message, so copy what you need. See
[Logging](logging.md#custom-sinks-sending-logs-anywhere).

## Replacing a platform service

Every field on `Flixel` that holds a service can be reassigned. Do it early, so nothing has captured the old one:

```java
Flixel.boot.beforeStart(() -> {
  FlixelFiles platformFiles = Flixel.files;
  Flixel.files = new EncryptedAssetFiles(platformFiles); // Wraps the platform's files, decrypting on read.
});
```

Wrapping the platform's implementation (instead of writing everything from scratch) is usually the right move: your
class adds one behavior and passes everything else through. Services you might replace or wrap this way include
`Flixel.files`, `Flixel.alert` (a styled in-game error screen instead of a native box), `Flixel.profiler` (send
sections to your own profiler), and `FlixelDefaultSoundManager.defaultFactory`.

## Gamepad mappings and custom bindings

- Add support for unusual controllers with `Flixel.gamepads.addMappingResolver(...)`. Your resolvers are asked first.
  See [Input](input.md#unusual-controllers).
- Write your own [input action](input-actions.md) bindings by implementing `FlixelDigitalBinding` (`evaluate()`) or `FlixelAnalogBinding`
  (`accumulate(vector)`).

## Camera scaling for every camera

`FlixelCamera.viewportFactory` builds the viewport of every camera the framework creates, including the default camera
after each state switch. Replace it to change the scaling policy everywhere:

```java
FlixelCamera.viewportFactory = (w, h) -> new FlixelViewport(w, h, FlixelViewport.Scaling.EXTEND);
```

See [Cameras](cameras.md#fitting-any-window-viewports-and-scaling).

## Custom eases and tween types

An ease is a `FlixelEaseFunction`: any function from time (0 to 1) to progress:

```java
FlixelEaseFunction wobble = t -> t + (float) Math.sin(t * Math.PI * 6) * 0.05f * (1f - t);
FlixelTween.tween(sprite, new FlixelTweenSettings()
    .addGoal(sprite::getX, 300f, sprite::setX)
    .setDuration(1f)
    .setEase(wobble));
```

For a completely new kind of tween, subclass `FlixelTween`, implement `updateTweenValues()`, and register a factory so
the tween pool can create and reuse it:

```java
FlixelTween.registerTweenType(MyTween.class, () -> new MyTween(null));
```

## Your own class hierarchy in states and groups

States and groups accept anything that implements `IFlixelBasic`, not only subclasses of `FlixelBasic`. If your class
must extend something else, implement the interface (update, draw, destroy, kill, revive, and the lifecycle flags)
and add it like any other object. For finer needs, implement only the small capability interfaces a system needs, such
as `FlixelPositional` for a camera target or `FlixelColorable` for a color tween. See
[Architecture](architecture.md#the-object-model-small-capability-interfaces).

## Debugger extensions

Watches, console commands, properties sections, trackers, custom hitboxes, custom scene children, and whole panels are
all extension points of the debugger. See [Extending the Debugger](debugger-extending.md) and
[Custom Debugger Panels](debugger-panels.md).

## Headless runs for tests and tools

`FlixelGameRunner.NOOP` is a runner that opens no window and runs no loop. With it, `Flixel.start(...)` wires up the
core and returns, which is how the framework's own unit tests run without a GPU. You can do the same to test game
logic (scoring rules, save migration, level parsing) in plain JUnit tests:

```java
Flixel.start(new MyGame(), FlixelGameRunner.NOOP);
// Core managers exist now. Graphics is the no-op manager, so skip anything that needs the GPU.
```

Keep game rules in plain classes that do not need a GPU, and these tests stay fast and simple.

## Recording your own GPU passes

Some rendering does not fit the sprite batch: a custom post-processing step, a video frame conversion, or anything
that needs its own pipeline or a depth buffer. `FlixelGpuGraphics` lets your code borrow the frame's WebGPU command
encoder, record its own render passes into it, and hand it back, all in the same frame and in draw order:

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

## Writing a new backend

A backend is a launcher plus implementations of the seams. The shape is always the same as the built-in launchers:

1. Install logging first (`Flixel.log.setConsoleSink(...)`, a site resolver, and optionally a file sink).
2. Create and assign the platform services: `Flixel.window`, `Flixel.graphics`, `Flixel.inputs`, `Flixel.files`,
   `Flixel.assets`, `Flixel.host`, `Flixel.alert`, `Flixel.runtime`, `FlixelSave.defaultHandler`,
   `FlixelDefaultSoundManager.defaultFactory`, and the font rasterizer. Anything you skip stays a safe no-op. Your runtime
   device should keep a `FlixelMainThreadQueue` for `queueMainThread(...)` and `runMainThreadTasks()`.
3. Register an `afterStart` callback for pieces that attach to core managers (gamepad provider, cursor manager).
4. Set the runtime mode, and install a `FlixelDebugTransport` if the platform can reach the debugger app.
5. Write a `FlixelGameRunner` that creates the window, calls `game.create()` once the surface is ready, then each frame
   `Flixel.runtime.runMainThreadTasks()`, `advanceTime(...)`, `beginFrame()`, `update(...)`, `draw(...)`, and `endFrame()`, plus `resize(...)` and the focus and suspend
   hooks. Call `game.destroy()` on exit.
6. Call `Flixel.start(game, runner)`.

For graphics, a new platform usually only needs a jwebgpu backend, a surface for its window, and a device, then hands
them to the shared `FlixelGpuGraphics` renderer. A new platform can also define its own `FlixelPlatform` id with
`FlixelPlatform.of("MyConsole")`. Read the desktop, web, and Android launchers in the framework's source as working
examples, and the `org.flixelgdx.debug.remote` package documentation for the debugger transport contract.

To build the launcher as part of a game, register its module as a platform in the settings file and list it in
`project.toml`. See
[Your own platforms and modules](building-and-shipping.md#your-own-platforms-and-modules).

## Contributing to FlixelGDX itself

If your extension would help everyone, consider contributing it. The repository's `CONTRIBUTING.md` explains the
process, and `COMPILING.md` explains how to build the framework and test it in a game project (through
`publishToMavenLocal`, a composite build, or JitPack).

## Check your understanding

1. Where do you replace `FlixelSave.defaultHandler`, and why there?
2. How can players override a sprite's image without you changing any loading code?
3. Your custom asset loader uploads a texture inside `load(...)` and crashes on desktop. Why?
4. Your library's manager needs to read this frame's input actions before the debugger hides the input it takes.
   Which order should it return?

(Answers: in a `beforeStart` boot callback, before any save object is created with the old default; with a custom
file resolver on `Flixel.assets` that checks a mods folder first; `load(...)` may run on a worker thread, and GPU
work must happen on the main thread, in `finish(...)`; an order between `ORDER_ACTIONS` and `ORDER_DEBUG`, such as
`ORDER_ACTIONS + 50`.)

**Next:** [Cookbook](cookbook.md)
