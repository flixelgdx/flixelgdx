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
import org.flixelgdx.collections.FlixelIntArray;
import org.flixelgdx.manager.FlixelManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;

/**
 * One input device, such as the keyboard, the mouse, a gamepad, or a device a game adds itself (a
 * MIDI pad, a dance mat, a serial board), described as a row of numbered buttons and a row of
 * numbered axes.
 *
 * <p>Think of a device as a control panel. Each button is a light that is either on or off, and
 * each axis is a dial that reads a number. Whatever is wired to the panel (the platform, a gamepad
 * driver, your own code) flips the lights and turns the dials through {@link #setButton(int,
 * boolean)} and {@link #setAxis(int, float)}. Everyone else just looks at the panel: game code
 * polls {@link #pressed(int)} and {@link #justPressed(int)} each frame, and a
 * {@link FlixelInputListener} hears about every change the moment it happens.
 *
 * <p>The class tracks everything a device needs so a subclass only has to report raw state:
 *
 * <ul>
 *   <li><b>Frame edges.</b> {@link #justPressed(int)} and {@link #justReleased(int)} compare this
 *       frame with the last. A button pressed and released within one frame (a tap) still reports
 *       both, so quick presses are never lost.</li>
 *   <li><b>Blocking.</b> {@link #block(int)} hides a button from game code, for example while a
 *       menu owns it. The {@code raw} methods ignore blocking.</li>
 *   <li><b>Injection.</b> {@link #injectButton(int, boolean)} lets tools such as the remote
 *       debugger press a button. An injected button stays down until the injector lets go, even if
 *       the hardware reports a release.</li>
 *   <li><b>Posting from other threads.</b> Give the constructor a queue capacity, then call
 *       {@link #postButton(int, boolean)} or {@link #postAxis(int, float)} from any one thread
 *       (for example a MIDI callback). The events are applied on the game thread at the start of
 *       the next frame.</li>
 * </ul>
 *
 * <p>Every device is also a {@link FlixelManager}, so it runs inside the normal frame lifecycle.
 * Add your own device with {@link FlixelInputs#add(FlixelInputDevice)}, which registers it with
 * {@link Flixel#managers} and makes it findable by name. Every field is {@code protected} and every
 * method can be overridden, so a subclass can change any part of this behavior.
 *
 * <p>Example of a polled device:
 *
 * <pre>{@code
 * public class DanceMat extends FlixelInputDevice {
 *
 *   public static final int UP = 0;
 *   public static final int DOWN = 1;
 *
 *   public DanceMat() {
 *     super("game.danceMat", 2);
 *   }
 *
 *   @Override
 *   protected void poll() {
 *     setButton(UP, MatDriver.isUpHeld());
 *     setButton(DOWN, MatDriver.isDownHeld());
 *   }
 * }
 *
 * DanceMat mat = Flixel.inputs.add(new DanceMat());
 * if (mat.justPressed(DanceMat.UP)) {
 *   jump();
 * }
 * }</pre>
 *
 * @see FlixelInputs
 * @see FlixelInputListener
 */
public abstract class FlixelInputDevice implements FlixelManager {

  /**
   * Pass to {@link #pressed(int)}, {@link #justPressed(int)}, {@link #justReleased(int)}, or their
   * {@code raw} versions to ask about any button of the device at once.
   */
  public static final int ANY = -1;

  /** Returned by the {@code first} methods when no button matches. */
  public static final int NONE = -2;

  /** A listener event for a button that went down. */
  protected static final int EVENT_DOWN = 0;

  /** A listener event for a button that went up. */
  protected static final int EVENT_UP = 1;

  /** A listener event for a held button that repeated. */
  protected static final int EVENT_REPEAT = 2;

  /** A listener event for an axis that moved. */
  protected static final int EVENT_AXIS_MOVED = 3;

  /** A listener event for a typed character. */
  protected static final int EVENT_TEXT = 4;

  private static final int QUEUE_BUTTON = 0;
  private static final int QUEUE_AXIS = 1;

  /** Which buttons are down right now. */
  protected final boolean[] buttons;

  /** Which buttons were down at the end of the last frame. */
  protected final boolean[] previousButtons;

  /** Which buttons were pressed and released again within the current frame. */
  protected final boolean[] tapped;

  /** Which buttons are hidden from game code by {@link #block(int)}. */
  protected final boolean[] blocked;

  /** Which buttons are held down by {@link #injectButton(int, boolean)}. */
  protected final boolean[] injected;

  /** The raw value of each axis right now, before the dead zone. */
  protected final float[] axes;

