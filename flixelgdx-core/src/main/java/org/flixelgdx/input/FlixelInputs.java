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
package org.flixelgdx.input;

import org.flixelgdx.Flixel;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.input.keyboard.FlixelKey;
import org.flixelgdx.input.mouse.FlixelMouseButton;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * The platform input layer, reached through {@link Flixel#inputs}, that each platform extends so
 * the framework can read input without naming a specific windowing library.
 *
 * <p>Think of it as the building's front desk: every key press, click, and touch from the platform
 * arrives here first, and the desk hands it to whoever asked to hear about it. This is one plain
 * class, not an interface, so every field is {@code protected} and every method can be overridden.
 * A game or extension can subclass it (or a platform's subclass) to change any single behavior.
 *
 * <p>Input arrives two complementary ways. Framework managers (keyboard, mouse, touch) <b>listen</b>:
 * they register a {@link FlixelKeyboardListener}, {@link FlixelMouseListener}, or
 * {@link FlixelTouchListener} so the platform delivers each event to them as it happens. Game code
 * typically <b>polls</b> instead: it asks "is this key down right now?" each frame through
 * {@link #isKeyPressed(int)} and the pointer position getters. The two views describe the same
 * hardware.
 *
 * <p>It also keeps the list of {@link FlixelInputDevice}s a game adds itself (see
 * {@link #add(FlixelInputDevice)}) and the {@link FlixelInputListener}s that hear every device.
 *
 * <p>Before startup {@code Flixel.inputs} holds a plain {@code new FlixelInputs()}, so it is never
 * {@code null}. On headless or not-yet-initialized sessions its polls report "nothing pressed" and
 * nothing ever dispatches to its listeners. The real desktop, mobile, and web platforms replace it
 * at launch with their own subclass.
 *
 * <p>Screen coordinates are in pixels with the origin at the top-left corner: X grows to the right
 * and Y grows downward. This matches raw window coordinates; FlixelGDX world coordinates share the
 * same top-left origin and downward Y but are offset and scaled by the camera, so convert through a
 * {@code FlixelCamera} when you need world space.
 *
 * <p>The {@code dispatch*} helpers iterate with indexed {@code for} loops and never allocate, so
 * they are safe to call from a per-frame event pump.
 *
 * <p>Example:
 *
 * <pre>{@code
 * if (Flixel.inputs.isKeyPressed(FlixelKey.SPACE)) {
 *   charge();
 * }
 * int mouseX = Flixel.inputs.getX();
 * }</pre>
 *
 * @see Flixel#inputs
 * @see FlixelKeyboardListener
 * @see FlixelMouseListener
 * @see FlixelTouchListener
 */
public class FlixelInputs {

  protected FlixelArray<FlixelKeyboardListener> keyboardListeners = new FlixelArray<>();
  protected FlixelArray<FlixelMouseListener> mouseListeners = new FlixelArray<>();
  protected FlixelArray<FlixelTouchListener> touchListeners = new FlixelArray<>();

  /** The listeners that hear every {@link FlixelInputDevice}, told after each device's own listeners. */
  protected final FlixelArray<FlixelInputListener> listeners = new FlixelArray<>();

  /** The devices added with {@link #add(FlixelInputDevice)}, in the order they were added. */
  protected final FlixelArray<FlixelInputDevice> devices = new FlixelArray<>();

  protected int textInputRequests;

  /**
   * Returns {@code true} when the given key is held down this instant, or {@code false} by default.
   *
   * @param key The {@link FlixelKey} code to test.
   * @return {@code true} if the key is currently held down.
   */
  public boolean isKeyPressed(int key) {
    return false;
  }

  /**
   * Returns {@code true} when the given mouse button is held down this instant, or {@code false} by default.
   *
   * @param button The {@link FlixelMouseButton} code to test.
   * @return {@code true} if the button is currently held down.
   */
  public boolean isButtonPressed(int button) {
    return false;
  }

  /**
   * Returns the pointer's horizontal position in screen pixels from the left edge, or {@code 0} when unknown.
   *
   * <p>Equivalent to {@link #getX(int)} with pointer {@code 0}.
   *
   * @return The horizontal position in screen pixels from the left edge, or {@code 0} when unknown.
   */
  public int getX() {
    return 0;
  }

  /**
   * Returns the horizontal position of a specific pointer, for multitouch.
   *
   * @param pointer The pointer (finger) index, where {@code 0} is the first finger or the mouse.
   * @return The horizontal position in screen pixels from the left edge, or {@code 0} when unknown.
   */
  public int getX(int pointer) {
    return 0;
  }

  /**
   * Returns the pointer's vertical position in screen pixels from the top edge, or {@code 0} when unknown.
   *
   * <p>Equivalent to {@link #getY(int)} with pointer {@code 0}.
   *
   * @return The vertical position in screen pixels from the top edge, or {@code 0} when unknown.
   */
  public int getY() {
    return 0;
  }

  /**
   * Returns the vertical position of a specific pointer, for multitouch.
   *
   * @param pointer The pointer (finger) index, where {@code 0} is the first finger or the mouse.
   * @return The vertical position in screen pixels from the top edge, or {@code 0} when unknown.
   */
  public int getY(int pointer) {
    return 0;
  }

  /**
   * Registers a listener to receive keyboard events.
   *
   * @param listener The listener to add. Ignored when {@code null}.
   */
  public void addKeyboardListener(FlixelKeyboardListener listener) {
    if (listener != null && !keyboardListeners.contains(listener, true)) {
      keyboardListeners.add(listener);
    }
  }

  /**
   * Removes a previously registered keyboard listener. Does nothing if the listener is not registered.
   *
   * @param listener The listener to remove.
   */
  public void removeKeyboardListener(FlixelKeyboardListener listener) {
    keyboardListeners.removeValue(listener, true);
  }

  /**
   * Registers a listener to receive mouse events.
   *
   * @param listener The listener to add. Ignored when {@code null}.
   */
  public void addMouseListener(FlixelMouseListener listener) {
    if (listener != null && !mouseListeners.contains(listener, true)) {
      mouseListeners.add(listener);
    }
  }

  /**
   * Removes a previously registered mouse listener. Does nothing if the listener is not registered.
   *
   * @param listener The listener to remove.
   */
  public void removeMouseListener(FlixelMouseListener listener) {
    mouseListeners.removeValue(listener, true);
  }

  /**
   * Registers a listener to receive touch events.
   *
   * @param listener The listener to add. Ignored when {@code null}.
   */
  public void addTouchListener(FlixelTouchListener listener) {
    if (listener != null && !touchListeners.contains(listener, true)) {
      touchListeners.add(listener);
    }
  }

  /**
   * Removes a previously registered touch listener. Does nothing if the listener is not registered.
   *
   * @param listener The listener to remove.
   */
  public void removeTouchListener(FlixelTouchListener listener) {
    touchListeners.removeValue(listener, true);
  }

  /**
   * Requests that the platform start delivering typed text through
   * {@link FlixelKeyboardListener#keyTyped(char)} and, on platforms that have one, show the
   * on-screen keyboard. Does nothing by default.
   *
   * <p>A UI text box typically calls this when it gains focus, and {@link #stopTextInput()} when it
   * loses it:
   *
   * <pre>{@code
   * void focus() {
   *   Flixel.inputs.startTextInput();
   * }
   *
   * void blur() {
   *   Flixel.inputs.stopTextInput();
   * }
   * }</pre>
   */
  public void startTextInput() {
    textInputRequests++;
    if (textInputRequests == 1) {
      onTextInputStarted();
    }
  }

  /**
   * Releases one previous {@link #startTextInput()} request. Does nothing by default.
   *
   * <p>A UI text box typically calls this when it loses focus, pairing it with
   * {@link #startTextInput()} on focus. See {@link #startTextInput()} for a usage example.
   */
  public void stopTextInput() {
    if (textInputRequests == 0) {
      return;
    }
    textInputRequests--;
    if (textInputRequests == 0) {
      onTextInputStopped();
    }
  }

  /**
   * Returns {@code true} when text input is currently active, or {@code false} by default.
   *
   * @return {@code true} if at least one {@link #startTextInput()} request is still outstanding.
   */
  public boolean isTextInputActive() {
    return textInputRequests > 0;
  }

  /**
   * Tells the platform where text is currently being edited, so it can place the IME candidate
   * window or an on-screen keyboard next to the caret. Does nothing by default.
   *
   * <p>A text box typically calls this whenever the caret moves while focused:
   *
   * <pre>{@code
   * void onCaretMoved(int caretX, int caretY, int caretHeight) {
   *   Flixel.inputs.setTextInputArea(caretX, caretY, 1, caretHeight);
   * }
   * }</pre>
   *
   * @param x The left edge of the edited text, in window pixels from the left edge.
   * @param y The top edge of the edited text, in window pixels from the top edge.
   * @param width The width of the edited text area, in pixels.
   * @param height The height of the edited text area, in pixels.
   */
  public void setTextInputArea(int x, int y, int width, int height) {
    onTextInputAreaChanged(x, y, width, height);
  }

  /**
   * Returns {@code true} when the platform shows an on-screen keyboard while text input is active,
   * or {@code false} by default.
   *
   * @return {@code true} if the platform has an on-screen keyboard.
   */
  public boolean hasScreenKeyboard() {
    return false;
  }

  /**
   * Returns {@code true} when this platform can move the pointer from code, or {@code false} by
   * default. Desktop backends return {@code true}; browsers and touch platforms cannot move the
   * pointer.
   *
   * @return {@code true} if {@link #warpPointer(int, int)} actually moves the pointer.
   */
  public boolean supportsPointerWarp() {
    return false;
  }

  /**
   * Moves the pointer to the given window position, then makes {@link #getX()} and {@link #getY()}
   * report it immediately. Does nothing by default, which is correct for platforms that cannot move
   * the pointer; see {@link #supportsPointerWarp()}.
   *
   * @param x The target X in window pixels from the left edge.
   * @param y The target Y in window pixels from the top edge.
   */
  public void warpPointer(int x, int y) {}

  /**
   * Adds an input device so it updates every frame and can be found by name.
   *
   * <p>The device is registered with {@link Flixel#managers}, so its {@code poll()} runs at the
   * start of each frame and its frame edges advance at the end. Adding a device that is already
   * added does nothing.
   *
   * <pre>{@code
   * DanceMat mat = Flixel.inputs.add(new DanceMat());
   * }</pre>
   *
   * @param device The device to add.
   * @param <T> The type of the device, so the call returns it typed.
   * @return The same device, for chaining.
   * @throws NullPointerException If {@code device} is {@code null}.
   * @throws IllegalArgumentException If another added device has the same name.
   */
  public <T extends FlixelInputDevice> T add(@NotNull T device) {
    Objects.requireNonNull(device, "The device cannot be null.");
    if (devices.contains(device, true)) {
      return device;
    }
    String name = device.getName();
    if (get(name) != null) {
      throw new IllegalArgumentException("Another input device is already named \"" + name + "\".");
    }
    devices.add(device);
    Flixel.managers.add(device);
    return device;
  }

  /**
   * Removes a device added with {@link #add(FlixelInputDevice)} and stops updating it.
   *
   * @param device The device to remove.
   * @return {@code true} if the device was added and is now removed.
   */
  public boolean remove(@Nullable FlixelInputDevice device) {
    if (device == null || !devices.removeValue(device, true)) {
      return false;
    }
    Flixel.managers.remove(device);
    return true;
  }

  /**
   * Finds a device by its name.
   *
   * @param name The name to look for, for example {@code "game.danceMat"}.
   * @return The device, or {@code null} when no device has that name.
   */
  @Nullable
  public FlixelInputDevice get(@Nullable String name) {
    if (name == null) {
      return null;
    }
    for (int i = 0, n = getDeviceCount(); i < n; i++) {
      FlixelInputDevice device = getDevice(i);
      if (name.equals(device.getName())) {
        return device;
      }
    }
    return null;
  }

  /**
   * Returns a device by its position, for listing every device in a menu or a tool.
   *
   * @param index The position, from {@code 0} to {@link #getDeviceCount()} minus one.
   * @return The device at that position.
   * @throws IndexOutOfBoundsException If {@code index} is out of range.
   */
  @NotNull
  public FlixelInputDevice getDevice(int index) {
    if (index < 0 || index >= getDeviceCount()) {
      throw new IndexOutOfBoundsException("Device index " + index + " is out of range (0 to "
          + (getDeviceCount() - 1) + ").");
    }
    return devices.get(index);
  }

  /**
   * Adds a listener that hears every device. Adding the same listener twice does nothing.
   *
   * @param listener The listener to add.
   * @throws NullPointerException If {@code listener} is {@code null}.
   */
  public void addListener(@NotNull FlixelInputListener listener) {
    Objects.requireNonNull(listener, "The listener cannot be null.");
    if (!listeners.contains(listener, true)) {
      listeners.add(listener);
    }
  }

  /**
   * Removes a listener added with {@link #addListener(FlixelInputListener)}.
   *
   * @param listener The listener to remove.
   */
  public void removeListener(@Nullable FlixelInputListener listener) {
    listeners.removeValue(listener, true);
  }

  /**
   * Delivers a key press to every keyboard listener as if the user had pressed it.
   *
   * <p>This is for tools that drive the game, such as the remote debugger. It does not change what the platform
   * reports through polling, so use {@code Flixel.keys.injectKey(...)}, which keeps the key manager's own state in
   * step and then calls this.
   *
   * @param keycode The {@link FlixelKey} code.
   */
  public void injectKeyDown(int keycode) {
    dispatchKeyDown(keycode);
  }

  /**
   * Delivers a key release to every keyboard listener as if the user had released it.
   *
   * @param keycode The {@link FlixelKey} code.
   * @see #injectKeyDown(int)
   */
  public void injectKeyUp(int keycode) {
    dispatchKeyUp(keycode);
  }

  /**
   * Delivers a typed character to every keyboard listener, the way text typed on a keyboard arrives.
   *
   * @param character The character that was "typed".
   * @see #injectKeyDown(int)
   */
  public void injectKeyTyped(char character) {
    dispatchKeyTyped(character);
  }

  /**
   * Delivers a mouse button press to every mouse listener.
   *
   * @param button The {@link FlixelMouseButton} code.
   * @param x The pointer's horizontal position in window pixels.
   * @param y The pointer's vertical position in window pixels.
   * @see #injectKeyDown(int)
   */
  public void injectMouseDown(int button, int x, int y) {
    dispatchMouseDown(button, x, y);
  }

  /**
   * Delivers a mouse button release to every mouse listener.
   *
   * @param button The {@link FlixelMouseButton} code.
   * @param x The pointer's horizontal position in window pixels.
   * @param y The pointer's vertical position in window pixels.
   * @see #injectKeyDown(int)
   */
  public void injectMouseUp(int button, int x, int y) {
    dispatchMouseUp(button, x, y);
  }

  /**
   * Delivers a mouse move to every mouse listener.
   *
   * @param x The pointer's horizontal position in window pixels.
   * @param y The pointer's vertical position in window pixels.
   * @see #injectKeyDown(int)
   */
  public void injectMouseMoved(int x, int y) {
    dispatchMouseMoved(x, y);
  }

  /**
   * Delivers a mouse drag (a move while a button is held) to every mouse listener.
   *
   * @param x The pointer's horizontal position in window pixels.
   * @param y The pointer's vertical position in window pixels.
   * @see #injectKeyDown(int)
   */
  public void injectMouseDragged(int x, int y) {
    dispatchMouseDragged(x, y);
  }

  /**
   * Delivers a mouse wheel scroll to every mouse listener.
   *
   * @param amountX The horizontal scroll amount.
   * @param amountY The vertical scroll amount. Positive scrolls down.
   * @see #injectKeyDown(int)
   */
  public void injectScrolled(float amountX, float amountY) {
    dispatchScrolled(amountX, amountY);
  }

  /**
   * Delivers a touch start to every touch listener.
   *
   * @param pointer The finger index.
   * @param x The horizontal position in window pixels.
   * @param y The vertical position in window pixels.
   * @see #injectKeyDown(int)
   */
  public void injectTouched(int pointer, int x, int y) {
    dispatchTouched(pointer, x, y);
  }

  /**
   * Delivers a touch end to every touch listener.
   *
   * @param pointer The finger index.
   * @param x The horizontal position in window pixels.
   * @param y The vertical position in window pixels.
   * @see #injectKeyDown(int)
   */
  public void injectTouchReleased(int pointer, int x, int y) {
    dispatchTouchReleased(pointer, x, y);
  }

  /**
   * Delivers a touch move to every touch listener.
   *
   * @param pointer The finger index.
   * @param x The horizontal position in window pixels.
   * @param y The vertical position in window pixels.
   * @see #injectKeyDown(int)
   */
  public void injectTouchDragged(int pointer, int x, int y) {
    dispatchTouchDragged(pointer, x, y);
  }

  protected void dispatchKeyDown(int keycode) {
    for (int i = 0; i < keyboardListeners.getSize(); i++) {
      keyboardListeners.get(i).keyDown(keycode);
    }
  }

  /**
   * Delivers a key-up event to every registered keyboard listener.
   *
   * @param keycode The {@link FlixelKey} code that came up.
   */
  protected void dispatchKeyUp(int keycode) {
    for (int i = 0; i < keyboardListeners.getSize(); i++) {
      keyboardListeners.get(i).keyUp(keycode);
    }
  }

  /**
   * Delivers a key-repeated event to every registered keyboard listener.
   *
   * @param keycode The {@link FlixelKey} code that is repeating.
   */
  protected void dispatchKeyRepeated(int keycode) {
    for (int i = 0; i < keyboardListeners.getSize(); i++) {
      keyboardListeners.get(i).keyRepeated(keycode);
    }
  }

  /**
   * Delivers a typed-character event to every registered keyboard listener.
   *
   * @param character The Unicode character that was typed.
   */
  protected void dispatchKeyTyped(char character) {
    for (int i = 0; i < keyboardListeners.getSize(); i++) {
      keyboardListeners.get(i).keyTyped(character);
    }
  }

  /**
   * Delivers a mouse-button-down event to every registered mouse listener.
   *
   * @param button The mouse button that went down.
   * @param x The pointer x in screen pixels from the left edge.
   * @param y The pointer y in screen pixels from the top edge.
   */
  protected void dispatchMouseDown(int button, int x, int y) {
    for (int i = 0; i < mouseListeners.getSize(); i++) {
      mouseListeners.get(i).mouseDown(button, x, y);
    }
  }

  /**
   * Delivers a mouse-button-up event to every registered mouse listener.
   *
   * @param button The mouse button that came up.
   * @param x The pointer x in screen pixels from the left edge.
   * @param y The pointer y in screen pixels from the top edge.
   */
  protected void dispatchMouseUp(int button, int x, int y) {
    for (int i = 0; i < mouseListeners.getSize(); i++) {
      mouseListeners.get(i).mouseUp(button, x, y);
    }
  }

  /**
   * Delivers a mouse-moved event to every registered mouse listener.
   *
   * @param x The pointer x in screen pixels from the left edge.
   * @param y The pointer y in screen pixels from the top edge.
   */
  protected void dispatchMouseMoved(int x, int y) {
    for (int i = 0; i < mouseListeners.getSize(); i++) {
      mouseListeners.get(i).mouseMoved(x, y);
    }
  }

  /**
   * Delivers a mouse-dragged event to every registered mouse listener.
   *
   * @param x The pointer x in screen pixels from the left edge.
   * @param y The pointer y in screen pixels from the top edge.
   */
  protected void dispatchMouseDragged(int x, int y) {
    for (int i = 0; i < mouseListeners.getSize(); i++) {
      mouseListeners.get(i).mouseDragged(x, y);
    }
  }

  /**
   * Delivers a scroll event to every registered mouse listener.
   *
   * @param amountX Horizontal scroll delta; positive scrolls right.
   * @param amountY Vertical scroll delta; positive scrolls down.
   */
  protected void dispatchScrolled(float amountX, float amountY) {
    for (int i = 0; i < mouseListeners.getSize(); i++) {
      mouseListeners.get(i).scrolled(amountX, amountY);
    }
  }

  /**
   * Delivers a touch-start event to every registered touch listener.
   *
   * @param pointer The finger index for this contact.
   * @param x The contact x in screen pixels from the left edge.
   * @param y The contact y in screen pixels from the top edge.
   */
  protected void dispatchTouched(int pointer, int x, int y) {
    for (int i = 0; i < touchListeners.getSize(); i++) {
      touchListeners.get(i).touched(pointer, x, y);
    }
  }

  /**
   * Delivers a touch-release event to every registered touch listener.
   *
   * @param pointer The finger index that was released.
   * @param x The x in screen pixels where the finger lifted.
   * @param y The y in screen pixels where the finger lifted.
   */
  protected void dispatchTouchReleased(int pointer, int x, int y) {
    for (int i = 0; i < touchListeners.getSize(); i++) {
      touchListeners.get(i).touchReleased(pointer, x, y);
    }
  }

  /**
   * Delivers a touch-drag event to every registered touch listener.
   *
   * @param pointer The finger index that moved.
   * @param x The new x in screen pixels from the left edge.
   * @param y The new y in screen pixels from the top edge.
   */
  protected void dispatchTouchDragged(int pointer, int x, int y) {
    for (int i = 0; i < touchListeners.getSize(); i++) {
      touchListeners.get(i).touchDragged(pointer, x, y);
    }
  }

  /**
   * Delivers a touch-cancel event to every registered touch listener.
   *
   * @param pointer The finger index whose contact was canceled.
   * @param x The last known x in screen pixels, or a system-provided estimate.
   * @param y The last known y in screen pixels, or a system-provided estimate.
   */
  protected void dispatchTouchCancelled(int pointer, int x, int y) {
    for (int i = 0; i < touchListeners.getSize(); i++) {
      touchListeners.get(i).touchCancelled(pointer, x, y);
    }
  }

  /**
   * Called once when the first {@link #startTextInput()} request arrives (the 0 to 1 transition).
   * Backends override this to ask the platform to begin delivering typed text.
   */
  protected void onTextInputStarted() {}

  /**
   * Called once when the last outstanding {@link #startTextInput()} request is released through
   * {@link #stopTextInput()} (the 1 to 0 transition). Backends override this to ask the platform to
   * stop delivering typed text.
   */
  protected void onTextInputStopped() {}

  /**
   * Called whenever {@link #setTextInputArea(int, int, int, int)} changes the edited text area.
   * Backends override this to tell the platform where to place the IME candidate window.
   *
   * @param x The left edge of the edited text, in window pixels from the left edge.
   * @param y The top edge of the edited text, in window pixels from the top edge.
   * @param w The width of the edited text area, in pixels.
   * @param h The height of the edited text area, in pixels.
   */
  protected void onTextInputAreaChanged(int x, int y, int w, int h) {}

  /**
   * Returns how many devices {@link #getDevice(int)} can return.
   *
   * @return The number of devices.
   */
  public int getDeviceCount() {
    return devices.getSize();
  }
}
