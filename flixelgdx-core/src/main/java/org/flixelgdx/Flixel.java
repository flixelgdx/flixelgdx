/*
 * MIT License
 *
 * Copyright (c) 2026 stringdotjar
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.flixelgdx;

import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.asset.FlixelNoopAssetManager;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.audio.FlixelNoopSoundManager;
import org.flixelgdx.audio.FlixelSoundManager;
import org.flixelgdx.boot.FlixelBootManager;
import org.flixelgdx.boot.FlixelGameRunner;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.debug.FlixelDebugManager;
import org.flixelgdx.file.FlixelFiles;
import org.flixelgdx.file.FlixelNoopFiles;
import org.flixelgdx.functional.FlixelAntialiasable;
import org.flixelgdx.functional.FlixelDrawable;
import org.flixelgdx.graphics.FlixelBatch;
import org.flixelgdx.graphics.FlixelGraphicsManager;
import org.flixelgdx.graphics.FlixelNoopGraphicsManager;
import org.flixelgdx.graphics.FlixelOverlayManager;
import org.flixelgdx.graphics.FlixelRenderManager;
import org.flixelgdx.group.FlixelGroupable;
import org.flixelgdx.host.FlixelAlerter;
import org.flixelgdx.host.FlixelHaptics;
import org.flixelgdx.host.FlixelHostIntegration;
import org.flixelgdx.host.FlixelNoopAlerter;
import org.flixelgdx.host.FlixelNoopHaptics;
import org.flixelgdx.host.FlixelNoopHostIntegration;
import org.flixelgdx.host.FlixelNoopWindow;
import org.flixelgdx.host.FlixelPlatform;
import org.flixelgdx.host.FlixelWindow;
import org.flixelgdx.input.FlixelDefaultInputs;
import org.flixelgdx.input.FlixelInputs;
import org.flixelgdx.input.FlixelKeyboardListener;
import org.flixelgdx.input.FlixelMouseListener;
import org.flixelgdx.input.FlixelTouchListener;
import org.flixelgdx.input.action.FlixelActionSets;
import org.flixelgdx.input.gamepad.FlixelDefaultGamepadInputManager;
import org.flixelgdx.input.gamepad.FlixelGamepadAxis;
import org.flixelgdx.input.gamepad.FlixelGamepadButton;
import org.flixelgdx.input.gamepad.FlixelGamepadInputManager;
import org.flixelgdx.input.gamepad.FlixelNoopGamepadInputManager;
import org.flixelgdx.input.keyboard.FlixelDefaultKeyInputManager;
import org.flixelgdx.input.keyboard.FlixelKey;
import org.flixelgdx.input.keyboard.FlixelKeyInputManager;
import org.flixelgdx.input.keyboard.FlixelNoopKeyInputManager;
import org.flixelgdx.input.mouse.FlixelDefaultMouseInputManager;
import org.flixelgdx.input.mouse.FlixelMouseButton;
import org.flixelgdx.input.mouse.FlixelMouseInputManager;
import org.flixelgdx.input.mouse.FlixelNoopMouseInputManager;
import org.flixelgdx.input.touch.FlixelDefaultTouchManager;
import org.flixelgdx.input.touch.FlixelNoopTouchManager;
import org.flixelgdx.input.touch.FlixelTouch;
import org.flixelgdx.input.touch.FlixelTouchManager;
import org.flixelgdx.locale.FlixelLocalization;
import org.flixelgdx.logging.FlixelDefaultLogger;
import org.flixelgdx.logging.FlixelExceptionUtil;
import org.flixelgdx.logging.FlixelLogMode;
import org.flixelgdx.logging.FlixelLogger;
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.manager.FlixelManagers;
import org.flixelgdx.math.FlixelRandom;
import org.flixelgdx.physics.FlixelCollisionGrid;
import org.flixelgdx.runtime.FlixelNoopProfiler;
import org.flixelgdx.runtime.FlixelNoopRuntimeDevice;
import org.flixelgdx.runtime.FlixelProfiler;
import org.flixelgdx.runtime.FlixelRuntimeDevice;
import org.flixelgdx.runtime.FlixelRuntimeMode;
import org.flixelgdx.save.FlixelNoopSaveHandler;
import org.flixelgdx.save.FlixelSave;
import org.flixelgdx.signal.FlixelSignal;
import org.flixelgdx.signal.FlixelSignalData.GamePausedSignalData;
import org.flixelgdx.signal.FlixelSignalData.StateSwitchSignalData;
import org.flixelgdx.signal.FlixelSignalData.UpdateSignalData;
import org.flixelgdx.text.FlixelFontRegistry;
import org.flixelgdx.timer.FlixelTimer;
import org.flixelgdx.timer.FlixelTimerListener;
import org.flixelgdx.tween.FlixelTween;
import org.flixelgdx.tween.type.FlixelAngleTween;
import org.flixelgdx.tween.type.FlixelColorTween;
import org.flixelgdx.tween.type.FlixelFlickerTween;
import org.flixelgdx.tween.type.FlixelGoalTween;
import org.flixelgdx.tween.type.FlixelNumTween;
import org.flixelgdx.tween.type.FlixelShakeTween;
import org.flixelgdx.tween.type.motion.FlixelCircularMotion;
import org.flixelgdx.tween.type.motion.FlixelCubicMotion;
import org.flixelgdx.tween.type.motion.FlixelLinearMotion;
import org.flixelgdx.tween.type.motion.FlixelLinearPath;
import org.flixelgdx.tween.type.motion.FlixelQuadMotion;
import org.flixelgdx.tween.type.motion.FlixelQuadPath;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/**
 * The static singleton entry point and global manager for the FlixelGDX framework.
 *
 * <p>This class exposes core services, settings, and utility methods needed to develop games and interactive
 * applications using FlixelGDX. Nearly all main gameplay logic interacts with Flixel via this class, either to control
 * the playback loop, switch states/scenes, access global systems (input, audio, asset management, logging, debugging),
 * or modify global properties.
 *
 * <h2>Core Responsibilities</h2>
 * <ul>
 *   <li>
 *     <b>State Management:</b>
 *     Switches between {@link FlixelState} instances to manage major scenes in your game.
 *   </li>
 *   <li>
 *     <b>Input Handling:</b>
 *     Provides access to the keyboard manager ({@link #keys}) for polling key states and input events.
 *   </li>
 *   <li>
 *     <b>Sound System:</b>
 *     Exposes a global {@link #sound} manager for playing music and sound effects.
 *   </li>
 *   <li>
 *     <b>Asset Loading:</b>
 *     Offers a unified {@link #assets} interface for loading, caching, and retrieving textures, sounds, and data.
 *   </li>
 *   <li>
 *     <b>Host integration:</b>
 *     Desktop notifications and task attention via {@link #host}. Separate from blocking
 *     {@link FlixelAlerter#info(String, String)} dialogs.
 *   </li>
 *   <li>
 *     <b>Window control:</b>
 *     Transparency helpers and desktop window tweaks via {@link #window}.
 *   </li>
 *   <li>
 *     <b>Logging and Debugging:</b>
 *     Centralizes log output through {@link #log}, and supplies tools for watches and performance tracking.
 *   </li>
 *   <li>
 *     <b>Camera and Drawing Context:</b>
 *     Handles the active camera selection and global antialiasing options.
 *   </li>
 *   <li>
 *     <b>Signals and Events:</b>
 *     Emits signals for state switches, updates, and critical events.
 *   </li>
 *   <li>
 *     <b>Frame timers:</b>
 *     {@link FlixelTimer#getGlobalManager()} is stepped from {@link FlixelGame}.
 *     Use {@link FlixelTimer#wait(float, FlixelTimerListener)} or {@code start(...)} on the manager.
 *     {@link #timeScale} scales timer elapsed only (not the whole game loop).
 *   </li>
 * </ul>
 *
 * <h2>Typical Usage</h2>
 *
 * <pre>{@code
 * // Switch states.
 * Flixel.switchState(() -> new MyGameState());
 *
 * // Play a sound.
 * Flixel.sound.play("explosion.mp3");
 *
 * // Check if a key is pressed.
 * if (Flixel.keys.justPressed(FlixelKeys.SPACE)) {
 *   // Jump!
 * }
 *
 * // Check if a mouse button is pressed.
 * if (Flixel.mouse.justPressed(FlixelMouseButton.LEFT)) {
 *   // Left mouse button was just pressed!
 * }
 *
 * // Log diagnostic information.
 * Flixel.info("Player has reached checkpoint.");
 * Flixel.warn("Player is low on health: {}", health);
 * Flixel.error("Game crashed!");
 * Flixel.debug("Player just touched the ground.");
 *
 * // Keep a tagged logger for a class that logs a lot.
 * private static final FlixelLogger LOG = Flixel.log.tagged("PlayState");
 * LOG.info("Spawned {} enemies.", count);
 *
 * // Load an asset.
 * Flixel.assets.load("player.png");
 *
 * // Use the global signal system.
 * Flixel.Signals.preStateSwitch.add(data -> {
 *   Flixel.info("Now switching to state: {}", data.state());
 * });
 * }</pre>
 *
 * <h2>Design Notes</h2>
 * <ul>
 *   <li>
 *     The {@code Flixel} class is <em>not</em> meant to be instantiated. It should be interacted with strictly via
 *     its static fields and methods.
 *   </li>
 *   <li>
 *     Custom configuration and subsystems can be plugged in by replacing or augmenting the static references, e.g.,
 *     custom {@link FlixelLogger} for advanced logging.
 *   </li>
 *   <li>
 *     All engine systems are globally accessible through this class to simplify game logic implementation.
 *   </li>
 * </ul>
 *
 * <h2>Threading</h2>
 * <p>
 * All Flixel APIs, unless otherwise noted, are intended to be called from the main rendering thread. Doing so on
 * another thread may have unknown results.
 * </p>
 *
 * @author stringdotjar
 */