  /** The raw value of each axis at the end of the last frame. */
  protected final float[] previousAxes;

  /** The held buttons, oldest press first, for {@link #firstPressed()}. */
  protected final FlixelIntArray pressOrder = new FlixelIntArray();

  /** The listeners that only hear this device. */
  protected final FlixelArray<FlixelInputListener> listeners = new FlixelArray<>();

  /** The dead zone applied to every axis; values closer to zero than this read as zero. */
  protected float deadZone;

  /** How many buttons are blocked, so the common case of none skips the array. */
  protected int blockedCount;

  /** How many buttons are injected, so the common case of none skips the array. */
  protected int injectedCount;

  @NotNull
  private final String name;

  @Nullable
  private final int[] queueKinds;

  @Nullable
  private final int[] queueCodes;

  @Nullable
  private final float[] queueValues;

  private volatile int queueHead;
  private volatile int queueTail;
  private volatile int dropped;

  /** Whether game code can see this device. Disabled devices report nothing pressed. */
  protected boolean enabled = true;

  /**
   * Creates a device with buttons only and no queue.
   *
   * @param name The unique name of the device, for example {@code "game.danceMat"}.
   * @param buttonCount How many buttons the device has. Codes run from {@code 0} to
   *     {@code buttonCount - 1}.
   * @throws NullPointerException If {@code name} is {@code null}.
   * @throws IllegalArgumentException If {@code buttonCount} is negative.
   */
  protected FlixelInputDevice(@NotNull String name, int buttonCount) {
    this(name, buttonCount, 0, 0);
  }

  /**
   * Creates a device with buttons and axes and no queue.
   *
   * @param name The unique name of the device.
   * @param buttonCount How many buttons the device has.
   * @param axisCount How many axes the device has. Codes run from {@code 0} to
   *     {@code axisCount - 1}.
   * @throws NullPointerException If {@code name} is {@code null}.
   * @throws IllegalArgumentException If either count is negative.
   */
  protected FlixelInputDevice(@NotNull String name, int buttonCount, int axisCount) {
    this(name, buttonCount, axisCount, 0);
  }

  /**
   * Creates a device with buttons, axes, and a queue for posting input from another thread.
   *
   * @param name The unique name of the device.
   * @param buttonCount How many buttons the device has.
   * @param axisCount How many axes the device has.
   * @param queueCapacity How many events {@link #postButton(int, boolean)} and
   *     {@link #postAxis(int, float)} can hold between two frames, or {@code 0} for no queue.
   * @throws NullPointerException If {@code name} is {@code null}.
   * @throws IllegalArgumentException If any count is negative.
   */
  protected FlixelInputDevice(@NotNull String name, int buttonCount, int axisCount, int queueCapacity) {
    this.name = Objects.requireNonNull(name, "The device name cannot be null.");
    if (buttonCount < 0 || axisCount < 0 || queueCapacity < 0) {
      throw new IllegalArgumentException("Device counts cannot be negative, but they were " + buttonCount
          + " buttons, " + axisCount + " axes, and a queue of " + queueCapacity + ".");
    }
    buttons = new boolean[buttonCount];
    previousButtons = new boolean[buttonCount];
    tapped = new boolean[buttonCount];
    blocked = new boolean[buttonCount];
    injected = new boolean[buttonCount];
    axes = new float[axisCount];
    previousAxes = new float[axisCount];
    if (queueCapacity > 0) {
      // One slot always stays empty so a full queue can be told apart from an empty one.
      queueKinds = new int[queueCapacity + 1];
      queueCodes = new int[queueCapacity + 1];
      queueValues = new float[queueCapacity + 1];
    } else {
      queueKinds = null;
      queueCodes = null;
      queueValues = null;
    }
  }

  /**
   * Applies every posted event, then calls {@link #poll()}. Runs once per frame on the game thread.
   *
   * @param elapsed The seconds since the last frame.
   */
  @Override
  public void update(float elapsed) {
    int[] kinds = queueKinds;
    if (kinds != null) {
      int head = queueHead;
      while (head != queueTail) {
        if (kinds[head] == QUEUE_BUTTON) {
          setButton(queueCodes[head], queueValues[head] != 0f);
        } else {
          setAxis(queueCodes[head], queueValues[head]);
        }
        head = (head + 1) % kinds.length;
        queueHead = head;
      }
    }
    poll();
  }

  /**
   * Reads the hardware once per frame. Override this in a device that is polled; call
   * {@link #setButton(int, boolean)} and {@link #setAxis(int, float)} with what you read. Does
   * nothing by default.
   */
  protected void poll() {}

