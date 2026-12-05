# Compiling & Testing

FlixelGDX is a framework, not a standalone game, so it cannot be run by itself. To test your changes, you use the framework as a local dependency (or composite build) in a separate test project. This guide walks you through every step from a clean machine to running and testing the framework, including prerequisites, IntelliJ IDEA setup on all major platforms, and how to avoid common mistakes.

---

## Table of contents

1. [Prerequisites](#prerequisites)
2. [Getting the source](#getting-the-source)
3. [IntelliJ IDEA setup](#intellij-idea-setup)
4. [Testing with a test project](#testing-with-a-test-project)
5. [How to run unit tests](#how-to-run-unit-tests)
6. [HTML5 setup and configuration](#html5-setup-and-configuration)
7. [Setting up the Android SDK (for contributing to the Android platform)](#setting-up-the-android-sdk-for-contributing-to-the-android-platform)
8. [Troubleshooting](#troubleshooting)

---

## Prerequisites

### 1. GitHub account and Git

- **GitHub account**: If you only need to build and test locally, you can clone the repository without an account. To contribute (fork, open PRs), create a free account at [github.com](https://github.com).
- **Git**: You need Git to clone the repository and switch branches.

| Platform | How to install Git |
|----------|--------------------|
| **Windows** | Download and run the installer from [git-scm.com](https://git-scm.com/download/win). Use the default options; “Git from the command line and also from 3rd-party software” is recommended so `git` works in Command Prompt and PowerShell. |
| **macOS** | Either install Xcode Command Line Tools (`xcode-select --install`) or install via Homebrew: `brew install git`. |
| **Linux (Ubuntu / Debian)** | `sudo apt update && sudo apt install git` |
| **Linux (Fedora / RHEL)** | `sudo dnf install git` |
| **Linux (Arch)** | `sudo pacman -S git` |
| **Linux (openSUSE)** | `sudo zypper install git` |

Verify: open a new terminal and run `git --version`.

### 2. Java (JDK 25 with Eclipse Temurin)

FlixelGDX requires **Java 25** (LTS). The build uses the Gradle wrapper (Gradle 9.x), which runs on JDK 25 or newer. IntelliJ IDEA and your command line must both use JDK 25.

**Use Eclipse Temurin:** install **[Eclipse Temurin 25 (Adoptium)](https://adoptium.net/temurin/releases/?package=jdk&version=25)** - the battle-tested, open-source HotSpot JDK used across the Java game development ecosystem. It gets timely security updates through Adoptium and integrates seamlessly with Gradle toolchains.

After install, `java -version` should show **25** and mention `OpenJDK`.

#### Windows

- Download the **Windows x64** JDK 25 MSI from the [Adoptium Temurin downloads](https://adoptium.net/temurin/releases/?package=jdk&version=25) page.
- Run the installer. Enable “Set JAVA_HOME” / “Add to PATH” if offered.
- **Set JAVA_HOME (if not set by installer)**
  - **Settings -> System -> About -> Advanced system settings -> Environment Variables**.
  - **System variables -> New**: `JAVA_HOME` = Temurin install folder (e.g. `C:\Program Files\Eclipse Adoptium\jdk-25.x.x`).
  - **Path** -> **New** -> `%JAVA_HOME%\bin`.
  - Restart the terminal.
- **Verify**
  - `java -version` - should show **25**.
  - `javac -version` - **25**.

#### macOS

- **Option A (Homebrew)**
  - `brew install --cask temurin@25`
  - Point `JAVA_HOME` at the Temurin install (e.g. under `/Library/Java/JavaVirtualMachines/`).
- **Option B (installer)**
  - Download **macOS** JDK 25 from [Adoptium Temurin downloads](https://adoptium.net/temurin/releases/?package=jdk&version=25) and install the `.pkg`.
- **Verify**
  - `java -version` and `javac -version` show 25.

#### Linux

Adoptium maintains official package repositories for major distributions.

**Ubuntu / Debian:**

```bash
wget -qO- https://packages.adoptium.net/artifactory/api/gpg/key/public \
  | sudo gpg --dearmor -o /usr/share/keyrings/adoptium.gpg
echo “deb [signed-by=/usr/share/keyrings/adoptium.gpg] \
  https://packages.adoptium.net/artifactory/deb $(lsb_release -cs) main” \
  | sudo tee /etc/apt/sources.list.d/adoptium.list
sudo apt update && sudo apt install -y temurin-25-jdk
```

**Fedora / RHEL:**

```bash
sudo dnf install https://packages.adoptium.net/artifactory/rpm/fedora/$(rpm -E %fedora)/adoptium.repo
sudo dnf install -y temurin-25-jdk
```

**Arch:**

```bash
sudo pacman -S jdk25-openjdk
```

(Arch ships HotSpot OpenJDK, which is binary-compatible with Temurin.)

- **Verify**
  - `java -version`, `javac -version`, and `echo $JAVA_HOME`.

---

## Getting the source

1. **Clone the repository** (replace with the actual repo URL if you use a fork):
  ```bash
   git clone https://github.com/flixelgdx/flixelgdx.git
   cd flixelgdx
  ```
2. **If you are contributing**: Fork the repo on GitHub, then clone your fork, and add the upstream remote:
  ```bash
   git remote add upstream https://github.com/flixelgdx/flixelgdx.git
   git fetch upstream
   git checkout master
  ```
3. **Branch off `master`** for development and PRs (see [CONTRIBUTING.md](CONTRIBUTING.md)).

---

## IntelliJ IDEA setup

It's highly advised you use **IntelliJ IDEA** as your development environment. Lightweight tools (such as VS Code or Eclipse) will
struggle trying to index FlixelGDX's massive codebase.

Additionally, some of the framework's configurations are deeply integrated with IntelliJ IDEA. You will have a much better
experience contributing to FlixelGDX using IntelliJ. It was designed for a large system just like this.

### Downloading IntelliJ via the Toolbox

We recommended installing IntelliJ through the official **[JetBrains Toolbox](https://www.jetbrains.com/toolbox-app/)**. It's completely
free, doesn't require Admin privlages to install, and you can update IntelliJ (or any JetBrains IDE) with one click of a button.

#### Windows

1. Go to the [JetBrains Toolbox download page](https://www.jetbrains.com/toolbox-app/) and click **Download**. It should auto-detect Windows.
2. Run the downloaded `.exe` installer and follow the prompts. No admin privileges are required.
3. Once installed, Toolbox launches automatically and appears in your system tray.
4. In the Toolbox window, find **IntelliJ IDEA** under the **Available tools** section and click **Install**.
5. After installation completes, click **Launch** to open IntelliJ for the first time.

#### macOS

1. Go to the [JetBrains Toolbox download page](https://www.jetbrains.com/toolbox-app/) and click **Download**. It should auto-detect macOS; if not, choose **macOS (Apple Silicon)** for M-series Macs or **macOS (Intel)** for older models.
2. Open the downloaded `.dmg` file, drag the **JetBrains Toolbox** app into your **Applications** folder, then launch it from there.
3. Toolbox adds itself to your menu bar. Click the Toolbox icon, find **IntelliJ IDEA** under **Available tools**, and click **Install**.
4. Once installed, click **Launch** from the same Toolbox menu.

> [!TIP]
> On macOS, if you see a "developer cannot be verified" warning when opening the `.dmg`, go to **System Settings -> Privacy & Security** and click **Open Anyway**.

#### Linux

Choose whichever method fits your distro. All of them end with Toolbox installed and ready to install IntelliJ from its **Available tools** list.

**Option A - Universal `.tar.gz` (works on any distro)**

1. Go to the [JetBrains Toolbox download page](https://www.jetbrains.com/toolbox-app/) and click **Download**. It should auto-detect Linux and give you a `.tar.gz` archive.
2. Extract and run the binary:
   ```bash
   tar -xzf jetbrains-toolbox-*.tar.gz
   ./jetbrains-toolbox-*/jetbrains-toolbox
   ```
   Toolbox installs itself to `~/.local/share/JetBrains/Toolbox/` and registers a launcher in your application menu automatically.

**Option B - Ubuntu / Debian (snap)**

The snap package is the simplest single-command install on Ubuntu / Debian:

```bash
sudo snap install jetbrains-toolbox --classic
jetbrains-toolbox
```

**Option C - Arch (AUR)**

Install the `jetbrains-toolbox` AUR package with your AUR helper of choice:

```bash
# Using yay:
yay -S jetbrains-toolbox

# Using paru:
paru -S jetbrains-toolbox
```

Then launch it with `jetbrains-toolbox` or from your application menu.

**Option D - Fedora / RHEL (Flatpak)**

Flatpak is available by default on Fedora. Install Toolbox from Flathub:

```bash
flatpak install flathub com.jetbrains.Toolbox
flatpak run com.jetbrains.Toolbox
```

**Option E - openSUSE (Flatpak)**

openSUSE ships with Flatpak support. Enable Flathub if you have not already, then install:

```bash
flatpak remote-add --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
flatpak install flathub com.jetbrains.Toolbox
flatpak run com.jetbrains.Toolbox
```

Alternatively, the universal `.tar.gz` from Option A works on openSUSE without any extra setup.

> [!TIP]
> On some Linux desktops, the Toolbox tray icon may not appear right away. Log out and back in, or run `jetbrains-toolbox` (or the Flatpak/snap equivalent) from a terminal to relaunch it.

---

## Testing with a test project

You need a separate test project that depends on FlixelGDX.

### Creating the project

Use the [FlixelGDX plugin for IntelliJ IDEA](https://github.com/flixelgdx/flixelgdx-intellij) to create a test
project. Its **File > New > Project > FlixelGDX** wizard writes a fully wired, ready-to-run Gradle multi-module
project.

> [!IMPORTANT]
> The plugin is **not published on the JetBrains Marketplace yet**, so for now build it from its repository
> (`./gradlew buildPlugin`, see its [COMPILING.md](https://github.com/flixelgdx/flixelgdx-intellij/blob/master/COMPILING.md))
> and install the ZIP from `build/distributions/` with **Settings > Plugins > gear icon > Install Plugin from Disk...**.
> Once it is published, install it from **Settings > Plugins > Marketplace** by searching `flixelgdx`. The full steps
> are in the handbook's [Getting Started](handbook/getting-started.md#installing-the-plugin) guide.

In the wizard, pick the platforms you need to test (Desktop, Web, Android) and the language (Java or Kotlin). The
result looks like this:

```
flixel-test/
  project.toml          -- app info, window and render settings, and the platform list
  assets/               -- game assets shared across all platforms
  core/                 -- your game's shared logic (depends on flixelgdx-core)
  desktop/              -- desktop launcher (depends on flixelgdx-desktop)
  html5/                -- web launcher (depends on flixelgdx-html5)
  buildSrc/             -- shared Gradle build logic
  gradle/libs.versions.toml -- the version catalog
  settings.gradle.kts   -- applies the project plugin and lists the modules
  gradlew / gradlew.bat -- Gradle wrapper script(s)
```

Open a terminal in the new folder and verify the project boots:

```bash
./gradlew :desktop:run
```

(Use `gradlew.bat :desktop:run` on Windows, or the **Desktop** run configuration the plugin created.)

Gradle auto-downloads a matching JDK toolchain on the first build. After a brief first-time download you should see the empty game window.

The template pre-creates a `FlixelGame` subclass and a `FlixelState` in `core/src/main/java/...` so you can start adding game logic immediately. Open those files and replace the state's `create()` method with your test code.

**Platform run commands:**

| Platform    | Run command                       |
|-------------|-----------------------------------|
| **Desktop** | `./gradlew :desktop:run`          |
| **Web**     | `./gradlew :html5:run`            |
| **Android** | `./gradlew :android:installDebug` |
| **iOS**     | -                                 |

Now that you have the project downloaded, you need to actually test your local changes, rather than from Maven Central. There are two methods of doing this:

- **Method 1**: Publish the framework to your local Maven repository and pull it in via `mavenLocal()`.
- **Method 2 (recommended)**: Use a **Gradle composite build** so your test project compiles directly against the FlixelGDX source, meaning no republishing needed after every change.

### Method 1: Using `mavenLocal()`

The project targets Maven Central by default, pulling the last stable release of FlixelGDX rather than your local clone. To test your local changes:

1. In the FlixelGDX repo, publish to your local Maven repository:
   ```bash
   ./gradlew publishToMavenLocal
   ```
2. In the test project's `settings.gradle.kts`, add `mavenLocal()` to the `repositories` blocks (in `pluginManagement` and in `dependencyResolutionManagement`) before `mavenCentral()`.

> [!WARNING]
> The published artifact version is derived from your most recent git tag using `git describe`. If git is not installed or your clone has no tags, the version will be `unspecified`, and the test project will fail to resolve the dependency. Use [Method 2](#method-2-composite-build-intellij-or-any-gradle-based-ide) to avoid version concerns entirely.

> [!NOTE]
> You must re-run `publishToMavenLocal` each time you change the framework and want the test project to pick up those changes. Use [Method 2](#method-2-composite-build) to avoid this.

### Method 2: Composite build

Composite build lets the test project use your local FlixelGDX source so changes are picked up without republishing.

1. **Open your test project** in IntelliJ IDEA.
2. **Add the composite to the test project's `settings.gradle.kts`**, below the existing `rootProject.name` line:
   ```kotlin
   includeBuild("/path/to/flixelgdx")
   ```
   Replace `/path/to/flixelgdx` with the path to your FlixelGDX clone.
   - **Windows**: use forward slashes, e.g. `C:/Users/You/flixelgdx`.
   - **macOS/Linux**: e.g. `/home/you/projects/flixelgdx`.
3. **Add the same folder to the `pluginManagement` block** at the top of the same file, so the project's Gradle plugins
   (such as `org.flixelgdx.project`) also come from your clone:
   ```kotlin
   pluginManagement {
     includeBuild("/path/to/flixelgdx")
     // ... existing repositories
   }
   ```
   The dependencies in `gradle/libs.versions.toml` stay as they are; the composite build substitutes them
   automatically.
4. **Refresh Gradle** (e.g. “Reload All Gradle Projects” or run a Gradle sync). The test project will compile against your FlixelGDX source; re-run or debug the game to see framework changes immediately.

---

## How to run the code quality checks

The framework uses [jlint](https://github.com/stringdotjar/jlint) to check the rules that Spotless (formatting) and
Javadoc (HTML validity) do not cover, such as naming, modifier order, banned collections, and Javadoc completeness. The
rules live in `jlint.yml` in the root folder. Run the check for every module, including `flixelgdx-android`, from the
root folder:

```bash
./gradlew jlintCheck
```

`jlintCheck` compiles each module first, because some rules (banned APIs, deprecated APIs, and Javadoc links) look at
the compiled types. For `flixelgdx-android`, those typed rules only run when the Android module is part of the build
(`includeAndroid=true`, which needs the Android SDK); without it, jlint prints that it skipped them. CI always lints with
the Android module included. `./gradlew jlintFix` applies the safe automatic fixes. There is no baseline file, so every finding
shows up. When a finding is a deliberate choice, such as an allocation inside a loop that only runs while something
loads, suppress that one spot with a reason instead of changing the rule:

```java
// jlint:ignore hot-path-allocation -- each glyph is created once while the font loads
FlixelGlyph glyph = new FlixelGlyph();
```

CI runs `jlintCheck` on every pull request.

## How to run unit tests

Most unit tests live in a separate Gradle module, `flixelgdx-test`, which does not depend on any platform backend. The
Gradle plugins in `flixelgdx-plugins` have tests of their own. Run all of them, in every module,
with Gradle's own `test` task from the root folder:

```bash
./gradlew test
```

Always run the root task rather than one module's, such as `:flixelgdx-test:test`, so a change that breaks a test in
another module is caught. CI runs the same command on every pull request.

### Test coverage

`./gradlew test` also measures which lines of the framework the tests actually run, using
[JaCoCo](https://www.jacoco.org/jacoco/), and fails when the tests cover less than **70% of the lines** or **60% of the
branches**. A run narrowed with `--tests` skips that check, since it only runs part of the suite. Code that only
forwards to a platform backend (the `audio` package and the interfaces in `org.flixelgdx.backend`) is left out of the
numbers.

To see what is covered, open `flixelgdx-test/build/reports/jacoco/testCodeCoverageReport/html/index.html` in a browser. Green lines ran
during the tests, red lines never ran, and yellow lines are branches where only some of the paths ran (for example an
`if` that was only ever `true`). Red and yellow lines are the best places to add tests. The report covers
`flixelgdx-core`, `flixelgdx-gpu` and `flixelgdx-jvm`. CI attaches it to every run as the `coverage-report` artifact.

The minimum is a floor, not a goal. A test should check what the code promises (its Javadoc), not just run lines so
they turn green.

---

## HTML5 setup and configuration

FlixelGDX supports web builds through the **TeaVM** backend (in the `flixelgdx-html5` module). TeaVM transpiles
Java bytecode into JavaScript and WebAssembly so your game can run in a browser.

The web backend draws with **WebGPU** (through `flixelgdx-gpu` and jwebgpu's browser backend) and has **no WebGL
fallback**. To run a web game you need a browser with WebGPU: Chrome or Edge 113 or newer, Safari 26 or newer, or
Firefox 141 or newer on Windows. On some systems (for example Linux) WebGPU may still need to be switched on in the
browser's settings. The page must be served over HTTPS or from `localhost`; the dev server started by `run` uses
`localhost`. A browser without WebGPU shows a message in the page instead of the game. Shaders are WGSL.

### Run the game in the browser

Running a FlixelGDX web game in your browser is as simple as executing the `run` task:

```bash
./gradlew :html5:run
```

The output under `teavm/build/generated/teavm/` (or whatever you set as `teavm.all.outputDir`) is a self-contained folder you can serve with any HTTP server. 
Thanks to the framework's [HTML5 plugin](./flixelgdx-plugins/flixelgdx-html5-plugin), running this simple task will automatically:

- Copy `<rootProject>/assets/` to `<outputDir>/assets/` before each build.
- Generate a default `index.html` (with the correct canvas ID and script path) if you do not
  provide one in the `html5 {}` extension block (refer to the [plugin module](./flixelgdx-plugins/flixelgdx-html5-plugin) and its Javadoc for more details).
- Wires everything to `generateJavaScript`.
- Opens a local port to test the game immediately.

### Optional plugin customization

Use the `html5 {}` block to override defaults:

```gradle
html5 {
  // Title of the game (default: "My FlixelGDX Game").
  title = 'My Game Title'

  // Canvas element ID (default: "flixelgdx-canvas").
  // Must match WebApplicationConfiguration.canvasID in your launcher.
  canvasId = 'my-canvas'

  // Runtime mode baked into the page (optional; the ?flixel.mode= URL parameter overrides it).
  mode = Html5Mode.DEBUG

  // Custom favicon (optional).
  favicon = file('src/main/webapp/favicon.ico')

  // Port for the `run` dev server task (default: 8080).
  devServerPort = 8080

  // Game assets to copy (default: rootProject/assets/).
  assetsDir = file('../assets')

  // User-provided web resources directory (default: src/main/webapp/).
  // If this directory contains an index.html the auto-generation is skipped.
  webappDir = file('src/main/webapp')

  // Set to false to disable index.html auto-generation entirely (default: true).
  generateDefaultIndexHtml = true
}
```

To provide a completely custom `index.html`, place it in `src/main/webapp/index.html`. The
plugin detects it and skips generation automatically. The canvas ID in your custom HTML must
match `FlixelHtml5Launcher`'s default (`flixelgdx-canvas`) or the value you pass to
`WebApplicationConfiguration.canvasID`.

---

## Setting up the Android SDK (for contributing to the Android platform)

If you want to contribute to the **flixelgdx-android** module or run and test FlixelGDX on Android (in this repo or in a test project), you need the Android SDK and a way to run an Android app (emulator or physical device). This section covers installation, configuration, and the limitations and workarounds you may hit depending on your OS.

### The Android module is optional (no SDK required by default)

The framework repo **does not require an Android SDK** to compile. By default, the **flixelgdx-android** module is **not included** in the build, so you can clone, build core/desktop/web, and contribute without installing the SDK. Testing on Android is done in a **separate test project** (see [Testing with a test project](#testing-with-a-test-project)); that test project has its own Android app and its own SDK. Install the SDK there when you need to run on device or emulator.

To **build the Android module in this repo** (e.g. to work on Android-specific code or to publish the AAR), you must enable it in one of two ways (do **not** add this to the committed `gradle.properties`, as that would require everyone to have the SDK):

- **CI or one-off builds**: pass the property on the command line:
  ```bash
  ./gradlew -PincludeAndroid=true :flixelgdx-android:assembleRelease
  ```
- **Local development (recommended if you often work on Android)**: add a line to **local.properties** (this file is gitignored, so you never commit it):
  ```properties
  includeAndroid=true
  ```
  Then any normal `./gradlew ...` run will include the Android module. You still need the Android SDK and the setup steps below when the module is enabled.

### Requirements of the Android backend

FlixelGDX on Android renders with WebGPU (Dawn, through jwebgpu's JNI backend), which runs on Vulkan. Keep these in mind when you build or test:

- **minSdk 26** (Android 8.0) and a device with **Vulkan 1.1**. The backend's manifest declares `android.hardware.vulkan.version` 0x401000 as required, so Google Play only offers the game to devices that can run it. Emulators need a Vulkan-capable GPU configuration.
- **64-bit only**: `arm64-v8a` and `x86_64`. The 32-bit ABIs are not supported, and the backend restricts its ABI filters accordingly.
- The `jwebgpu-jni` library is an Android library (AAR) from Maven Central. When you build against a local jwebgpu checkout, jwebgpu includes it whenever FlixelGDX enables Android, so nothing extra is needed in the checkout.
- The AAR carries `libwebgpu_dawn.so`, `libjwebgpu_jni.so` and `META-INF/jwebgpu/dawn-licenses.txt`; a game picks them up through its normal dependency on `flixelgdx-android`.
- Shaders are WGSL only, the same files as on desktop. The built-in preamble and sprite shader are Java text blocks in the framework's source, so they need no resources.

### Why you need the Android SDK

- **Building the flixelgdx-android module in this repo**: after enabling it (see above), `./gradlew :flixelgdx-android:assemble` (or `assembleRelease`) requires the Android SDK and build tools.
- **Building a test project that includes an Android module**: requires the Android SDK in that project (and `sdk.dir` in that project’s `local.properties`).
- **Running on an emulator or device**: to verify behavior and debug, you need either an Android Virtual Device (AVD) or a physical Android device.

### Installing the Android SDK via Android Studio

Android Studio is the recommended way to install and manage the Android SDK. It provides the SDK, SDK Manager, AVD Manager, and emulator support in one installer, with a graphical UI for managing SDK versions.

1. Download [Android Studio](https://developer.android.com/studio) for your OS and run the installer.
2. During the setup wizard, keep the default selections - **Android SDK**, **Android SDK Platform**, and **Android Virtual Device** should all be checked.
3. Once installation completes, open Android Studio. On the welcome screen, go to **More Actions -> SDK Manager** (or once a project is open, **Settings -> Languages & Frameworks -> Android SDK**).
4. Under the **SDK Platforms** tab, make sure **Android API 36** is installed.
5. Under the **SDK Tools** tab, make sure **Android SDK Build-Tools 36** and **Android SDK Platform-Tools** are installed.
6. Note the **Android SDK Location** shown at the top of the SDK Manager window - you will need this path in the next step.

> [!TIP]
> The typical SDK location is `C:\Users\<You>\AppData\Local\Android\Sdk` on Windows, `~/Library/Android/sdk` on macOS, and `~/Android/Sdk` on Linux.

### Running on emulator or device

- **Emulator**: In Android Studio, open **Tools -> Device Manager** and create an AVD (e.g. a Pixel 9 with an API 36 system image). Start the AVD, then run your test project’s Android run configuration or `./gradlew :android:installDebug`. Enable hardware acceleration (see the platform notes below) for good performance.
- **Physical device**: Enable **Developer options** and **USB debugging** on the device (**Settings -> About phone -> tap Build number 7 times**), connect via USB, and run the same Gradle install task.

### Limitations and workarounds by platform

| Platform    | Limitations                                                                               | Workarounds                                                                                                                                                                                                                                                                                     |
|-------------|-------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Windows** | Emulator can be slow without acceleration; Hyper-V and the Android Emulator can conflict. | Use **Windows Hypervisor Platform** (enable in Windows Features) for hardware-accelerated x86/x86_64 emulator images, or use a physical device. You can still **build** the module (`./gradlew -PincludeAndroid=true :flixelgdx-android:assemble`) and contribute code without running the app. |
| **macOS**   | Apple Silicon (M-series) does not support x86 emulation well.                             | In AVD Manager, select an **ARM64** system image (labeled “Apple Silicon” or “arm64-v8a”) to run the emulator natively on M-series chips.                                                                                                                                                       |
| **Linux**   | The emulator requires KVM for hardware acceleration.                                      | Install KVM and add your user to the `kvm` group (`sudo usermod -aG kvm $USER`, then log out and back in). If you cannot run an emulator, build the module and test with a physical device or rely on CI.                                                                                       |

**Contributing without running on a device/emulator**

You can still edit and build the **flixelgdx-android** module without a device or emulator. Enable the module (add `includeAndroid=true` to `local.properties` or use `-PincludeAndroid=true`), then run `./gradlew :flixelgdx-android:assemble` to confirm it compiles. For runtime behavior, rely on a maintainer or CI that has an Android environment, or test with a physical device.

---

## Troubleshooting

### JAVA_HOME not set or wrong

- **Symptom**: Gradle or IntelliJ IDEA reports “JAVA_HOME is not set” or uses the wrong Java version.
- **Fix**: Set `JAVA_HOME` to the **JDK 25** installation directory (see [Java (JDK 25 with Eclipse Temurin)](#2-java-jdk-25-with-eclipse-temurin) for your OS). Use a **new** terminal/IntelliJ IDEA restart after changing environment variables.

### Wrong Java version

- **Symptom**: Build fails with “invalid target release” or “class file version” errors, or `java -version` is not 25.
- **Fix**:  
  - From the command line: ensure `JAVA_HOME` and `PATH` point to JDK 25; run `java -version` and `javac -version`.  
  - In IntelliJ IDEA: set the **project SDK / JRE** to JDK 25 (see [IntelliJ IDEA setup](#intellij-idea-setup)).

### Gradle wrapper not executable (Linux / macOS)

- **Symptom**: `./gradlew` fails with “Permission denied”.
- **Fix**:  
`chmod +x gradlew`  
Then run your Gradle command again.

### Path with spaces or special characters

- **Symptom**: Gradle or scripts fail when the project path contains spaces (e.g. `C:\Users\My Name\flixelgdx`).
- **Fix**: Prefer a path without spaces (e.g. `C:\dev\flixelgdx`). If you must use spaces, quote the path in scripts and in composite build: `includeBuild('C:/Users/My Name/flixelgdx') { ... }`.

### Dependency not found

- **Symptom**: The test project fails to resolve the FlixelGDX dependency.
- **Fix**:  
  - If using **Maven Local**: run `./gradlew publishToMavenLocal` in the FlixelGDX repo, and ensure the test project’s root `build.gradle` has `mavenLocal()` in `repositories`.  
  - If using **composite build**: check that `includeBuild(...)` in the test project’s `settings.gradle.kts` uses the correct **absolute** path to the FlixelGDX directory and that the module name is `:flixelgdx-core`.

### Composite build path wrong (Windows)

- **Symptom**: “Project directory does not exist” or path not found in `includeBuild`.
- **Fix**: Use an absolute path with forward slashes, e.g. `C:/Users/You/flixelgdx`, or escaped backslashes. Avoid trailing backslash.

### Testing FlixelGDX against a local jwebgpu checkout

FlixelGDX gets [jwebgpu](https://github.com/stringdotjar/jwebgpu) from Maven Central, at the version in `gradle/libs.versions.toml`, so no checkout is needed. To try an unreleased jwebgpu change, point the build at your checkout with `-Pjwebgpu.dir=/path/to/jwebgpu`, `jwebgpu.dir=/path/to/jwebgpu` in `local.properties`, or the `JWEBGPU_DIR` environment variable. Gradle then uses the checkout in place of the published jars. If the path is not a jwebgpu checkout, the build stops and says so.

### Native access warning or `IllegalCallerException` on the desktop

- **Symptom**: The desktop backend reports it may not call native code.
- **Fix**: The WebGPU backend uses Java's Foreign Function and Memory API, which must be enabled with `--enable-native-access=ALL-UNNAMED`. Gradle `run` tasks and packaged games set this for you; set it yourself when you start a game with plain `java`.

### Version mismatch (test project vs published artifact)

- **Symptom**: Test project depends on `flixelgdx-core:<flixel-version>` but the locally published version does not match.
- **Fix**: The artifact version is derived from your most recent git tag. Make sure your clone has tags fetched (`git fetch --tags`), then re-run `publishToMavenLocal`. Alternatively, use a **composite build** so the test project ignores the version and compiles against your local source directly.

### Android: SDK not found or licenses not accepted

- **Symptom**: Building or running the Android part of FlixelGDX (or a test app with Android) fails with “SDK location not found” or license errors.
- **Fix**:  
  - Set `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) to your Android SDK path.
  - Create a `local.properties` file in the root of the project and add the following:
    ```properties
    sdk.dir=/path/to/android/sdk
    ```
  - Run `sdkmanager --licenses` (or accept licenses in Android Studio) and accept the required licenses.

### Line endings (CRLF vs LF) on Windows

- **Symptom**: `./gradlew` fails with “bad interpreter” or similar (often in Git Bash or WSL).
- **Fix**: Ensure `gradlew` uses Unix line endings (LF). In Git: `git config core.autocrlf input` and re-checkout, or run `dos2unix gradlew` if available. The repo should keep `gradlew` as LF.

### IntelliJ IDEA does not pick up Gradle or JDK after install

- **Symptom**: IntelliJ is failing to link and configure the framework's build system or required JDK. 
- **Fix**: File -> Invalidate Caches / Restart; and re-import the project or “Reload All Gradle Projects”.

### Gradle daemon or port issues

- **Symptom**: “Address already in use” or daemon-related errors.
- **Fix**: Stop Gradle daemons: `./gradlew --stop`. Then run your build again. This project sets `org.gradle.daemon=false` in `gradle.properties`, so the daemon may already be disabled.

If you hit an error not listed here, open an issue with your OS, Java version (`java -version`), Gradle version (`./gradlew --version`), and the full error message so maintainers can help.