public final class Flixel {

  /**
   * Minimum allowed elapsed time in seconds for one frame. {@link FlixelGame} clamps the raw frame delta to
   * at least this value so a zero-delta does not break motion and timers.
   */
  public static final float MIN_ELAPSED = 0.000001f;

  /**
   * Maximum allowed elapsed time in seconds for one frame. {@link FlixelGame} clamps the raw frame delta
   * to at most this value so a long hitch does not move physics too far in one step.
   */
  public static final float MAX_ELAPSED = 0.1f;

  /**
   * The default logger used for game diagnostics and debugging output.
   *
   * <p>The logger formats each message once and hands it to its sinks: the console, the remote
   * debugger's log panel, and optionally a persistent log file. It supports four severity levels:
   * {@link FlixelLogger#debug(Object) debug}, {@link FlixelLogger#info(Object) info},
   * {@link FlixelLogger#warn(Object) warn}, and {@link FlixelLogger#error(Object) error}, and it
   * throws away messages below its minimum level before doing any work for them.
   *
   * <p>For convenience, the logging calls are promoted to static methods on {@link Flixel} itself:
   * {@link Flixel#info(Object)}, {@link Flixel#warn(Object)}, {@link Flixel#error(Object)}, and
   * {@link Flixel#debug(Object)}. These all delegate to this field and print its tag. Each message is
   * annotated with the file and line of the call by the active
   * {@link FlixelLogger#getSiteResolver() site resolver}, making it easy to trace output back to its
   * source without a full stack dump.
   *
   * <p>This field is initialized first, before every other object in this class, so framework classes
   * can safely call {@code Flixel.log.tagged(...)} in their own static initializers. You can replace it
   * with your own {@link FlixelLogger}, but do it from the launcher before
   * {@link Flixel#start(FlixelGame, FlixelGameRunner) Flixel.start(...)} runs. Loggers returned by
   * {@link FlixelLogger#tagged(String)} keep pointing at the logger that created them, so a swap does
   * not affect the ones that already exist.
   *
   * <p>To write logs to a file, call {@link FlixelLogger#startFileLogging()} after configuring
   * {@link FlixelLogger#setCanStoreLogs(boolean)} and optionally
   * {@link FlixelLogger#setLogsFolder(String)}.
   *
   * <p>Example:
   * <pre>{@code
   * // Simple convenience wrappers on Flixel itself.
   * Flixel.info("Player spawned.");
   * Flixel.warn("Low health: {}", health);
   * Flixel.error("Save file corrupted.");
   *
   * // A logger that always prints its own tag.
   * private static final FlixelLogger LOG = Flixel.log.tagged("AI");
   * LOG.info("Pathfinding recalculated in {} ms.", ms);
   *
   * // Choose what is shown and how.
   * Flixel.log.setTag("MyGame");
   * Flixel.log.setLevel(FlixelLogLevel.WARN);
   *
   * // Enable persistent file logging at startup.
   * Flixel.log.setCanStoreLogs(true);
   * Flixel.log.startFileLogging();
   * }</pre>
   */
  @NotNull
  public static FlixelLogger log = new FlixelDefaultLogger(FlixelLogMode.SIMPLE);

  /**
   * The active {@link FlixelGame} instance driving the game lifecycle.
   *
   * <p>This reference is set during {@link #start(FlixelGame, FlixelGameRunner)} before any other system is
   * brought up. It runs the active state and drives every manager in {@link #managers} through the
   * game's lifecycle, and it owns pausing ({@link FlixelGame#setGamePaused(boolean)},
   * {@link FlixelGame#stepFrame()}) and the frame's elapsed time.
   *
   * <p>Most game code never needs to touch {@code Flixel.game} directly. Prefer the specialized
   * fields ({@link #sound}, {@link #assets}, {@link #keys}, {@link #cameras}, etc.) for day-to-day
   * work. Reach for this field only when the high-level APIs do not cover what you need.
   *
   * <p>Example:
   * <pre>{@code
   * // Pause the game, the same way the debugger does.
   * Flixel.game.setGamePaused(true);
   * }</pre>
   */
  @NotNull
  public static FlixelGame game;

  /**
   * The configuration supplied to the active {@link FlixelGame} at construction time.
   *
   * <p>Set once when the game is constructed and never changes at runtime. Contains the title,
   * studio name, design resolution, frame rate, VSync preference, and other startup settings.
   * Read it from anywhere after the game object has been constructed.
   *
   * @see FlixelConfig
   */
  @NotNull
  public static FlixelConfig config;

  /**
   * The global list of active {@link FlixelCamera cameras}, ordered back-to-front, and the manager
   * that keeps them in step with the game.
   *
   * <p>The first entry, {@code Flixel.cameras.first()}, is the main camera that the framework follows
   * and renders to by default. Add more cameras for split-screen, picture-in-picture, or separate UI
   * layers.
   *
   * <p>The framework creates a default camera at startup and puts a fresh one in place on every
   * state switch, so the list is safe to read from your state's {@code create()} onward. The
   * cameras move every frame, refit on resize, and the overlay camera lives here too. See
   * {@link FlixelCamera.Manager}.
   *
   * <p>Example:
   * <pre>{@code
   * // The main camera.
   * FlixelCamera main = Flixel.cameras.first();
   * main.follow(player);
   *
   * // A second camera for a UI overlay.
   * Flixel.cameras.add(new FlixelCamera(Flixel.getDesignWidth(), Flixel.getDesignHeight()));
   *
   * // Back to one default camera.
   * Flixel.cameras.reset();
   * }</pre>
   */
  @NotNull
  public static FlixelCamera.Manager cameras = new FlixelCamera.Manager();

  /**
   * The registry of every {@link FlixelManager} that follows the game's global lifecycle.
   *
   * <p>A manager is like a passenger on a train: once it boards, it rides through every stop of the
   * game loop (creation, every part of the update and draw passes, resizing, focus changes,
   * pausing, state switches, and destruction) without the game having to know about it. Register
   * your own managers here from a {@link FlixelBootManager boot callback}, instead of subclassing
   * {@link FlixelGame} or listening to several {@link Signals signals}.
   *
   * <p>The framework's own systems are already registered here, each at its own order: {@link #assets},
   * the font registry, {@link #render}, {@link #cameras}, {@link #overlay}, {@link #keys}, {@link #mouse}, {@link #touches}, {@link #gamepads}, the input
   * action sets, {@link #debug}, the global tweens and timers, and {@link #sound}. Their slots always
   * reach whatever object the field holds, so replacing a field such as {@link #sound} is safe. See
   * the {@code ORDER_*} constants of {@link FlixelManager} for where your own manager can
   * slip in.
   *
   * <p>Example:
   * <pre>{@code
   * Flixel.boot.afterStart(() -> Flixel.managers.add(new MyManager()));
   * }</pre>
   */
  @NotNull
  @SuppressWarnings("jlint:naming")
  public static final FlixelManagers managers = createManagers();

  /**
   * The framework's default random number generator.
   *
   * <p>This is a ready-to-use {@link FlixelRandom} for the common case where you
   * just want "a random number" without managing your own generator. Because it is
   * seedable, you can make an entire run reproducible by calling
   * {@link FlixelRandom#setSeed(long)} once at startup, which is invaluable for
   * deterministic replays, seeded procedural generation, and debugging.
   *
   * <p>Create your own {@link FlixelRandom} instead when you need an independent,
   * separately-seeded stream (for example, cosmetic effects that should not
   * disturb gameplay determinism).
   *
   * <p>Example:
   * <pre>{@code
   * int damage = Flixel.random.nextInt(8, 12);
   * if (Flixel.random.nextBool(0.1f)) {
   *   spawnRareDrop();
   * }
   * }</pre>
   */
  @NotNull
  @SuppressWarnings("jlint:naming")
  public static final FlixelRandom random = new FlixelRandom();

  /**
   * The centralized startup manager for the framework.
   *
   * <p>Register callbacks that run before or after {@link #start} and configure the boot sequence
   * through this object instead of directly modifying static fields. The callbacks stop being
   * accepted once the game starts.
   *
   * <p>Example:
   * <pre>{@code
   * Flixel.boot.beforeStart(() -> FlixelDefaultSoundManager.defaultFactory = myFactory);
   * Flixel.boot.afterStart(() -> Flixel.debug.console.register("reload", args -> reload()));
   * }</pre>
   */
  @NotNull
  public static FlixelBootManager boot = new FlixelBootManager();

  /**
   * The platform-specific alert dialog provider.
   *
   * <p>Alert dialogs are blocking modal windows that pause execution until the user dismisses them.
   * Reserve them for critical events (unrecoverable errors, required permission prompts) rather
   * than routine game feedback. For non-blocking OS notifications that do not interrupt gameplay,
   * use {@link #host} instead.
   *
   * <p>Example:
   * <pre>{@code
   * Flixel.alert.info("Hello", "Welcome to the game!");
   * Flixel.alert.warn("Warning", "These permissions are required to continue.");
   * Flixel.alert.error("Save Failed", "Could not write to disk. Check your permissions.");
   * }</pre>
   */
  @NotNull
  public static FlixelAlerter alert = FlixelNoopAlerter.INSTANCE;