  /**
   * Sets whether a button is down, and tells the listeners when that changes.
   *
   * <p>Call this from the game thread, for example from {@link #poll()} or from a platform event.
   * Setting a button to the state it already has does nothing. A release is ignored while the
   * button is injected. Use {@link #postButton(int, boolean)} instead from another thread.
   *
   * @param code The button code. Codes outside the device are ignored.
   * @param down {@code true} for down, {@code false} for up.
   * @return {@code true} if the button changed.
   */
  public boolean setButton(int code, boolean down) {
    if (!isValid(code) || buttons[code] == down || (!down && isInjected(code))) {
      return false;
    }
    buttons[code] = down;
    if (down) {
      pressOrder.add(code);
      notifyListeners(listeners, EVENT_DOWN, code, 0f, (char) 0);
      notifyListeners(Flixel.inputs.listeners, EVENT_DOWN, code, 0f, (char) 0);
    } else {
      pressOrder.removeValue(code);
      if (!previousButtons[code]) {
        tapped[code] = true;
      }
      notifyListeners(listeners, EVENT_UP, code, 0f, (char) 0);
      notifyListeners(Flixel.inputs.listeners, EVENT_UP, code, 0f, (char) 0);
    }
    return true;
  }

  /**
   * Tells the listeners that a held button is repeating, the way a held key repeats while typing.
   * It does not change the button's state. Only buttons that are down repeat.
   *
   * @param code The button code.
   */
  public void repeatButton(int code) {
    if (isValid(code) && buttons[code]) {
      notifyListeners(listeners, EVENT_REPEAT, code, 0f, (char) 0);
      notifyListeners(Flixel.inputs.listeners, EVENT_REPEAT, code, 0f, (char) 0);
    }
  }

  /**
   * Sets the value of an axis, and tells the listeners when the value they would read changes.
   *
   * <p>Call this from the game thread. Use {@link #postAxis(int, float)} from another thread.
   *
   * @param code The axis code. Codes outside the device are ignored.
   * @param value The new raw value. Values that are not finite numbers are ignored.
   * @return {@code true} if the value read through {@link #getAxis(int)} changed.
   */
  public boolean setAxis(int code, float value) {
    if (!isValidAxis(code) || !Float.isFinite(value)) {
      return false;
    }
    float before = getRawAxisValue(code);
    axes[code] = value;
    float after = getRawAxisValue(code);
    if (after == before) {
      return false;
    }
    notifyListeners(listeners, EVENT_AXIS_MOVED, code, after, (char) 0);
    notifyListeners(Flixel.inputs.listeners, EVENT_AXIS_MOVED, code, after, (char) 0);
    return true;
  }

  /**
   * Tells the listeners that a character was typed on this device. Use it for text, which does not
   * map to single buttons (an accent, a pasted letter, an on-screen keyboard).
   *
   * @param character The typed character.
   */
  public void typeChar(char character) {
    notifyListeners(listeners, EVENT_TEXT, 0, 0f, character);
    notifyListeners(Flixel.inputs.listeners, EVENT_TEXT, 0, 0f, character);
  }

  /**
   * Queues a button change from another thread, to be applied at the start of the next frame.
   *
   * <p>This is safe to call from one other thread at a time (for example a single MIDI or serial
   * callback thread) while the game thread runs. It never allocates.
   *
   * @param code The button code.
   * @param down {@code true} for down, {@code false} for up.
   * @return {@code true} if the event was queued, or {@code false} if the queue was full and the
   *     event was dropped.
   * @throws IllegalStateException If the device was created without a queue.
   */
  public boolean postButton(int code, boolean down) {
    return post(QUEUE_BUTTON, code, down ? 1f : 0f);
  }

  /**
   * Queues an axis change from another thread, to be applied at the start of the next frame. See
   * {@link #postButton(int, boolean)} for the threading rules.
   *
   * @param code The axis code.
   * @param value The new raw value.
   * @return {@code true} if the event was queued, or {@code false} if the queue was full.
   * @throws IllegalStateException If the device was created without a queue.
   */
  public boolean postAxis(int code, float value) {
    return post(QUEUE_AXIS, code, value);
  }

  /**
   * Returns {@code true} while the button is down, unless it is blocked or the device is disabled
   * or disconnected.
   *
   * @param code The button code, or {@link #ANY} for any button.
   * @return {@code true} if game code should see the button as held.
   */
  public boolean pressed(int code) {
    if (code == ANY) {
      return firstPressed() != NONE;
    }
    return isVisible(code) && buttons[code];
  }

