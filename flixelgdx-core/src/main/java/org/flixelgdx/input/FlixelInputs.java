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
import org.flixelgdx.input.keyboard.FlixelKey;
import org.flixelgdx.input.mouse.FlixelMouseButton;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The game's whole input system in one place: every input device, the listeners that hear them, and
 * the platform services underneath. Reached through {@link Flixel#inputs}.
 *
 * <p>Think of it as the control room of a theater. Each input device (the keyboard, the mouse, each
 * gamepad slot, and any device you add) is a panel of switches wired into the room.
 * {@code Flixel.inputs} keeps the list of panels, lets you listen to all of them at once, and also
 * runs the platform services that are not about one panel, such as text entry and the on-screen
 * keyboard.
 *
 * <h2>Devices</h2>
 *
 * <p>Every device is a {@link FlixelDeviceInputManager}. The built-in ones are always listed first:
 * {@link Flixel#keys}, {@link Flixel#mouse}, and one device per gamepad slot. Add your own with
 * {@link #add(FlixelDeviceInputManager)}:
 *
 * <pre>{@code
 * MidiPad pad = Flixel.inputs.add(new MidiPad());
 *
 * // Hear every button of every device, built-in or not:
 * Flixel.inputs.addButtonListener(new FlixelButtonListener() {
 *   @Override
 *   public void buttonDown(FlixelDeviceInputManager device, int code) {
 *     lastDevice = device;
 *   }
 * });
 * }</pre>
 *
 * <h2>Platform services</h2>
 *
 * <p>Each platform extends {@link FlixelDefaultInputs} and translates its own events into the
 * framework's. Framework managers (keyboard, mouse, touch) <b>listen</b>: they register a
 * {@link FlixelKeyboardListener}, {@link FlixelMouseListener}, or {@link FlixelTouchListener} here so
 * the platform delivers each event to them as it happens. Code can also <b>poll</b> the platform
 * directly through {@link #isKeyPressed(int)} and the pointer position getters, although the
 * managers are the better choice for game code.
 *
 * <p>A {@link FlixelDefaultInputs} with no platform behind it is installed before startup, so
 * {@code Flixel.inputs} is never {@code null}: its polls report "nothing pressed", and its device
 * list and listeners work as usual. The real desktop, mobile, and web versions replace it before the
 * game starts, so devices added from boot callbacks or game code are never lost. Every platform
 * method has a neutral default here, so a platform only implements what it actually supports.
 *
 * <p>Screen coordinates are in pixels with the origin at the top-left corner: X grows to the right
 * and Y grows downward. This matches raw window coordinates; FlixelGDX world coordinates share the
 * same top-left origin and downward Y but are offset and scaled by the camera, so convert through a
 * {@code FlixelCamera} when you need world space.
 *
 * @see Flixel#inputs
 * @see FlixelDefaultInputs
 * @see FlixelDeviceInputManager
 */
public interface FlixelInputs {

  /**
   * Adds a device so the game updates it every frame and tools can find it.
   *
   * <p>The device is also added to {@link Flixel#managers}, so it gets every manager hook. It runs
   * at its {@link FlixelDeviceInputManager#getOrder() order}, which for
   * {@link FlixelBaseDeviceInputManager} is after the built-in devices and before input actions.
   *
   * @param device The device to add.
   * @param <T> The device's type, so the call can be chained into a variable.
   * @return {@code device}, for chaining.
   * @throws IllegalArgumentException If another device already uses the same name.
   */
  <T extends FlixelDeviceInputManager> T add(T device);

  /**
   * Removes a device added through {@link #add(FlixelDeviceInputManager)}. The built-in devices
   * cannot be removed.
   *
   * @param device The device to remove.
   * @return {@code true} when the device was removed.
   */
  boolean remove(FlixelDeviceInputManager device);

  /**
   * Finds a device by its {@linkplain FlixelDeviceInputManager#getName() name}.
   *
   * @param name The name, for example {@code "flixel.keys"} or {@code "midi"}.
   * @return The device, or {@code null} when none has that name.
   */
  @Nullable
  FlixelDeviceInputManager get(String name);

  /**
   * Returns the device at a position in the list. The built-in devices come first, then the added
   * ones in the order they were added.
   *
   * @param index A position from {@code 0} to {@link #getDeviceCount()} minus one.
   * @return The device.
   * @throws IndexOutOfBoundsException If {@code index} is out of range.
   */
  @NotNull
  FlixelDeviceInputManager getDevice(int index);

  /**
   * Returns how many devices there are, built-in and added.
   *
   * @return The number of devices.
   */
  int getDeviceCount();

  /**
   * Starts sending the button events of every device, built-in and added, to a listener. Adding the
   * same listener twice does nothing.
   *
   * @param listener The listener.
   */
  void addButtonListener(@NotNull FlixelButtonListener listener);

  /**
   * Stops sending every device's button events to a listener.
   *
   * @param listener The listener.
   */
  void removeButtonListener(@NotNull FlixelButtonListener listener);

  /**
   * Starts sending the axis events of every device to a listener. Adding the same listener twice
   * does nothing.
   *
   * @param listener The listener.
   */
  void addAxisListener(@NotNull FlixelAxisListener listener);

  /**
   * Stops sending every device's axis events to a listener.
   *
   * @param listener The listener.
   */
  void removeAxisListener(@NotNull FlixelAxisListener listener);

  /**
   * Tells the listeners added through {@link #addButtonListener(FlixelButtonListener)} that a
   * device's button changed. Devices call this; game code does not need to.
   *
   * @param device The device.
   * @param code The button.
   * @param down {@code true} when the button went down.
   */
  void notifyButton(@NotNull FlixelDeviceInputManager device, int code, boolean down);

  /**
   * Tells the listeners added through {@link #addAxisListener(FlixelAxisListener)} that a device's
   * axis moved. Devices call this; game code does not need to.
   *
   * @param device The device.
   * @param code The axis.
   * @param value The new value.
   */
  void notifyAxis(@NotNull FlixelDeviceInputManager device, int code, float value);

  /**
   * Returns {@code true} when the given key is held down this instant, or {@code false} by default.
   *
   * @param key The {@link FlixelKey} code to test.
   * @return {@code true} if the key is currently held down.
   */
  default boolean isKeyPressed(int key) {
    return false;
  }

  /**
   * Returns {@code true} when the given mouse button is held down this instant, or {@code false} by default.
   *
   * @param button The {@link FlixelMouseButton} code to test.
   * @return {@code true} if the button is currently held down.
   */
  default boolean isButtonPressed(int button) {
    return false;
  }

  /**
   * Returns the pointer's horizontal position in screen pixels from the left edge, or {@code 0} when unknown.
   *
   * <p>Equivalent to {@link #getX(int)} with pointer {@code 0}.
   *
   * @return The horizontal position in screen pixels from the left edge, or {@code 0} when unknown.
   */
  default int getX() {
    return 0;
  }

  /**
   * Returns the horizontal position of a specific pointer, for multitouch.
   *
   * @param pointer The pointer (finger) index, where {@code 0} is the first finger or the mouse.
   * @return The horizontal position in screen pixels from the left edge, or {@code 0} when unknown.
   */
  default int getX(int pointer) {
    return 0;
  }

  /**
   * Returns the pointer's vertical position in screen pixels from the top edge, or {@code 0} when unknown.
   *
   * <p>Equivalent to {@link #getY(int)} with pointer {@code 0}.
   *
   * @return The vertical position in screen pixels from the top edge, or {@code 0} when unknown.
   */
  default int getY() {
    return 0;
  }

  /**
   * Returns the vertical position of a specific pointer, for multitouch.
   *
   * @param pointer The pointer (finger) index, where {@code 0} is the first finger or the mouse.
   * @return The vertical position in screen pixels from the top edge, or {@code 0} when unknown.
   */
  default int getY(int pointer) {
    return 0;
  }

  /**
   * Registers a listener to receive keyboard events.
   *
   * @param listener The listener to add. Ignored when {@code null}.
   */
  void addKeyboardListener(FlixelKeyboardListener listener);

  /**
   * Removes a previously registered keyboard listener. Does nothing if the listener is not registered.
   *
   * @param listener The listener to remove.
   */
  void removeKeyboardListener(FlixelKeyboardListener listener);

  /**
   * Registers a listener to receive mouse events.
   *
   * @param listener The listener to add. Ignored when {@code null}.
   */
  void addMouseListener(FlixelMouseListener listener);

  /**
   * Removes a previously registered mouse listener. Does nothing if the listener is not registered.
   *
   * @param listener The listener to remove.
   */
  void removeMouseListener(FlixelMouseListener listener);

  /**
   * Registers a listener to receive touch events.
   *
   * @param listener The listener to add. Ignored when {@code null}.
   */
  void addTouchListener(FlixelTouchListener listener);

  /**
   * Removes a previously registered touch listener. Does nothing if the listener is not registered.
   *
   * @param listener The listener to remove.
   */
  void removeTouchListener(FlixelTouchListener listener);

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
  default void startTextInput() {}

  /**
   * Releases one previous {@link #startTextInput()} request. Does nothing by default.
   *
   * <p>A UI text box typically calls this when it loses focus, pairing it with
   * {@link #startTextInput()} on focus. See {@link #startTextInput()} for a usage example.
   */
  default void stopTextInput() {}

  /**
   * Returns {@code true} when text input is currently active, or {@code false} by default.
   *
   * @return {@code true} if at least one {@link #startTextInput()} request is still outstanding.
   */
  default boolean isTextInputActive() {
    return false;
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
  default void setTextInputArea(int x, int y, int width, int height) {}

  /**
   * Returns {@code true} when the platform shows an on-screen keyboard while text input is active,
   * or {@code false} by default.
   *
   * @return {@code true} if the platform has an on-screen keyboard.
   */
  default boolean hasScreenKeyboard() {
    return false;
  }

  /**
   * Returns {@code true} when this platform can move the pointer from code, or {@code false} by
   * default. Desktop backends return {@code true}; browsers and touch platforms cannot move the
   * pointer.
   *
   * @return {@code true} if {@link #warpPointer(int, int)} actually moves the pointer.
   */
  default boolean supportsPointerWarp() {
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
  default void warpPointer(int x, int y) {}
}