  /**
   * The currently active state.
   *
   * <p>This is the {@link FlixelState} that is updated and drawn every frame. Switch to a
   * different state using {@link #switchState(Supplier)}; reading this field directly is useful
   * when you need to query the current state without holding a separate reference (for example,
   * inside a signal listener or a global utility method).
   *
   * <p>This field is {@code null} until the first call to {@link #switchState(Supplier)}.
   */
  @Nullable
  public static FlixelState state;

  /**
   * Factory that produces a fresh instance of the current state for {@link #resetState()}.
   *
   * <p>Updated automatically whenever {@link #switchState(Supplier)} (or any of its overloads)
   * is called. The factory is stored as-is, so calling {@code resetState()} re-invokes it to get
   * a brand-new state instance.
   *
   * <p>Set this to {@code null} to disable {@link #resetState()} for the current state, making
   * it a no-op.
   */
  @Nullable
  public static Supplier<FlixelState> currentStateFactory = null;

  /**
   * The keyboard input manager for the game.
   *
   * <p>Before {@link #start(FlixelGame, FlixelGameRunner)} runs, this holds
   * {@link FlixelNoopKeyInputManager}, which reports every key as released, so reading it early is
   * always safe. Starting the game replaces it with a {@link FlixelDefaultKeyInputManager}.
   *
   * <p>Poll key states every frame using the methods on this manager. FlixelGDX distinguishes
   * between keys that are held down, freshly pressed on the current frame, and freshly released
   * on the current frame, so your game logic can respond precisely to each event type.
   *
   * <p>Key constants are defined in {@link FlixelKey}. Pass any of
   * those constants to the methods below:
   * <ul>
   *   <li>{@link FlixelKeyInputManager#pressed(int)}: {@code true} while the key is held down.</li>
   *   <li>{@link FlixelKeyInputManager#justPressed(int)}: {@code true} on the first frame the key is pressed.</li>
   *   <li>{@link FlixelKeyInputManager#justReleased(int)}: {@code true} on the first frame the key is released.</li>
   * </ul>
   *
   * <p>Example:
   * <pre>{@code
   * // Check if the spacebar is held.
   * if (Flixel.keys.pressed(FlixelKey.SPACE)) {
   *   player.jump();
   * }
   *
   * // Fire a bullet only on the first frame the key is pressed.
   * if (Flixel.keys.justPressed(FlixelKey.Z)) {
   *   player.shoot();
   * }
   * }</pre>
   *
   * @see FlixelKey
   */
  @NotNull
  public static FlixelKeyInputManager keys = FlixelNoopKeyInputManager.INSTANCE;

  /**
   * The central audio manager.
   *
   * <p>Use this manager to play sound effects and background music. It separates
   * one-shot sound effects from long-running music tracks and exposes independent volume
   * controls for each category plus a master volume knob that scales both.
   *
   * <p>The audio backend is platform-specific and is injected by the launcher before
   * {@link #start(FlixelGame, FlixelGameRunner)}. On all platforms, it's typically powered by miniaudio,
   * and for web (TeaVM) it utilizes the Web Audio API.
   *
   * <p>Before {@link #start(FlixelGame, FlixelGameRunner)} runs, this holds
   * {@link FlixelNoopSoundManager}, which plays nothing but still returns silent sounds, so audio
   * calls made early are always safe. Starting the game replaces it with a
   * {@link FlixelDefaultSoundManager}.
   *
   * <p>Example:
   * <pre>{@code
   * // Play a one-shot sound effect.
   * Flixel.sound.play(Flixel.files.internal("hit.wav"));
   *
   * // Start looping background music at half volume.
   * Flixel.sound.playMusic(Flixel.files.internal("theme.ogg"), 0.5f, true);
   *
   * // Mute all audio.
   * Flixel.sound.setMasterVolume(0f);
   * }</pre>
   */
  @NotNull
  public static FlixelSoundManager sound = FlixelNoopSoundManager.INSTANCE;

  /**
   * The central asset manager for the game.
   *
   * <p>Use this manager to load, cache, and retrieve any external resource your game needs:
   * textures, audio clips, fonts, JSON data files, and more. The manager tracks which assets have
   * been loaded so the same file is never loaded twice. Assets stay in memory until explicitly
   * freed with {@link FlixelAssetManager#unload(String)}.
   *
   * <p>Example:
   * <pre>{@code
   * // Load a texture and retrieve it.
   * Flixel.assets.load("player.png");
   * FlixelGraphic tex = Flixel.assets.get<FlixelGraphic>("player.png").get();
   *
   * // Free the asset when it is no longer needed.
   * Flixel.assets.unload("player.png");
   * }</pre>
   */
  @NotNull
  public static FlixelAssetManager assets = FlixelNoopAssetManager.INSTANCE;

  /**
   * The central debug manager for the game.
   *
   * <p>The debug manager is the primary interface to FlixelGDX's built-in debugging toolset. The tools are
   * <em>panels</em>: small pieces that sample data from the running game and encode it for the remote
   * debugger app. Panels only run while the game is in debug mode, so every call below is safe in any
   * build and costs nothing in release builds.
   *
   * <p>Key capabilities:
   * <ul>
   *   <li>
   *     <b>Watches:</b> {@link FlixelDebugManager#watches} shows named, live values. Add one with a name and a
   *     getter, for example {@code Flixel.debug.watches.addFloat("Player X", player::getX)}.
   *   </li>
   *   <li>
   *     <b>Hitboxes and pausing:</b> {@link FlixelDebugManager#controls} turns on bounding-box and
   *     collision-shape visualization over every live object, and pauses or steps the game.
   *   </li>
   *   <li>
   *     <b>Custom commands:</b> {@link FlixelDebugManager#console} runs interactive commands that you register
   *     with {@code register(...)}, to run arbitrary game code from the debugger's command line.
   *   </li>
   *   <li>
   *     <b>Panels:</b> {@link FlixelDebugManager#panels} lists every tab of the debugger app. Every panel, the
   *     built-in ones included, is built by the game out of widgets, so you can add your own, redesign a built-in
   *     one under the same id, or remove the ones you do not need.
   *   </li>
   * </ul>
   *
   * <p>Example:
   * <pre>{@code
   * // Show the player's position live in the debugger (debug mode only).
   * Flixel.debug.watches.addFloat("Player X", player::getX);
   *
   * // Draw bounding boxes over all objects.
   * Flixel.debug.controls.setHitboxes(true);
   *
   * // Register a custom console command.
   * Flixel.debug.console.register("god", args -> player.setInvincible(true));
   * }</pre>
   *
   * <p>This manager is created as soon as {@code Flixel} loads, so it is never {@code null}. It stays idle until
   * {@link #start(FlixelGame, FlixelGameRunner)} runs the game in debug mode, and anything registered on it before
   * then (console commands, watches, panels, and so on) is kept.
   */
  @NotNull
  public static FlixelDebugManager debug = new FlixelDebugManager();

  /**
   * The preferences-based save data helper for the game.
   *
   * <p>{@link FlixelSave} is a simple key-value store that persists between sessions. It is
   * backed by the platform's {@link FlixelSave#defaultHandler}: a save file on desktop, the app's private
   * storage on Android, and browser {@code localStorage} on web.
   *
   * <p>Call {@link FlixelSave#bind(String, String)} once before using any other method to open (or
   * create) the named preferences file. After that, read and write values directly through the
   * {@link FlixelSave#data} map, then flush them to disk with {@link FlixelSave#flush()}.
   *
   * <p>Example:
   * <pre>{@code
   * // Open the save file (typically in FlixelState.create()).
   * Flixel.save.bind("MySaveFile", "slot1");
   *
   * // Read and write a high score.
   * int prevBest = Flixel.save.getInt("highScore", 0);
   * if (score > prevBest) {
   *   Flixel.save.data.put("highScore", score);
   *   Flixel.save.flush();
   * }
   * }</pre>
   *
   * <p>Before {@link #start(FlixelGame, FlixelGameRunner)} runs, this holds a save that uses
   * {@link FlixelNoopSaveHandler}, so it never reads or writes storage and early calls are always safe.
   * Starting the game replaces it with a save that uses {@link FlixelSave#defaultHandler}, so anything
   * written to the early save is not kept.
   */
  @NotNull
  public static FlixelSave save = new FlixelSave(FlixelNoopSaveHandler.INSTANCE);

  /**
   * The translation table for the game's text, used to show menus, dialogue, and HUD labels in the
   * player's language.
   *
   * <p>Load one JSON file per language, pick the language with {@link FlixelLocalization#setLocale(String)},
   * then ask for text by key. Missing strings fall back from the exact language ({@code "pt-BR"}) to its
   * general form ({@code "pt"}) and then to the fallback language ({@code "en"} by default).
   *
   * <pre>{@code
   * Flixel.locale.load("en", Flixel.files.internal("lang/en.json"));
   * Flixel.locale.load("fr", Flixel.files.internal("lang/fr.json"));
   * Flixel.locale.setLocale("fr");
   *
   * title.setText(Flixel.locale.get("menu.title"));
   * }</pre>
   *
   * <p>This is ready before the game starts, so tables can be loaded during boot.
   */
  public static FlixelLocalization locale = new FlixelLocalization();

