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
import org.flixelgdx.functional.FlixelPositional;
import org.flixelgdx.input.FlixelInputDevice;
import org.flixelgdx.input.FlixelInputListener;
import org.flixelgdx.math.FlixelVector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * The mouse, reached through {@link Flixel#mouse Flixel.mouse}, as one {@link FlixelInputDevice}
 * with the {@link FlixelMouseButton} buttons and four axes: the pointer position and the scroll
 * wheel.
 *
 * <p>The axes are {@link #AXIS_X} and {@link #AXIS_Y}, the pointer position in screen pixels from
 * the top-left corner of the window, and {@link #AXIS_SCROLL_X} and {@link #AXIS_SCROLL_Y}, how far
 * the wheel turned this frame. A {@link FlixelInputListener} hears a click as
 * {@code buttonDown}/{@code buttonUp} and a move or a scroll as {@code axisMoved}; read
 * {@link #getScreenX()} and {@link #getScreenY()} in either to know where it happened. Before the
 * game starts, {@code Flixel.mouse} already holds a mouse at {@code (0, 0)} with nothing pressed.
 *
 * <h2>Scroll wheel deltas</h2>
 *
 * <p>{@link #getScrollDeltaY()} is the usual wheel up and down; {@link #getScrollDeltaX()} is
 * sideways scrolling, mostly from trackpads. Values are deltas, not fixed {@code -1} or {@code 1}:
 * their size depends on the device (a notched wheel, a trackpad, a high-resolution wheel). The sign
 * gives the direction, but which sign means "up" can depend on the platform, so check it on each
 * platform you ship to. They add up during the frame and go back to zero at the end of it.
 *
 * <h2>World coordinates</h2>
 *
 * <p>{@link #getWorldX()} and {@link #getWorldY()} convert the pointer into the world of a camera
 * each time you read them,
 * by default the first camera in {@link Flixel#cameras}; see
 * {@link #setWorldCamera(FlixelCamera)}.
 *
 * <p>Example:
 *
 * <pre>{@code
 * if (Flixel.mouse.justPressed(FlixelMouseButton.LEFT) && Flixel.mouse.overlap(button)) {
 *   button.click();
 * }
 * camera.zoom += Flixel.mouse.getScrollDeltaY() * 0.1f;
 * }</pre>
 */
public class FlixelMouseInputManager extends FlixelInputDevice {

  /** The name of the mouse device. */
  public static final String NAME = "flixel.mouse";

  /** The axis of the pointer's X position, in screen pixels from the left edge. */
  public static final int AXIS_X = 0;

  /** The axis of the pointer's Y position, in screen pixels from the top edge. */
  public static final int AXIS_Y = 1;

  /** The axis of this frame's sideways scrolling. */
  public static final int AXIS_SCROLL_X = 2;

  /** The axis of this frame's up and down scrolling. */
  public static final int AXIS_SCROLL_Y = 3;

  private static final String[] AXIS_NAMES = { "X", "Y", "ScrollX", "ScrollY" };

  /** The buttons a tool took with {@link #consume(int)}, hidden until they are released. */
  protected final boolean[] consumed = new boolean[FlixelMouseButton.COUNT];

  /** The buttons whose release this frame belongs to a consumed press, so it is hidden too. */
  protected final boolean[] swallowed = new boolean[FlixelMouseButton.COUNT];

  /** The cursor icons, which a platform replaces with its own. */
  @NotNull
  protected FlixelMouseIconManager icons = FlixelNoopMouseIconManager.INSTANCE;

  /** The camera world coordinates use, or {@code null} for the first camera. */
  @Nullable
  protected FlixelCamera worldCamera;

  /** The last position the platform reported, so a tool's pointer stays until the real one moves. */
  protected int realX;

  /** The last position the platform reported, so a tool's pointer stays until the real one moves. */
  protected int realY;

  /** The scrolling a tool injected this frame, which shows through {@link #setScrollBlocked(boolean)}. */
  protected float injectedScrollX;

  /** The scrolling a tool injected this frame, which shows through {@link #setScrollBlocked(boolean)}. */
  protected float injectedScrollY;

  private final FlixelVector tmp = new FlixelVector();

  /** Whether game code sees no scrolling from the real wheel. */
  protected boolean scrollBlocked;

  /** Whether a tool moved the pointer and the real mouse has not moved since. */
  protected boolean injectedPointer;

  /** Creates a mouse at {@code (0, 0)} with every button released. */
  public FlixelMouseInputManager() {
    super(NAME, FlixelMouseButton.COUNT, AXIS_NAMES.length);
  }

  /**
   * Reports where the real pointer is, in screen pixels. Platforms call this whenever the mouse
   * moves and before each click, so listeners can read the position of the click.
   *
   * <p>If a tool moved the pointer with {@link #injectPosition(int, int)}, the tool keeps it until
   * the real pointer moves to a new spot.
   *
   * @param x The X position, from the left edge of the window.
   * @param y The Y position, from the top edge of the window.
   */
  public void moveTo(int x, int y) {
    if (injectedPointer && x == realX && y == realY) {
      return;
    }
    realX = x;
    realY = y;
    injectedPointer = false;
    setAxis(AXIS_X, x);
    setAxis(AXIS_Y, y);
  }

  /**
   * Reports that the real wheel turned. The amounts add up until the end of the frame.
   *
   * @param amountX The sideways scrolling.
   * @param amountY The up and down scrolling.
   */
  public void scroll(float amountX, float amountY) {
    addScroll(amountX, amountY);
  }

  /**
   * Moves the pointer on behalf of a tool, such as the remote debugger. The pointer stays there
   * until the real mouse moves.
   *
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void injectPosition(int x, int y) {
    if (!canInject()) {
      return;
    }
    injectedPointer = true;
    setAxis(AXIS_X, x);
    setAxis(AXIS_Y, y);
  }

  /**
   * Turns the wheel on behalf of a tool. Injected scrolling shows through
   * {@link #setScrollBlocked(boolean)}, but {@link #getRawScrollDeltaY()} leaves it out.
   *
   * @param amountX The sideways scrolling.
   * @param amountY The up and down scrolling.
   */
  public void injectScroll(float amountX, float amountY) {
    if (!canInject()) {
      return;
    }
    injectedScrollX += amountX;
    injectedScrollY += amountY;
    addScroll(amountX, amountY);
  }

  /**
   * Hides a held button from the game until it is released, release included. Use it when a tool
   * or an overlay takes a click so the game never sees it. Does nothing for a button that is not
   * held.
   *
   * @param button The {@link FlixelMouseButton} code.
   */
  public void consume(int button) {
    if (isValid(button) && rawPressed(button)) {
      consumed[button] = true;
    }
  }

  /**
   * Sets a button, and turns the release of a consumed press into a hidden one.
   *
   * @param code The {@link FlixelMouseButton} code.
   * @param down {@code true} for down, {@code false} for up.
   * @return {@code true} if the button changed.
   */
  @Override
  public boolean setButton(int code, boolean down) {
    boolean changed = super.setButton(code, down);
    if (changed && !down && consumed[code]) {
      consumed[code] = false;
      swallowed[code] = true;
    }
    return changed;
  }

  /**
   * Returns {@code true} on the frame the button went up, unless that release belongs to a press
   * taken with {@link #consume(int)}.
   *
   * @param code The button code, or {@link #ANY} for any button.
   * @return {@code true} if the button was just released.
   */
  @Override
  public boolean rawJustReleased(int code) {
    if (isValid(code) && swallowed[code]) {
      return false;
    }
    return super.rawJustReleased(code);
  }

  /** Releases every injected button and gives the pointer back to the real mouse. */
  @Override
  public void releaseInjected() {
    super.releaseInjected();
    if (injectedPointer) {
      injectedPointer = false;
      setAxis(AXIS_X, realX);
      setAxis(AXIS_Y, realY);
    }
  }

  /** Advances the frame and sets the scroll axes back to zero. */
  @Override
  public void endFrame() {
    super.endFrame();
    axes[AXIS_SCROLL_X] = 0f;
    axes[AXIS_SCROLL_Y] = 0f;
    previousAxes[AXIS_SCROLL_X] = 0f;
    previousAxes[AXIS_SCROLL_Y] = 0f;
    injectedScrollX = 0f;
    injectedScrollY = 0f;
    Arrays.fill(swallowed, false);
  }

  /** Releases everything, clears consumed clicks, and gives the pointer back to the real mouse. */
  @Override
  public void reset() {
    super.reset();
    Arrays.fill(consumed, false);
    Arrays.fill(swallowed, false);
    injectedPointer = false;
    injectedScrollX = 0f;
    injectedScrollY = 0f;
  }

  /**
   * Returns whether this platform can move the pointer from code. Desktop can; browsers and touch
   * screens cannot.
   *
   * @return {@code true} if {@link #setScreenPosition(float, float)} moves the pointer.
   */
  public boolean supportsSetPosition() {
    return Flixel.inputs.supportsPointerWarp();
  }

  /**
   * Moves the pointer to a screen X position, keeping its Y. Does nothing where the pointer cannot
   * be moved; see {@link #supportsSetPosition()}.
   *
   * @param x The X position, in screen pixels.
   */
  public void setScreenX(int x) {
    setScreenPosition(x, getScreenY());
  }

  /**
   * Moves the pointer to a screen Y position, keeping its X. Does nothing where the pointer cannot
   * be moved; see {@link #supportsSetPosition()}.
   *
   * @param y The Y position, in screen pixels.
   */
  public void setScreenY(int y) {
    setScreenPosition(getScreenX(), y);
  }

  /**
   * Moves the real pointer to a screen position. Does nothing while the mouse is disabled or where
   * the pointer cannot be moved; see {@link #supportsSetPosition()}.
   *
   * @param x The X position, in screen pixels.
   * @param y The Y position, in screen pixels.
   */
  public void setScreenPosition(float x, float y) {
    if (!enabled || !supportsSetPosition()) {
      return;
    }
    int px = Math.round(x);
    int py = Math.round(y);
    Flixel.inputs.warpPointer(px, py);
    moveTo(px, py);
  }

  /**
   * Moves the pointer to a world X position of the default camera, keeping its Y.
   *
   * @param x The X position in world units.
   */
  public void setWorldX(float x) {
    setWorldX(x, resolveCamera());
  }

  /**
   * Moves the pointer to a world X position of a camera, keeping its Y.
   *
   * @param x The X position in world units.
   * @param cam The camera, or {@code null} to treat world units as screen pixels.
   */
  public void setWorldX(float x, @Nullable FlixelCamera cam) {
    if (cam == null) {
      setScreenX((int) x);
      return;
    }
    tmp.set(x, getWorldY(cam));
    cam.project(tmp);
    setScreenPosition(tmp.x, getScreenY());
  }

  /**
   * Moves the pointer to a world Y position of the default camera, keeping its X.
   *
   * @param y The Y position in world units.
   */
  public void setWorldY(float y) {
    setWorldY(y, resolveCamera());
  }

  /**
   * Moves the pointer to a world Y position of a camera, keeping its X.
   *
   * @param y The Y position in world units.
   * @param cam The camera, or {@code null} to treat world units as screen pixels.
   */
  public void setWorldY(float y, @Nullable FlixelCamera cam) {
    if (cam == null) {
      setScreenY((int) y);
      return;
    }
    tmp.set(getWorldX(cam), y);
    cam.project(tmp);
    setScreenPosition(getScreenX(), tmp.y);
  }

  /**
   * Moves the pointer to a world position of the default camera.
   *
   * @param x The X position in world units.
   * @param y The Y position in world units.
   */
  public void setWorldPosition(float x, float y) {
    setWorldPosition(x, y, resolveCamera());
  }

  /**
   * Moves the pointer to a world position of a camera.
   *
   * @param x The X position in world units.
   * @param y The Y position in world units.
   * @param cam The camera, or {@code null} to treat world units as screen pixels.
   */
  public void setWorldPosition(float x, float y, @Nullable FlixelCamera cam) {
    if (cam == null) {
      setScreenPosition(x, y);
      return;
    }
    tmp.set(x, y);
    cam.project(tmp);
    setScreenPosition(tmp.x, tmp.y);
  }

  /**
   * Sets the cursor icons. Platforms call this at startup.
   *
   * @param iconManager The icon manager, or {@code null} for one that does nothing.
   */
  public void setMouseIconManager(@Nullable FlixelMouseIconManager iconManager) {
    icons = iconManager != null ? iconManager : FlixelNoopMouseIconManager.INSTANCE;
  }

  /**
   * Returns whether the pointer, in world coordinates, is inside an object's bounds.
   *
   * @param obj The object to test.
   * @return {@code true} if the pointer is over the object.
   */
  public boolean overlap(@NotNull FlixelPositional obj) {
    float x = getWorldX();
    float y = getWorldY();
    return x >= obj.getX() && x <= obj.getX() + obj.getWidth() && y >= obj.getY() && y <= obj.getY() + obj.getHeight();
  }

  /**
   * Returns the pointer's X position in the world of the world camera, or the screen X position
   * when there is no camera.
   *
   * @return The world X position.
   */
  public float getWorldX() {
    FlixelCamera cam = resolveCamera();
    return cam != null ? getWorldX(cam) : getScreenX();
  }

  /**
   * Returns the pointer's world X position for a specific camera.
   *
   * @param cam The camera to convert through.
   * @return The X position in that camera's world.
   */
  public float getWorldX(@NotNull FlixelCamera cam) {
    tmp.set(getScreenX(), getScreenY());
    cam.unproject(tmp);
    return tmp.x;
  }

  /**
   * Returns the pointer's Y position in the world of the world camera, or the screen Y position
   * when there is no camera.
   *
   * @return The world Y position.
   */
  public float getWorldY() {
    FlixelCamera cam = resolveCamera();
    return cam != null ? getWorldY(cam) : getScreenY();
  }

  /**
   * Returns the pointer's world Y position for a specific camera.
   *
   * @param cam The camera to convert through.
   * @return The Y position in that camera's world.
   */
  public float getWorldY(@NotNull FlixelCamera cam) {
    tmp.set(getScreenX(), getScreenY());
    cam.unproject(tmp);
    return tmp.y;
  }

  /**
   * Returns this frame's sideways scrolling. It is zero while the wheel is blocked, except for
   * scrolling a tool injected.
   *
   * @return The sideways scroll delta.
   */
  public float getScrollDeltaX() {
    return scrollBlocked ? injectedScrollX : getAxis(AXIS_SCROLL_X);
  }

  /**
   * Returns this frame's up and down scrolling. It is zero while the wheel is blocked, except for
   * scrolling a tool injected.
   *
   * @return The up and down scroll delta.
   */
  public float getScrollDeltaY() {
    return scrollBlocked ? injectedScrollY : getAxis(AXIS_SCROLL_Y);
  }

  /**
   * Returns this frame's up and down scrolling from the real wheel, even while it is blocked, and
   * without any scrolling a tool injected.
   *
   * @return The raw up and down scroll delta.
   */
  public float getRawScrollDeltaY() {
    return getRawAxis(AXIS_SCROLL_Y) - injectedScrollY;
  }

  /**
   * Returns the readable name of a mouse button, such as {@code "Left"}.
   *
   * @param code The {@link FlixelMouseButton} code.
   * @return The button's name, or {@code null} for a code that is not a mouse button.
   */
  @Nullable
  @Override
  public String getButtonName(int code) {
    return FlixelMouseButton.toString(code);
  }

  /**
   * Returns the name of an axis: {@code "X"}, {@code "Y"}, {@code "ScrollX"}, or {@code "ScrollY"}.
   *
   * @param code The axis code.
   * @return The axis name, or {@code null} for a code that is not an axis.
   */
  @Nullable
  @Override
  public String getAxisName(int code) {
    return isValidAxis(code) ? AXIS_NAMES[code] : null;
  }

  /**
   * Hides consumed presses as well as blocked ones.
   *
   * @param code A valid button code.
   * @return {@code true} if game code should not see the button.
   */
  @Override
  protected boolean isHidden(int code) {
    return super.isHidden(code) || (consumed[code] && !isInjected(code)) || swallowed[code];
  }

  private void addScroll(float amountX, float amountY) {
    if (amountX != 0f) {
      setAxis(AXIS_SCROLL_X, axes[AXIS_SCROLL_X] + amountX);
    }
    if (amountY != 0f) {
      setAxis(AXIS_SCROLL_Y, axes[AXIS_SCROLL_Y] + amountY);
    }
  }

  @Nullable
  private FlixelCamera resolveCamera() {
    if (worldCamera != null) {
      return worldCamera;
    }
    return Flixel.cameras.isEmpty() ? null : Flixel.cameras.first();
  }

  /**
   * The mouse updates right after the keyboard.
   *
   * @return {@link #ORDER_MOUSE}.
   */
  @Override
  public int getOrder() {
    return ORDER_MOUSE;
  }

  /**
   * Returns the pointer's X position in screen pixels from the left edge of the window.
   *
   * @return The X position.
   */
  public int getScreenX() {
    return (int) axes[AXIS_X];
  }

  /**
   * Returns the pointer's Y position in screen pixels from the top edge of the window.
   *
   * @return The Y position.
   */
  public int getScreenY() {
    return (int) axes[AXIS_Y];
  }

  @NotNull
  public FlixelMouseIconManager getIcons() {
    return icons;
  }

  @Nullable
  public FlixelCamera getWorldCamera() {
    return worldCamera;
  }

  /**
   * Sets the camera {@link #getWorldX()} and {@link #getWorldY()} use.
   *
   * @param worldCamera The camera, or {@code null} for the first camera in {@link Flixel#cameras}.
   */
  public void setWorldCamera(@Nullable FlixelCamera worldCamera) {
    this.worldCamera = worldCamera;
  }

  public boolean isScrollBlocked() {
    return scrollBlocked;
  }

  /**
   * Hides the real wheel from {@link #getScrollDeltaX()} and {@link #getScrollDeltaY()}, for example
   * while an overlay uses it to zoom. Injected scrolling still shows.
   *
   * @param scrollBlocked {@code true} to hide the wheel.
   */
  public void setScrollBlocked(boolean scrollBlocked) {
    this.scrollBlocked = scrollBlocked;
  }
}
