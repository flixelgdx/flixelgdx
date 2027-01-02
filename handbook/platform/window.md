# The Window: Size, Fullscreen, Position, and Effects

This guide is about the frame around your game: its title, its size, fullscreen, where it sits on the desktop, and a few
fun effects such as shaking or see-through windows. Everything here goes through `Flixel.window`. Talking to the rest of
the system (clipboard, notifications, vibration) is covered in [Platform Services](platform-services.md).

## Table of contents

1. [What the window is on each platform](#what-the-window-is-on-each-platform)
2. [Setting up the window before the game starts](#setting-up-the-window-before-the-game-starts)
3. [Title, size, and position](#title-size-and-position)
4. [Fullscreen and resolution options](#fullscreen-and-resolution-options)
5. [What happens to the picture when the size changes](#what-happens-to-the-picture-when-the-size-changes)
6. [Knowing when the player leaves](#knowing-when-the-player-leaves)
7. [Catching the close button](#catching-the-close-button)
8. [Borders, opacity, and staying on top](#borders-opacity-and-staying-on-top)
9. [Transparent windows](#transparent-windows)
10. [Shaking the window](#shaking-the-window)
11. [Common mistakes](#common-mistakes)
12. [Check your understanding](#check-your-understanding)

## What the window is on each platform

Desktop games have a real window. On the web, "the window" is the page's canvas plus the browser tab, and on a phone it
is the whole screen. `Flixel.window` is one remote control for all three: every button exists, but some buttons do
nothing on some devices. A call that a platform cannot do is ignored instead of crashing.

| Feature                                          | Desktop | Web                              | Android                     |
|--------------------------------------------------|---------|----------------------------------|-----------------------------|
| Title                                            | Yes     | The tab title                    | Not shown                   |
| Changing the size                                | Yes     | No, the canvas follows the page  | No, always the whole screen |
| Fullscreen                                       | Yes     | Yes, after a click or key press  | Always on                   |
| Position, opacity, borders, always on top        | Yes     | No                               | No                          |
| Bringing the window to the front                 | Yes     | No                               | No                          |
| Catching the close button                        | Yes     | [A "Leave site?" prompt instead](platform-services.md#asking-before-the-page-closes) | No |

Ask before you show an option that may not work, so players never see a switch that does nothing:

```java
fullscreenToggle.visible = Flixel.window.supportsFullscreen();
opacitySlider.visible = Flixel.window.supportsOpacity();
```

There is a matching method for most optional features: `supportsFullscreen()`, `supportsOpacity()`,
`supportsDecorated()`, `supportsFloating()`, `supportsBringToForeground()`, and `supportsAbsorbCloseRequests()`.

## Setting up the window before the game starts

The window's first size, title, and mode come from your
[`project.toml`](../foundations/project-tools.md#projecttoml-your-game-in-one-file):

```toml
[window]
width      = 640
height     = 360
framerate  = 60
vsync      = true
fullscreen = false
```

Without a `project.toml`, set the same values on the config in your game class:

```java
new FlixelConfig.Builder("My Game")
    .size(640, 360)
    .renderResolution(1280, 720) // Open a 1280 by 720 window for a 640 by 360 game.
    .fullscreen(false)
    .build();
```

Everything after that, while the game runs, goes through `Flixel.window`. Use it in `create()` or later, when the window
exists.

## Title, size, and position

```java
Flixel.window.setTitle("My Game - Level 3");
Flixel.window.setSize(1280, 720);
Flixel.window.setPosition(100, 100);
Flixel.window.changeX(20);               // Move it 20 pixels to the right of where it is.
Flixel.window.setResizable(false);       // The player cannot drag the edges.

int w = Flixel.window.getWidth();
int h = Flixel.window.getHeight();
```

Positions are measured on the desktop, from its top-left corner. With several monitors, each one has its own place on
that shared desktop, so this centers the window on the main monitor:

```java
FlixelMonitor monitor = Flixel.host.getPrimaryMonitor();
Flixel.window.setPosition(
    monitor.getVirtualX() + (monitor.getWidth() - Flixel.window.getWidth()) / 2,
    monitor.getVirtualY() + (monitor.getHeight() - Flixel.window.getHeight()) / 2);
```

See [Monitors](platform-services.md#monitors) for the rest of what a monitor can tell you.

### Two kinds of pixels

On a high-density screen, such as a Retina display, the system pretends the screen has fewer, larger pixels so that text
stays readable. That gives a window two sizes:

| Method                                           | Measures                                     | Use it for                             |
|--------------------------------------------------|----------------------------------------------|----------------------------------------|
| `getWidth()`, `getHeight()`                      | The size as the operating system counts it   | Sizing and placing the window          |
| `getBackBufferWidth()`, `getBackBufferHeight()`  | The real pixels the graphics card draws      | Anything that works with raw pixels    |

On Android both pairs are the same, because Android counts in real pixels too. To place things inside your game, use neither. Use
`Flixel.getDesignWidth()` or `Flixel.getVisibleWidth()` instead (see
[Screen size helpers](../foundations/the-flixel-class.md#screen-size-helpers)).

## Fullscreen and resolution options

```java
Flixel.window.setFullscreen(true);
Flixel.window.toggleFullscreen();
Flixel.window.setWindowed(1280, 720);
boolean full = Flixel.window.isFullscreen();
```

`setFullscreen(true)` fills the monitor at its own resolution. Leaving fullscreen brings the window back at your render
resolution, or at the design size when there is none. Use `setWindowed(...)` to pick another size.

A typical options menu combines fullscreen with a resolution list from `Flixel.graphics.getDisplayModes()` and
`Flixel.graphics.setRenderResolution(w, h)`. Save the player's choice with [`Flixel.save`](../data/saving.md) and apply
it in your first state.

On the web, browsers only allow fullscreen in response to a click, tap, or key press. If you ask at another moment, the
framework waits and enters fullscreen on the player's next input.

A keyboard shortcut is a nice touch for desktop players:

```java
if (Flixel.keys.justPressed(FlixelKey.F11)) {
  Flixel.window.toggleFullscreen();
}
```

## What happens to the picture when the size changes

Resizing the window does not change your game's coordinates. Your design size stays the same, and the framework fits the
picture into the new shape, like a projector showing the same film on a different wall. Three settings decide how:

- **How the picture fits the shape** (black bars, more of the world, or stretched) is the camera's viewport policy. See
  [Fitting any window](../graphics/cameras.md#fitting-any-window-viewports-and-scaling).
- **How large the picture is drawn** is the render resolution, and **how sharp** is the render scale. See
  [Three sizes](../graphics/graphics-and-shaders.md#three-sizes-design-render-resolution-render-scale).
- **How wide and tall the visible area is** comes from `Flixel.getVisibleWidth()` and `getVisibleHeight()`. Use them to
  pin a score or a health bar to the real edges.

Override `resize(...)` in your state when something has to move after a resize:

```java
@Override
public void resize(int width, int height) {
  super.resize(width, height);
  score.setX(Flixel.getVisibleWidth() - score.getWidth() - 8);
}
```

## Knowing when the player leaves

`Flixel.window.isFocused()` tells you whether the game is the window the player is using right now. To react at the
moment it changes, listen for the signals:

```java
Flixel.Signals.windowUnfocused.add(data -> Flixel.info("The player switched to another window."));
Flixel.Signals.windowFocused.add(data -> Flixel.info("Welcome back!"));
Flixel.Signals.windowMinimized.add(data -> Flixel.info("Minimized (desktop only)."));
```

By default the game pauses itself while it is out of focus.
[The Game Loop](../foundations/game-loop.md#focus-minimize-suspend-and-close) explains that and the matching state
methods.

`Flixel.window.bringToForeground()` asks the system to put your window in front again. It interrupts whatever the player
is doing, so keep it for things they asked to be told about.
[`requestAttention()`](platform-services.md#notifications-and-getting-attention) is the polite version.

## Catching the close button

Sometimes the game must not close right now, for example while it uploads a level over several seconds. Absorbing close
requests stops the window's close button from ending the game:

```java
private void startUpload() {
  Flixel.window.setAbsorbCloseRequests(true);
  uploadingText.visible = true; // Tell the player why the window stays open.
}

private void onUploadDone() {
  Flixel.window.setAbsorbCloseRequests(false);
  uploadingText.visible = false;
}
```

`Flixel.quit()` still closes the game while this is on, so your own "Quit" button keeps working.

Use this carefully. The click is simply ignored, and the framework does not tell your game that it happened, so a player
who clicks the button sees nothing. Players expect the close button to quit: keep it off most of the time, and always
offer another obvious way out. Check `supportsAbsorbCloseRequests()` first.

To make sure progress is saved when the game closes, you do not need this at all. Listen to
`Flixel.Signals.gameSuspended`, as shown in [Saving Progress](../data/saving.md).

## Borders, opacity, and staying on top

```java
Flixel.window.setDecorated(false);       // No title bar or border.
Flixel.window.setOpacity(0.9f);          // 0 is invisible, 1 is solid.
Flixel.window.setFloating(true);         // Stay above every other window.
```

A window without a title bar cannot be dragged or closed the usual way, so give the player another way to do both. A
window that stays on top can cover things the player needs, so make it a setting they turn on themselves.

## Transparent windows

Desktop pets, overlays, and widget-style games can draw with a see-through background. Request a transparent framebuffer
(a picture that can have see-through parts) in the config, then turn transparency on at runtime:

```java
new FlixelConfig.Builder("Desktop Pet").transparentFramebuffer(true).build();

// In create():
Flixel.window.setDecorated(false);
Flixel.window.setTransparencyActive(true); // Empty areas show the desktop behind the window.
```

With a `project.toml`, set `transparent = true` in its `[render]` table instead of using the builder.

Call `setTransparencyActive(false)` to bring back the background colors you had before. Transparent framebuffers cost a
little performance on low-end machines, so only request one when you use it.

## Shaking the window

The window itself can be shaken, just like a sprite. It is a fun surprise for a boss's entrance:

```java
FlixelTween.shake(Flixel.window, FlixelAxes.XY, 0.01f, new FlixelTweenSettings().setDuration(0.4f));
```

It only moves a real desktop window, so nothing happens on the web or on phones. For an effect that every player sees,
[shake the camera](../graphics/cameras.md#screen-effects-shake-flash-and-fade) instead.

## Common mistakes

- **Changing the window too early.** In your game's constructor there is no window yet. Use `create()` or later.
- **Using the window size to place sprites.** The window can be any size, but your world is measured in design pixels.
  Use `Flixel.getDesignWidth()` or `Flixel.getVisibleWidth()`.
- **Forgetting to save the setting.** Fullscreen and size go back to the config's values on the next start unless you
  store the player's choice with [`Flixel.save`](../data/saving.md).
- **Offering window options everywhere.** Hide them where `supports...()` returns `false`.

## Check your understanding

1. Why does `Flixel.window.setFullscreen(true)` sometimes wait until the next click in the browser?
2. You center a sprite with `Flixel.window.getWidth() / 2` and it ends up in the wrong place. What should you use?
3. You want to save the game when the player clicks the close button. Do you need to absorb close requests?

(Answers: browsers only allow fullscreen in response to player input; the design size, `Flixel.getDesignWidth()`, or
`sprite.screenCenter()`, because your world is not measured in window pixels; no, listen to
`Flixel.Signals.gameSuspended`, which also works on phones and in the browser.)

**Next:** [Platform Services](platform-services.md)