  /**
   * The mouse and pointer input manager for the game.
   *
   * <p>Before {@link #start(FlixelGame, FlixelGameRunner)} runs, this holds
   * {@link FlixelNoopMouseInputManager}, which reports every button as released and the pointer at
   * {@code (0, 0)}, so reading it early is always safe. Starting the game replaces it with a
   * {@link FlixelDefaultMouseInputManager}.
   *
   * <p>Poll button states and screen-space coordinates every frame. Like {@link #keys}, this
   * manager distinguishes between buttons that are currently held, just pressed this frame, and
   * just released this frame, so your code can react precisely to each event. Button constants are
   * defined in {@link FlixelMouseButton}.
   *
   * <p>Example:
   * <pre>{@code
   * // Fire on the first frame the left button is pressed.
   * if (Flixel.mouse.justPressed(FlixelMouseButton.LEFT)) {
   *   spawnBullet(Flixel.mouse.getWorldX(), Flixel.mouse.getWorldY());
   * }
   *
   * // Pan the camera while the right button is held.
   * if (Flixel.mouse.pressed(FlixelMouseButton.RIGHT)) {
   *   camera.pan(Flixel.mouse.getDeltaX(), Flixel.mouse.getDeltaY());
   * }
   * }</pre>
   *
   * @see FlixelMouseButton
   */
  @NotNull
  public static FlixelMouseInputManager mouse = FlixelNoopMouseInputManager.INSTANCE;

  /**
   * The multitouch input manager for the game.
   *
   * <p>Tracks up to {@link FlixelTouchManager#DEFAULT_MAX_POINTERS} simultaneous fingers. Access
   * per-pointer state through the pre-allocated array from {@link FlixelTouchManager#getList()}, or use
   * the convenience methods for quick checks:
   *
   * <pre>{@code
   * // React on first contact.
   * FlixelTouch first = Flixel.touches.getList()[0];
   * if (first.justPressed()) {
   *   spawnEffect(first.worldX, first.worldY);
   * }
   *
   * // Check how many fingers are down.
   * if (Flixel.touches.count() >= 2) {
   *   beginPinchZoom();
   * }
   * }</pre>
   *
   * <p>Before {@link #start(FlixelGame, FlixelGameRunner)} runs, this holds
   * {@link FlixelNoopTouchManager}, which never reports a touch, so reading it early is always safe.
   * Starting the game replaces it with a {@link FlixelDefaultTouchManager}.
   *
   * @see FlixelTouchManager
   * @see FlixelTouch
   */
  @NotNull
  public static FlixelTouchManager touches = FlixelNoopTouchManager.INSTANCE;

  /**
   * The gamepad and controller input manager.
   *
   * <p>The gamepad system abstracts physical controllers (Xbox, PlayStation, generic USB) behind
   * logical button and axis tokens from {@link FlixelGamepadButton} and {@link FlixelGamepadAxis}, so
   * the same game code works across different controller layouts without any platform-specific
   * branching. The same tokens build custom mappings, so a button minted with
   * {@link FlixelGamepadButton#of(String)} is polled exactly like the built-in ones.
   *
   * <p>Each connected controller is identified by a zero-based index. Player 1's controller is
   * index {@code 0}, player 2's is index {@code 1}, and so on. Query button states with
   * {@link FlixelGamepadInputManager#pressed(int, FlixelGamepadButton)},
   * {@link FlixelGamepadInputManager#justPressed(int, FlixelGamepadButton)}, and
   * {@link FlixelGamepadInputManager#justReleased(int, FlixelGamepadButton)}, or read analog axes with
   * {@link FlixelGamepadInputManager#getAxis(int, FlixelGamepadAxis)}.
   *
   * <p>Example:
   * <pre>{@code
   * // Check if player 1 pressed the A button this frame.
   * if (Flixel.gamepads.justPressed(0, FlixelGamepadButton.A)) {
   *   player.jump();
   * }
   *
   * // Read the left stick's horizontal axis for movement.
   * float horizontal = Flixel.gamepads.getAxis(0, FlixelGamepadAxis.LEFT_X);
   * player.setVelocityX(horizontal * MOVE_SPEED * elapsed);
   * }</pre>
   *
   * <p>Before {@link #start(FlixelGame, FlixelGameRunner)} runs, this holds
   * {@link FlixelNoopGamepadInputManager}, which never sees a gamepad, so reading it early is always
   * safe. Starting the game replaces it with a {@link FlixelDefaultGamepadInputManager}.
   *
   * @see FlixelGamepadButton
   * @see FlixelGamepadAxis
   */
  @NotNull
  public static FlixelGamepadInputManager gamepads = FlixelNoopGamepadInputManager.INSTANCE;

  /**
   * Game display integration for transparency helpers, opacity control, and OS-level window tweaks.
   *
   * <p>On desktop (LWJGL3), this field is replaced by a real implementation before
   * {@link Flixel#start(FlixelGame, FlixelGameRunner)} runs. On an unknown platform it falls back to
   * {@link FlixelNoopWindow}, which silently ignores every call, so you can always write
   * {@code Flixel.window.setOpacity(0.8f)} without wrapping it in a platform check.
   *
   * <p>Typical uses include transparent window backgrounds for overlay-style applications,
   * programmatic window repositioning, and toggling window decorations (title bar, border) at
   * runtime.
   *
   * <p>Example:
   * <pre>{@code
   * // Make the window semi-transparent.
   * Flixel.window.setOpacity(0.85f);
   *
   * // Remove the title bar and border.
   * Flixel.window.setDecorated(false);
   * }</pre>
   */
  @NotNull
  public static FlixelWindow window = FlixelNoopWindow.INSTANCE;

  /**
   * The single public surface for drawing and GPU state (the sprite batch, frame rate, vertical
   * sync, display modes, and pixel density).
   *
   * <p>The active graphics backend is installed here before {@link Flixel#start(FlixelGame, FlixelGameRunner)}
   * runs. Until then, and on headless targets, it falls back to {@link FlixelNoopGraphicsManager},
   * so calls are always safe to make. The underlying GPU library is never exposed; game code only
   * ever talks to this manager.
   *
   * <p>Example:
   *
   * <pre>{@code
   * // Grab the shared batch used throughout the game.
   * FlixelBatch batch = Flixel.graphics.getBatch();
   *
   * // Cap the frame rate and turn on vertical sync.
   * Flixel.graphics.setTargetFps(60);
   * Flixel.graphics.setVSync(true);
   * }</pre>
   */
  @NotNull
  public static FlixelGraphicsManager graphics = FlixelNoopGraphicsManager.INSTANCE;

  /**
   * The manager that draws every frame: each camera with the state on it, the global shaders, and
   * the overlay.
   *
   * <p>It also owns the window's background color and the render settings. See
   * {@link FlixelRenderManager}.
   *
   * <p>Example:
   * <pre>{@code
   * Flixel.render.bgColor.set(FlixelColor.BLUE); // The color behind every camera.
   * }</pre>
   */
  public static FlixelRenderManager render = new FlixelRenderManager();

  /**
   * The global overlay: a group drawn on top of every camera that stays on screen across state
   * switches, such as an FPS counter. It is off until you turn it on. See {@link FlixelOverlayManager}.
   *
   * <p>Example:
   * <pre>{@code
   * Flixel.overlay.add(fpsText);
   * Flixel.overlay.setEnabled(true);
   * }</pre>
   */
  public static FlixelOverlayManager overlay = new FlixelOverlayManager();

  /**
   * Host integration for toast notifications, taskbar attention signals, clipboard access and more.
   *
   * <p>This manager is typically what you would use to interact with the operating system or
   * environment the game is currently running on. A common case is checking what platform
   * is assigned for specific functionality, such as checking if it's on mobile and a mobile
   * button should be added.
   *
   * <p>Notifications can differ depending on the platform. For web, you need to request
   * permission first before sending one, otherwise {@link FlixelHostIntegration#supportsNotifications()}
   * will return false and sending a notification will do nothing.
   *
   * <p>Example:
   * <pre>{@code
   * // Show a non-blocking OS notification when a download finishes.
   * Flixel.host.requestNotificationPermission();
   * if (Flixel.host.supportsNotifications()) {
   *   Flixel.host.sendNotification("Download complete", "Your level pack is ready to play.");
   * }
   *
   * // Flash the taskbar button to get the user's attention.
   * Flixel.host.requestAttention();
   *
   * // Check the current platform.
   * if (Flixel.host.getPlatform() == FlixelPlatform.ANDROID) {
   *   addBackButton();
   * }
   * }</pre>
   */
  @NotNull
  public static FlixelHostIntegration host = FlixelNoopHostIntegration.INSTANCE;

  /**
   * Haptic (vibration) feedback for mobile devices.
   *
   * <p>On platforms without a vibration motor (desktop, web) this defaults to a silent no-op, so
   * all calls are always safe to make. Check {@link FlixelHaptics#isSupported()} first if your
   * game logic needs to know whether feedback will actually fire.
   *
   * <p>Example:
   *
   * <pre>{@code
   * // Short pulse when the player takes damage.
   * Flixel.haptics.vibrate(60);
   *
   * // Repeating heartbeat pattern (restarts from index 0) while a timer is critical.
   * Flixel.haptics.vibrate(new long[] { 0, 80, 120, 80, 600 }, 0);
   *
   * // Cancel when the timer ends.
   * Flixel.haptics.cancel();
   * }</pre>
   *
   * @see FlixelHaptics
   */
  @NotNull
  public static FlixelHaptics haptics = FlixelNoopHaptics.INSTANCE;

