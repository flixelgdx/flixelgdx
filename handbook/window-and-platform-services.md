# Window and Platform Services

Beyond drawing and input, games talk to the world around them: the window, the clipboard, notifications, file
pickers, phone vibration, message boxes, and facts about the device. This guide covers `Flixel.window`,
`Flixel.host`, `Flixel.haptics`, `Flixel.alert`, and `Flixel.runtime`, and how to write code that degrades gracefully
when a platform cannot do something.

## Table of contents

1. [Asking before you use: the supports pattern](#asking-before-you-use-the-supports-pattern)
2. [The window](#the-window)
3. [Fullscreen and resolution options](#fullscreen-and-resolution-options)
4. [Catching the close button](#catching-the-close-button)
5. [Transparent and borderless windows](#transparent-and-borderless-windows)
6. [Monitors](#monitors)
7. [Clipboard](#clipboard)
8. [Notifications and getting attention](#notifications-and-getting-attention)
9. [Keeping the screen awake](#keeping-the-screen-awake)
10. [Opening and saving files with the system dialog](#opening-and-saving-files-with-the-system-dialog)
11. [Opening a web page](#opening-a-web-page)
12. [Phone vibration](#phone-vibration)
13. [Message boxes](#message-boxes)
14. [Facts about the device and program](#facts-about-the-device-and-program)
15. [Which platform am I on?](#which-platform-am-i-on)
16. [Check your understanding](#check-your-understanding)

## Asking before you use: the supports pattern

Platforms differ. A browser cannot move its window; a phone has no window title; a desktop computer cannot vibrate.
Instead of crashing, unsupported calls simply do nothing, and each service has `supports...()` methods so your game
can hide options that would not work:

```java
fullscreenToggle.visible = Flixel.window.supportsFullscreen();
copyButton.visible = Flixel.host.supportsClipboard();
rumbleOption.visible = Flixel.haptics.isSupported();
```

Think of a universal remote control: every button exists on the remote, but some TVs ignore some buttons. Checking
`supports...()` is like greying out the buttons your TV does not have.

## The window

`Flixel.window` controls the game's window (on the web, the canvas and the browser tab):

```java
Flixel.window.setTitle("My Game - Level 3");
Flixel.window.setSize(1280, 720);
Flixel.window.setPosition(100, 100);
Flixel.window.setResizable(false);
Flixel.window.setDecorated(false);       // No title bar or border.
Flixel.window.setFloating(true);         // Always on top.
Flixel.window.setOpacity(0.9f);
Flixel.window.bringToForeground();

int w = Flixel.window.getWidth();
boolean focused = Flixel.window.isFocused();
```

| Feature                     | Desktop | Web                         | Android |
|-----------------------------|---------|-----------------------------|---------|
| Title                       | Yes     | The tab title               | No      |
| Size                        | Yes     | The canvas follows the page | No      |
| Position, opacity, decorations, floating | Yes | No                  | No      |
| Fullscreen                  | Yes     | Yes (after a click or key press) | Always fullscreen |

Window size and render resolution are related: see
[Graphics and Shaders](graphics-and-shaders.md#three-sizes-design-render-resolution-render-scale).

## Fullscreen and resolution options

```java
Flixel.window.setFullscreen(true);
Flixel.window.toggleFullscreen();
Flixel.window.setWindowed(1280, 720);
boolean full = Flixel.window.isFullscreen();
```

A typical options menu combines fullscreen with a resolution list from `Flixel.graphics.getDisplayModes()` and
`Flixel.graphics.setRenderResolution(w, h)`. Save the player's choice with [`Flixel.save`](saving.md) and apply it in
your first state.

On the web, browsers only allow fullscreen in response to a click, tap, or key press. If you ask at another moment, the
framework waits and enters fullscreen on the player's next input.

## Catching the close button

Sometimes you want to ask "Save before quitting?" when the player clicks the window's close button. Absorbing close
requests stops the window from closing by itself:

```java
Flixel.window.setAbsorbCloseRequests(true);

// Later, when the player confirms:
Flixel.quit();
```

Use this carefully. Players expect the close button to quit, so always provide an obvious way out, and do not trap
them in the game. Check `supportsAbsorbCloseRequests()` first. On the web, `Flixel.host.setExitConfirmation(message)`
asks the browser to show its own "Leave site?" prompt instead.

## Transparent and borderless windows

Desktop pets, overlays, and widget-style games can draw with a see-through background. Request a transparent
framebuffer in the config, then turn transparency on at runtime:

```java
new FlixelConfig.Builder("Desktop Pet").transparentFramebuffer(true).build();

// In create():
Flixel.window.setDecorated(false);
Flixel.window.setTransparencyActive(true); // Empty areas show the desktop behind the window.
```

Transparent framebuffers cost a little performance on low-end machines, so only request one when you use it.

## Monitors

```java
FlixelList<FlixelMonitor> monitors = Flixel.host.getMonitors();
FlixelMonitor primary = Flixel.host.getPrimaryMonitor();
if (primary != null) {
  Flixel.info("{}: {}x{} at {} Hz", primary.getName(), primary.getWidth(), primary.getHeight(),
      primary.getRefreshRate());
}
```

Each monitor also lists its own display modes. Browsers may need permission to see more than one screen; ask with
`Flixel.host.requestMonitorPermission()`.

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

If the clipboard is empty or holds no text, the signal is not fired.

## Notifications and getting attention

```java
Flixel.host.requestNotificationPermission();    // Needed on the web and some systems.
Flixel.host.sendNotification("Match found!", "Your game is ready.");

Flixel.host.requestAttention();                 // Flash the taskbar entry, bounce the dock icon, or flash the tab title.
```

Check `supportsNotifications()` before relying on them.

## Keeping the screen awake

Phones and some browsers dim and lock the screen when nobody touches it. During a cutscene or a long video, keep it
on, and remember to turn it off afterward:

```java
Flixel.host.keepScreenAwake(true);
// ... cutscene ...
Flixel.host.keepScreenAwake(false);
```

## Opening and saving files with the system dialog

The host can show the operating system's file dialogs, which is the right way to import and export player-made content
(levels, replays, screenshots):

```java
// Let the player pick a level file.
Flixel.host.pickFile(files -> {
  if (files.length > 0) {
    loadCustomLevel(files[0].readString());
  }
}, "json");

// Let the player save an export.
Flixel.host.saveFile(levelJson, "my-level.json", saved -> Flixel.info("Saved: {}", saved));
```

`pickFiles(...)` allows choosing several files. The extensions after the listener filter what the dialog shows. On the
web, the browser only opens a file dialog in response to a click or key press, so call these from your button
handling code. Check `supportsFilePicker()` first.

To let the player choose a whole folder, such as a mod folder or a song library, use `pickFolder(...)`:

```java
if (Flixel.host.supportsFolderPicker()) {
  Flixel.host.pickFolder(folders -> {
    if (folders.length > 0) {
      FlixelFile[] songs = folders[0].list(".ogg");
      for (int i = 0; i < songs.length; i++) {
        importSong(songs[i]);
      }
    }
  });
}
```

`list()` only returns what is directly inside the folder. Call it again on any child whose `isDirectory()` is `true`
to go deeper. The folder picker works on desktop, Android, and most browsers. Where `supportsFolderPicker()` returns
`false`, offer `pickFiles(...)` instead.

On Android and the web, the chosen folder is read-only. On Android, looking inside it can be slow, so call `list()` while
loading rather than every frame. On the web, every file in the folder is read into memory before your listener runs, so
only ask for small folders there. The browser also leaves out empty subfolders.

## Opening a web page

```java
Flixel.host.openUrl("https://example.com/my-game/credits");
```

## Phone vibration

`Flixel.haptics` vibrates the device itself (for controller rumble, see [Input](input.md#rumble)):

```java
if (Flixel.haptics.isSupported()) {
  Flixel.haptics.vibrate(30);                            // 30 milliseconds: a light tap.
  Flixel.haptics.vibrate(new long[] {0, 50, 50, 50}, -1); // A pattern of waits and buzzes; -1 = do not repeat.
  Flixel.haptics.cancel();
}
```

Keep vibrations short and offer an option to turn them off.

## Message boxes

`Flixel.alert` shows a native message box. It is meant for rare, important messages, such as a startup error, not for
in-game dialog:

```java
Flixel.alert.info("Welcome", "Thanks for playing the demo!");
Flixel.alert.warn("Warning", "Your save file is from a newer version of the game.");
Flixel.alert.error("Save Failed", "Could not write to disk. Check your permissions.");
```

The framework's crash handler also uses it to show uncaught errors to the player.

## Facts about the device and program

`Flixel.runtime` answers questions about the running program:

```java
FlixelRuntimeMode mode = Flixel.runtime.getMode();         // RELEASE, DEBUG, or TEST.
long javaHeap = Flixel.runtime.getJavaHeap();              // Bytes of Java memory in use.
long nativeHeap = Flixel.runtime.getNativeHeap();
boolean packaged = Flixel.runtime.isRunningFromJar();
boolean inIde = Flixel.runtime.isRunningInIDE();
```

It also owns the game's **main-thread queue**. Work that finishes on another thread (a network reply, a background
loader, a clipboard paste) must not touch sprites, text, or the GPU directly, because the game may be using them at
that moment. Hand it to `Flixel.runtime.queueMainThread(...)` instead, and the framework runs it on the main thread at
the start of the next frame:

```java
new Thread(() -> {
  String scores = downloadHighScores(); // Slow, so it runs on its own thread.
  Flixel.runtime.queueMainThread(() -> scoresText.setText(scores));
}).start();
```

Screen density is on the host: `Flixel.host.getDensity()` and `Flixel.host.getPpi()`, useful for sizing touch controls
on phones.

### What is running the code

Java code can be run in very different ways, and `getKind()` says which one is running the game:

```java
FlixelRuntimeKind kind = Flixel.runtime.getKind();   // JVM, ART, TEAVM_JS, TEAVM_WASM, NATIVE_IMAGE, or UNKNOWN.
String javaVersion = Flixel.runtime.getJavaVersion(); // "25.0.1" on desktop, null elsewhere.
String javaVendor = Flixel.runtime.getJavaVendor();   // Null on the web.
boolean checked = Flixel.runtime.isAssertionsEnabled();
```

This is different from the environment below: a packaged JAR and an IDE launch are different environments, but both run
on the `JVM`. Like the environment, `FlixelRuntimeKind` is an open type that a custom backend can extend with
`FlixelRuntimeKind.of("MyRuntime")`.

### How long the game has been running

```java
long startedAt = Flixel.runtime.getStartTimeMillis(); // Epoch milliseconds when the program started.
long uptime = Flixel.runtime.getUptimeMillis();       // Milliseconds since then.
```

The uptime uses a steady clock, so it stays correct even if the player changes the system time. On desktop it counts
from when the Java runtime started, on Android from when the app's process started, and on the web from when the page
started loading.

### Java heap and garbage collection

Every object the game creates lives on the Java heap. The runtime reports how full it is and how hard the garbage
collector has been working, which helps track down stutters:

```java
long used = Flixel.runtime.getJavaHeap();               // Bytes in use.
long committed = Flixel.runtime.getCommittedJavaHeap(); // Bytes claimed from the system so far.
long max = Flixel.runtime.getMaxJavaHeap();             // The limit, or 0 when unknown or unlimited.

long collections = Flixel.runtime.getGcCount();         // -1 when unknown.
long gcMillis = Flixel.runtime.getGcTimeMillis();       // Total so far, or -1 when unknown.
long lastGc = Flixel.runtime.getLastGcTimeMillis();     // The latest collection alone, or -1 when unknown.
```

`getGcCount()` and `getGcTimeMillis()` are running totals, so they only ever go up. To see how long a single
collection took, use `getLastGcTimeMillis()`. If several collections finish between two checks (Android only refreshes
its numbers about once per second), it reports their average.

If `getGcCount()` climbs quickly during gameplay, something is creating short-lived objects every frame. Desktop and
Android report all of these; the web has no access to its heap and reports `0` or `-1`.

### Before the heap runs out

When the Java heap fills up and the garbage collector cannot free enough space, the game crashes with an
`OutOfMemoryError`. `onHeapNearlyFull()` warns you first, on the main thread, so you can drop caches in time:

```java
Flixel.runtime.setHeapWarningThreshold(85);                    // Percent of the heap limit. The default is 90.
Flixel.runtime.onHeapNearlyFull().add(data -> levelCache.clear());
```

It fires once, and fires again only after the heap drops 10 points below the threshold, so a heap that hovers at the
edge does not fire it over and over. Desktop and Android watch the heap about once per second; the web cannot see its
heap, so the signal never fires there. For the whole machine running low on memory, use the host's low-memory signal
instead.

### Launch options

A desktop game gets command-line arguments, an Android game gets extras on the intent that opened it, and a web game
gets the query string at the end of its URL. `getLaunchArgs()` reads all three the same way:

```java
FlixelLaunchArgs args = Flixel.runtime.getLaunchArgs();
int level = Integer.parseInt(args.get("level", "1"));
boolean fullscreen = args.has("fullscreen");
```

| Platform | How to pass `level=3` and `fullscreen`                  |
|----------|---------------------------------------------------------|
| Desktop  | `--level=3 --fullscreen`                                |
| Android  | `adb shell am start -e level 3 -e fullscreen true ...`  |
| Web      | `index.html?level=3&fullscreen`                         |

On desktop, pass the arguments your `main` method received as the first argument of `launch(...)`. They come before
the game, so they are never mistaken for window icons:

```java
public static void main(String[] args) {
  FlixelDesktopLauncher.launch(args, new MyGame());
}
```

Desktop arguments that are not `--name` or `--name=value` (such as a file path) are positional: read them with
`getPositionalCount()` and `getPositional(index)`. On Android, the intent's data URI is the first positional argument,
and only string extras are read.

### Only one copy at a time

To stop the player from opening the game twice, ask early, before loading anything heavy, usually in a boot callback
in your `FlixelGame`'s constructor. A second copy hands its launch options to the first one and should quit:

```java
// In your game objects' constructor:
Flixel.boot.beforeStart(() -> {
  if (!Flixel.runtime.requestSingleInstance("com.example.mygame")) {
    Flixel.quit();
    return;
  }
});

Flixel.runtime.onSecondLaunch().add(args -> {
  if (args.getPositionalCount() > 0) {
    openSaveFile(args.getPositional(0)); // For example, a file the player double-clicked.
  }
});
```

Use an ID that belongs to your game, such as its package name. Only the desktop enforces this. Android already keeps one
copy open when the game's activity has `android:launchMode="singleTask"`; forward its new launches by calling
`FlixelAndroidLauncher.handleNewIntent(intent)` from the activity's `onNewIntent(...)`. A browser cannot see other tabs,
so the web always answers `true`.

## Which platform am I on?

Most code should never need to ask: the whole point of the framework is that the same code works everywhere. When you
truly must (for example, to hide a "Quit" button where quitting is not allowed), ask the host:

```java
FlixelPlatform platform = Flixel.host.getPlatform();
quitButton.visible = platform == FlixelPlatform.DESKTOP;
```

The values are `DESKTOP`, `HTML`, `ANDROID`, `IOS`, and `UNKNOWN`. `FlixelPlatform` is an open type, so a custom
backend can define its own. Prefer the `supports...()` checks when they exist: they keep working if a platform gains a
feature later.

To find out how the game was launched, ask the runtime for its environment:

```java
FlixelRuntimeEnvironment env = Flixel.runtime.getEnvironment();
boolean shipped = env == FlixelRuntimeEnvironment.BUNDLED || env == FlixelRuntimeEnvironment.NATIVE_IMAGE;
```

| Environment    | Meaning                                                                          |
|----------------|----------------------------------------------------------------------------------|
| `IDE`          | Launched from an IDE such as IntelliJ or Eclipse.                                |
| `CLASSPATH`    | Launched from loose class files, with no packaging.                              |
| `JAR`          | A runnable JAR on a Java runtime that was installed separately.                  |
| `BUNDLED`      | A JAR that ships with its own Java runtime, such as a packagr or jpackage build. |
| `NATIVE_IMAGE` | Compiled ahead of time into a native executable, such as a GraalVM native image. |
| `APK`          | An installed Android app.                                                        |
| `BROWSER`      | Running in a browser tab.                                                        |
| `UNKNOWN`      | The platform cannot tell.                                                        |

Like `FlixelPlatform`, `FlixelRuntimeEnvironment` is an open type, so a custom backend can name its own layout with
`FlixelRuntimeEnvironment.of("MyLauncher")`. Compare environments with `==`.

For a human-readable description of the machine (the OS and Java version on desktop, the phone model on Android, or the
browser on the web), useful in bug reports, ask the host too:

```java
String device = Flixel.host.getDeviceDescription();
```

## System memory

The host reports the machine's memory (RAM), which is separate from the game's own Java heap on `Flixel.runtime`:

```java
long total = Flixel.host.getTotalMemory();         // Bytes, or 0 when unknown.
long available = Flixel.host.getAvailableMemory(); // Bytes free right now, or 0 when unknown.

boolean smallDevice = total > 0 && total < 3L * 1024 * 1024 * 1024;
```

When the operating system warns that memory is running low, `onLowMemory()` fires on the main thread. Free anything
you can rebuild later, or the system may close the game to get its memory back:

```java
Flixel.host.onLowMemory().add(data -> levelCache.clear());
```

| Fact             | Desktop     | Android | Web                             |
|------------------|-------------|---------|---------------------------------|
| Total memory     | Yes         | Yes     | Chromium browsers only, rounded |
| Available memory | Yes         | Yes     | No                              |
| Low-memory alert | Rarely sent | Yes     | Never                           |

## Battery, power saving, and heat

A game can be kinder to a phone or laptop by doing less work when the battery is low, when the player has turned on
power saving, or when the device is getting hot. The host reports all three:

```java
int battery = Flixel.host.getBatteryLevel();          // 0 to 100, or -1 when unknown or there is no battery.
FlixelBatteryState state = Flixel.host.getBatteryState();

if (battery >= 0 && battery < 20 && state == FlixelBatteryState.DISCHARGING) {
  lowBatteryIcon.visible = true;
}

if (Flixel.host.isPowerSaveMode() || Flixel.host.getThermalState() == FlixelThermalState.CRITICAL) {
  rainEmitter.kill(); // Skip the optional rain effect.
}
```

The battery level is always a whole number from 0 to 100, on every platform. The values are refreshed every few
seconds, so reading them each frame costs nothing.

On the web, a computer with no battery (like most desktop PCs) is reported as a full battery on the charger, and the
browser gives no way to tell that apart from a laptop that is plugged in and fully charged. The web backend reports
`-1` and `FlixelBatteryState.UNKNOWN` for both, so your game never thinks a desktop PC is a laptop.

| Fact              | Desktop | Android                       | Web                    |
|-------------------|---------|-------------------------------|------------------------|
| Battery level     | Yes     | Yes                           | Chromium browsers only |
| Battery state     | Yes     | Yes                           | Chromium browsers only |
| Power-saving mode | No      | Yes                           | No                     |
| Thermal state     | No      | Android 10 (API 29) and newer | No                     |

## Processor

The host reports how many processor cores the machine has and what kind of processor it is:

```java
int cores = Flixel.host.getCpuCores();                      // Logical cores, or -1 when unknown.
FlixelCpuArchitecture arch = Flixel.host.getCpuArchitecture();

int workers = cores > 1 ? cores - 1 : 1;                    // Leave one core for the game loop.
```

The common architectures are `X86_64`, `X86`, `AARCH64`, `ARM`, `RISCV64`, and `UNKNOWN`. `FlixelCpuArchitecture` is an
open type like `FlixelPlatform`: a processor the framework does not know keeps its own name instead of becoming
`UNKNOWN`. Compare architectures with `==`. Browsers report the core count but never the processor, so the web always
reports `UNKNOWN` for the architecture.

## Language and clock style

The host reports the languages the player prefers, most preferred first, as language tags such as `"en-US"` or
`"pt-BR"`, and whether their clock shows 24-hour time:

```java
String language = Flixel.host.getSystemLocale();               // "en-US", or "und" when unknown.
FlixelList<String> languages = Flixel.host.getPreferredLanguages();
boolean clock24 = Flixel.host.uses24HourClock();               // 17:30 instead of 5:30 PM.
```

This is the player's system setting, not the language your game shows: that lives on `Flixel.locale` (see
[Localization](localization.md)). When the player changes their language or clock style while the game runs,
`onLocaleChanged()` fires on the main thread, after the getters already return the new values:

```java
Flixel.host.onLocaleChanged().add(data -> Flixel.locale.setLocale(Flixel.host.getSystemLocale()));
```

Desktop, Android, and the web all report the languages. Android reads the player's own 24-hour setting; the desktop and
the web use the usual clock style of the player's language.

On Android, the signal only fires if your activity tells Android it can handle a language change itself. Add `locale`
and `layoutDirection` to `android:configChanges` in your `AndroidManifest.xml`:

```xml
<activity
    android:name=".AndroidLauncher"
    android:configChanges="keyboard|keyboardHidden|navigation|orientation|screenLayout|screenSize|smallestScreenSize|locale|layoutDirection"
    ... >
```

Without them, Android closes the game's activity and starts a new one whenever the player changes their language, so the
game restarts instead of receiving `onLocaleChanged()`. (`layoutDirection` covers switching to or from a right-to-left
language such as Arabic.) A language the player picks for your app alone, in the app's settings on Android 13 and newer,
does not fire the signal, because the system language did not change.

## Check your understanding

1. Your "Paste level code" button never fills in the text box, but there are no errors. What is missing?
2. Why does `Flixel.window.setFullscreen(true)` sometimes wait until the next click in the browser?
3. How do you hide the Quit button on platforms where quitting does not make sense?

(Answers: a listener on `Flixel.host.onTextPasted()` registered before calling `pasteFromClipboard()`; browsers only
allow fullscreen in response to player input; check `Flixel.host.getPlatform() == FlixelPlatform.DESKTOP`.)

**Next:** [Logging](logging.md)
