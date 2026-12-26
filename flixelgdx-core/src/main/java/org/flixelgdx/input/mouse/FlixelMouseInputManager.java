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
package org.flixelgdx.input.mouse;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelCamera;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.boot.FlixelGameRunner;
import org.flixelgdx.functional.FlixelPositional;
import org.flixelgdx.input.FlixelDeviceInputManager;
import org.flixelgdx.input.FlixelMouseListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Mouse and pointer input with screen and world coordinates, reached through {@link Flixel#mouse Flixel.mouse}.
 *
 * <p>Until {@link Flixel#start(FlixelGame, FlixelGameRunner)} runs, {@code Flixel.mouse} holds
 * {@link FlixelNoopMouseInputManager}, which reports every button as released and the pointer at
 * {@code (0, 0)}, so reading it early never crashes. Starting the game replaces it with a
 * {@link FlixelDefaultMouseInputManager}.
 *
 * <h2>Scroll wheel deltas</h2>
 * <p>
 * {@link FlixelMouseListener#scrolled(float, float)} supplies {@code amountX} and {@code amountY}.
 * This manager <strong>accumulates</strong> them into {@link #getScrollDeltaX()} and
 * {@link #getScrollDeltaY()} until {@link #endFrame()}.
 * </p>
 * <ul>
 *   <li><strong>{@link #getScrollDeltaX()}</strong>: horizontal scroll (e.g. trackpad sideways,
 *       some Shift+wheel setups). Not the usual mouse-wheel up/down axis. This is typically used by
 *       trackpad users for horizontal scrolling.</li>
 *   <li><strong>{@link #getScrollDeltaY()}</strong>: vertical scroll. This is what you normally use
 *       for standard wheel up/down. You'll most likely use this a lot of the time.</li>
 * </ul>
 * <p>
 * Values are <strong>deltas</strong>, not fixed {@code -1}/{@code 1}: magnitude varies by device (notched
 * wheel vs trackpad, high-resolution wheels). The <strong>sign</strong> indicates direction, but which sign
 * means "up" vs "down" can depend on the backend/OS; verify on your target platform if
 * input feels inverted.
 * </p>
 * <p>
 * Read accumulated scroll <strong>after</strong> {@link #update()} and <strong>before</strong>
 * {@link #endFrame()} clears it (same timing as other per-frame input you consume in your game loop).
 * </p>
 */
public interface FlixelMouseInputManager extends FlixelDeviceInputManager, FlixelMouseListener {

  @Override
  default int getOrder() {
    return ORDER_MOUSE;
  }

  @NotNull
  @Override
  default String getName() {
    return "flixel.mouse";
  }

  /**
   * Returns how many buttons the mouse has, as a device: {@link FlixelMouseButton#LEFT} through
   * {@link FlixelMouseButton#FORWARD}.
   *
   * @return {@link FlixelMouseButton#COUNT}.
   */
  @Override
  default int getButtonCount() {
    return FlixelMouseButton.COUNT;
  }

  /**
   * Returns a mouse button's name, as {@link FlixelMouseButton#toString(int)} gives it.
   *
   * @param code The button.
   * @return The name, for example {@code "LEFT"}, or {@code null} for a code that is not a button.
   */
  @Nullable
  @Override
  default String getButtonName(int code) {
    return FlixelMouseButton.toString(code);
  }

  /**
   * Returns {@code true} when the current platform can move the pointer from code. Desktop returns
   * {@code true}; web, Android, and iOS return {@code false}, and every {@code set...} position
   * method on this manager is then a no-op.
   *
   * @return {@code true} if the {@code setScreen...} and {@code setWorld...} methods move the pointer.
   */
  boolean supportsSetPosition();

  /**
   * Moves the pointer horizontally to the given game-screen X, keeping the current Y.
   *
   * <p>The coordinate is in the same space {@link #getScreenX()} reports. This only works on
   * desktop; on web and mobile it does nothing and the tracked position does not change (see
   * {@link #supportsSetPosition()}).
   *
   * @param x The target X in screen pixels from the left edge.
   */
  void setScreenX(int x);

  /**
   * Moves the pointer vertically to the given game-screen Y, keeping the current X.
   *
   * <p>The coordinate is in the same space {@link #getScreenY()} reports. This only works on
   * desktop; on web and mobile it does nothing and the tracked position does not change (see
   * {@link #supportsSetPosition()}).
   *
   * @param y The target Y in screen pixels from the top edge.
   */
  void setScreenY(int y);

  /**
   * Moves the pointer to the given game-screen position.
   *
   * <p>Think of it as picking up the mouse and putting it down somewhere else on the desk: the
   * position you read back this frame is already the new one. Coordinates are in the same space
   * {@link #getScreenX()} and {@link #getScreenY()} report. This only works on desktop; browsers
   * and mobile systems cannot move the pointer, so on web, Android, and iOS this does nothing and
   * the tracked position does not change (see {@link #supportsSetPosition()}).
   *
   * <pre>{@code
   * // Snap the cursor back to the middle of a 1280x720 window.
   * if (Flixel.mouse.supportsSetPosition()) {
   *   Flixel.mouse.setScreenPosition(640f, 360f);
   * }
   * }</pre>
   *
   * @param x The target X in screen pixels from the left edge.
   * @param y The target Y in screen pixels from the top edge.
   */
  void setScreenPosition(float x, float y);

  /**
   * Moves the pointer horizontally to the given world X, keeping the current screen Y.
   *
   * <p>The coordinate is in the same space {@link #getWorldX()} reports, converted through the
   * world camera. Desktop only; see {@link #setScreenPosition(float, float)}.
   *
   * @param x The target X in world coordinates.
   */
  void setWorldX(float x);

  /**
   * Moves the pointer horizontally to the given world X of a specific camera, keeping the current
   * screen Y. Desktop only; see {@link #setScreenPosition(float, float)}.
   *
   * @param x The target X in world coordinates of {@code cam}.
   * @param cam The camera used to project world coordinates onto the screen, or {@code null} to
   *     treat world coordinates as screen coordinates.
   */
  void setWorldX(float x, @Nullable FlixelCamera cam);

  /**
   * Moves the pointer vertically to the given world Y, keeping the current screen X.
   *
   * <p>The coordinate is in the same space {@link #getWorldY()} reports, converted through the
   * world camera. Desktop only; see {@link #setScreenPosition(float, float)}.
   *
   * @param y The target Y in world coordinates.
   */
  void setWorldY(float y);

  /**
   * Moves the pointer vertically to the given world Y of a specific camera, keeping the current
   * screen X. Desktop only; see {@link #setScreenPosition(float, float)}.
   *
   * @param y The target Y in world coordinates of {@code cam}.
   * @param cam The camera used to project world coordinates onto the screen, or {@code null} to
   *     treat world coordinates as screen coordinates.
   */
  void setWorldY(float y, @Nullable FlixelCamera cam);

  /**
   * Moves the pointer to the given world position.
   *
   * <p>Handy for snapping the cursor onto an object, like dropping a pin on a map. Coordinates are
   * in the same space {@link #getWorldX()} and {@link #getWorldY()} report, converted through the
   * world camera (the one from {@link #getWorldCamera()}, or the default camera). This only works
   * on desktop; on web, Android, and iOS it does nothing (see {@link #supportsSetPosition()}).
   *
   * <pre>{@code
   * // Snap the cursor to the center of a button sprite.
   * Flixel.mouse.setWorldPosition(button.getX() + button.getWidth() / 2f,
   *     button.getY() + button.getHeight() / 2f);
   * }</pre>
   *
   * @param x The target X in world coordinates.
   * @param y The target Y in world coordinates.
   */
  void setWorldPosition(float x, float y);

  /**
   * Moves the pointer to the given world position of a specific camera. Desktop only; see
   * {@link #setWorldPosition(float, float)}.
   *
   * @param x The target X in world coordinates of {@code cam}.
   * @param y The target Y in world coordinates of {@code cam}.
   * @param cam The camera used to project world coordinates onto the screen, or {@code null} to
   *     treat world coordinates as screen coordinates.
   */
  void setWorldPosition(float x, float y, @Nullable FlixelCamera cam);

  /**
   * Returns whether the given mouse button is held down.
   *
   * @param button Button index (e.g. {@code 0} for left mouse button).
   * @return {@code true} if the button is pressed and input is enabled.
   */
  boolean pressed(int button);

  /**
   * Returns whether the given mouse button was just pressed this frame.
   *
   * @param button Button index.
   * @return {@code true} if the button was just pressed and input is enabled.
   */
  boolean justPressed(int button);

  /**
   * Returns whether the given mouse button was just released this frame.
   *
   * @param button Button index.
   * @return {@code true} if the button was just released and input is enabled.
   */
  boolean justReleased(int button);

  /**
   * Returns whether the given mouse button is held down, even when a tool hides it from the game.
   *
   * <p>This is for tools such as the debugger. Game code should use {@link #pressed(int)}.
   *
   * @param button Button index.
   * @return {@code true} if the button is pressed and input is enabled.
   * @see #consume(int)
   * @see #setBlocked(int, boolean)
   */
  boolean rawPressed(int button);

  /**
   * Returns whether the given mouse button was just pressed this frame, even when a tool hides it from the game.
   *
   * @param button Button index.
   * @return {@code true} if the button was just pressed and input is enabled.
   * @see #rawPressed(int)
   */
  boolean rawJustPressed(int button);

  /**
   * Returns whether the given mouse button was just released this frame, even when a tool hides it from the game.
   *
   * <p>The release of a press that was {@linkplain #consume(int) consumed} is not reported, because
   * {@link #update()} drops it.
   *
   * @param button Button index.
   * @return {@code true} if the button was just released and input is enabled.
   * @see #rawPressed(int)
   */
  boolean rawJustReleased(int button);

  /**
   * Hides the current press of a button from the game, so a tool can use a click without the game also reacting
   * to it.
   *
   * <p>The game sees the button as released until the player lets go of it, and it never sees the matching
   * release. Call this after {@link #update()} and before the game's own update reads the mouse. It only has an
   * effect while the button is held. {@link #rawPressed(int)} and the other {@code raw...} methods are not affected.
   *
   * @param button Button index.
   */
  void consume(int button);

  /**
   * Moves the pointer on behalf of a tool, so the game sees the mouse at that spot.
   *
   * <p>From the next {@link #update()} on, {@link #getScreenX()}, {@link #getWorldX()}, and
   * {@link #getWorldX(FlixelCamera)} (and the matching Y methods) report the injected position instead of the
   * real one, and every {@link FlixelMouseListener} gets a {@code mouseMoved} (or {@code mouseDragged} while an
   * injected button is held). The injected position stays until {@link #releaseInjected()} or until the real
   * mouse moves, whichever comes first.
   *
   * @param x The horizontal position in window pixels.
   * @param y The vertical position in window pixels.
   */
  void injectPosition(int x, int y);

  /**
   * Presses or releases a mouse button on behalf of a tool, so the game sees a real click.
   *
   * <p>The button shows up in {@link #pressed(int)}, {@link #justPressed(int)}, {@link #justReleased(int)}, and
   * every {@link FlixelMouseListener}, and it is never hidden by {@link #setBlocked(int, boolean)} or
   * {@link #consume(int)}. "Just" detection works like it does for a real button, so release the button in a later
   * frame than the press. Pointer position comes from {@link #injectPosition(int, int)}.
   *
   * @param button The {@link FlixelMouseButton} code.
   * @param down {@code true} to press, {@code false} to release.
   */
  void injectButton(int button, boolean down);

  /**
   * Scrolls the mouse wheel on behalf of a tool.
   *
   * <p>The amount is added to {@link #getScrollDeltaY()} for the current frame, even while scrolling is
   * {@linkplain #setScrollBlocked(boolean) blocked}, and every {@link FlixelMouseListener} gets
   * {@code scrolled(...)}. A positive amount scrolls down.
   *
   * @param amountX The horizontal scroll amount.
   * @param amountY The vertical scroll amount.
   */
  void injectScroll(float amountX, float amountY);

  /**
   * Releases every injected button and hands the pointer position back to the real mouse.
   *
   * <p>A tool calls this when it goes away, so a button it held down does not stay stuck.
   */
  void releaseInjected();

  /**
   * Returns {@code true} when the current mouse world position falls within the bounds of the given object.
   *
   * @param obj The object whose bounding box is tested against.
   * @return {@code true} if the mouse is inside {@code obj}'s axis-aligned bounding box.
   */
  boolean overlap(@NotNull FlixelPositional obj);

  /**
   * Returns the manager that changes the operating system's cursor.
   *
   * <p>Example:
   * <pre>{@code
   * Flixel.mouse.getIcons().setCursor(FlixelMouseCursor.HAND);
   * }</pre>
   *
   * @return The active cursor manager, never {@code null}.
   */
  @NotNull
  FlixelMouseIconManager getIcons();

  /**
   * Replaces the active {@link FlixelMouseIconManager}, for example with an LWJGL3 or web backend.
   * Pass {@code null} to force the shared no-op implementation.
   *
   * @param iconManager The {@link FlixelMouseIconManager} to implement.
   */
  void setMouseIconManager(@Nullable FlixelMouseIconManager iconManager);

  /**
   * Sets the camera for world coordinates; {@code null} uses {@link Flixel#cameras}.
   *
   * @param worldCamera The camera to use for world-coordinate unprojection, or {@code null} to use the default.
   */
  void setWorldCamera(@Nullable FlixelCamera worldCamera);

  /**
   * Returns the camera used for world coordinates.
   *
   * @return The camera set with {@link #setWorldCamera(FlixelCamera)}, or {@code null} when the default camera is used.
   */
  @Nullable
  FlixelCamera getWorldCamera();

  /**
   * Returns the pointer's horizontal position on the game screen.
   *
   * @return The X position in screen pixels from the left edge.
   */
  int getScreenX();

  /**
   * Returns the pointer's vertical position on the game screen.
   *
   * @return The Y position in screen pixels from the top edge.
   */
  int getScreenY();

  /**
   * Returns the pointer's horizontal position in world coordinates of the world camera.
   *
   * @return The world X coordinate, refreshed by {@link #update()}.
   */
  float getWorldX();

  /**
   * Returns the mouse X position in the world coordinates of the given camera.
   *
   * @param cam The camera used to unproject screen coordinates.
   * @return The unprojected world X coordinate.
   */
  float getWorldX(@NotNull FlixelCamera cam);

  /**
   * Returns the pointer's vertical position in world coordinates of the world camera.
   *
   * @return The world Y coordinate, refreshed by {@link #update()}.
   */
  float getWorldY();

  /**
   * Returns the mouse Y position in the world coordinates of the given camera.
   *
   * @param cam The camera used to unproject screen coordinates.
   * @return The unprojected world Y coordinate.
   */
  float getWorldY(@NotNull FlixelCamera cam);

  /**
   * Sum of horizontal scroll amounts received this frame via {@link FlixelMouseListener#scrolled(float, float)}
   * {@code amountX} (not cleared until {@link #endFrame()}). Use for sideways scroll; for typical wheel
   * up/down use {@link #getScrollDeltaY()}.
   *
   * @return The accumulated horizontal scroll delta for the current frame.
   */
  float getScrollDeltaX();

  /**
   * Sum of vertical scroll amounts received this frame via {@link FlixelMouseListener#scrolled(float, float)}
   * {@code amountY} (not cleared until {@link #endFrame()}). Sign and magnitude are device-dependent; see
   * class Javadoc.
   *
   * @return The accumulated vertical scroll delta for the current frame.
   */
  float getScrollDeltaY();

  /**
   * Returns the vertical scroll of this frame even when scrolling is {@linkplain #setScrollBlocked(boolean) blocked}.
   *
   * <p>This is for tools that take the wheel away from the game. Game code should use {@link #getScrollDeltaY()}.
   *
   * @return The accumulated vertical scroll delta for the current frame.
   */
  float getRawScrollDeltaY();

  /**
   * Hides a button from the game, or shows it again.
   *
   * <p>Unlike {@link #consume(int)} this lasts until it is undone, which suits a tool that owns a button for a
   * while (the debugger's free camera owns the right button). A tool that blocks a button must unblock it again.
   *
   * @param button Button index.
   * @param blocked {@code true} to hide the button from the game.
   */
  void setBlocked(int button, boolean blocked);

  /**
   * Returns whether a button is hidden from the game by {@link #setBlocked(int, boolean)}.
   *
   * @param button Button index.
   * @return {@code true} if the button is blocked.
   */
  boolean isBlocked(int button);

  /**
   * Hides the scroll wheel from the game, or shows it again.
   *
   * <p>While blocked, {@link #getScrollDeltaX()} and {@link #getScrollDeltaY()} return {@code 0}. The raw scroll
   * stays available through {@link #getRawScrollDeltaY()}.
   *
   * @param scrollBlocked {@code true} to hide the wheel from the game.
   */
  void setScrollBlocked(boolean scrollBlocked);

  /**
   * Returns whether the scroll wheel is hidden from the game.
   *
   * @return {@code true} if {@link #setScrollBlocked(boolean)} blocked the wheel.
   */
  boolean isScrollBlocked();

  /**
   * Returns whether a tool is holding a mouse button down through {@link #injectButton(int, boolean)}.
   *
   * @param button The button to check.
   * @return {@code true} while the injected press has not been released.
   */
  boolean isInjected(int button);

  /**
   * Returns whether mouse input is read at all.
   *
   * @return {@code true} if button checks can report presses; when {@code false}, every query reports inactive state.
   */
  boolean isEnabled();

  /**
   * Turns mouse input on or off.
   *
   * <p>While it is off, every button reads as released and the tracked position stops updating.
   *
   * @param enabled {@code true} to read the mouse, {@code false} to ignore it.
   */
  void setEnabled(boolean enabled);
}