  /**
   * Marks named sections of work so an external profiler can show where time goes.
   *
   * <p>The framework already marks its per-frame phases (update, draw, state switches). Add your own
   * markers around expensive game code to see them next to those. Android installs a real
   * implementation that feeds the system trace (viewable in Perfetto and the Android Studio
   * profiler). Other platforms keep the default no-op, so calls are always safe and nearly free.
   *
   * <p>Example:
   *
   * <pre>{@code
   * Flixel.profiler.begin("game.pathfinding");
   * try {
   *   findPath();
   * } finally {
   *   Flixel.profiler.end();
   * }
   * }</pre>
   *
   * @see FlixelProfiler
   */
  @NotNull
  public static FlixelProfiler profiler = FlixelNoopProfiler.INSTANCE;

  /**
   * The game's input system: every input device, the listeners that hear all of them, and the
   * platform's input services.
   *
   * <p>This is the plumbing beneath {@link #keys}, {@link #mouse}, {@link #touches}, and
   * {@link #gamepads}. It keeps the list of every input device (the built-in ones first, then any you
   * {@linkplain FlixelInputs#add add}), lets you listen to all of them at once, and runs platform
   * services such as text entry. The built-in managers register their event listeners with it, and
   * you can register your own {@link FlixelKeyboardListener}, {@link FlixelMouseListener}, or
   * {@link FlixelTouchListener}.
   *
   * <p>The platform's version is installed here before
   * {@link Flixel#start(FlixelGame, FlixelGameRunner)}. Until then (and on headless sessions) it is a
   * {@link FlixelDefaultInputs} with no platform behind it, which reports nothing pressed, so reads
   * are always safe.
   *
   * <p>Example:
   *
   * <pre>{@code
   * // Add a custom device and read it like any other.
   * MidiPad pad = Flixel.inputs.add(new MidiPad());
   * if (pad.justPressed(36)) {
   *   kickDrum.play();
   * }
   *
   * // Register a custom keyboard listener.
   * Flixel.inputs.addKeyboardListener(new FlixelKeyboardListener() {
   *   @Override
   *   public void keyDown(int keycode) {
   *     if (keycode == FlixelKey.F7) {
   *       triggerDebugFunction();
   *     }
   *   }
   * });
   * }</pre>
   *
   * @see FlixelInputs
   */
  @NotNull
  public static FlixelInputs inputs = new FlixelDefaultInputs();

  /**
   * The file system used to read assets, save data, and any other files the game needs.
   *
   * <p>This is the seam beneath every file read in FlixelGDX. Open a handle from one of its roots
   * (for example {@link FlixelFiles#internal internal} for bundled assets or
   * {@link FlixelFiles#external external} for save data), then query or read it. Asset loading, fonts,
   * and sounds all resolve their files through here.
   *
   * <p>The active backend is installed here before {@link Flixel#start(FlixelGame, FlixelGameRunner)}.
   * Until then (and on headless sessions) it is a safe no-op that reports every file as missing, so reads
   * never crash.
   *
   * <p>Example:
   *
   * <pre>{@code
   * FlixelFile level = Flixel.files.internal("levels/level1.json");
   * if (level.exists()) {
   *   parseLevel(level.readString());
   * }
   * }</pre>
   *
   * @see FlixelFiles
   */
  @NotNull
  public static FlixelFiles files = FlixelNoopFiles.INSTANCE;

  /**
   * The current machine and program layout: memory usage, whether the game runs from a JAR or an
   * IDE, the working directory, and where log files should go.
   *
   * <p>All of this is platform-specific, so like {@link #host} and {@link #window} it is a backend
   * seam. Desktop JVM builds install {@code FlixelJvmRuntimeDevice} here before
   * {@link Flixel#start(FlixelGame, FlixelGameRunner)}. Until then (and on platforms that cannot
   * report it) it falls back to {@link FlixelNoopRuntimeDevice}, so calls are always safe.
   *
   * <p>Example:
   *
   * <pre>{@code
   * if (Flixel.runtime.isRunningFromJar()) {
   *   // Behavior for a packaged build.
   * }
   * }</pre>
   *
   * @see FlixelRuntimeDevice
   */
  @NotNull
  public static FlixelRuntimeDevice runtime = FlixelNoopRuntimeDevice.INSTANCE;

  /**
   * Global timescale applied to the game's update loop each frame.
   *
   * <p>{@code 1f} is normal speed; values below {@code 1f} slow the game down, values above {@code 1f} speed it up.
   * The raw platform delta is clamped to [{@link #MIN_ELAPSED}, {@link #MAX_ELAPSED}] first, then multiplied by
   * this value before being stored in the active game and passed to {@code update()}. All systems that read
   * {@link #getElapsed()} (such as physics, animations, tweens, timers, and camera follow) are affected uniformly.
   */
  public static float timeScale = 1f;

  /**
   * Automatically applies the globally set {@link #setAntialiasing(boolean) antialiasing} value for any
   * member added to the current {@link FlixelState}.
   *
   * <p>Note that when this value is set to {@code true}, any {@link FlixelSprite}'s / {@link FlixelAntialiasable}'s
   * antialiasing property will be ignored.
   */
  public static boolean applyAntialiasingOnStateAdd = false;

  /**
   * Whether the game should pause audio and throttle the frame rate when the window loses focus.
   *
   * <p>When {@code true} (the default), audio is paused and the update loop suspends whenever the
   * game window loses focus. The render loop continues at a low background frame rate so the window
   * stays responsive, then both audio and updates resume automatically when focus returns.
   *
   * <p>Set this to {@code false} to keep the game running at full speed in the background. Note
   * that on mobile if this is {@code false}, audio will keep playing when the app is not focused.
   */
  public static boolean autoPause = true;

  /**
   * World bounds used by {@link #overlap} and {@link #collide} for broad-phase culling.
   * Objects that lie completely outside these bounds are skipped by collision checks.
   * Format: {@code [x, y, width, height]}. Defaults to a very large area.
   */
  @SuppressWarnings("jlint:naming")
  private static final float[] worldBounds = { -10000f, -10000f, 20000f, 20000f };

  /** Profiler section name for {@link #switchState}. */
  private static final String TRACE_SWITCH_STATE = "flixel.switchState";

  /** The camera currently being drawn in {@link FlixelDrawable#draw(FlixelBatch)}. */
  @Nullable
  private static FlixelCamera drawCamera;

  /** Whether the game should use antialiasing globally. */
  private static boolean antialiasing = false;

  /**
   * Starts the entire Flixel system and runs the game.
   *
   * <p>This is the single entry point a launcher calls. It runs the {@link FlixelBootManager#getBeforeStart()}
   * callbacks, wires up every core system Flixel needs ({@link FlixelAssetManager}, the audio
   * system, input managers, the logger, and more), runs the {@link FlixelBootManager#getAfterStart()}
   * callbacks, and finally hands the game to the given platform {@link FlixelGameRunner}, which
   * owns the update/draw loop from there.
   *
   * <p>Missing platform pieces never crash startup: any backend hook that was not installed
   * (alerter, sound factory, log site resolver) simply stays a safe no-op. Advanced users can
   * swap implementations from an {@link FlixelBootManager#getAfterStart()} callback before any core
   * system reads them.
   *
   * <p>Game code does not call this directly. The platform launcher builds the backend runner and
   * calls it for you, so starting a game is a single line:
   *
   * <pre>{@code
   * public static void main(String[] args) {
   *   FlixelDesktopLauncher.launch(new MyGame());
   * }
   * }</pre>
   *
   * @param gameInstance The {@link FlixelGame} instance to run.
   * @param runner The platform runner that owns the window and the update/draw loop. Use
   *     {@link FlixelGameRunner#NOOP} for headless sessions and tests.
   */
  public static void start(@NotNull FlixelGame gameInstance, @NotNull FlixelGameRunner runner) {
    if (boot.isInitialized()) {
      warn("Flixel.start(...) was called more than once; ignoring the extra call.");
      return;
    }

    // Always configure the crash handler before anything else.
    runtime.setCrashHandler((thread, throwable) -> {
      String logs = FlixelExceptionUtil.getFullExceptionMessage(throwable);
      String threadName = thread != null ? thread.getName() : "main";
      String msg = "There was an uncaught exception on thread \"" + threadName + "\"!\n" + logs;
      error("There was an uncaught exception on thread \"{}\"!", threadName, throwable);
      alert.error("Uncaught Exception", msg);
      // It's possible that something in boot.beforeStart can throw an exception, so we add a
      // guard here before the game object is assigned, because who wants a crash handler
      // that crashes while trying to say it crashed?
      if (game != null) {
        // A state that crashed partway through create() can throw again while being destroyed
        // (for example a field that was never assigned). Report that secondary failure, but never
        // let it replace the original error or escape the handler and kill the process.
        try {
          game.destroy();
        } catch (Throwable destroyError) {
          error("The game also failed to clean up after the crash.", destroyError);
        }
      }
      // Close the game only on desktop to avoid issues on web and compliance with iOS guidelines.
      FlixelPlatform platform = host.getPlatform();
      if (platform == FlixelPlatform.DESKTOP) {
        window.setAbsorbCloseRequests(false);
        quit();
      }
    });

    FlixelArray<Runnable> beforeCallbacks = boot.getBeforeStart();
    for (int i = 0; i < beforeCallbacks.getSize(); i++) {
      beforeCallbacks.get(i).run();
    }

    game = gameInstance;

    // Initialize the core systems.
    keys = new FlixelDefaultKeyInputManager();
    save = new FlixelSave();
    mouse = new FlixelDefaultMouseInputManager();
    touches = new FlixelDefaultTouchManager();
    gamepads = new FlixelDefaultGamepadInputManager();
    sound = new FlixelDefaultSoundManager(FlixelDefaultSoundManager.defaultFactory);

    FlixelTween.registerTweenType(FlixelGoalTween.class, () -> new FlixelGoalTween(null))
        .registerTweenType(FlixelNumTween.class, () -> new FlixelNumTween(0, 0, null, null))
        .registerTweenType(FlixelAngleTween.class, () -> new FlixelAngleTween(null))
        .registerTweenType(FlixelColorTween.class, () -> new FlixelColorTween(null))
        .registerTweenType(FlixelShakeTween.class, () -> new FlixelShakeTween(null))
        .registerTweenType(FlixelFlickerTween.class, () -> new FlixelFlickerTween(null))
        .registerTweenType(FlixelLinearMotion.class, () -> new FlixelLinearMotion(null))
        .registerTweenType(FlixelCircularMotion.class, () -> new FlixelCircularMotion(null))
        .registerTweenType(FlixelQuadMotion.class, () -> new FlixelQuadMotion(null))
        .registerTweenType(FlixelCubicMotion.class, () -> new FlixelCubicMotion(null))
        .registerTweenType(FlixelLinearPath.class, () -> new FlixelLinearPath(null))
        .registerTweenType(FlixelQuadPath.class, () -> new FlixelQuadPath(null));

    registerShutdownListeners();

    boot.markInitialized();

    FlixelArray<Runnable> afterCallbacks = boot.getAfterStart();
    for (int i = 0; i < afterCallbacks.getSize(); i++) {
      afterCallbacks.get(i).run();
    }

    runner.run(gameInstance);
  }

