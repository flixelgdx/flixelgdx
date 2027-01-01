# What FlixelGDX Is: The Mental Model

This guide explains what FlixelGDX is, who it is for, and the handful of ideas the whole framework is built on. The
most important of them is that every game is made of two halves: **states**, the screens the player moves through, and
**managers**, the systems that keep running underneath every screen. Read it first. Every other guide in this
handbook assumes you know the picture painted here.

## Table of contents

1. [FlixelGDX in one paragraph](#flixelgdx-in-one-paragraph)
2. [The one analogy to remember: a theater](#the-one-analogy-to-remember-a-theater)
3. [The two halves: states and managers](#the-two-halves-states-and-managers)
4. [The five big ideas](#the-five-big-ideas)
5. [How a frame feels from the inside](#how-a-frame-feels-from-the-inside)
6. [The rules of the house](#the-rules-of-the-house)
7. [What runs where: platforms and modules](#what-runs-where-platforms-and-modules)
8. [The design goals behind every decision](#the-design-goals-behind-every-decision)
9. [Where the framework came from](#where-the-framework-came-from)
10. [A map of this handbook](#a-map-of-this-handbook)
11. [Check your understanding](#check-your-understanding)

## FlixelGDX in one paragraph

FlixelGDX is a 2D game framework for Java. It handles the boring, platform-specific parts of making a game
(opening a window, talking to the graphics card, reading the keyboard, playing audio, saving files) so you can
spend your time on the fun part: the game itself. You write your game once, in plain Java, and the same code runs
on desktop (Windows, macOS, and Linux), in a web browser, and on Android. It draws everything with WebGPU, and it
is built from the ground up to avoid the small memory hiccups that make Java games stutter.

## The one analogy to remember: a theater

The easiest way to understand how a FlixelGDX game is organized is to picture a theater.

| In the theater...                  | In FlixelGDX...                                          | What it does                                                                    |
|------------------------------------|----------------------------------------------------------|---------------------------------------------------------------------------------|
| The theater building               | Your `FlixelGame` subclass                               | There is exactly one. It is open for as long as the game runs.                  |
| A play performed on the stage      | A `FlixelState` (title screen, level one, game over)     | Only one play runs at a time. When it ends, the stage is cleared for the next. |
| A curtain lowered over part of it  | A `FlixelSubState` (pause menu, dialog box)              | Covers the play without ending it. The play waits behind it.                    |
| The actors and props               | Your objects, mostly `FlixelSprite`s                     | You add them to the play, and the play updates and draws them.                  |
| The stage crew                     | Managers (`FlixelManager`): input, sound, cameras        | Work every performance, before, during, and after each play. Never leave.       |
| The crew schedule                  | `Flixel.managers`                                        | The list of every crew member and the order they get their cues in.            |
| The call sheet backstage           | The static `Flixel` class                                | Tells you where to find everyone: `Flixel.keys`, `Flixel.sound`, and the rest.  |
| The audience's view                | A `FlixelCamera`                                         | Decides which part of the stage is visible. It can follow, zoom, and shake.     |

Keep this picture in mind. Almost every question about "where does this code go?" has an answer in it:

- Something that only matters on one screen belongs to that play (`FlixelState`).
- Something that has to keep running on every screen is a crew member (a manager in `Flixel.managers`).
- Something you can see or touch is an actor (`FlixelSprite` or one of its relatives).
- Settings for the game as a whole (its title, size, and first state) belong to the theater (`FlixelGame`).

## The two halves: states and managers

If you remember one thing from this guide, make it this: **a FlixelGDX game is a state plus a crew of managers.**

**A state is one screen.** The title screen, a level, and the game over screen are each their own `FlixelState`. Only
one runs at a time (plus any substates opened on top of it). When you switch, the old state and everything you added
to it is destroyed, and the new one starts fresh. That makes a state the natural place for anything that only matters
on one screen, because you never have to remember to clean it up.

**A manager is a system that runs for the whole game.** Reading the keyboard, playing music, moving the cameras,
drawing the frame, advancing tweens and timers: none of these belong to any one screen, so each is a manager, an
object that implements `FlixelManager` and sits in `Flixel.managers`. Managers are created once when the game starts,
receive a call at every step of every frame (and on events like resizing, losing focus, and switching states), and
are destroyed once when the game closes.

The two halves meet in the game loop. Every frame, the managers get their turn before the state (input is read,
tweens advance), then the state updates, then the managers get their turn after it (the cameras follow the player).
Drawing works the same way: the renderer, itself a manager, draws the state through every camera.

```
                 every frame
  managers ---> [ the state ] ---> managers
  (input, tweens,   (your screen)     (cameras, overlay,
   timers, sound)                      renderer, input cleanup)
```

The framework does not treat managers as a special case for its own use. Your game and your libraries can add their
own (an achievement tracker, a networking layer, a replay recorder), and they get exactly the same hooks, in the same
order, as the built-in ones. See [States and Substates](states-and-substates.md) and [Managers](managers.md) for each
half in depth.

## The five big ideas

### 1. One game, many states, and a crew that never leaves

Your game is a single `FlixelGame` that moves between states. Each screen is its own class:

```java
public class TitleState extends FlixelState { /* ... */ }
public class PlayState extends FlixelState { /* ... */ }
public class GameOverState extends FlixelState { /* ... */ }
```

You move between them with `Flixel.switchState(PlayState::new)`. When you switch, the old state and everything you
added to it is thrown away, and the new state starts fresh. That makes a state the natural unit of cleanup: if
something only matters on one screen, put it in that state and you never have to remember to delete it. The
[States and Substates](states-and-substates.md) guide covers this in depth.

Everything that must survive the switch is a manager. Managers are one of the two core building blocks of every
FlixelGDX game: the built-in ones run input, sound, cameras, and drawing, and your own run every system that belongs
to the whole game rather than one screen, such as achievements, progression, or saving. Writing one is a small class:

```java
public class PlayTimeManager implements FlixelManager {

  public float seconds;

  @Override
  public void update(float elapsed) {  // Every frame, on every screen.
    seconds += elapsed;
  }
  
  @Override
  public void onSuspended() {
    // Game might close, so save total playtime here!
  }
}

// 
Flixel.boot.afterStart(() -> Flixel.managers.add(new PlayTimeManager()));
```

The [Managers](managers.md) guide covers this in depth.

### 2. Everything visible is an object you add

Things on screen are objects. The family tree is small and nests like Russian dolls:

```
FlixelBasic            Can be updated and drawn. Has on/off flags. No position.
  FlixelObject         Adds a position, a size (its hitbox), and built-in physics.
    FlixelSprite       Adds a picture: images, animation, scale, tint, transparency.
      FlixelText       Text is a sprite.
      FlixelParticle   Particles are sprites.
      FlixelSpriteGroup  A group that moves, fades, and scales as one sprite.
```

An object does nothing until you `add(...)` it to a state (or to a group that is in a state). Once added, the state
updates and draws it every frame. See [Basics, Objects, and Sprites](sprites-and-objects.md).

### 3. The game is a loop, and you fill in the blanks

A game is a loop that runs many times per second. Each pass is a **frame**, and each frame does two things: update
(read input, move things, check collisions) and draw. You rarely write the loop yourself. Instead, states and managers
override a few methods and the framework calls them at the right time. In a state, that looks like this:

```java
@Override
public void create() {               // Once, when the state starts.
  super.create();
}

@Override
public void update(float elapsed) {  // Every frame. elapsed is seconds since the last frame.
  super.update(elapsed);
}

@Override
public void destroy() {              // Once, when the state is replaced.
  super.destroy();
}
```

A manager has the same `create()`, `update(...)`, and `destroy()`, plus hooks for every other step of the loop, such
as `postUpdate(...)` after the state and `onSuspended()` when the platform may stop the game. See
[The Game Loop](game-loop.md) for exactly what happens each frame and in what order.

### 4. The `Flixel` class is the call sheet

`Flixel` is a static class you never create. It holds the global services every game needs, and most of them are
managers, so `Flixel` is where you find each member of the crew:

```java
Flixel.keys.justPressed(FlixelKey.SPACE);               // Keyboard.
Flixel.sound.play(Flixel.files.internal("jump.ogg"));   // Sound.
Flixel.switchState(MenuState::new);                     // Move to another screen.
Flixel.info("Score is {}", score);                      // Logging.
```

Every service is an interface with a platform implementation behind it. Your game code never names a platform, so
the same line works on desktop, the web, and Android. See [The Flixel Class](the-flixel-class.md).

### 5. Input is polled, not pushed

Instead of waiting for "a key was pressed" events, you ask "what is the state of this key right now?" inside
`update(...)`. Every device answers the same three questions: `pressed(...)` (held this frame),
`justPressed(...)` (went down this exact frame), and `justReleased(...)` (came up this exact frame). This keeps game
logic simple and in one place. See [Input](../input/input.md).

## How a frame feels from the inside

Here is the life of one frame, seen from your code's point of view. Notice how the managers wrap around the state.
The full, exact order is in [The Game Loop](game-loop.md), but this is enough to reason about most bugs:

1. **Managers, before the state.** The input managers read the hardware: keys, mouse, touches, and gamepads now have
   this frame's state. The global tweens and timers advance. Your own managers' `update(...)` runs.
2. **The state.** Your state's `update(elapsed)` runs. Calling `super.update(elapsed)` updates every member you added,
   which moves sprites by their velocity and advances their animations.
3. **Managers, after the state.** The camera manager moves the cameras (following, shaking, fading) to where the
   player ended up.
4. **Drawing.** The renderer, also a manager, has every camera draw the state: each visible member draws itself, in
   the order you added them. The global overlay draws on top.
5. **Managers, finishing up.** The input managers clear "just pressed" and "just released" so they are fresh next
   frame.

Everything happens on one thread, in this order, every frame. There are no hidden background threads changing your
objects behind your back, which means you never need locks in game code.

## The rules of the house

These are the habits the whole framework is designed around. Each one has a guide that explains the "why" in depth.

1. **Always call `super`.** When you override `create()`, `update(...)`, `draw(...)`, or `destroy()`, call the parent
   version. Forgetting `super.update(elapsed)` is the number one reason sprites "stop moving."
2. **Multiply speeds by `elapsed`.** Write "200 pixels per second," not "3 pixels per frame," so the game runs at the
   same speed on every computer.
3. **Kill and revive instead of creating and destroying.** Bullets, enemies, and coins come and go constantly. Reusing
   them avoids garbage. See [Groups and Recycling](../gameplay/groups-and-recycling.md).
4. **Do not create objects inside `update(...)`.** Make them fields and reuse them. See
   [Optimization](../debugging/optimization.md).
5. **Use the framework's collections.** `FlixelArray` and `FlixelMap` instead of `ArrayList` and `HashMap`. See
   [Collections and Pooling](../data/collections-and-pooling.md).
6. **Use services after the game starts.** `Flixel.keys`, `Flixel.sound`, and friends are ready from your first state's
   `create()` onward, not in static initializers or in your game's constructor.
7. **Stay on the main thread.** Call framework APIs from your states and managers, not from your own threads.
8. **One screen goes in a state; every screen goes in a manager.** Do not copy the same code into every state, and do
   not subclass `FlixelGame` to hook into the loop. See [Managers](managers.md).
9. **The origin is the top-left.** X grows to the right and Y grows **downward**. "Up" means a smaller Y, and gravity is
   a positive Y acceleration.

## What runs where: platforms and modules

FlixelGDX is split into Gradle modules so your game depends only on what it needs.

| Module                | What it is                                                                                         |
|-----------------------|----------------------------------------------------------------------------------------------------|
| `flixelgdx-core`      | The framework itself. Your game code only depends on this.                                         |
| `flixelgdx-desktop`   | Windows, macOS, and Linux, through SDL3 (window and input), WebGPU (drawing), and miniaudio.        |
| `flixelgdx-html5`     | The web, through TeaVM (Java to JavaScript or WebAssembly), WebGPU, and the Web Audio API.         |
| `flixelgdx-android`   | Android 8.0 (API 26) or newer with Vulkan 1.1, on 64-bit devices.                                  |
| `flixelgdx-ios`       | Planned. Not supported yet.                                                                        |
| `flixelgdx-gpu`       | The one WebGPU renderer that every platform shares.                                                |
| Gradle plugins        | Web builds, desktop packaging, shader checking, and Android texture compression.                   |

A typical game project mirrors this split: a `core` module holds your game, and tiny `desktop`, `html5`, and
`android` modules each hold a one-line launcher. You almost never touch the launchers after the first day. See
[Getting Started](getting-started.md) and [Architecture](../internals/architecture.md).

## The design goals behind every decision

When something in FlixelGDX looks unusual, one of these goals is usually the reason.

- **Smooth on every device.** Java's garbage collector pauses the game to clean up thrown-away objects. FlixelGDX
  avoids creating garbage in anything that runs every frame, and gives you tools (pools, recycling, `FlixelString`,
  primitive collections) to do the same.
- **Write once, run everywhere.** Core code never names a platform. Platform differences live behind interfaces, so
  your game does not need `if (desktop)` checks.
- **No reflection.** Reflection breaks platforms that compile ahead of time (the web, native images). Features that
  usually need it, such as turning objects into JSON, use code generated at compile time instead.
- **Friendly to beginners, powerful for experts.** The everyday path is short (`add(sprite)`, `Flixel.switchState`),
  while every global service can be swapped for your own implementation.
- **Replaceable pieces.** The logger, the save system, the asset manager, the debugger panels: all of them can be
  replaced without forking the framework. Because the framework's own systems are managers, yours plug into the loop
  the exact same way. See [Extending the Framework](../internals/extending-the-framework.md).

## Where the framework came from

FlixelGDX is heavily inspired by [HaxeFlixel](https://haxeflixel.com/), the classic Haxe framework. If you have used
HaxeFlixel, many names will feel familiar: states and substates, `FlxSprite` becoming `FlixelSprite`, `kill()` and
`revive()`, `Flixel.collide(...)`, tweens with eases, and emitters with ranges. Where the two differ, FlixelGDX
usually traded a little familiarity for speed (no garbage) or portability (no reflection).

## A map of this handbook

The handbook is ordered from "you need this today" to "good to know later." The [index](../README.md) has the full table
of contents. A good path for a newcomer is:

1. [Getting Started](getting-started.md): make a project and move a square around.
2. [Project Tools](project-tools.md): the commands that run, check, and package your game.
3. [The Game Loop](game-loop.md), [States and Substates](states-and-substates.md), and [Managers](managers.md): the two
   halves of every game, and where code goes.
4. [Basics, Objects, and Sprites](sprites-and-objects.md): putting things on screen.
5. [Input](../input/input.md), [Physics and Collisions](../gameplay/physics-and-collisions.md), and
   [Groups and Recycling](../gameplay/groups-and-recycling.md): making it a game.
6. Everything else as you need it. The [Cookbook](../cookbook.md) answers quick "how do I...?" questions.

## Check your understanding

1. You want a pause menu that dims the level behind it. Is that a new `FlixelState` or a `FlixelSubState`? Why?
2. Your score counter needs to survive switching from `PlayState` to `GameOverState`. Where could it live?
3. A sprite you created in `create()` never appears on screen. What is the first thing to check?
4. You want to count how many seconds the player has played in total, on every screen. State or manager?

(Answers: a substate, because the level must stay alive behind it; in a constructor argument of the next state, a
manager, or `Flixel.save`; whether you called `add(sprite)`; a manager, because it has to keep running on every
screen.)

**Next:** [Getting Started](getting-started.md)
