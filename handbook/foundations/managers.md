# Managers: The Systems That Run the Whole Game

A FlixelGDX game is built from two halves. **States** are the screens the player moves through, and **managers** are
the systems that keep running underneath every screen: input, sound, the cameras, the renderer, tweens, timers, and
anything you add yourself. This guide explains what a manager is, how it differs from a state, which managers the
framework ships with, and how to write, register, and order your own.

## Table of contents

1. [Why managers exist](#why-managers-exist)
2. [The mental model: the play and the crew](#the-mental-model-the-play-and-the-crew)
3. [States or managers: where does my code go?](#states-or-managers-where-does-my-code-go)
4. [The built-in managers](#the-built-in-managers)
5. [Writing your first manager](#writing-your-first-manager)
6. [Registering a manager](#registering-a-manager)
7. [Every hook, and when it runs](#every-hook-and-when-it-runs)
8. [Choosing an order](#choosing-an-order)
9. [Pausing](#pausing)
10. [Working with states: the switch hooks](#working-with-states-the-switch-hooks)
11. [Drawing from a manager](#drawing-from-a-manager)
12. [Replacing a built-in manager](#replacing-a-built-in-manager)
13. [Managers, signals, or a `FlixelGame` subclass?](#managers-signals-or-a-flixelgame-subclass)
14. [Profiling for free](#profiling-for-free)
15. [Common mistakes](#common-mistakes)
16. [Check your understanding](#check-your-understanding)

## Why managers exist

A state lives for one screen. That is exactly what you want for a level: when the player leaves it, every enemy,
sprite, tween, and timer that belonged to it is cleaned up for you. But some work has to outlive every screen:

- The keyboard has to be read every frame, whether the player is on the title screen or in level nine.
- Music has to keep playing while the game moves from the menu to the first level.
- An achievement tracker has to notice progress in every state, and save when the phone puts the game to sleep.

You could copy that code into every state, but you would forget one. You could subclass `FlixelGame` and override its
loop, but then two libraries that both want to do that cannot be used together. FlixelGDX solves it the same way for
everyone, the framework included: a **manager** is an object that follows the game's global lifecycle from start to
finish, and the game calls it at every step of every frame.

The framework does not treat managers as an add-on. Almost everything in `Flixel` that runs on its own (input, sound,
the cameras, the renderer, the asset manager, the debugger) is a manager. When you write one, it gets exactly the same
hooks, in the same predictable order, as the framework's own systems.

## The mental model: the play and the crew

Picture a theater again (see the [Introduction](introduction.md#the-one-analogy-to-remember-a-theater)).

- **The state is the play.** It has its own set and actors. When it ends, the stage is cleared and the next play
  starts fresh.
- **The managers are the stage crew.** The lighting operator, the sound engineer, and the stagehands do not belong to
  any one play. They arrive before the first curtain, work every performance, and leave after the last one.
- **The `Flixel` class is the call sheet.** It lists where to find each crew member (`Flixel.keys`, `Flixel.sound`,
  `Flixel.render`), so anyone in the building can reach them.
- **`Flixel.managers` is the crew schedule.** It is the list of every crew member and the order they work in. At every
  cue (update, draw, resize, a scene change), the stage manager goes down the list and gives each crew member that cue.

Every frame, the game does two things. It runs the play (updates and draws the state), and it gives every crew member
its cues around the play. That is the whole loop. The exact order is in [The Game Loop](game-loop.md).

## States or managers: where does my code go?

| Question                                   | A state                                      | A manager                                         |
|--------------------------------------------|----------------------------------------------|---------------------------------------------------|
| How long does it live?                     | One screen. Destroyed on every switch.        | The whole game. Created once, destroyed on close. |
| How many run at once?                      | One (plus any open substates).               | All of them, every frame.                         |
| Who creates it?                            | `Flixel.switchState(...)`.                    | You register it once in `Flixel.managers`.        |
| What does it own?                          | The objects you `add(...)` to it.             | Whatever system it runs.                          |
| Does it stop when the game is paused?      | Yes.                                          | Its update hooks do, unless it opts out.          |
| Typical examples                           | A title screen, a level, a game over screen. | Input, sound, achievements, networking, analytics. |

A good rule of thumb: **if it would make sense on every screen, it is a manager. If it only makes sense on one, it
belongs to that screen's state.** Managers are a core part of every FlixelGDX game, not an advanced extra: any system
that outlives a single screen, such as achievements, progression, saving, or networking, should be one. Libraries and
engines built on FlixelGDX are made of them too.

## The built-in managers

These are the framework's own managers, from first to last. Each has an **order**, a number that decides where it runs
(lower first). The orders are named by the `ORDER_*` constants of `FlixelManager`.

| Order constant   | Value | Manager                                         | Its job in the loop                                      |
|------------------|-------|-------------------------------------------------|----------------------------------------------------------|
| `ORDER_ASSETS`   | -2000 | `Flixel.assets`                                 | Created first and destroyed last, since everything loads through it. |
| `ORDER_FONTS`    | -1900 | `FlixelFontRegistry.MANAGER`                    | Disposes baked fonts before the assets go away.          |
| `ORDER_RENDER`   | -1800 | `Flixel.render` (`FlixelRenderManager`)         | Render settings, the background color, and drawing every frame. |
| `ORDER_CAMERAS`  | -1700 | `Flixel.cameras` (`FlixelCamera.Manager`)       | Creates, moves, refits, and resets the cameras.          |
| `ORDER_OVERLAY`  | -1600 | `Flixel.overlay` (`FlixelOverlayManager`)       | The global overlay drawn on top of every camera.         |
| `ORDER_KEYS`     | -1000 | `Flixel.keys`                                   | Reads the keyboard first, finishes the frame last.       |
| `ORDER_MOUSE`    | -900  | `Flixel.mouse`                                  | The mouse.                                               |
| `ORDER_TOUCHES`  | -800  | `Flixel.touches`                                | Touch screens.                                           |
| `ORDER_GAMEPADS` | -700  | `Flixel.gamepads`                               | Controllers.                                             |
| `ORDER_ACTIONS`  | -600  | `FlixelActionSets.MANAGER`                      | Input actions, right after the devices.                  |
| `ORDER_DEBUG`    | -500  | `Flixel.debug`                                  | Takes the input it owns, then samples the frame.         |
| `ORDER_TWEENS`   | -400  | The global tween manager                        | Advances tweens; clears them on state switches.          |
| `ORDER_TIMERS`   | -300  | The global timer manager                        | Advances timers; cancels them on state switches.         |
| `ORDER_SOUND`    | -200  | `Flixel.sound`                                  | Advances sounds; pauses them with the game and the window. |
| `ORDER_DEFAULT`  | 0     | Your managers, unless they choose an order      | Run after every built-in manager.                        |

Notice how the order tells a story. The assets come first because every other system loads through them. Input is
read before anything that reacts to it. The cameras update after the state, so they follow where the player ended up
this frame. Your managers run last by default, so they see a frame where input, tweens, and timers are already up to
date.

## Writing your first manager

A manager is any class that implements `FlixelManager`. Every hook has an empty default, so you only override the ones
you need. Here is a play-time tracker that counts how long the player has played, across every state, and saves it
when the platform may stop the game:

```java
import org.flixelgdx.Flixel;
import org.flixelgdx.manager.FlixelManager;
import org.jetbrains.annotations.NotNull;

public class PlayTimeManager implements FlixelManager {

  private float seconds;

  @Override
  public void create() {
    // Runs once, when the game starts. The window, GPU, assets, and input are ready.
    seconds = Flixel.save.getFloat("playTime", 0f);
  }

  @Override
  public void update(float elapsed) {
    // Runs every frame, right before the state updates. Skipped while the game is paused.
    seconds += elapsed;
  }

  @Override
  public void onSuspended() {
    // The platform may stop the game soon without warning, so save now.
    Flixel.save.data.put("playTime", seconds);
    Flixel.save.flush();
  }

  @NotNull
  @Override
  public String getName() {
    return "mygame.playtime"; // Its section in platform profilers.
  }

  public float getSeconds() {
    return seconds;
  }
}
```

Nothing in this class knows which state is active, and no state has to know it exists. That is the point: the play
and the crew stay out of each other's way.

## Registering a manager

A manager does nothing until it is in `Flixel.managers`. The best place to add it is an `afterStart(...)` boot
callback, which runs during startup, before the game is created. The manager is then created along with the built-in
ones, before your first state:

```java
public class MyGame extends FlixelGame {

  public static final PlayTimeManager playTime = new PlayTimeManager();

  public MyGame() {
    super("My Game", 640, 360, TitleState::new);
    Flixel.boot.afterStart(() -> Flixel.managers.add(playTime));
  }
}
```

Any state can now read `MyGame.playTime.getSeconds()`. See [The Boot Sequence](../internals/boot-sequence.md) for
exactly when boot callbacks run.

You can also add or remove a manager while the game is running. A manager added to a running game is created right
away, and one removed from a running game is destroyed right away. Doing either from inside another manager's hook is
safe, and never makes the registry skip or repeat any other manager.

```java
Flixel.managers.add(replayRecorder);    // Created now, starts receiving hooks.
Flixel.managers.remove(replayRecorder); // Destroyed now, receives no more hooks.
```

### Registering a source instead of an object

If your manager lives in a field that can be replaced later, register a **source** instead: a function that returns
whatever the field holds right now, plus the order it should run at. The registry calls it every time a hook runs, so
swapping the field never leaves a stale manager behind, and a source that returns `null` is simply skipped.

```java
Flixel.managers.add(() -> MyLibrary.instance, FlixelManager.ORDER_DEFAULT);
```

The built-in managers are all registered this way. That is why replacing `Flixel.sound` with your own sound manager is
safe at any time (see [Replacing a built-in manager](#replacing-a-built-in-manager)).

## Every hook, and when it runs

| Hook                        | When it runs                                                                       |
|-----------------------------|------------------------------------------------------------------------------------|
| `create()`                  | Once, when the game starts, or right away when added to a running game.            |
| `beginFrame()`              | At the start of every frame, before anything updates. Runs even while paused.      |
| `preUpdate(elapsed)`        | At the very start of the update pass.                                              |
| `update(elapsed)`           | Every frame, right before the state updates.                                       |
| `postUpdate(elapsed)`       | Every frame, right after the state updates. The cameras and overlay update here.   |
| `preDraw(batch)`            | Before anything is drawn. Good for preparing your own render targets.              |
| `draw(batch)`               | The main draw pass. The renderer draws every camera here.                          |
| `drawCamera(camera, batch)` | Once per camera, after the state drew on it and before the camera's flash and fade. |
| `postDraw(batch)`           | After the whole frame is drawn and stretched to the window.                        |
| `endFrame()`                | After the frame is updated and drawn. Input clears `justPressed` here.             |
| `resize(width, height)`     | When the window or screen changes size.                                            |
| `onFocusLost()` / `onFocusGained()` | When the window loses or regains focus.                                    |
| `onMinimized()`             | When the desktop window is minimized. Never on mobile or the web.                  |
| `onSuspended()`             | When the platform may stop the game soon. Save here.                               |
| `onPaused(paused)`          | When the game is paused or resumed.                                                |
| `preStateSwitch(data)`      | A state switch begins, before the old state is destroyed.                          |
| `onStateSwitch(data)`       | Between destroying the old state and creating the new one.                         |
| `postStateSwitch(data)`     | A state switch ends, after the new state was created.                              |
| `destroy()`                 | Once, when the game closes, or right away when removed from a running game.        |

Each frame, the hooks run like this, with the state in the middle:

```
beginFrame()
preUpdate(...)  ->  update(...)  ->  [ the state updates ]  ->  postUpdate(...)
preDraw(...)    ->  draw(...)  [ the renderer draws every camera; drawCamera(...) runs inside each one ]
postDraw(...)
endFrame()
```

Every hook visits the managers from the lowest order to the highest. The full step-by-step order, including signals, is
in [The Game Loop](game-loop.md#the-exact-order-of-one-frame).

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

## Choosing an order

Override `getOrder()` to decide where your manager runs. Managers with the same order run in the order they were
added. `destroy()` is the one exception to "lowest first": it runs from the highest order to the lowest, so a manager
is always destroyed before the managers it depends on (yours before the assets, for example).

The default, `ORDER_DEFAULT`, is the right choice almost every time. Reach for another order only when your manager has
to see something before a built-in manager does. The built-in orders are spaced apart so you can slip in between two of
them:

```java
@Override
public int getOrder() {
  // After the input actions update, but before the debugger takes the input it owns.
  return FlixelManager.ORDER_ACTIONS + 50;
}
```

The order is read once, when the manager is added, so changing what `getOrder()` returns later has no effect.

## Pausing

While the game is paused (by the debugger's pause, or by auto-pause when the window loses focus), the state stops
updating, and so do the three update hooks (`preUpdate`, `update`, and `postUpdate`) of every manager whose
`isPausable()` returns `true`, which is the default. Everything else keeps running: `beginFrame()`, the draw hooks, and
the event hooks.

Return `false` for work that must keep going while the game is paused:

```java
@Override
public boolean isPausable() {
  return false; // Keep talking to the server while the game is paused.
}
```

The built-in managers follow the same rule. Input and the debugger are not pausable, so a pause menu and the debugger
keep working. Tweens, timers, sound, the cameras, and the overlay are pausable, so they freeze along with the state.

`onPaused(paused)` tells you the moment the game is paused or resumed, if you need to react to it, for example by
muting your own audio.

## Working with states: the switch hooks

Managers outlive states, but they often need to know when the play changes. Three hooks follow every
`Flixel.switchState(...)`:

1. `preStateSwitch(data)`: the switch is starting. `data.state()` is the state about to be destroyed (`null` for the
   first state).
2. `onStateSwitch(data)`: the old state is gone and the new one has not started yet. This is the moment to clear
   anything that belonged to the old state.
3. `postStateSwitch(data)`: the new state was created. `data.state()` is the new state.

The built-in managers use `onStateSwitch(...)` to give every screen a clean start: the cameras reset to one fresh
camera, the global tweens and timers are cleared, and sounds that are not marked as persistent stop.
`data.clearTweens()` and `data.clearTimers()` tell you what the caller asked to clear.

A manager that keeps per-screen data can do the same:

```java
@Override
public void onStateSwitch(@NotNull StateSwitchSignalData data) {
  enemiesSeenThisLevel.clear(); // The old level is gone; start counting again.
}
```

A manager should never hold on to a state, or to objects inside one, past `onStateSwitch(...)`. The state destroys them,
and keeping a reference would also keep a whole screen's worth of memory alive.

## Drawing from a manager

A manager can draw in three places, depending on where the picture should end up:

| Where                                   | How                                                                        |
|-----------------------------------------|----------------------------------------------------------------------------|
| In the world, inside each camera        | Override `drawCamera(camera, batch)`. The batch is already begun with the camera's view, so draw at world coordinates. Do not end it. |
| At fixed screen coordinates, like a HUD | Add objects to `Flixel.overlay` instead of drawing from a hook. They draw on top of every camera and survive state switches. |
| On the finished window picture          | Override `draw(batch)` with any order after `ORDER_RENDER` (the default is), or `postDraw(batch)`. The batch has not been begun. |

For example, a manager that marks every camera's center while debugging:

```java
@Override
public void drawCamera(@NotNull FlixelCamera camera, @NotNull FlixelBatch batch) {
  float x = camera.scrollX + camera.width / 2f;
  float y = camera.scrollY + camera.height / 2f;
  batch.draw(dot, x - 1f, y - 1f, 2f, 2f); // dot is a FlixelTexture loaded once in create().
}
```

## Replacing a built-in manager

The built-in managers live in fields such as `Flixel.sound`, and the registry reads the field every time a hook runs.
To swap one, assign the field (usually in an `afterStart(...)` callback); the new object gets every hook from then on.
`Flixel.sound` is typed as the `FlixelSoundManager` interface, so you can extend the standard
`FlixelDefaultSoundManager` to change a few things, or implement the interface yourself to replace it completely:

```java
Flixel.boot.afterStart(() -> Flixel.sound = new MySoundManager(FlixelDefaultSoundManager.defaultFactory));
```

To let others replace a manager of your own the same way, register it as a
[source](#registering-a-source-instead-of-an-object). To replace a service that is not a manager, such as
`Flixel.files`, see [Extending the Framework](../internals/extending-the-framework.md#replacing-a-platform-service).

## Managers, signals, or a `FlixelGame` subclass?

There are three ways to run code outside of a state. Use the one that fits:

- **A manager** when a whole system has to follow the game: it gets every hook in one place, in a predictable order,
  with its own name in the profiler and a clear place to clean up. This is the right choice for libraries and for most
  "always running" game systems.
- **A [signal](../gameplay/signals.md) listener** when you only need to react to one event, such as saving on
  `Flixel.Signals.gameSuspended`. Signals are lighter, but they have no order and no lifecycle of their own, so a
  listener has to remember to remove itself.
- **A `FlixelGame` subclass** for settings that belong to your game as a whole, such as its configuration and first
  state. Avoid overriding the loop methods there: a manager does the same job without blocking anyone else from doing
  it too.

## Profiling for free

Every manager call is wrapped in a `Flixel.profiler` section named by the manager's `getName()`. The built-in ones use
names such as `flixel.render`, `flixel.keys`, and `flixel.sound`, and the state update has its own section,
`flixel.update.state`. A platform profiler, such as the Android system trace, therefore shows every system by name with
no extra code.

Return a constant from `getName()`, such as `"mylibrary.network"`, so tracing never builds a new string. See
[Optimization](../debugging/optimization.md).

## Common mistakes

- **Putting a manager's work in a state instead.** If you find yourself copying the same code into every state, or
  passing a system from state to state, it wants to be a manager.
- **Putting one screen's logic in a manager.** If it only matters on one screen, it belongs to that state, where it is
  cleaned up for free.
- **Allocating in a per-frame hook.** `update(...)` and the draw hooks run every frame, just like a state's. Create
  objects once and reuse them. See [Optimization](../debugging/optimization.md).
- **Keeping references to a state's objects.** Clear them in `onStateSwitch(...)`, or the old state can never be freed.
- **Changing the order later.** `getOrder()` is read once, when the manager is added.
- **Ending the batch in `drawCamera(...)`.** The renderer began it and will end it.

## Check your understanding

1. Your game plays a different song on each level, but the music must not cut out between them. Should the music
   system be a manager or part of each level's state?
2. A manager counts enemies defeated this level. Where should it reset the count?
3. Your manager reacts to `justPressed(...)` checks, but needs to run before the debugger takes the input it owns. What
   order do you return?
4. You pause the game with the debugger, and your networking manager stops sending heartbeats. What do you change?

(Answers: a manager, because it has to outlive each level's state; in `onStateSwitch(...)`; an order between
`ORDER_ACTIONS` and `ORDER_DEBUG`, such as `ORDER_ACTIONS + 50`; return `false` from `isPausable()`.)

**Next:** [Basics, Objects, and Sprites](sprites-and-objects.md)