  /**
   * Switches to the state produced by the given factory.
   *
   * <p>The factory is called immediately to obtain the new state, then stored so that
   * {@link #resetState()} can call it again later to get a fresh instance.
   *
   * <p>Example:
   * <pre>{@code
   * Flixel.switchState(() -> new GameplayState());
   * }</pre>
   *
   * @param stateFactory A factory that returns the new {@link FlixelState} to enter. Must not be
   *     {@code null} and must not return {@code null}.
   */
  public static void switchState(@NotNull Supplier<FlixelState> stateFactory) {
    switchState(stateFactory, true);
  }

  /**
   * Switches to the state produced by the given factory.
   *
   * @param stateFactory A factory that returns the new {@link FlixelState} to enter. Must not be
   *     {@code null} and must not return {@code null}.
   * @param clearTweens Should all active tweens be canceled and their pools be cleared?
   */
  public static void switchState(@NotNull Supplier<FlixelState> stateFactory, boolean clearTweens) {
    switchState(stateFactory, clearTweens, true);
  }

  /**
   * Switches to the state produced by the given factory.
   *
   * @param stateFactory A factory that returns the new {@link FlixelState} to enter. Must not be
   *     {@code null} and must not return {@code null}.
   * @param clearTweens Should all active tweens be canceled and their pools be cleared?
   * @param clearTimers Should all active timers be canceled?
   */
  public static void switchState(@NotNull Supplier<FlixelState> stateFactory, boolean clearTweens,
      boolean clearTimers) {
    switchState(stateFactory, clearTweens, clearTimers, true);
  }

  /**
   * Switches to the state produced by the given factory.
   *
   * <p>This is the primary overload all others delegate to. The factory is invoked once to
   * obtain the state, then retained as {@link #currentStateFactory} so {@link #resetState()}
   * can produce a fresh instance without any extra work from the caller.
   *
   * @param stateFactory A factory that returns the new {@link FlixelState} to enter. Must not be
   *     {@code null} and must not return {@code null}.
   * @param clearTweens Should all active tweens be canceled and their pools be cleared?
   * @param clearTimers Should all active timers be canceled?
   * @param triggerGC Should Java's garbage collector be triggered for memory cleanup?
   */
  public static void switchState(@NotNull Supplier<FlixelState> stateFactory, boolean clearTweens, boolean clearTimers,
      boolean triggerGC) {
    Objects.requireNonNull(stateFactory, "State factory cannot be null.");
    profiler.begin(TRACE_SWITCH_STATE);
    try {
      FlixelState newState = stateFactory.get();

      StateSwitchSignalData preData = new StateSwitchSignalData(state, clearTweens, clearTimers);
      Signals.preStateSwitch.dispatch(preData);
      managers.preStateSwitch(preData);

      if (!boot.isInitialized()) {
        throw new IllegalStateException("Flixel has not been initialized yet.");
      }
      if (state != null) {
        state.destroy();
      }
      // The cameras reset, and the sound, tween, and timer managers clear what belonged to the old state.
      managers.onStateSwitch(preData);
      state = Objects.requireNonNull(newState, "State factory must not return null.");
      state.ensureMembers();
      state.create();
      currentStateFactory = stateFactory;

      if (triggerGC) {
        System.gc();
      }

      StateSwitchSignalData postData = new StateSwitchSignalData(state, clearTweens, clearTimers);
      managers.postStateSwitch(postData);
      Signals.postStateSwitch.dispatch(postData);
    } finally {
      profiler.end();
    }
  }

  /**
   * Logs a debug message.
   *
   * <p>Debug messages are verbose and low-priority; they help while developing a game. The message is logged through
   * {@link #log}, using its tag.
   *
   * @param message The message to log.
   */
  public static void debug(Object message) {
    log.debug(message);
  }

  /**
   * Logs a debug message with one argument.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void debug(String format, Object a1) {
    log.debug(format, a1);
  }

  /**
   * Logs a debug message with two arguments.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument.
   * @param a2 The second argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void debug(String format, Object a1, Object a2) {
    log.debug(format, a1, a2);
  }

  /**
   * Logs a debug message with three arguments.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument.
   * @param a2 The second argument.
   * @param a3 The third argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void debug(String format, Object a1, Object a2, Object a3) {
    log.debug(format, a1, a2, a3);
  }

  /**
   * Logs a debug message with any number of arguments. Prefer the fixed-argument overloads when you have three or
   * fewer arguments, because they do not create an array.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param args The arguments. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void debug(String format, Object... args) {
    log.debug(format, args);
  }

  /**
   * Logs a generic informational message.
   *
   * <p>This is likely the method you will use the most, as it is for general messages that do not fit the other
   * levels. The message is logged through {@link #log}, using its tag.
   *
   * @param message The message to log.
   */
  public static void info(Object message) {
    log.info(message);
  }

  /**
   * Logs a generic informational message with one argument.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void info(String format, Object a1) {
    log.info(format, a1);
  }

  /**
   * Logs a generic informational message with two arguments.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument.
   * @param a2 The second argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void info(String format, Object a1, Object a2) {
    log.info(format, a1, a2);
  }

  /**
   * Logs a generic informational message with three arguments.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument.
   * @param a2 The second argument.
   * @param a3 The third argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void info(String format, Object a1, Object a2, Object a3) {
    log.info(format, a1, a2, a3);
  }

  /**
   * Logs a generic informational message with any number of arguments. Prefer the fixed-argument overloads when you have three or
   * fewer arguments, because they do not create an array.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param args The arguments. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void info(String format, Object... args) {
    log.info(format, args);
  }

  /**
   * Logs a warning message.
   *
   * <p>Use it for problems that are not errors, but should be looked at. The message is logged through {@link #log},
   * using its tag.
   *
   * @param message The message to log.
   */
  public static void warn(Object message) {
    log.warn(message);
  }

  /**
   * Logs a warning message with one argument.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void warn(String format, Object a1) {
    log.warn(format, a1);
  }

  /**
   * Logs a warning message with two arguments.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument.
   * @param a2 The second argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void warn(String format, Object a1, Object a2) {
    log.warn(format, a1, a2);
  }

  /**
   * Logs a warning message with three arguments.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument.
   * @param a2 The second argument.
   * @param a3 The third argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void warn(String format, Object a1, Object a2, Object a3) {
    log.warn(format, a1, a2, a3);
  }

  /**
   * Logs a warning message with any number of arguments. Prefer the fixed-argument overloads when you have three or
   * fewer arguments, because they do not create an array.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param args The arguments. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void warn(String format, Object... args) {
    log.warn(format, args);
  }

  /**
   * Logs an error message.
   *
   * <p>Use it for something that is wrong and needs attention. To attach an exception, pass it as the last argument,
   * for example {@code Flixel.error("Save failed", exception)}. The message is logged through {@link #log}, using its
   * tag.
   *
   * @param message The message to log.
   */
  public static void error(Object message) {
    log.error(message);
  }

  /**
   * Logs an error message with one argument.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void error(String format, Object a1) {
    log.error(format, a1);
  }

  /**
   * Logs an error message with two arguments.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument.
   * @param a2 The second argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void error(String format, Object a1, Object a2) {
    log.error(format, a1, a2);
  }

  /**
   * Logs an error message with three arguments.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param a1 The first argument.
   * @param a2 The second argument.
   * @param a3 The third argument. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void error(String format, Object a1, Object a2, Object a3) {
    log.error(format, a1, a2, a3);
  }

  /**
   * Logs an error message with any number of arguments. Prefer the fixed-argument overloads when you have three or
   * fewer arguments, because they do not create an array.
   *
   * @param format The message, where each {@code {}} is replaced by the next argument.
   * @param args The arguments. A trailing {@link Throwable} that no placeholder uses becomes the exception.
   */
  public static void error(String format, Object... args) {
    log.error(format, args);
  }

