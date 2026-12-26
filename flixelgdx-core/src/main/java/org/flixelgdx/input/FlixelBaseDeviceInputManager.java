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
import org.flixelgdx.manager.FlixelManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * The starting point for writing your own input device: it owns the button and axis bookkeeping,
 * the listeners, and the frame edges, so a device only has to report what its hardware says.
 *
 * <p>Think of this class as the device's front desk. The hardware (a MIDI pad, a dance mat, a
 * serial arcade board) only has to tell the desk "button 3 went down" through
 * {@link #setButton(int, boolean)} or "knob 0 is at 0.4" through {@link #setAxis(int, float)}. The
 * desk keeps the {@linkplain FlixelButtonStates button states} and
 * {@linkplain FlixelAxisStates axis states}, calls every listener, and answers the game's
 * {@code pressed}, {@code justPressed}, and {@code getAxis} questions.
 *
 * <h2>Reporting input</h2>
 *
 * <p>There are two ways to feed the desk, and a device may use both:
 *
 * <ul>
 *   <li><b>Polling</b>: override {@link #poll()} and read the hardware there. It runs once per frame
 *       on the main thread, so it can call {@code setButton} and {@code setAxis} directly.
 *   <li><b>Callbacks from another thread</b>: give the constructor a queue capacity and call
 *       {@link #postButton(int, boolean)} and {@link #postAxis(int, float)} from the hardware's
 *       thread. The changes wait in a {@link FlixelInputEventQueue} and are applied on the main
 *       thread at the start of the next frame, before {@link #poll()}.
 * </ul>
 *
 * <p>Example - a four-button arcade board read over a serial port:
 *
 * <pre>{@code
 * public class ArcadeBoard extends FlixelBaseDeviceInputManager {
 *
 *   public static final int RED = 0;
 *   public static final int BLUE = 1;
 *
 *   private final SerialPort port;
 *
 *   public ArcadeBoard(SerialPort port) {
 *     super("arcade", 4);
 *     this.port = port;
 *   }
 *
 *   @Override
 *   protected void poll() {
 *     int bits = port.readByte();
 *     for (int i = 0; i < 4; i++) {
 *       setButton(i, (bits & (1 << i)) != 0);
 *     }
 *   }
 * }
 *
 * // Register it once, then read it like any other device:
 * ArcadeBoard board = Flixel.inputs.add(new ArcadeBoard(port));
 * if (board.justPressed(ArcadeBoard.RED)) {
 *   fire();
 * }
 * }</pre>
 *
 * <p>By default a device runs at {@link FlixelManager#ORDER_DEVICES}, after the built-in devices
 * and before the input action sets, so actions bound to it see this frame's state.
 *
 * @see FlixelDeviceInputManager
 */
public abstract class FlixelBaseDeviceInputManager implements FlixelDeviceInputManager {

  /** The device's buttons. Subclasses may read it directly, for example to block a button. */
  protected final FlixelButtonStates buttons;

  /** The device's axes. Subclasses may read it directly, for example to change the dead zone. */
  protected final FlixelAxisStates axes;

  protected final FlixelArray<FlixelButtonListener> buttonListeners = new FlixelArray<>();
  protected final FlixelArray<FlixelAxisListener> axisListeners = new FlixelArray<>();

  @NotNull
  private final String name;

  @Nullable
  private final FlixelInputEventQueue queue;

  private boolean enabled = true;

  /**
   * Creates a device with buttons and no axes, fed by {@link #poll()} or direct calls on the main
   * thread.
   *
   * @param name The device's unique name.
   * @param buttonCount How many buttons it has. Must be at least {@code 1}.
   */
  protected FlixelBaseDeviceInputManager(@NotNull String name, int buttonCount) {
    this(name, buttonCount, 0, 0);
  }

  /**
   * Creates a device with buttons and axes, fed by {@link #poll()} or direct calls on the main
   * thread.
   *
   * @param name The device's unique name.
   * @param buttonCount How many buttons it has. Must be at least {@code 1}.
   * @param axisCount How many axes it has. May be {@code 0}.
   */
  protected FlixelBaseDeviceInputManager(@NotNull String name, int buttonCount, int axisCount) {
    this(name, buttonCount, axisCount, 0);
  }

  /**
   * Creates a device with buttons, axes, and optionally a queue for changes reported from another
   * thread.
   *
   * @param name The device's unique name.
   * @param buttonCount How many buttons it has. Must be at least {@code 1}.
   * @param axisCount How many axes it has. May be {@code 0}.
   * @param queueCapacity How many changes {@link #postButton(int, boolean)} and
   *     {@link #postAxis(int, float)} can hold between two frames, or {@code 0} for no queue.
   * @throws IllegalArgumentException If a count is out of range, or {@code queueCapacity} is
   *     negative.
   */
  protected FlixelBaseDeviceInputManager(@NotNull String name, int buttonCount, int axisCount, int queueCapacity) {
    this.name = Objects.requireNonNull(name, "The device name cannot be null.");
    if (queueCapacity < 0) {
      throw new IllegalArgumentException("The queue capacity cannot be negative, but it was " + queueCapacity + ".");
    }
    this.buttons = new FlixelButtonStates(buttonCount);
    this.axes = new FlixelAxisStates(axisCount);
    this.queue = queueCapacity > 0 ? new FlixelInputEventQueue(queueCapacity) : null;
  }

  /**
   * Applies changes waiting from {@link #postButton(int, boolean)} and {@link #postAxis(int, float)},
   * then calls {@link #poll()}. Subclasses override {@link #poll()} instead of this.
   */
  @Override
  public void update() {
    FlixelInputEventQueue q = queue;
    if (q != null) {
      while (q.hasNext()) {
        if (q.isButton()) {
          setButton(q.getCode(), q.getValue() != 0f);
        } else {
          setAxis(q.getCode(), q.getValue());
        }
        q.next();
      }
    }
    poll();
  }

  /**
   * Reads the hardware once per frame, on the main thread. Call {@link #setButton(int, boolean)} and
   * {@link #setAxis(int, float)} from here. Does nothing by default.
   */
  protected void poll() {}

  /**
   * Reports that a button went down or came up, and tells the listeners when it changed: this
   * device's own, then the ones added to {@link Flixel#inputs}.
   *
   * <p>Call it from the main thread only, for example from {@link #poll()}. From another thread, use
   * {@link #postButton(int, boolean)}. Reporting the state a button already has does nothing, so a
   * polled device can report every button every frame. While a tool holds a button through
   * {@link #injectButton(int, boolean)}, a release reported by the hardware is ignored.
   *
   * @param code The button. A code out of range is ignored.
   * @param down {@code true} when the button is held.
   */
  protected void setButton(int code, boolean down) {
    if (!down && buttons.isInjected(code)) {
      return;
    }
    if (!buttons.set(code, down)) {
      return;
    }
    for (int i = 0; i < buttonListeners.getSize(); i++) {
      FlixelButtonListener listener = buttonListeners.get(i);
      if (down) {
        listener.buttonDown(this, code);
      } else {
        listener.buttonUp(this, code);
      }
    }
    Flixel.inputs.notifyButton(this, code, down);
  }

  /**
   * Reports an axis's new value, and tells the listeners when the value the game reads changed:
   * this device's own, then the ones added to {@link Flixel#inputs}.
   *
   * <p>Call it from the main thread only. From another thread, use {@link #postAxis(int, float)}.
   *
   * @param code The axis. A code out of range is ignored.
   * @param value The new value.
   */
  protected void setAxis(int code, float value) {
    if (!axes.set(code, value)) {
      return;
    }
    float read = axes.get(code);
    for (int i = 0; i < axisListeners.getSize(); i++) {
      axisListeners.get(i).axisMoved(this, code, read);
    }
    Flixel.inputs.notifyAxis(this, code, read);
  }

  /**
   * Reports a button change from any thread. The change is applied at the start of the next frame.
   *
   * @param code The button.
   * @param down {@code true} when the button went down.
   * @return {@code true} when the change was queued, {@code false} when the queue was full.
   * @throws IllegalStateException If the device was created without a queue.
   */
  protected boolean postButton(int code, boolean down) {
    return requireQueue().pushButton(code, down);
  }

  /**
   * Reports an axis change from any thread. The change is applied at the start of the next frame.
   *
   * @param code The axis.
   * @param value The new value.
   * @return {@code true} when the change was queued, {@code false} when the queue was full.
   * @throws IllegalStateException If the device was created without a queue.
   */
  protected boolean postAxis(int code, float value) {
    return requireQueue().pushAxis(code, value);
  }

  @Override
  public boolean pressed(int code) {
    return enabled && isConnected() && buttons.pressed(code);
  }

  @Override
  public boolean justPressed(int code) {
    return enabled && isConnected() && buttons.justPressed(code);
  }

  @Override
  public boolean justReleased(int code) {
    return enabled && isConnected() && buttons.justReleased(code);
  }

  @Override
  public float getAxis(int code) {
    return enabled && isConnected() ? axes.get(code) : 0f;
  }

  @Override
  public void injectButton(int code, boolean down) {
    if (!buttons.isValid(code)) {
      return;
    }
    if (down) {
      buttons.setInjected(code, true);
      setButton(code, true);
    } else if (buttons.isInjected(code)) {
      buttons.setInjected(code, false);
      setButton(code, false);
    }
  }

  @Override
  public void injectAxis(int code, float value) {
    setAxis(code, value);
  }

  @Override
  public void releaseInjected() {
    if (!buttons.anyInjected()) {
      return;
    }
    for (int i = 0, n = buttons.getCount(); i < n; i++) {
      injectButton(i, false);
    }
  }

  @Override
  public boolean isInjected(int code) {
    return buttons.isInjected(code);
  }

  @Override
  public void addButtonListener(@NotNull FlixelButtonListener listener) {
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
    if (!axisListeners.contains(listener, true)) {
      axisListeners.add(listener);
    }
  }

  @Override
  public void removeAxisListener(@NotNull FlixelAxisListener listener) {
    axisListeners.removeValue(listener, true);
  }

  /** Remembers this frame's buttons and axes so next frame's "just" checks work. */
  @Override
  public void endFrame() {
    buttons.endFrame();
    axes.endFrame();
  }

  /** Releases every button, sets every axis to {@code 0}, and throws away queued changes. */
  @Override
  public void reset() {
    buttons.clear();
    axes.clear();
    if (queue != null) {
      queue.clear();
    }
  }

  @Override
  public int getOrder() {
    return ORDER_DEVICES;
  }

  private FlixelInputEventQueue requireQueue() {
    if (queue == null) {
      throw new IllegalStateException("The device \"" + name + "\" was created without a queue. "
          + "Pass a queue capacity to its constructor to post input from another thread.");
    }
    return queue;
  }

  @NotNull
  @Override
  public String getName() {
    return name;
  }

  @Override
  public int getButtonCount() {
    return buttons.getCount();
  }

  @Override
  public int getAxisCount() {
    return axes.getCount();
  }

  @Override
  public boolean isEnabled() {
    return enabled;
  }

  @Override
  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  @NotNull
  public FlixelButtonStates getButtons() {
    return buttons;
  }

  @NotNull
  public FlixelAxisStates getAxes() {
    return axes;
  }

  @Nullable
  public FlixelInputEventQueue getQueue() {
    return queue;
  }
}
