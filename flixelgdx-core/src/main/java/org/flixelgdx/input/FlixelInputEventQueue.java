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

/**
 * A fixed-size, allocation-free queue that carries button and axis changes from a hardware thread
 * to the game's main thread.
 *
 * <p>Much hardware reports input from a thread of its own: MIDI libraries, serial ports, and
 * Bluetooth stacks call you back whenever data arrives, not when the game is ready. Changing a
 * device's state from that thread would race with game code reading it. This queue is the mailbox
 * between the two: the hardware thread drops changes in, and the device takes them out at the start
 * of the next frame, on the main thread. {@link FlixelBaseDeviceInputManager} creates one for you
 * when you give it a queue capacity, and its {@code post} methods write to it.
 *
 * <p>The queue is safe for exactly <strong>one</strong> writing thread and one reading thread at a
 * time. If several threads write, guard the {@code push} calls with your own lock. When the queue is
 * full, new changes are dropped and counted in {@link #getDropped()}, so make the capacity larger
 * than the most changes one frame can bring.
 *
 * <p>Example:
 *
 * <pre>{@code
 * FlixelInputEventQueue queue = new FlixelInputEventQueue(128);
 *
 * // On the hardware thread:
 * queue.pushButton(note, true);
 *
 * // On the main thread, once per frame:
 * while (queue.hasNext()) {
 *   handle(queue.isButton(), queue.getCode(), queue.getValue());
 *   queue.next();
 * }
 * }</pre>
 */
public class FlixelInputEventQueue {

  private static final int KIND_BUTTON = 0;
  private static final int KIND_AXIS = 1;

  private final int[] kinds;
  private final int[] codes;
  private final float[] values;

  /** The next slot the reader takes. Only the reading thread writes it. */
  private volatile int head;

  /** The next slot the writer fills. Only the writing thread writes it. */
  private volatile int tail;

  private volatile int dropped;

  /**
   * Creates a queue that holds up to the given number of changes.
   *
   * @param capacity The most changes that can wait at once. Must be at least {@code 1}.
   * @throws IllegalArgumentException If {@code capacity} is less than {@code 1}.
   */
  public FlixelInputEventQueue(int capacity) {
    if (capacity < 1) {
      throw new IllegalArgumentException("The queue capacity must be at least 1, but it was " + capacity + ".");
    }
    // One slot always stays empty so a full queue can be told apart from an empty one.
    kinds = new int[capacity + 1];
    codes = new int[capacity + 1];
    values = new float[capacity + 1];
  }

  /**
   * Adds a button change. Safe to call from the writing thread.
   *
   * @param code The button.
   * @param down {@code true} when the button went down.
   * @return {@code true} when the change was queued, {@code false} when the queue was full.
   */
  public boolean pushButton(int code, boolean down) {
    return push(KIND_BUTTON, code, down ? 1f : 0f);
  }

  /**
   * Adds an axis change. Safe to call from the writing thread.
   *
   * @param code The axis.
   * @param value The new value.
   * @return {@code true} when the change was queued, {@code false} when the queue was full.
   */
  public boolean pushAxis(int code, float value) {
    return push(KIND_AXIS, code, value);
  }

  /**
   * Returns whether a change is waiting at the front of the queue. Call from the reading thread.
   *
   * @return {@code true} when there is a change to read.
   */
  public boolean hasNext() {
    return head != tail;
  }

  /**
   * Returns whether the change at the front is a button change rather than an axis change.
   *
   * @return {@code true} for a button change.
   */
  public boolean isButton() {
    return kinds[head] == KIND_BUTTON;
  }

  /**
   * Returns the button or axis code of the change at the front.
   *
   * @return The code.
   */
  public int getCode() {
    return codes[head];
  }

  /**
   * Returns the value of the change at the front: {@code 1} or {@code 0} for a button that went down
   * or up, or the new value of an axis.
   *
   * @return The value.
   */
  public float getValue() {
    return values[head];
  }

  /** Removes the change at the front. Does nothing when the queue is empty. */
  public void next() {
    int h = head;
    if (h != tail) {
      head = (h + 1) % kinds.length;
    }
  }

  /** Throws away every waiting change. Call from the reading thread. */
  public void clear() {
    head = tail;
  }

  private boolean push(int kind, int code, float value) {
    int t = tail;
    int nextTail = (t + 1) % kinds.length;
    if (nextTail == head) {
      dropped++;
      return false;
    }
    kinds[t] = kind;
    codes[t] = code;
    values[t] = value;
    // Writing the volatile tail last publishes the slot to the reading thread.
    tail = nextTail;
    return true;
  }

  /**
   * Returns the most changes that can wait at once.
   *
   * @return The capacity given to the constructor.
   */
  public int getCapacity() {
    return kinds.length - 1;
  }

  public int getDropped() {
    return dropped;
  }
}