  /**
   * Returns the game's fixed design width in game pixels, as set by {@link FlixelConfig}.
   *
   * <p>This is the width your game logic is authored against. It never changes at runtime, no matter
   * the window size, fullscreen state, render resolution, or viewport policy, so it is the value to
   * use when laying things out against the game's own coordinate space (for example, centering).
   *
   * <p>If you instead want the width of the world that is actually visible on screen (which an
   * extend-style viewport can grow beyond the design width) use {@link #getVisibleWidth()}.
   *
   * @return The fixed design width in game pixels.
   */
  public static int getDesignWidth() {
    return config.getWidth();
  }

  /**
   * Returns the game's fixed design height in game pixels, as set by {@link FlixelConfig}.
   *
   * @return The fixed design height in game pixels.
   * @see #getDesignWidth()
   */
  public static int getDesignHeight() {
    return config.getHeight();
  }

  /**
   * Returns the width of the world that is currently visible on screen, in game pixels.
   *
   * <p>When cameras are active this is the first camera's viewport world width, which reflects the
   * active viewport policy: it equals {@link #getDesignWidth()} for a letterboxing (FIT) viewport,
   * but an extend-style viewport grows it to fill the screen. Unlike {@link #getDesignWidth()}, this
   * can change when the window is resized, so reach for it (not the design width) when you want to
   * scale or place things relative to the actual visible screen area.
   *
   * @return The visible world width in game pixels.
   */
  public static int getVisibleWidth() {
    if (!cameras.isEmpty()) {
      return (int) cameras.first().getWorldWidth();
    }
    return config.getWidth();
  }

  /**
   * Returns the height of the world that is currently visible on screen, in game pixels.
   *
   * @return The visible world height in game pixels.
   * @see #getVisibleWidth()
   */
  public static int getVisibleHeight() {
    if (!cameras.isEmpty()) {
      return (int) cameras.first().getWorldHeight();
    }
    return config.getHeight();
  }

  /**
   * Requests that the game quits.
   *
   * <p>This is a convenience that forwards to {@link FlixelWindow#close()}. If the window is
   * absorbing close requests (see {@link FlixelWindow#setAbsorbCloseRequests(boolean)}), that
   * still applies. On web and mobile, where the host owns the lifecycle, this may do nothing.
   */
  public static void quit() {
    window.close();
  }

  /**
   * Returns the capped elapsed time (in seconds) for the current frame. This value is clamped
   * between {@link #MIN_ELAPSED} and {@link #MAX_ELAPSED} and scaled by {@link #timeScale}.
   *
   * @return The elapsed time in seconds for the current frame, scaled by {@link #timeScale}.
   */
  public static float getElapsed() {
    return game.getElapsed();
  }

  /**
   * Returns the raw platform delta (in seconds) for the current frame, clamped to
   * [{@link #MIN_ELAPSED}, {@link #MAX_ELAPSED}] but not multiplied by {@link #timeScale}.
   * Use this when you need actual wall-clock frame time regardless of the active timescale.
   *
   * @return The raw elapsed time in seconds for the current frame, unaffected by {@link #timeScale}.
   */
  public static float getRawElapsed() {
    return game.getRawElapsed();
  }

  /**
   * Returns {@code true} when the current runtime mode is {@link FlixelRuntimeMode#DEBUG}.
   *
   * @return {@code true} if the runtime is in debug mode, {@code false} otherwise.
   */
  public static boolean isDebugMode() {
    return runtime.getMode() == FlixelRuntimeMode.DEBUG;
  }

  /**
   * Refreshes the current state by invoking the factory last set by {@link #switchState(Supplier)}.
   * Does nothing if the factory is {@code null}.
   *
   * <p>This is the equivalent of calling {@code Flixel.switchState(() -> new CurrentState())}.
   */
  public static void resetState() {
    Objects.requireNonNull(game, "Game is not initialized. Call start(...) first.");
    var factory = currentStateFactory;
    if (factory != null) {
      switchState(factory, true, true, true);
    }
  }

  /**
   * The camera currently being drawn in {@link FlixelDrawable#draw(FlixelBatch)},
   * or {@code null} if not in a camera pass.
   *
   * @return The active draw camera, or {@code null} if no camera pass is in progress.
   */
  @Nullable
  public static FlixelCamera getDrawCamera() {
    return drawCamera;
  }

  /**
   * Sets the camera currently being drawn, which {@link #getDrawCamera()} returns.
   *
   * <p>The render manager sets this around every camera pass and clears it with {@code null} once the
   * pass ends. Only call it from a custom renderer that runs its own camera passes.
   *
   * @param camera The camera being drawn, or {@code null} once the pass ends.
   */
  public static void setDrawCamera(@Nullable FlixelCamera camera) {
    drawCamera = camera;
  }

  /**
   * Whether something with the given {@code cameras} list should render during the current draw pass.
   *
   * <p>When {@code cameras} is {@code null} or empty, the result follows
   * {@link FlixelCamera#defaultDrawTarget} of the current draw camera: the object is drawn there
   * only if that camera accepts objects that did not explicitly list any cameras of their own.
   * Otherwise, the object is drawn only if {@link #getDrawCamera()} is reference-equal to an entry
   * in {@code cameras}.
   *
   * @param cameras The camera list to check against, or {@code null} to defer to the current draw
   *     camera's {@link FlixelCamera#defaultDrawTarget}.
   * @return {@code true} if the object should be drawn on the current draw camera.
   */
  public static boolean isOnDrawCamera(@Nullable FlixelCamera[] cameras) {
    FlixelCamera active = drawCamera;
    if (active == null) {
      return true;
    }
    if (cameras == null || cameras.length == 0) {
      return active.defaultDrawTarget;
    }
    for (FlixelCamera c : cameras) {
      if (c == active) {
        return true;
      }
    }
    return false;
  }

  public static boolean isAntialiasing() {
    return antialiasing;
  }

  /**
   * Sets antialiasing to be applied to all {@link FlixelSprite} / {@link FlixelAntialiasable} objects.
   *
   * <p>Calling this function automatically updates the current state. Note that if you want this
   * value to actually apply to any {@link FlixelSprite} / {@link FlixelAntialiasable} object being
   * added to a {@link FlixelState}, set {@link #applyAntialiasingOnStateAdd} to {@code true}.
   *
   * <p>After propagating the new value to every state member, this method calls
   * {@link #refreshAntialiasing()} to guarantee that members sharing the same underlying texture
   * end up with a consistent filter. See that method's documentation for details.
   *
   * @param enabled If antialiasing should be applied to all current
   *     {@link FlixelSprite} / {@link FlixelAntialiasable} objects.
   */
  public static void setAntialiasing(boolean enabled) {
    if (enabled == antialiasing) {
      return;
    }
    antialiasing = enabled;

    if (state == null) {
      return;
    }

    var members = state.getMembers();
    if (members == null) {
      return;
    }
    var mbrs = members.begin();
    for (int i = 0; i < members.getSize(); i++) {
      var member = mbrs[i];
      if (member == null) {
        continue;
      }
      if (member instanceof FlixelAntialiasable m) {
        m.setAntialiasing(enabled);
      }
    }
    members.end();
    refreshAntialiasing();
  }

  /**
   * Re-applies texture filter settings for every {@link FlixelAntialiasable} member of the current
   * state in a two-pass order that resolves conflicts on shared textures.
   *
   * <p>Texture filtering is a property of the texture object itself, not of each individual
   * sprite. When multiple sprites share the same underlying texture (for example, every arrow in a
   * rhythm game's strumline atlas), the last call sets the filter for the texture directly, regardless
   * of which sprite made the call. This can leave sprites with {@code antialiasing = true} rendering with
   * a nearest-neighbor filter if a sprite with {@code antialiasing = false} that
   * uses the same texture was set up last.
   *
   * <p>This method fixes that by always processing members in two passes:
   * <ol>
   *   <li>First, all members whose {@code antialiasing} flag is {@code false} re-apply Nearest.</li>
   *   <li>Then, all members whose {@code antialiasing} flag is {@code true} re-apply Linear.</li>
   * </ol>
   * Because the Linear pass runs last, any texture shared between a "smooth" and a "pixelated"
   * member will end up with a linear (bilinear) filter, matching what a developer who requested
   * antialiasing would expect.
   *
   * <p>Call this after finishing the setup of a state (for example, at the end of
   * {@link FlixelState#create()}), especially when some state members share textures but have
   * different antialiasing settings.
   *
   * <p>Example usage:
   * <pre>{@code
   * @Override
   * public void create() {
   *   // ... add all sprites, groups, etc. ...
   *   Flixel.refreshAntialiasing();
   * }
   * }</pre>
   */
  public static void refreshAntialiasing() {
    if (state == null) {
      return;
    }
    var members = state.getMembers();
    if (members == null) {
      return;
    }

    var mbrs = members.begin();
    for (int i = 0; i < members.getSize(); i++) {
      var member = mbrs[i];
      if (member instanceof FlixelAntialiasable m && !m.isAntialiasing()) {
        m.setAntialiasing(false);
      }
    }
    members.end();

    mbrs = members.begin();
    for (int i = 0; i < members.getSize(); i++) {
      var member = mbrs[i];
      if (member instanceof FlixelAntialiasable m && m.isAntialiasing()) {
        m.setAntialiasing(true);
      }
    }
    members.end();
  }

