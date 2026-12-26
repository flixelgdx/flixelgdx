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
package org.flixelgdx.manager;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelCamera;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.functional.FlixelCreatable;
import org.flixelgdx.functional.FlixelDestroyable;
import org.flixelgdx.functional.FlixelUpdatable;
import org.flixelgdx.graphics.FlixelBatch;
import org.flixelgdx.signal.FlixelSignalData.StateSwitchSignalData;
import org.jetbrains.annotations.NotNull;

/**
 * An object that follows the game's global lifecycle, from creation to destruction.
 *
 * <p>Every hook has an empty default, so a manager only overrides the hooks it needs. Register
 * a manager with {@link FlixelManagers#add(FlixelManager)}, usually through {@link Flixel#managers}.
 *
 * <p>The framework's own systems are managers too, and each one has a fixed order (the
 * {@code ORDER_*} constants below). They are spaced apart so your manager can slip in between
 * two of them. For example, a manager with an order between {@link #ORDER_ACTIONS} and
 * {@link #ORDER_DEBUG} sees this frame's input before the debugger takes the input it owns:
 * <pre>{@code
 * @Override
 * public int getOrder() {
 *   return FlixelManager.ORDER_ACTIONS + 50;
 * }
 * }</pre>
 *
 * <p>One frame calls the hooks in this order:
 * <ol>
 *   <li>{@link #beginFrame()}, at the start of the frame.</li>
 *   <li>{@link #preUpdate(float)}, at the start of the update pass.</li>
 *   <li>{@link #update(float)}, right before the state updates.</li>
 *   <li>The state updates.</li>
 *   <li>{@link #postUpdate(float)}, after the state. The cameras and the global overlay update here.</li>
 *   <li>{@link #preDraw(FlixelBatch)}, before anything is drawn.</li>
 *   <li>{@link #draw(FlixelBatch)}, the main draw pass. {@link Flixel#render} draws the cameras
 *       here, and during that it calls {@link #drawCamera(FlixelCamera, FlixelBatch)} once for each
 *       camera (after the state drew on it), then draws the global shaders and the global overlay
 *       on top.</li>
 *   <li>{@link #postDraw(FlixelBatch)}, after the frame is drawn.</li>
 *   <li>{@link #endFrame()}, after the frame is updated and drawn.</li>
 * </ol>
 *
 * <p>The other hooks run when their event happens: {@link #create()}, {@link #resize(int, int)},
 * the focus hooks, {@link #onSuspended()}, {@link #onPaused(boolean)}, the state switch hooks, and
 * {@link #destroy()}.
 *
 * <p>While the game is paused (by the debugger, or by {@link Flixel#autoPause} when the window
 * loses focus), the three update hooks are skipped for every manager whose {@link #isPausable()}
 * returns {@code true}. The draw hooks and the event hooks always run.
 */
public interface FlixelManager extends FlixelCreatable, FlixelUpdatable, FlixelDestroyable {

  /**
   * The order of {@link Flixel#assets}. It is created before and destroyed after every other built-in
   * manager, since the others load and release assets through it.
   */
  int ORDER_ASSETS = -2000;

  /** The order of the font registry, which destroys its baked fonts before the assets go away. */
  int ORDER_FONTS = -1900;

  /**
   * The order of {@link Flixel#render}. It draws every camera first in the draw pass, so a manager
   * with a later order that uses {@link #draw(FlixelBatch)} draws on top of the finished picture.
   */
  int ORDER_RENDER = -1800;

  /**
   * The order of {@link Flixel#cameras}. The cameras update first in {@link #postUpdate(float)},
   * right after the state, so every manager after them sees where the cameras ended up.
   */
  int ORDER_CAMERAS = -1700;

  /** The order of {@link Flixel#overlay}, which updates right after the cameras. */
  int ORDER_OVERLAY = -1600;

  /** The order of {@link Flixel#keys}. Input reads the hardware before anything else updates. */
  int ORDER_KEYS = -1000;

  /** The order of {@link Flixel#mouse}. */
  int ORDER_MOUSE = -900;

  /** The order of {@link Flixel#touches}. */
  int ORDER_TOUCHES = -800;

  /** The order of {@link Flixel#gamepads}. */
  int ORDER_GAMEPADS = -700;

  /**
   * The order of custom input devices (see {@code FlixelBaseDeviceInputManager}). They read their
   * hardware after the built-in devices and before the input action sets.
   */
  int ORDER_DEVICES = -650;

  /** The order of the input action sets, which read this frame's state from every input device. */
  int ORDER_ACTIONS = -600;

  /**
   * The order of {@link Flixel#debug}. The debugger takes the input it owns right after the input
   * devices are read and before the game logic sees it.
   */
  int ORDER_DEBUG = -500;

  /** The order of the global tween manager. */
  int ORDER_TWEENS = -400;

  /** The order of the global timer manager. */
  int ORDER_TIMERS = -300;

  /** The order of {@link Flixel#sound}. */
  int ORDER_SOUND = -200;

  /**
   * The order a manager gets unless it overrides {@link #getOrder()}. Every built-in manager runs
   * before it, so a manager with this order already sees this frame's input, tweens, and timers.
   */
  int ORDER_DEFAULT = 0;

  /** Called once when the game starts, or right away when added to a running game. */
  @Override
  default void create() {}