  /**
   * Returns {@code true} on the frame the button went down. A tap that went down and up within one
   * frame also counts.
   *
   * @param code The button code, or {@link #ANY} for any button.
   * @return {@code true} if the button was just pressed and game code can see it.
   */
  public boolean justPressed(int code) {
    if (code == ANY) {
      return firstJustPressed() != NONE;
    }
    return isVisible(code) && rawJustPressed(code);
  }

  /**
   * Returns {@code true} on the frame the button went up. A tap that went down and up within one
   * frame also counts.
   *
   * @param code The button code, or {@link #ANY} for any button.
   * @return {@code true} if the button was just released and game code can see it.
   */
  public boolean justReleased(int code) {
    if (code == ANY) {
      return firstJustReleased() != NONE;
    }
    return isVisible(code) && rawJustReleased(code);
  }

  /**
   * Returns {@code true} while the button is down, even when it is blocked. A disabled or
   * disconnected device still reports nothing.
   *
   * @param code The button code, or {@link #ANY} for any button.
   * @return {@code true} if the button is held.
   */
  public boolean rawPressed(int code) {
    if (code == ANY) {
      return isReadable() && pressOrder.getSize() > 0;
    }
    return isReadable() && isValid(code) && buttons[code];
  }

  /**
   * Returns {@code true} on the frame the button went down, even when it is blocked.
   *
   * @param code The button code, or {@link #ANY} for any button.
   * @return {@code true} if the button was just pressed.
   */
  public boolean rawJustPressed(int code) {
    if (code == ANY) {
      for (int i = 0; i < buttons.length; i++) {
        if (rawJustPressed(i)) {
          return true;
        }
      }
      return false;
    }
    return isReadable() && isValid(code) && ((buttons[code] && !previousButtons[code]) || tapped[code]);
  }

  /**
   * Returns {@code true} on the frame the button went up, even when it is blocked.
   *
   * @param code The button code, or {@link #ANY} for any button.
   * @return {@code true} if the button was just released.
   */
  public boolean rawJustReleased(int code) {
    if (code == ANY) {
      for (int i = 0; i < buttons.length; i++) {
        if (rawJustReleased(i)) {
          return true;
        }
      }
      return false;
    }
    return isReadable() && isValid(code) && ((!buttons[code] && previousButtons[code]) || tapped[code]);
  }

  /**
   * Returns {@code true} when any button of this device is held. The same as
   * {@code pressed(ANY)}.
   *
   * @return {@code true} if at least one visible button is held.
   */
  public boolean anyPressed() {
    return pressed(ANY);
  }

  /**
   * Returns {@code true} when the given button is held. The same as {@link #pressed(int)}.
   *
   * @param c1 The button code to test.
   * @return {@code true} if the button is held.
   */
  public boolean anyPressed(int c1) {
    return pressed(c1);
  }

