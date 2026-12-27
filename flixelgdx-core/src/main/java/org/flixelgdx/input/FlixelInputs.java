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
import org.flixelgdx.input.gamepad.FlixelGamepadInputManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * The platform input layer, reached through {@link Flixel#inputs}, that each platform extends so
 * the framework can read input without naming a specific windowing library.
 *
 * <p>Think of it as the building's front desk. It keeps the list of every
 * {@link FlixelInputDevice} (see {@link #add(FlixelInputDevice)}), the
 * {@link FlixelInputListener}s that hear every device at once, and the services only a platform can
 * provide: text input and the on-screen keyboard, and moving the pointer. The platform reports
 * keys and clicks straight into the devices, for example through {@link Flixel#keys} and
 * {@link Flixel#mouse}.
 *
 * <p>This is one plain class, not an interface, so every field is {@code protected} and every
 * method can be overridden. A game or extension can subclass it (or a platform's subclass) to
 * change any single behavior.
 *
 * <p>Before startup {@code Flixel.inputs} holds a plain {@code new FlixelInputs()}, so it is never
 * {@code null}. The real desktop, mobile, and web platforms replace it at launch with their own
 * subclass.
 *
 * <p>Screen coordinates are in pixels with the origin at the top-left corner: X grows to the right
 * and Y grows downward. This matches raw window coordinates; FlixelGDX world coordinates share the
 * same top-left origin and downward Y but are offset and scaled by the camera, so convert through a
 * {@code FlixelCamera} when you need world space.
 *
 * <p>Example of hearing every button on every device:
 *
 * <pre>{@code
 * Flixel.inputs.addListener(new FlixelInputListener() {
 *   @Override
 *   public void buttonDown(FlixelInputDevice device, int code) {
 *     Flixel.log.info(device.getName() + " pressed " + device.getButtonName(code));
 *   }
 * });
 * }</pre>
 *
 * @see Flixel#inputs
 * @see FlixelInputDevice
 * @see FlixelInputListener
 */
public class FlixelInputs {

  /**
   * How many built-in devices come first in {@link #getDevice(int)}: the keyboard, the mouse, and
   * one device per gamepad slot.
   */
  public static final int BUILT_IN_DEVICES = 2 + FlixelGamepadInputManager.MAX_GAMEPADS;

  protected FlixelArray<FlixelTouchListener> touchListeners = new FlixelArray<>();

  /** The listeners that hear every {@link FlixelInputDevice}, told after each device's own listeners. */
  protected final FlixelArray<FlixelInputListener> listeners = new FlixelArray<>();

  /** The devices added with {@link #add(FlixelInputDevice)}, in the order they were added. */
  protected final FlixelArray<FlixelInputDevice> devices = new FlixelArray<>();

  protected int textInputRequests;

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
   * Returns the vertical position of a specific pointer, for multitouch.
   *
   * @param pointer The pointer (finger) index, where {@code 0} is the first finger or the mouse.
   * @return The vertical position in screen pixels from the top edge, or {@code 0} when unknown.
   */
  public int getY(int pointer) {
    return 0;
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
   * {@link FlixelInputListener#textTyped(FlixelInputDevice, char)} and, on platforms that have one,
   * show the on-screen keyboard. Does nothing by default.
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
   * Moves the real pointer to the given window position. Does nothing by default, which is correct for platforms that cannot move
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
   * @return {@code true} if the device was added and is now removed, or {@code false} for a device
   *     that was never added, including the built-in ones.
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
   * Returns a device by its position, for listing every device in a menu or a tool. The built-in
   * devices come first ({@link Flixel#keys} at {@code 0}, then {@link Flixel#mouse}, then the
   * gamepad slots of {@link Flixel#gamepads}), followed by the devices added with
   * {@link #add(FlixelInputDevice)}.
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
    if (index == 0) {
      return Flixel.keys;
    }
    if (index == 1) {
      return Flixel.mouse;
    }
    if (index < BUILT_IN_DEVICES) {
      return Flixel.gamepads.ensureDevice(index - 2);
    }
    return devices.get(index - BUILT_IN_DEVICES);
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
   * Delivers a touch start to every touch listener.
   *
   * @param pointer The finger index.
   * @param x The horizontal position in window pixels.
   * @param y The vertical position in window pixels.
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
   */
  public void injectTouchDragged(int pointer, int x, int y) {
    dispatchTouchDragged(pointer, x, y);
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
    return BUILT_IN_DEVICES + devices.getSize();
  }
}