  /**
   * Called at the start of every frame, before anything is updated or drawn.
   *
   * <p>It runs whether or not the game is paused, and {@link Flixel#getElapsed()} already holds
   * this frame's time. It is the place for work that must be done before any other manager or the
   * state looks at the frame, such as resetting per-frame counters.
   */
  default void beginFrame() {}

  /**
   * Called at the very start of the update pass, before any {@link #update(float)}.
   *
   * @param elapsed The scaled seconds since the last frame.
   */
  default void preUpdate(float elapsed) {}

  /**
   * Called every frame right before the state updates.
   *
   * @param elapsed The scaled seconds since the last frame.
   */
  @Override
  default void update(float elapsed) {}

  /**
   * Called every frame after the state updated. The cameras and the global overlay update in this
   * pass too, at {@link #ORDER_CAMERAS} and {@link #ORDER_OVERLAY}.
   *
   * @param elapsed The scaled seconds since the last frame.
   */
  default void postUpdate(float elapsed) {}

  /**
   * Called every frame before anything is drawn, so a manager can prepare its own render targets.
   *
   * @param batch The framework batch. It has not been begun.
   */
  default void preDraw(@NotNull FlixelBatch batch) {}

  /**
   * Called every frame in the main draw pass.
   *
   * <p>{@link Flixel#render} draws every camera, the global shaders, and the overlay here at
   * {@link #ORDER_RENDER}, which comes before every other built-in order. A manager that draws here
   * with a later order draws straight on top of the finished picture. To draw inside a camera
   * instead, use {@link #drawCamera(FlixelCamera, FlixelBatch)}.
   *
   * @param batch The framework batch. It has not been begun.
   */
  default void draw(@NotNull FlixelBatch batch) {}

  /**
   * Called once for every camera, after the state drew on it and before the camera's effects
   * (such as a flash or a fade) are drawn on top.
   *
   * <p>The batch is already begun with the camera's projection, so drawing at world coordinates
   * lands in the right place. Do not end the batch. {@link Flixel#getDrawCamera()} returns
   * {@code camera} during this call.
   *
   * @param camera The camera being drawn.
   * @param batch The framework batch, already begun.
   */
  default void drawCamera(@NotNull FlixelCamera camera, @NotNull FlixelBatch batch) {}

  /**
   * Called every frame after the whole frame is drawn and stretched to the window.
   *
   * @param batch The framework batch. It has not been begun.
   */
  default void postDraw(@NotNull FlixelBatch batch) {}

  /**
   * Called every frame after the frame is updated and drawn. Input managers use it to finalize
   * this frame's state, which keeps checks such as {@code justPressed()} valid for the whole frame.
   */
  default void endFrame() {}

  /**
   * Called when the game's drawable surface changes size.
   *
   * @param width The new surface width in pixels.
   * @param height The new surface height in pixels.
   */
  default void resize(int width, int height) {}

  /** Called when the window loses focus, or the application goes to the background. */
  default void onFocusLost() {}

  /** Called when the window regains focus, or the application returns to the foreground. */
  default void onFocusGained() {}

  /** Called when the desktop window is minimized. Never called on mobile or web. */
  default void onMinimized() {}

  /** Called when the platform may stop the game soon without a clean shutdown, so data should be saved now. */
  default void onSuspended() {}

  /**
   * Called when the game is paused or resumed through {@link FlixelGame#setGamePaused(boolean)}.
   *
   * @param paused {@code true} when the game was just paused, {@code false} when it was resumed.
   */
  default void onPaused(boolean paused) {}

  /**
   * Called when a state switch begins, before the current state is destroyed.
   *
   * @param data Holds the state that is about to be destroyed, which is {@code null} for the
   *     first state.
   */
  default void preStateSwitch(@NotNull StateSwitchSignalData data) {}

  /**
   * Called in the middle of a state switch, after the old state was destroyed and before the new
   * state is created.
   *
   * <p>This is the place to clear anything that belonged to the old state, since the old state
   * already released what it owned and the new state has not started anything yet.
   *
   * @param data Holds the state that was just destroyed, which is {@code null} for the first state.
   */
  default void onStateSwitch(@NotNull StateSwitchSignalData data) {}

  /**
   * Called when a state switch ends, after the new state was created.
   *
   * @param data Holds the state that was just created.
   */
  default void postStateSwitch(@NotNull StateSwitchSignalData data) {}

  /** Called once when the game closes, or right away when removed from a running game. */
  @Override
  default void destroy() {}

  /**
   * Returns whether the update hooks of this manager stop while the game is paused.
   *
   * <p>Return {@code false} for work that must keep going while the game is paused, such as
   * reading input or talking to the debugger.
   *
   * @return {@code true} (the default) if the update hooks are skipped while the game is paused.
   */
  default boolean isPausable() {
    return true;
  }

  /**
   * Returns the name of this manager, used as its section in {@link Flixel#profiler}.
   *
   * <p>Return a constant, such as {@code "mylibrary.network"}, so tracing never builds a string.
   *
   * @return The name of this manager. The default is {@code "flixel.manager"}.
   */
  @NotNull
  default String getName() {
    return "flixel.manager";
  }

  /**
   * Returns where this manager runs compared to the others. Lower orders run first, and managers
   * with the same order run in the order they were added.
   *
   * <p>{@link FlixelManagers#add(FlixelManager)} reads this once, when the manager is added.
   *
   * @return The order of this manager. The default is {@link #ORDER_DEFAULT}.
   */
  default int getOrder() {
    return ORDER_DEFAULT;
  }
}
