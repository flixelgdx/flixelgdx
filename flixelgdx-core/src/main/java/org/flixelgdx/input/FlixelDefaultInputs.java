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
import org.flixelgdx.input.keyboard.FlixelKey;
import org.flixelgdx.input.mouse.FlixelMouseButton;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * The standard {@link FlixelInputs}: it owns the device list, every listener, and event dispatch,
 * so a platform only has to translate its own events.
 *
 * <p>Used on its own, with no platform behind it, it is the input system of headless sessions and
 * of the time before a platform is installed: every poll reports "nothing pressed", while devices
 * and listeners work as usual. Each platform (desktop, mobile, web) extends it, keeps its polled
 * state (which key or button is down, the pointer position), and forwards each decoded event
 * through one of the {@code dispatch*} helpers.
 *
 * <p>The {@code dispatch*} and {@code notify*} helpers iterate with indexed {@code for} loops and
 * never allocate, so they are safe to call from a per-frame event pump.
 */
public class FlixelDefaultInputs implements FlixelInputs {

  /** How many built-in devices come first in the list: the keyboard, the mouse, and every gamepad slot. */
  public static final int BUILT_IN_DEVICES = 2 + FlixelGamepadInputManager.MAX_GAMEPADS;

  protected FlixelArray<FlixelKeyboardListener> keyboardListeners = new FlixelArray<>();
  protected FlixelArray<FlixelMouseListener> mouseListeners = new FlixelArray<>();
  protected FlixelArray<FlixelTouchListener> touchListeners = new FlixelArray<>();
  protected FlixelArray<FlixelButtonListener> buttonListeners = new FlixelArray<>();
  protected FlixelArray<FlixelAxisListener> axisListeners = new FlixelArray<>();
  private final FlixelArray<FlixelDeviceInputManager> devices = new FlixelArray<>();

  private int textInputRequests;

  @Override
  public <T extends FlixelDeviceInputManager> T add(T device) {
    Objects.requireNonNull(device, "device cannot be null.");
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

  @Override
  public boolean remove(FlixelDeviceInputManager device) {
    if (device == null || !devices.removeValue(device, true)) {
      return false;
    }
    Flixel.managers.remove(device);
    return true;
  }

  @Nullable
  @Override
  public FlixelDeviceInputManager get(String name) {
    if (name == null) {
      return null;
    }
    for (int i = 0, n = getDeviceCount(); i < n; i++) {
      FlixelDeviceInputManager device = getDevice(i);
      if (name.equals(device.getName())) {
        return device;
      }
    }
    return null;
  }

  @NotNull
  @Override
  public FlixelDeviceInputManager getDevice(int index) {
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

  @Override
  public int getDeviceCount() {
    return BUILT_IN_DEVICES + devices.getSize();
  }

  @Override
  public void addButtonListener(@NotNull FlixelButtonListener listener) {
    Objects.requireNonNull(listener, "listener cannot be null.");
    if (!buttonListeners.contains(listener, true)) {
      buttonListeners.add(listener);
    }
  }

  @Override
  public void removeButtonListener(@NotNull FlixelButtonListener listener) {
    buttonListeners.removeValue(listener, true);
  }

  @Override
  public void addAxisListener(@NotNull FlixelAxisListener listener) {
    Objects.requireNonNull(listener, "listener cannot be null.");
    if (!axisListeners.contains(listener, true)) {
      axisListeners.add(listener);
    }
  }

  @Override
  public void removeAxisListener(@NotNull FlixelAxisListener listener) {
    axisListeners.removeValue(listener, true);
  }

  @Override
  public void notifyButton(@NotNull FlixelDeviceInputManager device, int code, boolean down) {
    for (int i = 0; i < buttonListeners.getSize(); i++) {
      FlixelButtonListener listener = buttonListeners.get(i);
      if (down) {
        listener.buttonDown(device, code);
      } else {
        listener.buttonUp(device, code);
      }
    }
  }

  @Override
  public void notifyAxis(@NotNull FlixelDeviceInputManager device, int code, float value) {
    for (int i = 0; i < axisListeners.getSize(); i++) {
      axisListeners.get(i).axisMoved(device, code, value);
    }
  }

  @Override
  public void addKeyboardListener(FlixelKeyboardListener listener) {
    if (listener != null && !keyboardListeners.contains(listener, true)) {
      keyboardListeners.add(listener);
    }
  }

  @Override
  public void removeKeyboardListener(FlixelKeyboardListener listener) {
    keyboardListeners.removeValue(listener, true);
  }

  @Override
  public void addMouseListener(FlixelMouseListener listener) {
    if (listener != null && !mouseListeners.contains(listener, true)) {
      mouseListeners.add(listener);
    }
  }

  @Override
  public void removeMouseListener(FlixelMouseListener listener) {
    mouseListeners.removeValue(listener, true);
  }

  @Override
  public void addTouchListener(FlixelTouchListener listener) {
    if (listener != null && !touchListeners.contains(listener, true)) {
      touchListeners.add(listener);
    }
  }

  @Override
  public void removeTouchListener(FlixelTouchListener listener) {
    touchListeners.removeValue(listener, true);
  }

  /**
   * Increments the outstanding text-input request count and, on the 0 to 1 transition, calls
   * {@link #onTextInputStarted()} so several owners (for example a debug console and a UI text box)
   * can share one text-input session without turning it off from under each other.
   */
  @Override
  public void startTextInput() {
    textInputRequests++;
    if (textInputRequests == 1) {
      onTextInputStarted();
    }
  }

  /**
   * Decrements the outstanding text-input request count, never below zero, and on the 1 to 0
   * transition calls {@link #onTextInputStopped()}.
   */
  @Override
  public void stopTextInput() {
    if (textInputRequests == 0) {
      return;
    }
    textInputRequests--;
    if (textInputRequests == 0) {
      onTextInputStopped();
    }
  }

  @Override
  public boolean isTextInputActive() {
    return textInputRequests > 0;
  }

  /**
   * Stores the given area and forwards it through {@link #onTextInputAreaChanged(int, int, int, int)}.
   *
   * @param x The left edge of the edited text, in window pixels from the left edge.
   * @param y The top edge of the edited text, in window pixels from the top edge.
   * @param width The width of the edited text area, in pixels.
   * @param height The height of the edited text area, in pixels.
   */
  @Override
  public void setTextInputArea(int x, int y, int width, int height) {
    onTextInputAreaChanged(x, y, width, height);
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
}