  /**
   * Returns {@code true} when any of the given buttons is held.
   *
   * <p>Calling this with a list of codes creates a small array each time, so in code that runs every
   * frame prefer the overloads that take up to six codes.
   *
   * @param codes The button codes to test, or {@code null} for none.
   * @return {@code true} if at least one of the buttons is held.
   */
  public boolean anyPressed(int... codes) {
    if (codes == null) {
      return false;
    }
    for (int code : codes) {
      if (pressed(code)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns {@code true} when any of the given buttons is held. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @return {@code true} if at least one of the buttons is held.
   */
  public boolean anyPressed(int c1, int c2) {
    return pressed(c1) || pressed(c2);
  }

  /**
   * Returns {@code true} when any of the given buttons is held. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @return {@code true} if at least one of the buttons is held.
   */
  public boolean anyPressed(int c1, int c2, int c3) {
    return pressed(c1) || pressed(c2) || pressed(c3);
  }

  /**
   * Returns {@code true} when any of the given buttons is held. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @return {@code true} if at least one of the buttons is held.
   */
  public boolean anyPressed(int c1, int c2, int c3, int c4) {
    return pressed(c1) || pressed(c2) || pressed(c3) || pressed(c4);
  }

  /**
   * Returns {@code true} when any of the given buttons is held. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @param c5 A button code to test.
   * @return {@code true} if at least one of the buttons is held.
   */
  public boolean anyPressed(int c1, int c2, int c3, int c4, int c5) {
    return pressed(c1) || pressed(c2) || pressed(c3) || pressed(c4) || pressed(c5);
  }

  /**
   * Returns {@code true} when any of the given buttons is held. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @param c5 A button code to test.
   * @param c6 A button code to test.
   * @return {@code true} if at least one of the buttons is held.
   */
  public boolean anyPressed(int c1, int c2, int c3, int c4, int c5, int c6) {
    return pressed(c1) || pressed(c2) || pressed(c3) || pressed(c4) || pressed(c5) || pressed(c6);
  }

  /**
   * Returns {@code true} when any button of this device was just pressed. The same as
   * {@code justPressed(ANY)}.
   *
   * @return {@code true} if at least one visible button was just pressed.
   */
  public boolean anyJustPressed() {
    return justPressed(ANY);
  }

  /**
   * Returns {@code true} when the given button was just pressed. The same as {@link #justPressed(int)}.
   *
   * @param c1 The button code to test.
   * @return {@code true} if the button was just pressed.
   */
  public boolean anyJustPressed(int c1) {
    return justPressed(c1);
  }

  /**
   * Returns {@code true} when any of the given buttons was just pressed.
   *
   * <p>Calling this with a list of codes creates a small array each time, so in code that runs every
   * frame prefer the overloads that take up to six codes.
   *
   * @param codes The button codes to test, or {@code null} for none.
   * @return {@code true} if at least one of the buttons was just pressed.
   */
  public boolean anyJustPressed(int... codes) {
    if (codes == null) {
      return false;
    }
    for (int code : codes) {
      if (justPressed(code)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns {@code true} when any of the given buttons was just pressed. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @return {@code true} if at least one of the buttons was just pressed.
   */
  public boolean anyJustPressed(int c1, int c2) {
    return justPressed(c1) || justPressed(c2);
  }

  /**
   * Returns {@code true} when any of the given buttons was just pressed. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @return {@code true} if at least one of the buttons was just pressed.
   */
  public boolean anyJustPressed(int c1, int c2, int c3) {
    return justPressed(c1) || justPressed(c2) || justPressed(c3);
  }

  /**
   * Returns {@code true} when any of the given buttons was just pressed. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @return {@code true} if at least one of the buttons was just pressed.
   */
  public boolean anyJustPressed(int c1, int c2, int c3, int c4) {
    return justPressed(c1) || justPressed(c2) || justPressed(c3) || justPressed(c4);
  }

  /**
   * Returns {@code true} when any of the given buttons was just pressed. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @param c5 A button code to test.
   * @return {@code true} if at least one of the buttons was just pressed.
   */
  public boolean anyJustPressed(int c1, int c2, int c3, int c4, int c5) {
    return justPressed(c1) || justPressed(c2) || justPressed(c3) || justPressed(c4) || justPressed(c5);
  }

  /**
   * Returns {@code true} when any of the given buttons was just pressed. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @param c5 A button code to test.
   * @param c6 A button code to test.
   * @return {@code true} if at least one of the buttons was just pressed.
   */
  public boolean anyJustPressed(int c1, int c2, int c3, int c4, int c5, int c6) {
    return justPressed(c1) || justPressed(c2) || justPressed(c3)
        || justPressed(c4) || justPressed(c5) || justPressed(c6);
  }

  /**
   * Returns {@code true} when any button of this device was just released. The same as
   * {@code justReleased(ANY)}.
   *
   * @return {@code true} if at least one visible button was just released.
   */
  public boolean anyJustReleased() {
    return justReleased(ANY);
  }

  /**
   * Returns {@code true} when the given button was just released. The same as {@link #justReleased(int)}.
   *
   * @param c1 The button code to test.
   * @return {@code true} if the button was just released.
   */
  public boolean anyJustReleased(int c1) {
    return justReleased(c1);
  }

  /**
   * Returns {@code true} when any of the given buttons was just released.
   *
   * <p>Calling this with a list of codes creates a small array each time, so in code that runs every
   * frame prefer the overloads that take up to six codes.
   *
   * @param codes The button codes to test, or {@code null} for none.
   * @return {@code true} if at least one of the buttons was just released.
   */
  public boolean anyJustReleased(int... codes) {
    if (codes == null) {
      return false;
    }
    for (int code : codes) {
      if (justReleased(code)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns {@code true} when any of the given buttons was just released. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @return {@code true} if at least one of the buttons was just released.
   */
  public boolean anyJustReleased(int c1, int c2) {
    return justReleased(c1) || justReleased(c2);
  }

  /**
   * Returns {@code true} when any of the given buttons was just released. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @return {@code true} if at least one of the buttons was just released.
   */
  public boolean anyJustReleased(int c1, int c2, int c3) {
    return justReleased(c1) || justReleased(c2) || justReleased(c3);
  }

  /**
   * Returns {@code true} when any of the given buttons was just released. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @return {@code true} if at least one of the buttons was just released.
   */
  public boolean anyJustReleased(int c1, int c2, int c3, int c4) {
    return justReleased(c1) || justReleased(c2) || justReleased(c3) || justReleased(c4);
  }

  /**
   * Returns {@code true} when any of the given buttons was just released. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @param c5 A button code to test.
   * @return {@code true} if at least one of the buttons was just released.
   */
  public boolean anyJustReleased(int c1, int c2, int c3, int c4, int c5) {
    return justReleased(c1) || justReleased(c2) || justReleased(c3) || justReleased(c4) || justReleased(c5);
  }

  /**
   * Returns {@code true} when any of the given buttons was just released. This overload never allocates.
   *
   * @param c1 A button code to test.
   * @param c2 A button code to test.
   * @param c3 A button code to test.
   * @param c4 A button code to test.
   * @param c5 A button code to test.
   * @param c6 A button code to test.
   * @return {@code true} if at least one of the buttons was just released.
   */
  public boolean anyJustReleased(int c1, int c2, int c3, int c4, int c5, int c6) {
    return justReleased(c1) || justReleased(c2) || justReleased(c3)
        || justReleased(c4) || justReleased(c5) || justReleased(c6);
  }

  /**
   * Returns the button that has been held the longest and that game code can see.
   *
   * @return The button code, or {@link #NONE} when no visible button is held.
   */
  public int firstPressed() {
    if (!isReadable()) {
      return NONE;
    }
    for (int i = 0, n = pressOrder.getSize(); i < n; i++) {
      int code = pressOrder.get(i);
      if (!isHidden(code)) {
        return code;
      }
    }
    return NONE;
  }

  /**
   * Returns the lowest button code that was just pressed and that game code can see.
   *
   * @return The button code, or {@link #NONE} when none was just pressed.
   */
  public int firstJustPressed() {
    for (int i = 0; i < buttons.length; i++) {
      if (justPressed(i)) {
        return i;
      }
    }
    return NONE;
  }

  /**
   * Returns the lowest button code that was just released and that game code can see.
   *
   * @return The button code, or {@link #NONE} when none was just released.
   */
  public int firstJustReleased() {
    for (int i = 0; i < buttons.length; i++) {
      if (justReleased(i)) {
        return i;
      }
    }
    return NONE;
  }

  /**
   * Returns the value of an axis after the dead zone, or {@code 0} when the device is disabled or
   * disconnected.
   *
   * @param code The axis code.
   * @return The axis value, or {@code 0} for a code outside the device.
   */
  public float getAxis(int code) {
    return isReadable() ? getRawAxisValue(code) : 0f;
  }

  /**
   * Returns the value of an axis as it was reported, without the dead zone.
   *
   * @param code The axis code.
   * @return The raw axis value, or {@code 0} for a code outside the device.
   */
  public float getRawAxis(int code) {
    return isValidAxis(code) ? axes[code] : 0f;
  }

  /**
   * Returns how much an axis moved since the last frame, after the dead zone.
   *
   * @param code The axis code.
   * @return This frame's value minus last frame's value.
   */
  public float getAxisDelta(int code) {
    if (!isReadable() || !isValidAxis(code)) {
      return 0f;
    }
    return getRawAxisValue(code) - applyDeadZone(previousAxes[code]);
  }

  /**
   * Hides a button from game code until {@link #unblock(int)}. The {@code raw} methods still see
   * it, and an injected press still shows through.
   *
   * @param code The button code.
   */
  public void block(int code) {
    if (isValid(code) && !blocked[code]) {
      blocked[code] = true;
      blockedCount++;
    }
  }

  /**
   * Shows a button blocked by {@link #block(int)} to game code again.
   *
   * @param code The button code.
   */
  public void unblock(int code) {
    if (isValid(code) && blocked[code]) {
      blocked[code] = false;
      blockedCount--;
    }
  }

  /** Unblocks every button. */
  public void unblockAll() {
    Arrays.fill(blocked, false);
    blockedCount = 0;
  }

  /**
   * Presses or releases a button on behalf of a tool, such as the remote debugger.
   *
   * <p>An injected button stays down until it is injected up, even if the hardware reports a
   * release, and it shows through {@link #block(int)}. Injecting a release does nothing for a
   * button that was not injected, so a tool never lets go of a button the player is holding.
   *
   * @param code The button code. Codes outside the device are ignored.
   * @param down {@code true} to press, {@code false} to release.
   */
  public void injectButton(int code, boolean down) {
    if (!isValid(code) || !canInject()) {
      return;
    }
    if (down) {
      if (!injected[code]) {
        injected[code] = true;
        injectedCount++;
      }
      setButton(code, true);
    } else if (injected[code]) {
      injected[code] = false;
      injectedCount--;
      setButton(code, false);
    }
  }

  /**
   * Sets an axis on behalf of a tool. The same as {@link #setAxis(int, float)} when the device
   * accepts injection.
   *
   * @param code The axis code.
   * @param value The new raw value.
   */
  public void injectAxis(int code, float value) {
    if (canInject()) {
      setAxis(code, value);
    }
  }

  /** Releases every injected button. Called when a tool disconnects. */
  public void releaseInjected() {
    if (injectedCount == 0) {
      return;
    }
    for (int i = 0; i < injected.length; i++) {
      injectButton(i, false);
    }
  }

  /**
   * Adds a listener that only hears this device. To hear every device at once, use
   * {@link FlixelInputs#addListener(FlixelInputListener)} instead. Adding the same listener twice
   * does nothing.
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
   * Returns the name of a button, for menus and tools. Override this to give buttons readable
   * names.
   *
   * @param code The button code.
   * @return The name, by default the code as text, or {@code null} for a code outside the device.
   */
  @Nullable
  public String getButtonName(int code) {
    return isValid(code) ? Integer.toString(code) : null;
  }

  /**
   * Returns the name of an axis, for menus and tools. Override this to give axes readable names.
   *
   * @param code The axis code.
   * @return The name, by default the code as text, or {@code null} for a code outside the device.
   */
  @Nullable
  public String getAxisName(int code) {
    return isValidAxis(code) ? Integer.toString(code) : null;
  }

  /**
   * Finds a button by the name {@link #getButtonName(int)} gives it, ignoring case.
   *
   * @param buttonName The name to look for.
   * @return The button code, or {@link #NONE} when no button has that name.
   */
  public int findButton(@Nullable String buttonName) {
    if (buttonName == null) {
      return NONE;
    }
    for (int i = 0; i < buttons.length; i++) {
      if (buttonName.equalsIgnoreCase(getButtonName(i))) {
        return i;
      }
    }
    return NONE;
  }

  /**
   * Sets the dead zone for every axis: values closer to zero than this read as zero.
   *
   * @param deadZone The dead zone. Negative or non-finite values mean no dead zone.
   */
  public void setDeadZone(float deadZone) {
    this.deadZone = Float.isFinite(deadZone) && deadZone > 0f ? deadZone : 0f;
  }

  /**
   * Copies this frame's state into the last frame's state. Runs at the end of every frame.
   */
  @Override
  public void endFrame() {
    System.arraycopy(buttons, 0, previousButtons, 0, buttons.length);
    System.arraycopy(axes, 0, previousAxes, 0, axes.length);
    Arrays.fill(tapped, false);
  }

  /**
   * Releases every button and zeroes every axis without telling the listeners, and drops every
   * queued event. Blocked buttons stay blocked.
   */
  public void reset() {
    Arrays.fill(buttons, false);
    Arrays.fill(previousButtons, false);
    Arrays.fill(tapped, false);
    Arrays.fill(injected, false);
    Arrays.fill(axes, 0f);
    Arrays.fill(previousAxes, 0f);
    injectedCount = 0;
    pressOrder.clear();
    queueHead = queueTail;
  }

  /**
   * Returns whether the code names a button of this device.
   *
   * @param code The button code.
   * @return {@code true} if {@code code} is between {@code 0} and {@link #getButtonCount()} minus one.
   */
  public boolean isValid(int code) {
    return code >= 0 && code < buttons.length;
  }

  /**
   * Returns whether the code names an axis of this device.
   *
   * @param code The axis code.
   * @return {@code true} if {@code code} is between {@code 0} and {@link #getAxisCount()} minus one.
   */
  public boolean isValidAxis(int code) {
    return code >= 0 && code < axes.length;
  }

  /**
   * Returns whether a button is blocked by {@link #block(int)}.
   *
   * @param code The button code.
   * @return {@code true} if the button is blocked.
   */
  public boolean isBlocked(int code) {
    return blockedCount > 0 && isValid(code) && blocked[code];
  }

  /**
   * Returns whether a button is held down by {@link #injectButton(int, boolean)}.
   *
   * @param code The button code.
   * @return {@code true} if the button is injected.
   */
  public boolean isInjected(int code) {
    return injectedCount > 0 && isValid(code) && injected[code];
  }

  /**
   * Returns whether tools may press this device's buttons. Override this to return {@code false}
   * for a device that must only ever reflect real hardware.
   *
   * @return {@code true} by default.
   */
  public boolean canInject() {
    return true;
  }

  /**
   * Returns whether the device is plugged in. Override this for hardware that can come and go. A
   * disconnected device reports nothing pressed.
   *
   * @return {@code true} by default.
   */
  public boolean isConnected() {
    return true;
  }

  /**
   * Input devices keep running while the game is paused, so menus can still read them.
   *
   * @return {@code false}.
   */
  @Override
  public boolean isPausable() {
    return false;
  }

  /**
   * Returns whether game code should not see a button right now. By default a button is hidden
   * while it is blocked, unless it is injected. Override this to hide buttons for other reasons.
   *
   * @param code A valid button code.
   * @return {@code true} if {@link #pressed(int)} and the other non-raw methods should ignore it.
   */
  protected boolean isHidden(int code) {
    return isBlocked(code) && !injected[code];
  }

  /**
   * Tells every listener in {@code list} about one event. Indexed so it never allocates.
   *
   * @param list The listeners to tell.
   * @param event The kind of event, one of the {@code EVENT_} constants.
   * @param code The button or axis code.
   * @param value The axis value, for axis events.
   * @param character The typed character, for text events.
   */
  protected void notifyListeners(@NotNull FlixelArray<FlixelInputListener> list, int event, int code, float value,
      char character) {
    for (int i = 0; i < list.getSize(); i++) {
      FlixelInputListener listener = list.get(i);
      switch (event) {
        case EVENT_DOWN -> listener.buttonDown(this, code);
        case EVENT_UP -> listener.buttonUp(this, code);
        case EVENT_REPEAT -> listener.buttonRepeated(this, code);
        case EVENT_AXIS_MOVED -> listener.axisMoved(this, code, value);
        default -> listener.textTyped(this, character);
      }
    }
  }

  private boolean post(int kind, int code, float value) {
    int[] kinds = queueKinds;
    if (kinds == null) {
      throw new IllegalStateException("The device \"" + name + "\" has no queue. Pass a queue capacity to its "
          + "constructor to post input from another thread.");
    }
    int tail = queueTail;
    int next = (tail + 1) % kinds.length;
    if (next == queueHead) {
      dropped++;
      return false;
    }
    kinds[tail] = kind;
    queueCodes[tail] = code;
    queueValues[tail] = value;
    // Writing the volatile tail last publishes the slot to the game thread.
    queueTail = next;
    return true;
  }

  private boolean isReadable() {
    return enabled && isConnected();
  }

  private boolean isVisible(int code) {
    return isReadable() && isValid(code) && !isHidden(code);
  }

  private float getRawAxisValue(int code) {
    return isValidAxis(code) ? applyDeadZone(axes[code]) : 0f;
  }

  private float applyDeadZone(float value) {
    return Math.abs(value) < deadZone ? 0f : value;
  }

  /**
   * Returns how many events the queue can hold between two frames.
   *
   * @return The queue capacity, or {@code 0} when the device has no queue.
   */
  public int getQueueCapacity() {
    return queueKinds != null ? queueKinds.length - 1 : 0;
  }

  /**
   * Returns the unique name of this device, for example {@code "flixel.keys"}.
   *
   * @return The device name.
   */
  @NotNull
  @Override
  public String getName() {
    return name;
  }

  /**
   * Input devices update just before the action sets that read them.
   *
   * @return {@link FlixelManager#ORDER_DEVICES} by default.
   */
  @Override
  public int getOrder() {
    return ORDER_DEVICES;
  }

  /**
   * Returns how many buttons the device has. Button codes run from {@code 0} to this count minus one.
   *
   * @return The number of buttons.
   */
  public int getButtonCount() {
    return buttons.length;
  }

  /**
   * Returns how many axes the device has. Axis codes run from {@code 0} to this count minus one.
   *
   * @return The number of axes.
   */
  public int getAxisCount() {
    return axes.length;
  }

  public float getDeadZone() {
    return deadZone;
  }

  /**
   * Returns how many posted events were dropped because the queue was full.
   *
   * @return The number of dropped events since the device was created.
   */
  public int getDropped() {
    return dropped;
  }

  public boolean isEnabled() {
    return enabled;
  }

  /**
   * Turns the device on or off for game code. A disabled device keeps tracking its hardware but
   * reports nothing pressed and every axis at zero.
   *
   * @param enabled {@code false} to hide the device from game code.
   */
  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

}
