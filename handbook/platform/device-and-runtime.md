# Device and Runtime: Platform, Memory, Battery, and Launch Options

Sometimes a game needs to know where it is running: on a phone or a desktop, with plenty of memory or very little, on a
charger or on the last few percent of its battery. This guide covers every question you can ask about the device and
about the running program, and how the game was started.

## Table of contents

1. [Two places to ask](#two-places-to-ask)
2. [Which platform am I on?](#which-platform-am-i-on)
3. [How the game was built and launched](#how-the-game-was-built-and-launched)
4. [Launch options](#launch-options)
5. [Only one copy at a time](#only-one-copy-at-a-time)
6. [How long the game has been running](#how-long-the-game-has-been-running)
7. [Java heap and garbage collection](#java-heap-and-garbage-collection)
8. [System memory](#system-memory)
9. [Battery, power saving, and heat](#battery-power-saving-and-heat)
10. [Processor](#processor)
11. [Check your understanding](#check-your-understanding)

## Two places to ask

Think of a tenant in an apartment building. Questions about the building, such as how many floors it has or whether the
power is out, go to the building manager. Questions about your own apartment, such as how full the fridge is, you answer
by looking inside. FlixelGDX splits its facts the same way:

| Ask              | About                | Examples                                                                 |
|------------------|----------------------|--------------------------------------------------------------------------|
| `Flixel.host`    | The whole device     | Platform, total memory, battery, heat, processor, screen density.        |
| `Flixel.runtime` | Your running program | Debug or release mode, Java heap, garbage collection, launch options.    |

This is why there are two memory readings: the host reports the machine's RAM, and the runtime reports how much of its
own Java heap the game has filled.

Not every platform can answer every question. An unknown fact comes back as a clear "unknown" value (such as `-1`, `0`,
`null`, or `UNKNOWN`) instead of an exception, so check for it before you rely on the answer.

For things the platform can *do*, such as showing a file dialog or sending a notification, see
[Window and Platform Services](window.md).

## Which platform am I on?

Most code should never need to ask: the whole point of the framework is that the same code works everywhere. When you
truly must (for example, to hide a "Quit" button where quitting is not allowed), ask the host:

```java
FlixelPlatform platform = Flixel.host.getPlatform();
quitButton.visible = platform == FlixelPlatform.DESKTOP;
```

The values are `DESKTOP`, `HTML5`, `ANDROID`, `IOS`, and `UNKNOWN`. `FlixelPlatform` is an open type, so a custom
backend can define its own. Prefer the `supports...()` checks when they exist: they keep working if a platform gains a
feature later.

### Describing the device

For a human-readable description of the machine (the OS and Java version on desktop, the phone model on Android, or the
browser on the web), useful in bug reports, ask the host:

```java
String device = Flixel.host.getDeviceDescription();
```

### Screen density

Two phones with the same resolution can have very different physical sizes. `Flixel.host.getDensity()` and
`Flixel.host.getPpi()` report how tightly packed the screen's pixels are, which helps you make touch controls big enough
for a thumb.

## How the game was built and launched

`Flixel.runtime` knows which mode the game runs in and what kind of build it is:

```java
FlixelRuntimeMode mode = Flixel.runtime.getMode();         // RELEASE, DEBUG, or TEST.
boolean packaged = Flixel.runtime.isRunningFromJar();
boolean inIde = Flixel.runtime.isRunningInIDE();
```

See [Getting Started](../foundations/getting-started.md#runtime-modes-release-debug-and-test) for what each mode does. For more detail
than "jar or IDE," ask for the environment:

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

### What is running the code

Java code can be run in very different ways, and `getKind()` says which one is running the game:

```java
FlixelRuntimeKind kind = Flixel.runtime.getKind();   // JVM, ART, TEAVM_JS, TEAVM_WASM, NATIVE_IMAGE, or UNKNOWN.
String javaVersion = Flixel.runtime.getJavaVersion(); // "25.0.1" on desktop, null elsewhere.
String javaVendor = Flixel.runtime.getJavaVendor();   // Null on the web.
boolean checked = Flixel.runtime.isAssertionsEnabled();
```

This is different from the environment above: a packaged JAR and an IDE launch are different environments, but both run
on the `JVM`. Like the environment, `FlixelRuntimeKind` is an open type that a custom backend can extend with
`FlixelRuntimeKind.of("MyRuntime")`.

## Launch options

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

## Only one copy at a time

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

## How long the game has been running

```java
long startedAt = Flixel.runtime.getStartTimeMillis(); // Epoch milliseconds when the program started.
long uptime = Flixel.runtime.getUptimeMillis();       // Milliseconds since then.
```

The uptime uses a steady clock, so it stays correct even if the player changes the system time. On desktop it counts
from when the Java runtime started, on Android from when the app's process started, and on the web from when the page
started loading.

## Java heap and garbage collection

Every object the game creates lives on the Java heap. The runtime reports how full it is and how hard the garbage
collector has been working, which helps track down stutters:

```java
long used = Flixel.runtime.getJavaHeap();               // Bytes in use.
long committed = Flixel.runtime.getCommittedJavaHeap(); // Bytes claimed from the system so far.
long max = Flixel.runtime.getMaxJavaHeap();             // The limit, or 0 when unknown or unlimited.
long nativeHeap = Flixel.runtime.getNativeHeap();       // Memory outside the Java heap.

long collections = Flixel.runtime.getGcCount();         // -1 when unknown.
long gcMillis = Flixel.runtime.getGcTimeMillis();       // Total so far, or -1 when unknown.
long lastGc = Flixel.runtime.getLastGcTimeMillis();     // The latest collection alone, or -1 when unknown.
```

`getGcCount()` and `getGcTimeMillis()` are running totals, so they only ever go up. To see how long a single
collection took, use `getLastGcTimeMillis()`. If several collections finish between two checks (Android only refreshes
its numbers about once per second), it reports their average.

If `getGcCount()` climbs quickly during gameplay, something is creating short-lived objects every frame;
[Optimization](../debugging/optimization.md) shows how to find and fix it. Desktop and Android report all of these; the web has no
access to its heap and reports `0` or `-1`.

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
instead (see [System memory](#system-memory)).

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

## Check your understanding

1. How do you hide the Quit button on platforms where quitting does not make sense?
2. `Flixel.host.getAvailableMemory()` reports plenty of free memory, but the game still crashed with an
   `OutOfMemoryError`. How is that possible, and which signal would have warned you?
3. `getBatteryLevel()` returns `-1`. Is the battery empty?

(Answers: check `Flixel.host.getPlatform() == FlixelPlatform.DESKTOP`; the host reports the machine's RAM, but the game
filled its own Java heap, which has a separate limit, so listen to `Flixel.runtime.onHeapNearlyFull()`; no, `-1` means
the level is unknown or there is no battery.)

**Next:** [Logging](../debugging/logging.md)
