# The FlixelGDX Handbook

Welcome! This handbook is the main guide to using FlixelGDX, a 2D game framework for Java that runs the same game on
desktop, in the browser, and on Android. It explains every part of the framework in plain language, with analogies,
working code examples, and short quizzes, ordered from what you need on day one to what is good to know later.

## Table of contents

1. [How to use this handbook](#how-to-use-this-handbook)
2. [Suggested reading paths](#suggested-reading-paths)
3. [Part 1: Foundations](#part-1-foundations)
4. [Part 2: Building gameplay](#part-2-building-gameplay)
5. [Part 3: Graphics](#part-3-graphics)
6. [Part 4: Input](#part-4-input)
7. [Part 5: Audio](#part-5-audio)
8. [Part 6: Data and resources](#part-6-data-and-resources)
9. [Part 7: The window and the system](#part-7-the-window-and-the-system)
10. [Part 8: Debugging and performance](#part-8-debugging-and-performance)
11. [Part 9: Shipping](#part-9-shipping)
12. [Part 10: Under the hood](#part-10-under-the-hood)
13. [Appendices](#appendices)
14. [Other documentation](#other-documentation)

## How to use this handbook

- **Every guide stands on its own.** Each one starts with its own table of contents and links to related guides when it
  touches their topics, so you can jump straight to what you need.
- **Guides are sorted into folders by topic,** one folder for each part below. The numbers are a suggested reading
  order.
- **Guides follow the same shape:** why the feature exists, the mental model (usually an analogy), how to use it with
  real code, common mistakes, and a short "Check your understanding" quiz with answers.
- **Code examples use real FlixelGDX APIs.** Copy them into your project and adapt them. Imports are shown in longer
  examples; shorter snippets assume the usual `org.flixelgdx` imports.
- **The [Cookbook](cookbook.md)** answers quick "How do I...?" questions in one or two lines each, and the
  [Glossary](glossary.md) defines every term.
- **The Javadoc goes deeper.** Every class and package in the framework is documented in detail. This handbook is the
  map; the Javadoc is the street-level view.

## Suggested reading paths

**Brand new to FlixelGDX (or to game development):** read Part 1 in order, then
[Groups and Recycling](gameplay/groups-and-recycling.md), [Physics and Collisions](gameplay/physics-and-collisions.md),
and [Input](input/input.md). You can then build a complete small game. Dip into everything else as you need it.

**Coming from HaxeFlixel:** skim the [Introduction](foundations/introduction.md) and
[The Flixel Class](foundations/the-flixel-class.md), then read [Managers](foundations/managers.md),
[Optimization](debugging/optimization.md), and [Collections and Pooling](data/collections-and-pooling.md), which cover
the biggest differences: FlixelGDX runs every whole-game system as a manager, is designed to create no garbage per
frame, and uses no reflection.

**Experienced and in a hurry:** the [Cookbook](cookbook.md), then [Managers](foundations/managers.md),
[Architecture](internals/architecture.md), and [The Boot Sequence](internals/boot-sequence.md) for how the pieces fit
together.

**Preparing a release:** [Project Tools](foundations/project-tools.md), [Platform Guide](shipping/platforms.md),
[Building and Shipping](shipping/building-and-shipping.md), and [Optimization](debugging/optimization.md).

## Part 1: Foundations

The core ideas everything else builds on, starting with the two halves of every game: states and managers. Read
these first, in order. Folder: [`foundations/`](foundations)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 1 | [What FlixelGDX Is: The Mental Model](foundations/introduction.md) | The theater analogy, the two halves (states and managers), the big ideas, and the house rules. |
| 2 | [Getting Started: Your First Project and Your First Game](foundations/getting-started.md) | Tools, creating a project, the project layout, launchers, and a first game in two classes. |
| 3 | [Project Tools: project.toml, Gradle Tasks, and Plugins](foundations/project-tools.md) | `project.toml`, every Gradle task worth knowing, profiles, `doctor`, `bumpBuild`, and the Gradle and IntelliJ plugins. |
| 4 | [The Game Loop: Create, Update, Draw, and Destroy](foundations/game-loop.md) | What `elapsed` is, the exact order of a frame, time scale, pausing, and platform events. |
| 5 | [States and Substates: Organizing Your Game into Screens](foundations/states-and-substates.md) | Switching and restarting states, passing data, pause menus, and transitions. |
| 6 | [Managers: The Systems That Run the Whole Game](foundations/managers.md) | The other half of every game: built-in managers, writing your own, orders, pausing, and switch hooks. |
| 7 | [Basics, Objects, and Sprites: The Building Blocks](foundations/sprites-and-objects.md) | Lifecycle flags, kill versus destroy, graphics, scaling, tinting, hitboxes, and draw order. |
| 8 | [The Flixel Class: Your Toolbox of Global Services](foundations/the-flixel-class.md) | Every global service, screen-size and time helpers, and global signals. |

## Part 2: Building gameplay

Everything that turns a scene into a game. Folder: [`gameplay/`](gameplay)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 9 | [Groups and Recycling: Managing Many Objects at Once](gameplay/groups-and-recycling.md) | Group types, garbage-free iteration, recycling, sprite groups, and sorting. |
| 10 | [Movement, Physics, and Collisions](gameplay/physics-and-collisions.md) | Velocity, acceleration, drag, platformer and top-down movement, overlap and collide. |
| 11 | [Tweens and Timers: Smooth Changes and Delayed Actions](gameplay/tweens-and-timers.md) | Goals, eases, tween types, chaining, motion paths, and global and per-state timers. |
| 12 | [Signals: Events Without Tangled Code](gameplay/signals.md) | Creating and dispatching signals, global signals, leaks, and garbage. |

## Part 3: Graphics

Everything the player sees. Folder: [`graphics/`](graphics)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 13 | [Animation: Spritesheets, Atlases, Rigs, and State Machines](graphics/animation.md) | Grid sheets, Sparrow atlases, offsets, frame events, Adobe Animate rigs, and state machines. |
| 14 | [Cameras: Following, Effects, HUDs, and Split Screens](graphics/cameras.md) | Following, bounds, zoom, shake, flash, fade, parallax, HUD cameras, and viewports. |
| 15 | [Text, HUDs, and Bars](graphics/text-and-ui.md) | Text, fonts, borders, wrapping, garbage-free text, bars, and simple buttons. |
| 16 | [Particles: Sparks, Smoke, Rain, and Explosions](graphics/particles.md) | Emitters, bursts and streams, ranges, shapes, custom particles, and recipes. |
| 17 | [Graphics, Rendering, and Shaders](graphics/graphics-and-shaders.md) | Batching, design size versus render resolution and scale, blend modes, render targets, WGSL shaders, and your own GPU passes. |

## Part 4: Input

Everything the player presses, touches, and turns. Folder: [`input/`](input)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 18 | [Input: Keyboard, Mouse, Touch, and Gamepads](input/input.md) | Polling, the three questions, screen versus world space, gamepads, and typed text. |
| 19 | [Input Actions: Rebindable Controls for Every Device](input/input-actions.md) | Digital and analog actions, bindings, menu repeat, and rebinding screens. |
| 20 | [Input Devices: Drum Pads, Arcade Boards, and Unusual Gamepads](input/input-devices.md) | Writing a device, hardware on other threads, gamepad mappings, and custom bindings. |

## Part 5: Audio

Everything the player hears. Folder: [`audio/`](audio)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 21 | [Audio: Sounds, Music, and Groups](audio/audio.md) | Sounds, music, fades, volume sliders, groups, persistence across states, and platform notes. |
| 22 | [Audio Effects: Filters, Reverb, Sends, and Visualizers](audio/audio-effects.md) | Effect chains, filters, echoes, reverb, shared effect buses, recipes, and reading the audio. |

## Part 6: Data and resources

Loading files, saving progress, and working with data. Folder: [`data/`](data)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 23 | [Files: Finding, Reading, Writing, and Picking Them](data/files.md) | The five roots, reading and writing, listing folders, zip archives, and letting the player pick files. |
| 24 | [Assets: Loading, Sharing, and Making Your Own](data/assets.md) | Loading screens, groups, failures, reference counting, your own file formats, dependencies, and mods. |
| 25 | [Saving Progress: Persistent Game Data](data/saving.md) | Bind, write, flush, slots, defaults, saving safely on phones and browsers, and custom storage. |
| 26 | [JSON and XML: Load, Parse, and Handle Data Formats](data/data-serialization.md) | Reading and writing JSON, `@JsonSerializable` code generation, XML, and data recipes. |
| 27 | [Localization: Translating Your Game's Text](data/localization.md) | String files, loading, the fallback chain, `{0}` placeholders, plurals, switching language, and the system language. |
| 28 | [Collections and Pooling: Garbage-Free Lists, Maps, and Pools](data/collections-and-pooling.md) | `FlixelArray`, `FlixelMap`, primitive collections, snapshot iteration, and object pools. |
| 29 | [Math, Randomness, Colors, and Utilities](data/math-and-utilities.md) | `FlixelMath`, random numbers and seeds, vectors, bounds and ranges, and colors. |

## Part 7: The window and the system

How the game talks to the world around it. Folder: [`platform/`](platform)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 30 | [The Window: Size, Fullscreen, Position, and Effects](platform/window.md) | Title, size, fullscreen, position, resizing, the close button, and see-through or shaking windows. |
| 31 | [Platform Services: The Host, Vibration, and Message Boxes](platform/platform-services.md) | What works where, clipboard, notifications, web pages, monitors, vibration, and message boxes. |
| 32 | [Device and Runtime: Platform, Memory, Battery, and Launch Options](platform/device-and-runtime.md) | Platform checks, launch options, a single running copy, the Java heap, memory, battery, and heat. |

## Part 8: Debugging and performance

Finding out what your game is doing, and making it fast. Folder: [`debugging/`](debugging)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 33 | [Logging: Messages, Levels, Tags, and Sinks](debugging/logging.md) | Log levels, placeholders, tagged loggers, log files, and custom sinks. |
| 34 | [Debugging and the Debugger App](debugging/debugging.md) | Debug mode, hotkeys, the debugger app and its panels, phones, browsers, and AI agents. |
| 35 | [Extending the Debugger: Watches, Commands, Properties, Trackers, and Assets](debugging/debugger-extending.md) | Live values, console commands, properties sections, trackers, asset viewers, and feeds. |
| 36 | [Custom Debugger Panels: The Widget Toolkit](debugging/debugger-panels.md) | Building panels, widgets, tables, graphs, events, and replacing built-in panels. |
| 37 | [Optimization: Writing Fast, Garbage-Free Games](debugging/optimization.md) | Why garbage stutters, measuring, the seven habits, drawing, collisions, and memory. |

## Part 9: Shipping

Getting the game to players. Folder: [`shipping/`](shipping)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 38 | [Platform Guide: Desktop, Web, and Android](shipping/platforms.md) | Requirements, feature differences, and the gotchas of each platform. |
| 39 | [Building and Shipping: Packaging for Desktop, Web, and Android](shipping/building-and-shipping.md) | Desktop packages, the web build, Android and its textures, versioning, every `flixel.` setting, and a release checklist. |

## Part 10: Under the hood

How the framework works inside, and how to extend it. Folder: [`internals/`](internals)

| # | Guide | What you will learn |
|----|-------|---------------------|
| 40 | [Architecture: Core, Backends, and the Seams Between Them](internals/architecture.md) | Modules, seams, no-op defaults, the shared WebGPU renderer, threads, and the package map. |
| 41 | [The Boot Sequence: How a Game Starts Up](internals/boot-sequence.md) | Every step from `main` to the first frame, shutdown, web and Android startup, and boot callbacks. |
| 42 | [Extending the Framework: Replacing Services and Writing Backends](internals/extending-the-framework.md) | A map of every extension point, replacing services, headless runs, and new backends. |

## Appendices

| Guide | What it is |
|--------------------------------|-----------------------------------------------------------|
| ["How Do I...?" Cookbook](cookbook.md) | Quick answers to common questions, grouped by topic. |
| [Glossary](glossary.md) | Plain-language definitions of every term in the handbook. |

## Other documentation

- **The Javadoc.** Every package has a detailed guide in its `package-info.java`, starting with the root
  `org.flixelgdx` package, which is a complete beginner's tutorial of its own.
- **[`README.md`](../README.md)**: the project overview and feature tour.
- **[`ARCHITECTURE.md`](../ARCHITECTURE.md)**: the module layout and the rendering contract, for contributors.
- **[`ANDROID_DEBUGGING.md`](../ANDROID_DEBUGGING.md)**: logcat, Android Studio, profiling, and native crash stacks.
- **[`DEBUG_PROTOCOL.md`](../DEBUG_PROTOCOL.md)**: the wire protocol between a game and the debugger app.
- **[`COMPILING.md`](../COMPILING.md)** and **[`CONTRIBUTING.md`](../CONTRIBUTING.md)**: building the framework and
  contributing to it.
- **The plugin READMEs** in [`flixelgdx-plugins/`](../flixelgdx-plugins): full option references for every Gradle plugin.

Have fun making something great!
