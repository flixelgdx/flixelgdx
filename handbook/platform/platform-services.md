# Platform Services: The Host, Vibration, and Message Boxes

Games sometimes need a favor from the system they run on: copy some text, show a notification, buzz the phone, or open a
web page. This guide covers those favors, which go through `Flixel.host`, `Flixel.haptics`, and `Flixel.alert`, and
shows how to write code that still behaves well when a platform says no.

Three neighbors have guides of their own: [The Window](window.md) covers the window itself,
[Device and Runtime](device-and-runtime.md) answers questions about the machine and the running program, and the
system's open and save dialogs are in [Files](../data/files.md#letting-the-player-choose-files).

## Table of contents

1. [What the host is](#what-the-host-is)
2. [Asking before you use: the supports pattern](#asking-before-you-use-the-supports-pattern)
3. [What works where](#what-works-where)
4. [Clipboard](#clipboard)
5. [Notifications and getting attention](#notifications-and-getting-attention)
6. [Keeping the screen awake](#keeping-the-screen-awake)
7. [Opening a web page](#opening-a-web-page)
8. [Asking before the page closes](#asking-before-the-page-closes)
9. [Monitors](#monitors)
10. [Phone vibration](#phone-vibration)
11. [Message boxes](#message-boxes)
12. [Facts about the device](#facts-about-the-device)
13. [Check your understanding](#check-your-understanding)

## What the host is

Think of your game as a guest in a hotel. The guest does not fix the lights or call a taxi; they ask the front desk.
`Flixel.host` is that front desk. Each platform has a different person behind it (Windows, macOS, Linux, a browser, or
Android), but you always ask the same way.

| Service          | Ask it for                                                                                     |
|------------------|------------------------------------------------------------------------------------------------|
| `Flixel.host`    | Clipboard, notifications, web pages, monitors, file dialogs, and facts about the device        |
| `Flixel.haptics` | Phone vibration                                                                                |
| `Flixel.alert`   | Message boxes for rare, important messages                                                     |

## Asking before you use: the supports pattern

Platforms differ: a desktop computer cannot vibrate, and a browser asks the player before it shows a notification.
Instead of crashing, a favor the platform cannot do is simply ignored, and `supports...()` methods let your game hide
options that would not work:

```java
copyButton.visible = Flixel.host.supportsClipboard();
importButton.visible = Flixel.host.supportsFilePicker();
rumbleOption.visible = Flixel.haptics.isSupported();
```

Think of a universal remote control: every button exists on the remote, but some TVs ignore some buttons. Checking
`supports...()` is like greying out the buttons your TV does not have.

Prefer these checks over asking which platform you are on. When a platform gains a feature later, your game starts using
it without a change.

## What works where

| Feature                                | Desktop                  | Web                                   | Android |
|----------------------------------------|--------------------------|---------------------------------------|---------|
| Clipboard                              | Yes                      | Yes                                   | Not yet |
| Notifications                          | macOS and Linux          | After the player allows it            | Not yet |
| Getting attention                      | Flashes the taskbar entry | Flashes the tab title                 | Not yet |
| Keeping the screen awake               | Yes, from the start      | Where the browser supports it         | Not yet |
| Opening a web page                     | Yes                      | Yes                                   | Yes     |
| Asking before the page closes          | No                       | Yes                                   | No      |
| Listing monitors                       | Yes                      | Some browsers, after the player allows it | No  |
| File and folder dialogs                | Yes                      | Yes, folders in most browsers         | Yes     |
| Vibration                              | No                       | No                                    | Yes     |
| Message boxes                          | A system dialog          | A panel on the page                   | A system dialog |

"Not yet" means the call exists and is safe, but does nothing today.

## Clipboard

Copying is immediate. Pasting is **asynchronous** (the result arrives later, especially in browsers), so listen to the
`onTextPasted()` signal first, then ask:

```java
Flixel.host.copyToClipboard(levelCode);

// Once:
Flixel.host.onTextPasted().add(text -> levelCodeInput.setText(text));

// When the player presses "Paste":
Flixel.host.pasteFromClipboard();
```

Add the listener once, for example in `create()`, not every time the button is pressed. Otherwise the text arrives once
per listener.

The text can be anything the player copied last, so check it before you use it. When the clipboard holds no text, you
get either an empty string or no answer at all, depending on the platform. On the web, the browser may ask the player
for permission to read the clipboard, so paste in response to a click or key press.

## Notifications and getting attention

```java
Flixel.host.requestNotificationPermission();    // Needed on the web and some systems.
Flixel.host.sendNotification("Match found!", "Your game is ready.");

Flixel.host.requestAttention();                 // Flash the taskbar entry, bounce the dock icon, or flash the tab title.
```

Browsers only show the permission question in response to a click or key press, so ask from a button such as "Notify me
when my turn starts". On the web, `supportsNotifications()` stays `false` until the player agrees.

On desktop it returns `true` on every system, but Windows does not show notifications yet. Never rely on a notification
for something the player must know; show it inside the game too.

## Keeping the screen awake

Phones and some browsers dim and lock the screen when nobody touches it. During a cutscene or a long video, keep it
on, and remember to turn it off afterward:

```java
Flixel.host.keepScreenAwake(true);
// ... cutscene ...
Flixel.host.keepScreenAwake(false);
```

Check `Flixel.host.supportsWakeLock()` to find out whether it works on this device.

On desktop the screen stays awake from the start, so controller players are not interrupted. There, the last line lets
the screen sleep again, so leave it out if the rest of your game should keep the screen on.

## Opening a web page

```java
Flixel.host.openUrl("https://example.com/my-game/credits");
```

The page opens in the player's browser, and your game keeps running behind it. On the web, call it from a click or key
press, because browsers block pages that open on their own.

## Asking before the page closes

In a browser, one wrong key closes the tab and the game with it. `setExitConfirmation(...)` makes the browser ask first:

```java
Flixel.host.setExitConfirmation("Your run is not saved yet.");

// Later, when it is safe to leave:
Flixel.host.setExitConfirmation(null);
```

Most browsers show their own wording instead of your message. Turn it off again when there is nothing to lose, because a
question at every exit gets annoying. It does nothing on desktop, where
[the window can ignore its close button](window.md#catching-the-close-button).

## Monitors

```java
FlixelList<FlixelMonitor> monitors = Flixel.host.getMonitors();
for (int i = 0; i < monitors.getSize(); i++) {
  FlixelMonitor monitor = monitors.get(i);
  Flixel.info("{}: {}x{} at {} Hz", monitor.getName(), monitor.getWidth(), monitor.getHeight(),
      monitor.getRefreshRate());
}
```

`Flixel.host.getPrimaryMonitor()` returns the main one, and never `null`: a platform that cannot tell returns a stand-in
without a size. `getVirtualX()` and `getVirtualY()` say where a monitor sits next to the others, which is how you
[place the window](window.md#title-size-and-position) on a specific one. On desktop, `getDisplayModes()` lists the
resolutions of that monitor.

Some browsers can list more than one screen, but ask the player for permission first. Request it with
`Flixel.host.requestMonitorPermission()` from a click or key press. Without it, the list is empty.

## Phone vibration

`Flixel.haptics` vibrates the device itself (for controller rumble, see [Input](../input/input.md#rumble)):

```java
if (Flixel.haptics.isSupported()) {
  Flixel.haptics.vibrate(30);                            // 30 milliseconds: a light tap.
  Flixel.haptics.vibrate(new long[] {0, 50, 50, 50}, -1); // A pattern of waits and buzzes; -1 = do not repeat.
  Flixel.haptics.cancel();
}
```

Keep vibrations short and offer an option to turn them off.

Read a pattern in pairs: wait, buzz, wait, buzz. In the example, the phone waits 0 ms, buzzes for 50 ms, waits 50 ms,
and buzzes for 50 ms again: a double tap. Instead of `-1`, pass a position in the pattern to start over from, and the
phone keeps going until you call `cancel()`.

Create the pattern array once and keep it in a field, since a new array for every hit is garbage.

## Message boxes

`Flixel.alert` shows a native message box. It is meant for rare, important messages, such as a startup error, not for
in-game dialog:

```java
Flixel.alert.info("Welcome", "Thanks for playing the demo!");
Flixel.alert.warn("Warning", "Your save file is from a newer version of the game.");
Flixel.alert.error("Save Failed", "Could not write to disk. Check your permissions.");
```

The framework's crash handler also uses it to show uncaught errors to the player.

On desktop the game stops until the player closes the box, so do not show one in the middle of the action.

## Facts about the device

`Flixel.host` also knows things about the machine. These have their own guides:

| You want to know                                         | See                                                                     |
|----------------------------------------------------------|-------------------------------------------------------------------------|
| The platform, device name, and screen density            | [Which platform am I on?](device-and-runtime.md#which-platform-am-i-on) |
| Free memory, and when the system runs low                | [System memory](device-and-runtime.md#system-memory)                    |
| Battery, power saving, and heat                          | [Battery, power saving, and heat](device-and-runtime.md#battery-power-saving-and-heat) |
| The player's language and clock style                    | [The player's system language and clock](../data/localization.md#the-players-system-language-and-clock) |

## Check your understanding

1. Your "Paste level code" button never fills in the text box, but there are no errors. What is missing?
2. Your options menu shows a "Vibration" switch on desktop, where it does nothing. How do you hide it?
3. You ask for notification permission as soon as the web game starts, and nothing happens. Why?

(Answers: a listener on `Flixel.host.onTextPasted()`, added before calling `pasteFromClipboard()`; show it only when
`Flixel.haptics.isSupported()` returns `true`; browsers only show the question in response to a click or key press.)

**Next:** [Device and Runtime](device-and-runtime.md)
