/// The heart of FlixelGDX, and a complete beginner's tutorial for building your first game with it.
///
/// This page is written like a handbook. If you are brand new, read it from top to bottom once:
/// it walks you through setting up a project, explains the handful of ideas the whole framework is
/// built on, and then shows you how to do the everyday things almost every game needs (moving a
/// character, playing a sound, showing a score, switching screens, saving progress, and so on).
/// If you already know the basics, skip straight to the "How do I...?" cookbook near the end.
///
/// Every code example on this page uses real FlixelGDX APIs, so you can copy them into your own
/// project and adapt them.
///
/// ## Table of contents
///
/// 1. What FlixelGDX is (and the one analogy to remember)
/// 1. Setting up a project
/// 1. Your first game, step by step
/// 1. The game loop: create, update, draw
/// 1. The building blocks: basics, objects, and sprites
/// 1. The `Flixel` class: your toolbox of global services
/// 1. States and substates: organizing your game into screens
/// 1. Sprites in depth
/// 1. Animation
/// 1. Movement, physics, and collisions
/// 1. Groups and recycling
/// 1. Input: keyboard, mouse, touch, and gamepads
/// 1. Text and HUDs
/// 1. Sound and music
/// 1. Files and assets
/// 1. Cameras
/// 1. Tweens and timers
/// 1. Signals (events)
/// 1. Saving progress
/// 1. Logging and debugging
/// 1. Writing fast code: the framework's performance habits
/// 1. "How do I...?" cookbook
/// 1. Where to go next
///
/// ## 1. What FlixelGDX is (and the one analogy to remember)
///
/// FlixelGDX is a 2D game framework for Java. It handles the boring, platform-specific parts of
/// making a game (opening a window, talking to the graphics card, reading the keyboard, playing
/// audio, saving files) so you can spend your time on the fun part: the game itself. The same game
/// code runs on desktop, in a web browser, and on Android.
///
/// The easiest way to understand how a FlixelGDX game is organized is to picture a
/// **theater**:
///
/// - The **theater building** is your [FlixelGame][org.flixelgdx.FlixelGame]. There is
///   exactly one, it is open for as long as the game runs, and it owns the stage, the lights,
///   and the sound system.
/// - Each **play** performed on the stage is a [FlixelState][org.flixelgdx.FlixelState]:
///   the title screen, the main menu, level one, the game over screen. Only one play runs at a
///   time, and when it ends the stage is cleared for the next one.
/// - The **actors and props** are your objects: mostly
///   [FlixelSprite][org.flixelgdx.FlixelSprite] instances (the player, enemies, bullets,
///   backgrounds) plus text, groups, and particle emitters. You add them to the current state
///   and the state takes care of updating and drawing them.
/// - The **stage crew** is the [Flixel][org.flixelgdx.Flixel] class. It is always
///   available backstage, and you call on it whenever you need something: read input, play a
///   sound, switch to another play, log a message.
/// - The **audience's view** is a [FlixelCamera][org.flixelgdx.FlixelCamera]. It decides
///   which part of the stage is visible, and it can follow an actor, shake, zoom, or fade to
///   black.
///
/// Keep this picture in mind. Almost every question about "where does this code go?" has an
/// answer in it: global things live on the theater (`FlixelGame`) or the crew
/// (`Flixel`), and everything about a particular screen lives in its play
/// (`FlixelState`).
///
/// ## 2. Setting up a project
///
/// ### What you need
///
/// - **A Java 25 JDK.** Eclipse Temurin is the recommended distribution. You usually do not
///   even need to install it yourself: the generated project asks Gradle to download a matching
///   JDK on the first build.
/// - **An IDE** such as IntelliJ IDEA, Eclipse, or VS Code with the Java extensions. Any
///   editor that understands Gradle projects will work.
/// - **(Optional) The Android SDK**, only if you want to build for Android.
///
/// ### Creating the project
///
/// The recommended way to start is the FlixelGDX plugin for IntelliJ IDEA
/// (`https://github.com/flixelgdx/flixelgdx-intellij`). It is installed by building it from
/// source for now. Then choose File, New, Project, FlixelGDX, and fill in the game's title, company,
/// version, window size, language, and platforms.
///
/// You will get a Gradle project with several modules:
///
/// ```java
/// my-game/
///   project.toml      App info, window and render settings, and the platform list.
///   assets/           Images, sounds, fonts, and data files shared by every platform.
///   core/             Your actual game code. This is where you will spend almost all your time.
///   desktop/          A tiny launcher that starts the game in a desktop window.
///   html5/            A tiny launcher that starts the game in a web browser.
///   android/          A tiny launcher that starts the game on Android (if you chose it).
///   buildSrc/         Shared Gradle build logic used by every module.
///   gradle/libs.versions.toml   The version catalog of every library and plugin.
///   settings.gradle.kts         Applies the project plugin and lists the modules.
///   gradlew           The Gradle wrapper (gradlew.bat on Windows).
/// ```
///
/// `project.toml` is the single source of truth for the game's title, company, version,
/// window size, and platforms. The `org.flixelgdx.project` Gradle settings plugin reads it and
/// generates a `Project` class in `core`, so change the window settings in the file
/// rather than in code. Libraries and plugins live in the version catalog,
/// `gradle/libs.versions.toml`.
///
/// The important idea here is the split between `core` and the launchers. Your game is
/// written once, in `core`, and it only depends on `flixelgdx-core`. Each platform
/// module is a thin "plug" that connects that shared game to one kind of device. You almost never
/// need to edit the launchers after the first day.
///
/// ### Running the game
///
/// Open a terminal in the project folder and run one of these:
///
/// ```java
/// ./gradlew :desktop:run             Desktop window.
/// ./gradlew :html5:run               Web browser.
/// ./gradlew :android:installDebug    Android device or emulator.
/// ```
///
/// On Windows, use `gradlew.bat` instead of `./gradlew`. The first build takes a little
/// longer because Gradle downloads the JDK and the framework. After that you should see an empty
/// game window, which means everything is wired correctly.
///
/// ### The launchers
///
/// Each platform has a one-line launcher. It installs everything that platform needs (window,
/// graphics, audio, input, files, saving, logging) and then starts your game. You never start the
/// framework by hand.
///
/// ```java
/// // desktop/src/main/java/.../DesktopLauncher.java
/// public final class DesktopLauncher {
///   public static void main(String[] args) {
///     FlixelDesktopLauncher.launch(new MyGame());
///   }
///
///   private DesktopLauncher() {}
/// }
///
/// // html5/src/main/java/.../WebLauncher.java
/// public final class WebLauncher {
///   public static void main(String[] args) {
///     FlixelHtml5Launcher.launch(new MyGame());
///   }
///
///   private WebLauncher() {}
/// }
///
/// // android/src/main/java/.../GameActivity.java
/// public final class GameActivity extends Activity {
///   @Override
///   protected void onCreate(Bundle savedInstanceState) {
///     super.onCreate(savedInstanceState);
///     FlixelAndroidLauncher.launch(this, new MyGame());
///   }
/// }
/// ```
///
/// The desktop launcher can also take window icon paths, listed from smallest to largest, for
/// example `FlixelDesktopLauncher.launch(new MyGame(), "icons/icon16.png", "icons/icon32.png")`.
///
/// ### Runtime modes
///
/// A game runs in one of three modes: release (the default), debug, or test. Debug mode turns on
/// extra checks and connects the game to the remote debugger app (see section 20). Pick it without
/// rebuilding:
///
/// - Desktop: pass `-Dflixel.mode=debug` to the JVM.
/// - Web: add `?flixel.mode=debug` to the page address.
/// - Android: any debuggable build runs in debug mode.
///
/// Your code can ask which mode it is in with
/// [Flixel.isDebugMode()][org.flixelgdx.Flixel#isDebugMode()].
///
/// ## 3. Your first game, step by step
///
/// A FlixelGDX game needs exactly two classes of your own to get going: a game class and a
/// first state. Let's build a tiny game where you move a square around with the arrow keys.
///
/// ### Step 1: the game class
///
/// Subclass [FlixelGame][org.flixelgdx.FlixelGame] and hand its constructor two things: a
/// [FlixelConfig][org.flixelgdx.FlixelConfig] describing the window, and a "recipe" for the
/// first state to show. A project made by the IntelliJ IDEA plugin already has this class. The
/// window values come from `project.toml` through the generated `Project` class:
///
/// ```java
/// package com.example.mygame;
///
/// import org.flixelgdx.FlixelGame;
///
/// public class MyGame extends FlixelGame {
///
///   public MyGame() {
///     super(Project.config().build(), PlayState::new); // PlayState::new is the first state.
///   }
/// }
/// ```
///
/// `Project.config()` returns a [org.flixelgdx.FlixelConfig.Builder] that is already
/// filled in, so you can still tweak a value before building. When a project does not use
/// `project.toml`, build the config by hand with
/// [FlixelConfig.Builder][org.flixelgdx.FlixelConfig.Builder]:
///
/// ```java
/// super(
///     new FlixelConfig.Builder("My Game")
///         .company("My Studio")    // Used to pick the save folder.
///         .version("1.0.0")
///         .size(640, 360)          // The design resolution, in game pixels.
///         .framerate(60)
///         .vsync(true)
///         .build(),
///     PlayState::new);             // The first state to show.
/// ```
///
/// Two details are worth understanding right away:
///
/// - **The size is a design resolution.** You write all your positions as if the screen is
///   always 640 by 360 pixels. When the real window is bigger or smaller, the framework scales
///   the picture for you, so your coordinates never change. Ask for the design size at runtime
///   with [Flixel.getDesignWidth()][org.flixelgdx.Flixel#getDesignWidth()] and
///   [Flixel.getDesignHeight()][org.flixelgdx.Flixel#getDesignHeight()].
/// - **`PlayState::new` is a recipe, not a state.** The framework asks for a
///   `Supplier<FlixelState>`, a small function that builds a fresh state when called. This
///   way the framework decides _when_ the state is created (after the window and graphics
///   are ready), and it can rebuild the state from scratch later, for example when you call
///   [Flixel.resetState()][org.flixelgdx.Flixel#resetState()].
///
/// If you do not need a company name or version yet, there are shorter constructors:
/// `super("My Game", PlayState::new)` and `super("My Game", 640, 360, PlayState::new)`.
///
/// ### Step 2: the first state
///
/// Subclass [FlixelState][org.flixelgdx.FlixelState]. Build your scene in
/// [create()][org.flixelgdx.FlixelState#create()] and run your game logic in
/// [update(float)][org.flixelgdx.FlixelState#update(float)].
///
/// ```java
/// package com.example.mygame;
///
/// import org.flixelgdx.Flixel;
/// import org.flixelgdx.FlixelSprite;
/// import org.flixelgdx.FlixelState;
/// import org.flixelgdx.input.keyboard.FlixelKey;
/// import org.flixelgdx.color.FlixelColor;
///
/// public class PlayState extends FlixelState {
///
///   private FlixelSprite player;
///
///   @Override
///   public void create() {
///     super.create();
///
///     player = new FlixelSprite();
///     player.makeGraphic(16, 16, FlixelColor.WHITE); // A plain white square.
///     player.screenCenter();
///     add(player); // Without add(), the sprite is never updated or drawn.
///   }
///
///   @Override
///   public void update(float elapsed) {
///     super.update(elapsed); // Updates every member that was add()-ed. Do not forget it!
///
///     float speed = 200f * elapsed; // 200 pixels per second.
///     if (Flixel.keys.pressed(FlixelKey.LEFT)) {
///       player.changeX(-speed);
///     }
///     if (Flixel.keys.pressed(FlixelKey.RIGHT)) {
///       player.changeX(speed);
///     }
///     if (Flixel.keys.pressed(FlixelKey.UP)) {
///       player.changeY(-speed);
///     }
///     if (Flixel.keys.pressed(FlixelKey.DOWN)) {
///       player.changeY(speed);
///     }
///   }
/// }
/// ```
///
/// ### Step 3: run it
///
/// Make sure your launcher creates `new MyGame()` and run `./gradlew :desktop:run`.
/// You now have a white square you can move with the arrow keys. Everything else in this tutorial
/// builds on these two classes.
///
/// ### The coordinate system
///
/// The origin `(0, 0)` is the **top-left** corner of the screen. X grows to the right
/// and Y grows **downward**, the same as most 2D drawing tools. So "move up" means making Y
/// smaller, and "gravity" means a positive Y acceleration. A sprite's `(x, y)` is its own
/// top-left corner.
///
/// ## 4. The game loop: create, update, draw
///
/// A game is a loop that runs many times per second. Each pass through the loop is a
/// **frame**, and every frame does two things in order:
///
/// 1. **Update.** Read input, move things, check collisions, run timers and tweens. Your code
///    runs here, in `update(float elapsed)`.
/// 1. **Draw.** Render everything that is visible. You rarely touch this: every sprite you
///    `add()` draws itself.
///
/// Before the loop starts, the framework calls `create()` once on your state. When the
/// state is replaced, it calls `destroy()` once.
///
/// ### What is `elapsed`?
///
/// `elapsed` is the number of seconds since the previous frame. At 60 frames per second it
/// is about `0.0167`. Multiply speeds by it so the game runs at the same speed on a fast
/// computer and a slow one. Think of it like the difference between "walk 3 steps per frame" (the
/// walker goes faster on a faster machine) and "walk 180 steps per second" (always the same pace).
///
/// ```java
/// // Bad: moves 5 pixels per frame, so speed depends on the frame rate.
/// player.changeX(5f);
///
/// // Good: moves 300 pixels per second, no matter the frame rate.
/// player.changeX(300f * elapsed);
/// ```
///
/// You can also read the current frame's elapsed time anywhere with
/// [Flixel.getElapsed()][org.flixelgdx.Flixel#getElapsed()]. Built-in movement (velocity and
/// acceleration, see section 10) already uses it for you.
///
/// ### Slow motion and pausing
///
/// - [Flixel.timeScale][org.flixelgdx.Flixel#timeScale] scales the time that timers see.
///   Set it to `0.5f` for half-speed timers.
/// - [Flixel.autoPause][org.flixelgdx.Flixel#autoPause] (on by default) pauses updates
///   and audio when the window loses focus, and resumes them when it comes back. Set it to
///   `false` to keep the game running in the background.
///
/// ### Always call `super`
///
/// When you override `create()`, `update(float)`, `draw(...)`, or
/// `destroy()`, call the `super` version too. The parent class does real work in each
/// of them: `FlixelState.update(...)` updates every member, `FlixelSprite.update(...)`
/// moves the sprite and advances its animation, and `destroy()` releases memory. Forgetting
/// `super.update(elapsed)` is the number one reason a beginner's sprites "stop moving."
///
/// ## 5. The building blocks: basics, objects, and sprites
///
/// Nearly everything you put on screen comes from a small family of classes. Each one adds a
/// layer on top of the previous one, like Russian nesting dolls:
///
/// - [FlixelBasic][org.flixelgdx.FlixelBasic]: the smallest doll. It can be updated and
///   drawn, and it carries four on/off flags (below). It has no position. Use it directly for
///   invisible "manager" objects that need to tick every frame.
/// - [FlixelObject][org.flixelgdx.FlixelObject]: adds a position, a size (its hitbox),
///   an angle, and built-in physics: velocity, acceleration, drag, and collisions. It still has
///   no picture. Use it for invisible trigger zones and walls.
/// - [FlixelSprite][org.flixelgdx.FlixelSprite]: adds a picture: an image, animations,
///   scale, color tint, transparency, flipping, and blend modes. This is the class you will use
///   the most by far.
///
/// Other visual classes build on top of `FlixelSprite`:
/// [FlixelText][org.flixelgdx.text.FlixelText] (text),
/// [FlixelSpriteGroup][org.flixelgdx.group.FlixelSpriteGroup] (several sprites moved as one),
/// and [FlixelParticle][org.flixelgdx.particle.FlixelParticle] (particles). Because they are
/// all sprites, everything you learn about sprites also works for them.
///
/// ### The four lifecycle flags
///
/// Every `FlixelBasic` has four public flags that control what the framework does with it
/// each frame:
///
/// - `active` - when `false`, `update(...)` is skipped (the object freezes in
///   place but is still drawn).
/// - `visible` - when `false`, `draw(...)` is skipped (the object is
///   invisible but keeps updating).
/// - `alive` - a gameplay flag meaning "this thing has not been defeated." It is what
///   `kill()` and `revive()` flip.
/// - `exists` - when `false`, the object is neither updated nor drawn. It is
///   effectively switched off but kept in memory for reuse.
///
/// ### kill(), revive(), and destroy()
///
/// These three methods sound similar but mean very different things:
///
/// - [kill()][org.flixelgdx.FlixelBasic#kill()] switches an object off
///   (`alive = false`, `exists = false`) **without** freeing it. It is like
///   putting a toy back in the toy box: it is out of the game, but you can take it out again
///   later.
/// - [revive()][org.flixelgdx.FlixelBasic#revive()] takes it back out of the toy box.
/// - [destroy()][org.flixelgdx.FlixelBasic#destroy()] throws the toy away for good and
///   releases its memory. Never use an object after destroying it.
///
/// The golden rule: for things that come and go often (bullets, enemies, coins, particles),
/// **kill and revive** instead of creating and destroying. Section 11 shows the recycling
/// pattern that makes this easy. You rarely need to call `destroy()` yourself, because a
/// state destroys all of its members when it is replaced.
///
/// ## 6. The `Flixel` class: your toolbox of global services
///
/// [Flixel][org.flixelgdx.Flixel] is a static class: you never create it, you just use its
/// fields and methods from anywhere. It is the "stage crew" from the theater analogy. These are
/// the members you will use the most:
///
/// - [Flixel.switchState(...)][org.flixelgdx.Flixel#switchState(java.util.function.Supplier)]
///   - move to another state (screen).
/// - [Flixel.keys][org.flixelgdx.Flixel#keys]: the keyboard.
/// - [Flixel.mouse][org.flixelgdx.Flixel#mouse]: the mouse.
/// - [Flixel.touches][org.flixelgdx.Flixel#touches]: touch screens.
/// - [Flixel.gamepads][org.flixelgdx.Flixel#gamepads]: controllers.
/// - [Flixel.sound][org.flixelgdx.Flixel#sound]: sound effects and music.
/// - [Flixel.files][org.flixelgdx.Flixel#files]: open files from the assets folder and
///   other locations.
/// - [Flixel.assets][org.flixelgdx.Flixel#assets]: preload and cache images, sounds, and
///   data.
/// - [Flixel.cameras][org.flixelgdx.Flixel#cameras]: the list of active cameras.
/// - [Flixel.save][org.flixelgdx.Flixel#save] - a ready-to-use save file.
/// - [Flixel.locale][org.flixelgdx.Flixel#locale]: translated text for the player's language.
/// - [Flixel.random][org.flixelgdx.Flixel#random]: random numbers, booleans, and
///   picks.
/// - [Flixel.log][org.flixelgdx.Flixel#log], plus the shortcuts
///   `Flixel.info(...)`, `Flixel.warn(...)`, `Flixel.error(...)`, and
///   `Flixel.debug(...)`: logging.
/// - [Flixel.debug][org.flixelgdx.Flixel#debug]: watches and console commands for the
///   remote debugger.
/// - [Flixel.window][org.flixelgdx.Flixel#window]: the game window (title, fullscreen,
///   and so on).
/// - [Flixel.Signals][org.flixelgdx.Flixel.Signals]: global events such as "a state is
///   about to switch" or "the game is being suspended."
/// - [Flixel.collide(...)][org.flixelgdx.Flixel#collide(org.flixelgdx.FlixelBasic,org.flixelgdx.FlixelBasic)] and
///   [Flixel.overlap(...)][org.flixelgdx.Flixel#overlap(org.flixelgdx.FlixelBasic,org.flixelgdx.FlixelBasic)] - collision checks.
/// - [Flixel.quit()][org.flixelgdx.Flixel#quit()] - close the game.
///
/// Three things to know about these services:
///
/// - **They are ready once your first state is created.** Use them from `create()`,
///   `update(...)`, and later. Do not use them in a static initializer or in your
///   `FlixelGame` constructor, because the platform has not installed them yet.
/// - **They are replaceable.** Each service is an interface with a platform implementation
///   behind it, so advanced users can swap in their own logger, save handler, or asset
///   manager without forking the framework.
/// - **Use them from the main thread.** Unless a method's documentation says otherwise,
///   call framework APIs from your game code (your state's methods), not from your own
///   background threads.
///
/// ## 7. States and substates: organizing your game into screens
///
/// ### Switching states
///
/// Each screen of your game should be its own `FlixelState` subclass: `TitleState`,
/// `MenuState`, `PlayState`, `GameOverState`. Move between them with
/// `Flixel.switchState(...)`, passing a recipe for the next state:
///
/// ```java
/// if (Flixel.keys.justPressed(FlixelKey.ENTER)) {
///   Flixel.switchState(PlayState::new);
/// }
///
/// // A state that needs data can use a lambda instead.
/// Flixel.switchState(() -> new GameOverState(score));
/// ```
///
/// When you switch, the old state and everything you `add()`-ed to it is destroyed, active
/// tweens and timers are cleared, and the new state's `create()` runs. That makes a state the
/// natural "unit of cleanup": if something only matters on one screen, put it in that state and you
/// never have to remember to delete it. To restart the current state from scratch (for example,
/// after the player dies), call [Flixel.resetState()][org.flixelgdx.Flixel#resetState()].
///
/// Carry data between states through constructor arguments (as above), through a field on your
/// game class, or through `Flixel.save` if it must survive a restart.
///
/// ### Background color
///
/// Set the color behind everything with
/// [setBgColor(...)][org.flixelgdx.FlixelState#setBgColor(org.flixelgdx.color.FlixelColor)] in
/// your state's `create()`:
///
/// ```java
/// setBgColor(new FlixelColor(0.1f, 0.1f, 0.2f, 1f)); // A dark blue night sky.
/// ```
///
/// ### Substates: pause menus and pop-ups
///
/// A [FlixelSubState][org.flixelgdx.FlixelSubState] is a smaller state that opens
/// _on top of_ the current one without replacing it. It is perfect for pause menus,
/// dialog boxes, and inventories. Think of it like a sheet of glass held in front of the stage: the
/// play behind it is still there and still visible, but it is frozen until you take the glass
/// away.
///
/// ```java
/// public class PauseSubState extends FlixelSubState {
///
///   public PauseSubState() {
///     super(new FlixelColor(0f, 0f, 0f, 0.5f)); // Dim the game behind it by 50%.
///   }
///
///   @Override
///   public void create() {
///     super.create();
///     FlixelText label = new FlixelText(0f, 0f, 0f, "PAUSED", 32);
///     label.screenCenter();
///     add(label);
///   }
///
///   @Override
///   public void update(float elapsed) {
///     super.update(elapsed);
///     if (Flixel.keys.justPressed(FlixelKey.ESCAPE)) {
///       close(); // Go back to the game.
///     }
///   }
/// }
///
/// // In PlayState.update(...):
/// if (Flixel.keys.justPressed(FlixelKey.ESCAPE)) {
///   openSubState(new PauseSubState());
/// }
/// ```
///
/// While a substate is open, the parent state keeps drawing but stops updating. Change that with
/// the parent's [persistentDraw][org.flixelgdx.FlixelState#persistentDraw] and
/// [persistentUpdate][org.flixelgdx.FlixelState#persistentUpdate] flags. Substates can open
/// their own substates too, which is handy for "Are you sure you want to quit?" prompts on top of
/// a pause menu.
///
/// ### Focus and window events
///
/// States can react to the window losing or regaining focus by overriding
/// [onFocusLost()][org.flixelgdx.FlixelState#onFocusLost()] and
/// [onFocusGained()][org.flixelgdx.FlixelState#onFocusGained()]. A common use is opening the
/// pause menu automatically when the player tabs out.
///
/// ## 8. Sprites in depth
///
/// ### Giving a sprite a picture
///
/// ```java
/// // From an image in the assets folder.
/// FlixelSprite player = new FlixelSprite(100f, 50f);
/// player.loadGraphic(Flixel.files.internal("images/player.png"));
///
/// // Or in one line, through the constructor.
/// FlixelSprite tree = new FlixelSprite(300f, 80f, Flixel.files.internal("images/tree.png"));
///
/// // A solid colored rectangle, great for prototypes, walls, and fade overlays.
/// FlixelSprite floor = new FlixelSprite(0f, 340f);
/// floor.makeGraphic(640, 20, FlixelColor.GRAY);
/// ```
///
/// `loadGraphic(...)` resizes the sprite (and its hitbox) to match the image. To cut an
/// image into equally sized frames for animation, pass the frame size:
/// `loadGraphic(file, 32, 32)`.
///
/// ### Position, size, and movement helpers
///
/// ```java
/// player.setPosition(120f, 200f);
/// player.setX(10f);
/// player.changeX(5f);          // Move 5 pixels to the right.
/// player.screenCenter();       // Center on the screen on both axes.
/// player.screenCenter(FlixelAxes.X); // Center horizontally only.
/// float centerX = player.getMidpointX();
/// ```
///
/// ### Looks: scale, rotation, color, alpha, and flipping
///
/// ```java
/// player.setScale(2f);                       // Twice as big, grown around the origin (hitbox unchanged).
/// player.updateHitbox();                     // Make the hitbox match the new size and line up with it.
/// player.setGraphicSize(64, 64);             // Stretch to an exact pixel size.
/// player.setAngle(45f);                      // Rotate 45 degrees clockwise.
/// player.setOrigin(0f, 0f);                  // Rotate and scale around the top-left corner instead of the center.
/// player.setAlpha(0.5f);                     // Half transparent.
/// player.setColor(FlixelColor.RED);          // Tint red.
/// player.setFlipX(true);                     // Mirror horizontally.
/// player.setFacing(FlixelDirectionFlags.LEFT); // Face left (flips automatically).
/// player.setBlendMode(FlixelBlendMode.ADD);  // Glowing, additive blending.
/// player.setAntialiasing(false);             // Crisp pixels for pixel art.
/// ```
///
/// A key idea: **the hitbox and the picture are separate.** The hitbox
/// (`getX()`, `getY()`, `getWidth()`, `getHeight()`) is what collisions use.
/// The picture can be scaled, rotated, or shifted with
/// [setOffset(...)][org.flixelgdx.FlixelSprite#setOffset(float,float)] without moving the
/// hitbox. This is how you give a character a hitbox smaller than its drawing (for example, so
/// that its hair does not bump into ceilings):
///
/// ```java
/// player.loadGraphic(Flixel.files.internal("images/player.png")); // A 32 by 48 image.
/// player.setSize(20f, 40f);   // A slimmer hitbox.
/// player.setOffset(6f, 8f);   // Shift the picture so it lines up with the hitbox.
/// ```
///
/// ### Draw order
///
/// Objects are drawn in the order you `add()` them: the first added is at the back, the
/// last added is in front. Add the background first and the HUD last. If you need to reorder later,
/// groups have helpers such as `bringToFront(...)` and `sendToBack(...)`.
///
/// ## 9. Animation
///
/// A sprite's [animation][org.flixelgdx.FlixelSprite#animation] controller plays named
/// clips. It is created on demand, so call
/// [ensureAnimation()][org.flixelgdx.FlixelSprite#ensureAnimation()] once before you use it.
///
/// ### From a grid spritesheet
///
/// If your frames are laid out on a grid of equally sized cells, load the sheet with a frame size
/// and list the frame indices for each clip. Indices count from the top-left cell, left to right,
/// then top to bottom.
///
/// ```java
/// player.loadGraphic(Flixel.files.internal("images/hero.png"), 32, 32);
/// player.ensureAnimation();
/// player.animation.add("idle", new int[] {0, 1}, 4);         // 4 frames per second.
/// player.animation.add("walk", new int[] {2, 3, 4, 5}, 10);  // 10 frames per second.
/// player.animation.play("idle", true); // true = loop.
///
/// // Later, in update(...):
/// player.animation.play(moving ? "walk" : "idle", true);
/// ```
///
/// Calling `play(...)` with the clip that is already playing does nothing, so it is safe
/// to call every frame. Pass `forceRestart = true` through
/// `play(name, loop, true)` to restart a clip from its first frame.
///
/// ### From a Sparrow atlas
///
/// A Sparrow atlas is a packed PNG plus an XML file naming every frame. Pass the shared base path
/// without an extension, then build clips from frame name prefixes:
///
/// ```java
/// FlixelSprite hero = new FlixelSprite();
/// hero.ensureAnimation().addSparrowFrames(Flixel.files.internal("images/hero"));
/// hero.animation.addByPrefix("idle", "Hero Idle", 24, true);
/// hero.animation.addByPrefix("jump", "Hero Jump", 24, false);
/// hero.animation.play("idle");
/// ```
///
/// For Adobe Animate rigs and animation state machines, see the
/// [animation][org.flixelgdx.animation] package.
///
/// ## 10. Movement, physics, and collisions
///
/// ### Built-in motion
///
/// Instead of moving objects by hand every frame, you can describe _how_ they move and
/// let the framework do the math. Every `FlixelObject` has:
///
/// - **Velocity**: speed in pixels per second. The object moves by itself.
/// - **Acceleration**: change in velocity per second. Gravity is just a constant downward
///   acceleration.
/// - **Drag**: slows the object down when it is not accelerating, like friction.
/// - **Max velocity** - a speed limit.
///
/// A simple platformer character, using all four:
///
/// ```java
/// // In create():
/// player.setAcceleration(0f, 900f);   // Gravity pulls down (positive Y is down).
/// player.setMaxVelocity(200f, 600f);  // Horizontal and falling speed limits.
/// player.setDrag(800f, 0f);           // Stop quickly when no key is held.
///
/// // In update(...), before super.update(elapsed):
/// player.setAccelerationX(0f);
/// if (Flixel.keys.pressed(FlixelKey.LEFT)) {
///   player.setAccelerationX(-1000f);
/// } else if (Flixel.keys.pressed(FlixelKey.RIGHT)) {
///   player.setAccelerationX(1000f);
/// }
/// if (Flixel.keys.justPressed(FlixelKey.SPACE) && player.isTouching(FlixelDirectionFlags.FLOOR)) {
///   player.setVelocityY(-350f); // Jump: a quick upward push.
/// }
/// ```
///
/// There are rotation equivalents too: `setAngularVelocity(...)`,
/// `setAngularAcceleration(...)`, and `setAngularDrag(...)`. Turn built-in motion off
/// for one object with `setMoves(false)`.
///
/// ### Collisions
///
/// There are two kinds of collision checks, and choosing the right one matters:
///
/// - `Flixel.overlap(a, b)` only **asks** whether things touch. Nothing is moved. Use it
///   for pickups, damage zones, and triggers.
/// - `Flixel.collide(a, b)` touches **and pushes apart**. Use it for solid things such
///   as walls, floors, and crates.
///
/// Either argument can be a single object or a whole group, so one call can check the player
/// against every wall at once. Both return `true` if anything touched, and both accept an
/// optional callback that runs once for every touching pair:
///
/// ```java
/// // Walls and floors: push the player out.
/// Flixel.collide(player, walls);
///
/// // Coins: just detect it, then react.
/// Flixel.overlap(player, coins, (p, coin) -> {
///   coin.kill();
///   score++;
/// }, null);
/// ```
///
/// Some settings change how collisions resolve:
///
/// - `setImmovable(true)` - the object never gets pushed. Floors and moving platforms
///   should be immovable.
/// - `setAllowCollisions(FlixelDirectionFlags.UP)` - only collide on certain sides, which
///   is how you make a one-way platform you can jump up through.
/// - `setElasticity(0.8f)` - bounciness, from `0` (no bounce) to `1`.
/// - `setMass(...)` - heavier objects push lighter ones more.
///
/// After a collision, [isTouching(...)][org.flixelgdx.FlixelObject#isTouching(int)] tells you
/// which sides are touching something this frame, and
/// [justTouched(...)][org.flixelgdx.FlixelObject#justTouched(int)] tells you if that contact
/// just started (good for landing sounds). Use the constants in
/// [FlixelDirectionFlags][org.flixelgdx.physics.FlixelDirectionFlags], such as `FLOOR`,
/// `CEILING`, `LEFT`, `RIGHT`, and `ANY`.
///
/// Collision callbacks are lambdas. If you check collisions every frame, store the lambda in a
/// field once instead of writing it inline, so a new one is not created each frame (see section
/// 21).
///
/// ## 11. Groups and recycling
///
/// ### Why groups?
///
/// A group is a container of objects that is itself an object. Adding a group to a state updates
/// and draws every member. Groups let you treat many things as one: collide the player against
/// "all walls" in one call, kill "all enemies" when a level ends, or put "all bullets" on one layer.
/// A `FlixelState` is itself a group, which is why `add(...)` works in it.
///
/// There are three group types, from simplest to fanciest:
///
/// - [FlixelGroup][org.flixelgdx.group.FlixelGroup]: just an organized list. You drive it
///   yourself.
/// - [FlixelBasicGroup][org.flixelgdx.group.FlixelBasicGroup] - a list of game objects that
///   updates and draws its members. This is the everyday choice.
/// - [FlixelSpriteGroup][org.flixelgdx.group.FlixelSpriteGroup] - a group that is also a
///   sprite: moving, fading, or scaling the group moves, fades, or scales every child. Use it for
///   things built from several pieces, such as a character with a separate hat.
///
/// ### Recycling: the toy box pattern
///
/// Creating a brand new object every time the player fires a bullet is slow and fills memory
/// with garbage that the computer then has to clean up, which can cause small stutters. Instead,
/// keep a group of bullets and **recycle** them: when a bullet leaves the screen, `kill()`
/// it, and when you need a new one, ask the group for a dead one to revive. A new bullet is only
/// created when no dead one is available.
///
/// ```java
/// public class Bullet extends FlixelSprite {
///
///   public Bullet() {
///     makeGraphic(4, 4, FlixelColor.YELLOW);
///   }
///
///   @Override
///   public void update(float elapsed) {
///     super.update(elapsed);
///     if (getY() < 0 - getHeight()) {
///       kill(); // Off the top of the screen: back in the toy box.
///     }
///   }
/// }
///
/// // In PlayState:
/// private FlixelBasicGroup<Bullet> bullets;
///
/// @Override
/// public void create() {
///   super.create();
///   // Up to 32 bullets. The group calls createMemberForRecycle() when it needs a new one.
///   bullets = new FlixelBasicGroup<>(Bullet[]::new, 32) {
///     @Override
///     protected Bullet createMemberForRecycle() {
///       return new Bullet();
///     }
///   };
///   add(bullets);
/// }
///
/// private void shoot() {
///   Bullet bullet = bullets.recycle(); // A revived old bullet, a new one, or null when full.
///   if (bullet != null) {
///     bullet.setPosition(player.getMidpointX(), player.getY());
///     bullet.setVelocity(0f, -500f);
///   }
/// }
/// ```
///
/// Remember that `recycle()` hands back an _old_ object, so always reset everything
/// that might still hold an old value (position, velocity, health, animation) right after you get
/// it. [reset(x, y)][org.flixelgdx.FlixelObject#reset(float,float)] is a convenient way to
/// revive an object and move it in one call.
///
/// Removing a member with `remove(...)` only takes it out of the group; it does not destroy
/// it. Destroying a group destroys all of its members.
///
/// ### Particles
///
/// For sparks, smoke, dust, and confetti, use a
/// [FlixelEmitter][org.flixelgdx.particle.FlixelEmitter]. It is a specialized recycling group
/// that launches many short-lived particles with random ranges of speed, angle, color, and so on,
/// without creating any objects while the game runs:
///
/// ```java
/// FlixelEmitter<FlixelParticle> sparks = new FlixelEmitter<>(64, FlixelParticle::new);
/// sparks.loadGraphic(Flixel.files.internal("images/spark.png"));
/// sparks.speed.set(100f, 250f);
/// sparks.acceleration.set(0f, 400f); // Gravity.
/// add(sparks);
///
/// // When something explodes:
/// sparks.setPosition(enemy.getMidpointX(), enemy.getMidpointY());
/// sparks.start(true, 0f, 20); // Burst 20 sparks at once.
/// ```
///
/// ## 12. Input: keyboard, mouse, touch, and gamepads
///
/// Input in FlixelGDX is **polled**: instead of waiting for events, you ask "what is the state
/// of this key right now?" inside `update(...)`. Every device answers the same three
/// questions:
///
/// - `pressed(...)` - is it held down this frame? Use it for continuous actions like
///   walking.
/// - `justPressed(...)` - did it go down this exact frame? Use it for one-shot actions
///   like jumping, shooting, or confirming a menu choice.
/// - `justReleased(...)` - did it come up this exact frame? Use it for charge-up
///   attacks.
///
/// ### Keyboard
///
/// ```java
/// if (Flixel.keys.pressed(FlixelKey.D)) {
///   player.changeX(150f * elapsed);
/// }
/// if (Flixel.keys.justPressed(FlixelKey.SPACE)) {
///   jump();
/// }
/// // Check several keys at once (no array is created for up to six keys).
/// if (Flixel.keys.anyJustPressed(FlixelKey.ENTER, FlixelKey.Z, FlixelKey.SPACE)) {
///   confirm();
/// }
/// ```
///
/// Key codes live in [FlixelKey][org.flixelgdx.input.keyboard.FlixelKey].
/// `FlixelKey.ANY` matches any key, which is handy for "press any key to start."
///
/// ### Mouse
///
/// ```java
/// if (Flixel.mouse.justPressed(FlixelMouseButton.LEFT)) {
///   // Where in the game world was the click? (This accounts for camera scroll and zoom.)
///   spawnAt(Flixel.mouse.getWorldX(), Flixel.mouse.getWorldY());
/// }
/// if (Flixel.mouse.overlap(playButton) && Flixel.mouse.justPressed(FlixelMouseButton.LEFT)) {
///   Flixel.switchState(PlayState::new);
/// }
/// float wheel = Flixel.mouse.getScrollDeltaY();
/// ```
///
/// Use the **world** position for things in the level and the **screen** position
/// (`getScreenX()`, `getScreenY()`) for HUD elements that do not scroll.
///
/// ### Touchscreens
///
/// Touch input is switched on automatically on Android. On desktop and the web it starts switched
/// off; turn it on with `Flixel.touches.setEnabled(true)` if your game supports touchscreen
/// monitors or phone browsers.
///
/// ```java
/// if (Flixel.touches.anyJustPressed()) {
///   jump();
/// }
/// // Was the left half of the screen just tapped?
/// if (Flixel.touches.justTouchedScreen(0f, 0f, Flixel.getDesignWidth() / 2f, Flixel.getDesignHeight())) {
///   moveLeft();
/// }
/// ```
///
/// ### Gamepads
///
/// ```java
/// if (Flixel.gamepads.anyJustPressed(FlixelGamepadButton.A)) {
///   jump();
/// }
/// FlixelGamepadDevice pad = Flixel.gamepads.getFirstActiveGamepad();
/// if (pad != null) {
///   player.setVelocityX(pad.getXAxis() * 200f);
/// }
/// ```
///
/// ### Actions: one control scheme for every device
///
/// Checking the keyboard, the gamepad, and touch separately for every action gets repetitive. The
/// [action][org.flixelgdx.input.action] package lets you define named actions such as "jump"
/// or "move" once, bind them to any number of keys, buttons, and sticks, and then ask only about the
/// action. It also makes rebindable controls much easier to build.
///
/// ## 13. Text and HUDs
///
/// [FlixelText][org.flixelgdx.text.FlixelText] draws text. It is a sprite, so you can move,
/// tint, fade, scale, and tween it like any other sprite.
///
/// ```java
/// // x, y, field width (0 = grow to fit), text, size in pixels.
/// FlixelText title = new FlixelText(0f, 40f, 0f, "My Awesome Game", 32);
/// title.setFormat(32, FlixelColor.YELLOW);
/// title.setBorderStyle(FlixelText.BorderStyle.OUTLINE, FlixelColor.BLACK);
/// title.screenCenter(FlixelAxes.X);
/// add(title);
///
/// // A fixed-width, word-wrapped paragraph.
/// FlixelText dialog = new FlixelText(20f, 280f, 600f, "Welcome, traveler!", 16);
/// dialog.setWordWrap(true);
/// add(dialog);
/// ```
///
/// For custom fonts, point `setFont(...)` at a `.ttf` or `.otf` file in your
/// assets, or register fonts once in [FlixelFontRegistry][org.flixelgdx.text.FlixelFontRegistry]
/// and select them by id.
///
/// ### Text that changes every frame
///
/// Building a new `String` like `"Score: " + score` every frame creates garbage. For
/// a score, timer, or FPS counter, keep one reusable
/// [FlixelString][org.flixelgdx.util.FlixelString] and write numbers into it:
///
/// ```java
/// private final FlixelString scoreBuffer = new FlixelString();
/// private FlixelText scoreText;
///
/// // In update(...):
/// scoreBuffer.set("Score: ").concat(score);
/// scoreText.setText(scoreBuffer); // No new String is created.
/// ```
///
/// To keep the HUD still while the world camera scrolls, give it its own camera (see section 16).
/// For bars such as health and loading progress, see
/// [FlixelBar][org.flixelgdx.util.FlixelBar].
///
/// ## 14. Sound and music
///
/// ```java
/// // A one-shot sound effect.
/// Flixel.sound.play(Flixel.files.internal("sounds/jump.ogg"));
///
/// // Quieter, at 50% volume.
/// Flixel.sound.play(Flixel.files.internal("sounds/coin.ogg"), 0.5f);
///
/// // Background music, looping. Only one music track plays at a time.
/// Flixel.sound.playMusic(Flixel.files.internal("music/theme.ogg"), 0.8f, true);
///
/// // Fade the music out over one second.
/// Flixel.sound.getMusic().fadeOut(1f);
///
/// // Overall volume for everything.
/// Flixel.sound.setMasterVolume(0.7f);
/// ```
///
/// `play(...)` returns a [FlixelSound][org.flixelgdx.audio.FlixelSound] you can keep
/// to control it later: `pause()`, `resume()`, `stop()`, `setVolume(...)`,
/// `setPitch(...)`, `setPan(...)`, `fadeIn(...)`, and an `onComplete` signal
/// that fires when it finishes. Sound groups ([FlixelSoundGroup][org.flixelgdx.audio.FlixelSoundGroup]) let you control volumes by category, so you can offer separate "music" and
/// "effects" sliders in an options menu.
///
/// ## 15. Files and assets
///
/// ### Files
///
/// [Flixel.files][org.flixelgdx.Flixel#files] hands out
/// [FlixelFile][org.flixelgdx.file.FlixelFile] handles. A handle is just an address: creating
/// one is cheap and does not touch the disk until you read from it. The root you pick says where to
/// look:
///
/// - `Flixel.files.internal("images/player.png")` - inside your `assets/` folder.
///   This is what you want 95% of the time.
/// - `Flixel.files.external(...)` - in the user's home directory.
/// - `Flixel.files.local(...)`, `absolute(...)`, and `classpath(...)`: for
///   less common cases.
///
/// ```java
/// FlixelFile levelFile = Flixel.files.internal("data/level1.json");
/// if (levelFile.exists()) {
///   String json = levelFile.readString();
/// }
/// ```
///
/// Use forward slashes in paths on every platform, and keep file names lowercase: the web and
/// Android are case-sensitive even when your desktop is not.
///
/// ### Assets: preloading and caching
///
/// [Flixel.assets][org.flixelgdx.Flixel#assets] loads files into memory once and shares them.
/// You do not have to use it directly, since `loadGraphic(...)` and `Flixel.sound` load
/// what they need. But loading lots of large files at the moment they are first used can cause a
/// hitch, so bigger games usually **preload** them on a loading screen:
///
/// ```java
/// public class LoadingState extends FlixelState {
///
///   @Override
///   public void create() {
///     super.create();
///     Flixel.assets.queue(Flixel.files.internal("images/player.png"));
///     Flixel.assets.queue(Flixel.files.internal("images/tiles.png"));
///     Flixel.assets.queue(Flixel.files.internal("music/theme.ogg"));
///   }
///
///   @Override
///   public void update(float elapsed) {
///     super.update(elapsed);
///     // update() loads a little each frame and returns true when everything is ready.
///     if (Flixel.assets.update()) {
///       Flixel.switchState(MenuState::new);
///     }
///     // Flixel.assets.getProgress() goes from 0 to 1 for a loading bar.
///   }
/// }
/// ```
///
/// Loaded assets stay in memory until you call `Flixel.assets.unload(file)`. Nothing is
/// thrown away automatically when you switch states, so you stay in control of when memory is
/// freed. See the [asset][org.flixelgdx.asset] package for reference counting and custom asset
/// types.
///
/// ## 16. Cameras
///
/// The game starts with one camera that covers the whole window. Get it with
/// `Flixel.cameras.first()`. Moving a camera does not move the objects in the world; it moves
/// _the view_, the same way a film camera pans across a set.
///
/// ```java
/// FlixelCamera camera = Flixel.cameras.first();
///
/// // Follow the player, with a style suited to the genre.
/// camera.follow(player, FlixelCamera.FollowStyle.PLATFORMER);
///
/// // Do not scroll past the edges of the level (minX, maxX, minY, maxY).
/// camera.setScrollBounds(0f, levelWidth, 0f, levelHeight);
///
/// camera.setZoom(2f);                         // Zoom in.
/// camera.shake(0.01f, 0.3f);                  // Shake for 0.3 seconds, like an explosion hit.
/// camera.flash(FlixelColor.WHITE, 0.2f);      // A quick white flash.
/// camera.fade(FlixelColor.BLACK, 1f);         // Fade to black over one second.
/// ```
///
/// A fade with a callback is the classic way to transition between states smoothly:
///
/// ```java
/// camera.fade(FlixelColor.BLACK, 0.5f, false, () -> Flixel.switchState(NextState::new), false);
/// ```
///
/// ### Parallax and HUD cameras
///
/// `setScrollFactor(x, y)` controls how much an object moves when the camera scrolls.
/// `1` is normal, `0.5` moves at half speed (a distant background, for a parallax
/// effect), and `0` never moves (a quick way to pin something to the screen).
///
/// For a real HUD, use a second camera that never scrolls. Turning off
/// `defaultDrawTarget` keeps world objects off it, and HUD objects opt in through their
/// `cameras` field:
///
/// ```java
/// FlixelCamera hud = new FlixelCamera(Flixel.getDesignWidth(), Flixel.getDesignHeight());
/// hud.bgColor.setAlpha(0f);      // Transparent, so the world shows through.
/// hud.useBgAlphaBlending = true; // Don't forget this to allow the alpha value to render properly!
/// hud.defaultDrawTarget = false; // World objects stay on the main camera.
/// Flixel.cameras.add(hud);
///
/// scoreText.cameras = new FlixelCamera[] {hud};
/// ```
///
/// ## 17. Tweens and timers
///
/// ### Tweens: smooth changes over time
///
/// A **tween** (short for "in-between") smoothly changes a value from where it is now to a
/// target over a duration. Fading in a title, sliding a menu onto the screen, or bouncing a coin
/// are all one-liners with tweens. An **ease** function shapes the motion: linear is robotic,
/// while "out" eases start fast and land gently.
///
/// ```java
/// // Slide the title to y = 80 over 1 second, landing with a bounce.
/// FlixelTween.tween(title, new FlixelTweenSettings()
///     .addGoal(title::getY, 80f, title::setY)
///     .setDuration(1f)
///     .setEase(FlixelEase::bounceOut));
///
/// // Fade a sprite in, then run code when it finishes.
/// logo.setAlpha(0f);
/// FlixelTween.tween(logo, new FlixelTweenSettings()
///     .addGoal(logo::getAlpha, 1f, logo::setAlpha)
///     .setDuration(0.5f)
///     .setOnComplete(tween -> Flixel.info("Logo is visible!")));
///
/// // Make a coin bob up and down forever.
/// FlixelTween.tween(coin, new FlixelTweenSettings(FlixelTweenType.PINGPONG)
///     .addGoal(coin::getY, coin.getY() - 6f, coin::setY)
///     .setDuration(0.6f)
///     .setEase(FlixelEase::sineInOut));
///
/// // Ready-made effects.
/// FlixelTween.shake(player, FlixelAxes.XY, 0.02f, new FlixelTweenSettings().setDuration(0.2f));
/// FlixelTween.flicker(player, new FlixelTweenSettings().setDuration(1f)); // Blink after being hit.
/// ```
///
/// Tween types control what happens at the end: `ONESHOT` (the default) runs once,
/// `LOOPING` restarts, `PINGPONG` goes back and forth, `BACKWARD` runs in reverse,
/// and `PERSIST` stays around so you can restart it. Cancel tweens on an object with
/// `FlixelTween.cancelTweensOf(object)`. All tweens are cleared when the state switches.
///
/// ### Timers: do something later
///
/// ```java
/// // Once, after 2 seconds.
/// FlixelTimer.wait(2f, timer -> spawnBoss());
///
/// // Every 0.5 seconds, 10 times. Pass 0 to repeat forever.
/// FlixelTimer.loop(0.5f, timer -> spawnEnemy(), 10);
/// ```
///
/// Both return the [FlixelTimer][org.flixelgdx.timer.FlixelTimer], which you can keep to
/// cancel it early. Timers are paused along with the game and cleared when the state switches, so
/// they never fire on the wrong screen. Prefer them over counting `elapsed` by hand.
///
/// ## 18. Signals (events)
///
/// A [FlixelSignal][org.flixelgdx.signal.FlixelSignal] is a list of listeners you can notify
/// all at once. It is like a school bell: when it rings, every class that cares hears it, and the
/// bell does not need to know who is listening. Signals keep code decoupled: the player does not
/// need to know about the HUD, the sound system, and the achievement tracker; it just rings its
/// "died" bell.
///
/// ```java
/// // In your Player class:
/// public final FlixelSignal<Integer> onHurt = new FlixelSignal<>();
///
/// public void hurt(int damage) {
///   health -= damage;
///   onHurt.dispatch(health);
/// }
///
/// // Somewhere else, such as the HUD:
/// player.onHurt.add(health -> healthBar.setValue(health));
/// ```
///
/// Use `addOnce(...)` for a listener that should only run one time, and `remove(...)`
/// to stop listening. The framework's own events live in
/// [Flixel.Signals][org.flixelgdx.Flixel.Signals], for example:
///
/// ```java
/// Flixel.Signals.preStateSwitch.add(data -> Flixel.info("Switching states..."));
/// Flixel.Signals.gameSuspended.add(data -> Flixel.save.flush()); // Save before a phone kills the app.
/// ```
///
/// Listeners added to the global signals stay until you remove them, even across state
/// switches. Remove listeners that belong to a single state in that state's `destroy()`.
///
/// ## 19. Saving progress
///
/// [Flixel.save][org.flixelgdx.Flixel#save] is a key-value store that survives restarts.
/// The same code works everywhere: it writes to the app data folder on desktop, private storage on
/// Android, and browser storage on the web.
///
/// ```java
/// // Once, early (for example in your first state's create()):
/// Flixel.save.bind("MyGame", "slot1");
///
/// // Read, with a default for the very first run.
/// int best = Flixel.save.getInt("highScore", 0);
/// boolean musicOn = Flixel.save.getBool("musicOn", true);
///
/// // Write, then flush to actually store it.
/// if (score > best) {
///   Flixel.save.data.put("highScore", score);
///   Flixel.save.flush();
/// }
/// ```
///
/// Supported values are strings, numbers, booleans, and nested
/// [FlixelMap][org.flixelgdx.collections.FlixelMap] and
/// [FlixelArray][org.flixelgdx.collections.FlixelArray] values. Flush as soon as something
/// important changes: browsers and phones often stop a game without warning, so waiting until the
/// game closes is not safe. Use a different slot name for each save slot, and `erase()` to
/// start over. For your own data classes, the [json][org.flixelgdx.json] package can turn them
/// into JSON and back.
///
/// ## 20. Logging and debugging
///
/// ### Logging
///
/// ```java
/// Flixel.info("Level {} started.", levelNumber);
/// Flixel.warn("Player health is low: {}", health);
/// Flixel.error("Could not load the level file!");
/// Flixel.debug("Jump pressed."); // The lowest, most detailed level.
///
/// // A tagged logger for a class that logs a lot, so you can tell where messages come from.
/// private static final FlixelLogger LOG = Flixel.log.tagged("PlayState");
/// ```
///
/// The `{}` markers are filled in with the arguments, in order. Prefer them over string
/// concatenation: the logger fills them in without creating a new string for every call, and skips
/// the work entirely when that log level is turned off.
///
/// ### The remote debugger
///
/// Run the game in debug mode (see section 2) and it connects to the FlixelGDX debugger app,
/// which shows frame times, memory, the log, a tree of every object in the state, a properties panel that
/// edits values live, and more. Add your own values and commands with one line each:
///
/// ```java
/// Flixel.debug.watches.addFloat("Player X", player::getX);
/// Flixel.debug.console.register("heal", args -> player.heal()); // heal() is your own method.
/// ```
///
/// Nothing runs and nothing is sent in release builds, so you can leave these lines in.
///
/// ## 21. Writing fast code: the framework's performance habits
///
/// Games redo the same work 60 or more times per second, so small waste adds up fast. The most
/// common cause of stutter in Java games is **garbage**: objects created and thrown away every
/// frame, which the computer must periodically stop and clean up. FlixelGDX is designed to make
/// garbage-free code easy. Follow these habits and your game will stay smooth, even on phones and
/// in the browser:
///
/// 1. **Create objects in `create()`, not in `update(...)`.** If you need a
///    temporary vector, rectangle, or color every frame, make it a field and reuse it.
/// 1. **Recycle instead of creating and destroying.** Use `kill()`, `revive()`,
///    and `recycle()` (section 11), or a
///    [FlixelPool][org.flixelgdx.collections.FlixelPool] for plain objects.
/// 1. **Use the framework's collections.** The
///    [collections][org.flixelgdx.collections] package
///    (`FlixelArray`, `FlixelMap`, `FlixelIntArray`, and friends) is built to
///    avoid hidden allocations. For example, a for-each loop over a `FlixelArray` reuses
///    its iterator instead of making a new one.
/// 1. **Use `FlixelString` for changing text** instead of `String`
///    concatenation (section 13).
/// 1. **Store lambdas you pass every frame in fields.** A capturing lambda written inline in
///    `update(...)` can create a new object each frame:
///
/// ```java
/// // Created once, reused every frame.
/// private final BiConsumer<FlixelObject, FlixelObject> onCoin = (p, coin) -> coin.kill();
///
/// // In update(...):
/// Flixel.overlap(player, coins, onCoin, null);
/// ```
/// 1. **Prefer indexed `for` loops over streams** in per-frame code.
/// 1. **Preload big assets** on a loading screen instead of loading them the moment they are
///    first shown (section 15).
///
/// ## 22. "How do I...?" cookbook
///
/// - **...change the window title, size, or frame rate?** Set them on the `FlixelConfig.Builder` in your game class
///   (section 3). Use [Flixel.window][org.flixelgdx.Flixel#window] for changes while the game runs.
/// - **...go to another screen?** `Flixel.switchState(NextState::new);`
/// - **...restart the level?** `Flixel.resetState();`
/// - **...pause the game?** Open a `FlixelSubState` with `openSubState(new PauseSubState())` (section 7).
/// - **...quit the game?** `Flixel.quit();`
/// - **...show an image?** `add(new FlixelSprite(x, y, Flixel.files.internal("images/thing.png")));`
/// - **...make a placeholder rectangle?** `sprite.makeGraphic(32, 32, FlixelColor.RED);`
/// - **...center something on the screen?** `sprite.screenCenter();`
/// - **...hide something without deleting it?** `sprite.setVisible(false);` to hide it while it keeps updating, or
///   `sprite.kill();` to switch it off completely.
/// - **...remove an enemy that was defeated?** `enemy.kill();` If it is in a group, the group can `recycle()` it later.
/// - **...make something fall?** `sprite.setAccelerationY(900f);` (positive Y is down).
/// - **...stop the player from walking through walls?** Make walls immovable with `wall.setImmovable(true)`, put them
///   in a group, and call `Flixel.collide(player, walls);` every frame.
/// - **...know if the player is standing on the ground?** `player.isTouching(FlixelDirectionFlags.FLOOR)`, after
///   calling `Flixel.collide(...)`.
/// - **...pick up coins?** `Flixel.overlap(player, coins, onCoin, null);` where `onCoin` kills the coin and adds to the
///   score.
/// - **...react to a single key press?** `Flixel.keys.justPressed(FlixelKey.SPACE)`. Use `pressed(...)` for keys that
///   are held.
/// - **...know where the mouse is in the level?** `Flixel.mouse.getWorldX()` and `Flixel.mouse.getWorldY()`.
/// - **...play a sound effect or music?** `Flixel.sound.play(file);` and `Flixel.sound.playMusic(file, 1f, true);`
/// - **...show a score that updates?** A `FlixelText` plus a reusable `FlixelString` (section 13).
/// - **...keep the HUD from scrolling?** Put it on a HUD camera, or for a quick fix use `setScrollFactor(0f, 0f)`.
/// - **...make the camera follow the player?** `Flixel.cameras.first().follow(player,
///   FlixelCamera.FollowStyle.PLATFORMER);`
/// - **...shake the screen?** `Flixel.cameras.first().shake(0.01f, 0.25f);`
/// - **...fade out between screens?** A camera `fade(...)` with a callback that calls `Flixel.switchState(...)`
///   (section 16).
/// - **...animate a value smoothly?** `FlixelTween.tween(...)` with a `FlixelTweenSettings` goal (section 17).
/// - **...run code after a delay?** `FlixelTimer.wait(seconds, timer -> doSomething());`
/// - **...pick something at random?** Use [Flixel.random][org.flixelgdx.Flixel#random], for example for random spawn
///   positions or loot rolls.
/// - **...save a high score?** `Flixel.save.data.put("highScore", score); Flixel.save.flush();` after binding once
///   (section 19).
/// - **...print a message for debugging?** `Flixel.info("x is {}", x);`
/// - **...make pixel art look crisp?** `sprite.setAntialiasing(false);`, or turn antialiasing off globally with
///   [Flixel.setAntialiasing(false)][org.flixelgdx.Flixel#setAntialiasing(boolean)].
/// - **...give the game a background color?** `setBgColor(...)` in your state's `create()`.
///
/// ## 23. Where to go next
///
/// You now know enough to build a complete small game. When you want to go deeper, each package
/// has its own guide:
///
/// - [animation][org.flixelgdx.animation]: spritesheets, Sparrow atlases, Adobe Animate
///   rigs, and animation state machines.
/// - [group][org.flixelgdx.group]: group types, iteration, sorting, and recycling.
/// - [input][org.flixelgdx.input]: every input device and the action system.
/// - [audio][org.flixelgdx.audio]: sounds, music, groups, and effects.
/// - [asset][org.flixelgdx.asset] and [file][org.flixelgdx.file]: loading, caching,
///   and file locations.
/// - [tween][org.flixelgdx.tween] and [timer][org.flixelgdx.timer]: every tween type
///   and ease.
/// - [text][org.flixelgdx.text]: fonts and text layout.
/// - [particle][org.flixelgdx.particle]: emitters and particles.
/// - [physics][org.flixelgdx.physics]: the broad phase behind overlap and collide
///   checks.
/// - [graphics][org.flixelgdx.graphics]: shaders, blend modes, and rendering.
/// - [math][org.flixelgdx.math] and [util][org.flixelgdx.util]: vectors, rectangles,
///   random numbers, string helpers, and the bar.
/// - [color][org.flixelgdx.color]: colors, color bounds, and color ranges.
/// - [collections][org.flixelgdx.collections]: the garbage-free collections.
/// - [save][org.flixelgdx.save] and [json][org.flixelgdx.json]: saving and
///   serialization.
/// - [signal][org.flixelgdx.signal]: events.
/// - [debug][org.flixelgdx.debug] and [logging][org.flixelgdx.logging]: the remote
///   debugger and logging.
/// - [host][org.flixelgdx.host] and [runtime][org.flixelgdx.runtime]: the device and window
///   around the game, and the running program itself.
/// - [boot][org.flixelgdx.boot]: startup callbacks, and the main loop for power users who want to
///   add a platform.
///
/// Have fun creating! Now go make something great. <3
///
/// @see org.flixelgdx.Flixel
/// @see org.flixelgdx.FlixelGame
/// @see org.flixelgdx.FlixelState
/// @see org.flixelgdx.FlixelSprite
package org.flixelgdx;
