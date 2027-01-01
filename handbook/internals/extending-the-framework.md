# Extending the Framework: Replacing Services and Writing Backends

FlixelGDX is built from replaceable pieces. This guide is the map of every extension point: it tells you which guide
covers each one and when to plug your piece in. It then covers the extensions that reach across the whole framework:
replacing a platform service, using your own class hierarchy, running without a window, and writing a new backend.

## Table of contents

1. [Extend, do not fork](#extend-do-not-fork)
2. [Find the right extension point](#find-the-right-extension-point)
3. [When to plug things in](#when-to-plug-things-in)
4. [Replacing a platform service](#replacing-a-platform-service)
5. [Your own class hierarchy in states and groups](#your-own-class-hierarchy-in-states-and-groups)
6. [Headless runs for tests and tools](#headless-runs-for-tests-and-tools)
7. [Writing a new backend](#writing-a-new-backend)
8. [Contributing to FlixelGDX itself](#contributing-to-flixelgdx-itself)
9. [Check your understanding](#check-your-understanding)

## Extend, do not fork

Copying the framework's source to change one behavior means you stop receiving fixes and features. Every global
service in FlixelGDX is an interface with a replaceable implementation (see [Architecture](architecture.md)), so you
can almost always plug in your own piece instead. Think of a power strip: you do not rewire the house to add a lamp;
you plug the lamp into a socket that was designed for it.

## Find the right extension point

Most extension points are explained in the guide for the feature they extend, next to everything else you need to know
about it:

| You want to...                                        | Use                                                | Guide |
|-------------------------------------------------------|----------------------------------------------------|-------|
| Run a system for the whole game                       | `FlixelManager`                                    | [Managers](../foundations/managers.md#writing-your-first-manager) |
| Replace a built-in system, such as sound              | Assign its field, such as `Flixel.sound`           | [Managers](../foundations/managers.md#replacing-a-built-in-manager) |
| Load your own file format                             | `FlixelAssetLoader`                                | [Custom Assets](../data/assets.md#writing-a-loader) |
| Let players mod your game                             | `Flixel.assets.setFileResolver(...)`               | [Custom Assets](../data/assets.md#mod-support-redirecting-asset-paths) |
| Store saves somewhere else                            | `FlixelSaveHandler`                                | [Saving Progress](../data/saving.md#custom-storage-cloud-saves-and-tests) |
| Send logs somewhere else                              | `FlixelLogSink`                                    | [Logging](../debugging/logging.md#custom-sinks-sending-logs-anywhere) |
| Support new input hardware                            | `FlixelInputDevice`                                | [Custom Input Devices](../input/input-devices.md#writing-a-device) |
| Fix the buttons of an unusual gamepad                 | `Flixel.gamepads.addMappingResolver(...)`          | [Custom Input Devices](../input/input-devices.md#mapping-an-unusual-gamepad) |
| Bind an action to something unusual                   | `FlixelDigitalBinding`, `FlixelAnalogBinding`      | [Custom Input Devices](../input/input-devices.md#custom-bindings-for-input-actions) |
| Change how every camera fits the window               | `FlixelCamera.viewportFactory`                     | [Cameras](../graphics/cameras.md#fitting-any-window-viewports-and-scaling) |
| Add an ease or a kind of tween                        | `FlixelEaseFunction`, `FlixelTween`                | [Tweens and Timers](../gameplay/tweens-and-timers.md#writing-your-own-tween-type) |
| Draw with WebGPU directly                             | `FlixelGpuGraphics`                                | [Graphics and Shaders](../graphics/graphics-and-shaders.md#recording-your-own-gpu-passes) |
| Reach the platform's audio engine                     | `Flixel.sound.getFactory()`                        | [Audio Effects](../audio/audio-effects.md#reaching-the-platforms-audio-engine) |
| Add watches, commands, or asset viewers               | `Flixel.debug`                                     | [Extending the Debugger](../debugging/debugger-extending.md) |
| Add a whole debugger panel                            | The widget toolkit                                 | [Custom Debugger Panels](../debugging/debugger-panels.md) |
| Replace any other service, or support a new platform  | The seams                                          | This guide |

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

If your extension needs to follow the game's lifecycle (update every frame, draw on top of a camera, save when the app
is suspended, clean up when the game closes), register a manager in `Flixel.managers` from an `afterStart(...)` callback
instead of asking users to subclass `FlixelGame`. See [Managers](../foundations/managers.md#registering-a-manager).

Register boot callbacks before the game starts, for example in your game class's constructor. See
[The Boot Sequence](boot-sequence.md#hooking-into-startup-boot-callbacks).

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

## Your own class hierarchy in states and groups

States and groups accept anything that implements `IFlixelBasic`, not only subclasses of `FlixelBasic`. If your class
must extend something else, implement the interface (update, draw, destroy, kill, revive, and the lifecycle flags)
and add it like any other object. For finer needs, implement only the small capability interfaces a system needs, such
as `FlixelPositional` for a camera target or `FlixelColorable` for a color tween. See
[Architecture](architecture.md#the-object-model-small-capability-interfaces).

## Headless runs for tests and tools

`FlixelGameRunner.NOOP` is a runner that opens no window and runs no loop. With it, `Flixel.start(...)` wires up the
core and returns, which is how the framework's own unit tests run without a GPU. You can do the same to test game
logic (scoring rules, save migration, level parsing) in plain JUnit tests:

```java
Flixel.start(new MyGame(), FlixelGameRunner.NOOP);
// Core managers exist now. Graphics is the no-op manager, so skip anything that needs the GPU.
```

Keep game rules in plain classes that do not need a GPU, and these tests stay fast and simple.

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
[Your own platforms and modules](../shipping/building-and-shipping.md#your-own-platforms-and-modules).

## Contributing to FlixelGDX itself

If your extension would help everyone, consider contributing it. The repository's `CONTRIBUTING.md` explains the
process, and `COMPILING.md` explains how to build the framework and test it in a game project (through
`publishToMavenLocal`, a composite build, or JitPack).

## Check your understanding

1. Where do you replace `Flixel.files` with your own wrapper, and why there?
2. Why is it usually better to wrap the platform's implementation than to write a service from scratch?
3. You write a backend for a device that cannot vibrate. What do you have to do about `Flixel.haptics`?

(Answers: in a `beforeStart` boot callback, so nothing has captured the old one yet; your class adds one behavior and
passes everything else through, so you keep what the platform already does; nothing, because any service you skip stays
a safe no-op.)

**Next:** [Cookbook](../cookbook.md)