  /**
   * Returns the world bounds used for collision broad-phase culling.
   *
   * <p>{@link #overlap} and {@link #collide} skip any object that lies completely outside these bounds.
   * The returned array is {@code [x, y, width, height]}.
   *
   * @return A float array of length 4 containing {@code [x, y, width, height]}.
   */
  public static float[] getWorldBounds() {
    return worldBounds;
  }

  /**
   * Sets the world bounds used for collision culling.
   *
   * <p>{@link #overlap} and {@link #collide} skip any object that lies completely outside these bounds,
   * so make them cover your whole level if it is larger than the default 20,000 by 20,000 pixel area
   * centered on the origin.
   *
   * @param x Left edge of the world.
   * @param y Top edge of the world.
   * @param width Width of the world in pixels.
   * @param height Height of the world in pixels.
   */
  public static void setWorldBounds(float x, float y, float width, float height) {
    worldBounds[0] = x;
    worldBounds[1] = y;
    worldBounds[2] = width;
    worldBounds[3] = height;
  }

  /**
   * Checks for overlaps between two objects or groups. Can be called with
   * any combination of single {@link FlixelObject}s and {@link FlixelGroupable}s.
   *
   * <p>Groups are flattened (nested groups included), and objects that do not exist or lie completely
   * outside the {@linkplain #setWorldBounds(float, float, float, float) world bounds} are skipped. When
   * both sides hold many objects, the objects are sorted into a uniform spatial grid first, so only
   * objects that are near each other are tested. When one side is small (for example a single player
   * against a group of coins), every pair is tested directly, because that is faster. Either way, the
   * call creates no garbage, as long as the callbacks are stored in fields instead of being written as
   * new lambdas every frame.
   *
   * <p>A callback may safely call {@code overlap(...)} or {@code collide(...)} again.
   *
   * <p>Example usage:
   * <pre>{@code
   * // Store the callbacks in fields so no lambda is created every frame.
   * private final BiConsumer<FlixelObject, FlixelObject> onHit = (bullet, enemy) -> {
   *   bullet.kill();
   *   enemy.kill();
   * };
   * private final BiPredicate<FlixelObject, FlixelObject> canHit = (bullet, enemy) -> !enemy.isKilled();
   *
   * @Override
   * public void update(float elapsed) {
   *   super.update(elapsed);
   *   Flixel.overlap(bullets, enemies, onHit, canHit);
   * }
   * }</pre>
   *
   * @param objectOrGroup1 First object or group (may be {@code null} to use the current state).
   * @param objectOrGroup2 Second object or group (may be {@code null} to use the current state).
   * @param notifyCallback Called for each overlapping pair. May be {@code null}.
   * @param processCallback If provided, must return {@code true} for the pair to count as overlapping.
   *   It returns a plain {@code boolean}, so nothing is boxed. Pass {@code null} for simple AABB overlap.
   * @return {@code true} if any overlaps were detected.
   */
  public static boolean overlap(@Nullable FlixelBasic objectOrGroup1,
      @Nullable FlixelBasic objectOrGroup2,
      @Nullable BiConsumer<FlixelObject, FlixelObject> notifyCallback,
      @Nullable BiPredicate<FlixelObject, FlixelObject> processCallback) {
    if (objectOrGroup1 == null) {
      objectOrGroup1 = state;
    }
    if (objectOrGroup2 == null) {
      objectOrGroup2 = state;
    }
    if (objectOrGroup1 == null || objectOrGroup2 == null) {
      return false;
    }
    return FlixelCollisionGrid.overlap(objectOrGroup1, objectOrGroup2, notifyCallback, processCallback);
  }

  /**
   * Shorthand for {@link #overlap(FlixelBasic, FlixelBasic, BiConsumer, BiPredicate)}
   * with no callbacks.
   *
   * @param objectOrGroup1 First object or group (may be {@code null} to use the current state).
   * @param objectOrGroup2 Second object or group (may be {@code null} to use the current state).
   * @return {@code true} if any overlaps were detected.
   */
  public static boolean overlap(@Nullable FlixelBasic objectOrGroup1, @Nullable FlixelBasic objectOrGroup2) {
    return overlap(objectOrGroup1, objectOrGroup2, null, null);
  }

  /**
   * Checks for overlaps and separates colliding objects. Equivalent to calling
   * {@link #overlap} with {@link FlixelObject#separate} as the process callback.
   *
   * @param objectOrGroup1 First object or group.
   * @param objectOrGroup2 Second object or group.
   * @param notifyCallback Called for each pair that was separated. May be {@code null}.
   * @return {@code true} if any objects were separated.
   */
  public static boolean collide(@Nullable FlixelBasic objectOrGroup1,
      @Nullable FlixelBasic objectOrGroup2,
      @Nullable BiConsumer<FlixelObject, FlixelObject> notifyCallback) {
    return overlap(objectOrGroup1, objectOrGroup2, notifyCallback, FlixelObject::separate);
  }

  /**
   * Shorthand for {@link #collide(FlixelBasic, FlixelBasic, BiConsumer)} with
   * no {@code notifyCallback}.
   *
   * @param objectOrGroup1 First object or group.
   * @param objectOrGroup2 Second object or group.
   * @return {@code true} if any objects were separated.
   */
  public static boolean collide(@Nullable FlixelBasic objectOrGroup1,
      @Nullable FlixelBasic objectOrGroup2) {
    return collide(objectOrGroup1, objectOrGroup2, null);
  }

  /**
   * Registers the framework's own listeners on the close signals.
   *
   * <p>After every manager was destroyed, {@link #assets} is replaced with the no-op manager so late
   * code never reaches a destroyed one. File logging stops last of all, after every
   * {@link Signals#postGameClose} listener ran, so their messages still reach the log file. To make
   * sure it runs after listeners added at any time, it is added to {@code postGameClose} only once the
   * game starts closing.
   */
  static void registerShutdownListeners() {
    Signals.postGameClose.add(data -> assets = FlixelNoopAssetManager.INSTANCE);
    Signals.preGameClose.add(data -> Signals.postGameClose.addOnce(last -> log.stopFileLogging()));
  }

  /**
   * Creates the manager registry with a slot for every built-in manager.
   *
   * <p>Each slot reads its field (or global instance) every time a hook runs, rather than holding
   * the object, so the fields can be replaced at any time. The lookups are lambdas instead of
   * direct references so that creating the registry does not load those classes early.
   *
   * @return The new registry.
   */
  private static FlixelManagers createManagers() {
    FlixelManagers list = new FlixelManagers();
    list.add(() -> assets, FlixelManager.ORDER_ASSETS);
    list.add(() -> FlixelFontRegistry.MANAGER, FlixelManager.ORDER_FONTS);
    list.add(() -> render, FlixelManager.ORDER_RENDER);
    list.add(() -> cameras, FlixelManager.ORDER_CAMERAS);
    list.add(() -> overlay, FlixelManager.ORDER_OVERLAY);
    list.add(() -> keys, FlixelManager.ORDER_KEYS);
    list.add(() -> mouse, FlixelManager.ORDER_MOUSE);
    list.add(() -> touches, FlixelManager.ORDER_TOUCHES);
    list.add(() -> gamepads, FlixelManager.ORDER_GAMEPADS);
    list.add(() -> FlixelActionSets.MANAGER, FlixelManager.ORDER_ACTIONS);
    list.add(() -> debug, FlixelManager.ORDER_DEBUG);
    list.add(() -> FlixelTween.getGlobalManager(), FlixelManager.ORDER_TWEENS);
    list.add(() -> FlixelTimer.getGlobalManager(), FlixelManager.ORDER_TIMERS);
    list.add(() -> sound, FlixelManager.ORDER_SOUND);
    return list;
  }

  /**
   * Contains all the global events that get dispatched when something happens in the game.
   *
   * <p>This includes anything from the screen being switched, the game updating every frame, and
   * just about everything you can think of.
   *
   * <p><b>NOTE:</b> Anything with the {@code pre} and {@code post} prefixes always mean the
   * same thing. If a signal has {@code pre}, then the signal gets ran BEFORE any functionality is
   * executed, and {@code post} means AFTER all functionality was executed.
   *
   * <p><b>WARNING:</b> Calling {@link FlixelSignal#clear()} on any signal in this class is a
   * no-op and will not remove any listeners. These signals are shared across the entire framework,
   * and clearing them would silently break any extension, library, or game system that subscribed
   * to them. Use {@link FlixelSignal#remove(FlixelSignal.SignalHandler)} to unsubscribe a specific
   * listener instead.
   */
  public static final class Signals {

    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<UpdateSignalData> preUpdate = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<UpdateSignalData> postUpdate = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<Void> preDraw = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<Void> postDraw = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<StateSwitchSignalData> preStateSwitch = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<StateSwitchSignalData> postStateSwitch = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<Void> preGameClose = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<Void> postGameClose = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<Void> gameSuspended = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<GamePausedSignalData> gamePaused = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<Void> windowFocused = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<Void> windowUnfocused = new FlixelLifecycleSignal<>();
    @SuppressWarnings("jlint:naming")
    public static final FlixelSignal<Void> windowMinimized = new FlixelLifecycleSignal<>();

    private Signals() {}

    private static final class FlixelLifecycleSignal<T> extends FlixelSignal<T> {

      @Override
      public void clear() {}
    }
  }

  private Flixel() {}
}
