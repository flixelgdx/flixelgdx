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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelInputEventQueueTest {

  @Test
  void rejectsACapacityBelowOne() {
    assertThrows(IllegalArgumentException.class, () -> new FlixelInputEventQueue(0));
  }

  @Test
  void deliversChangesInOrder() {
    FlixelInputEventQueue queue = new FlixelInputEventQueue(4);
    assertFalse(queue.hasNext());
    queue.pushButton(3, true);
    queue.pushAxis(1, 0.5f);

    assertTrue(queue.hasNext());
    assertTrue(queue.isButton());
    assertEquals(3, queue.getCode());
    assertEquals(1f, queue.getValue());
    queue.next();

    assertFalse(queue.isButton());
    assertEquals(1, queue.getCode());
    assertEquals(0.5f, queue.getValue());
    queue.next();
    assertFalse(queue.hasNext());
    queue.next();
    assertFalse(queue.hasNext());
  }

  @Test
  void fullQueueDropsAndCounts() {
    FlixelInputEventQueue queue = new FlixelInputEventQueue(2);
    assertEquals(2, queue.getCapacity());
    assertTrue(queue.pushButton(0, true));
    assertTrue(queue.pushButton(0, false));
    assertFalse(queue.pushButton(1, true));
    assertEquals(1, queue.getDropped());

    queue.next();
    assertTrue(queue.pushButton(1, true));
  }

  @Test
  void wrapsAroundItsEnd() {
    FlixelInputEventQueue queue = new FlixelInputEventQueue(2);
    for (int i = 0; i < 10; i++) {
      assertTrue(queue.pushButton(i, true));
      assertEquals(i, queue.getCode());
      queue.next();
    }
    assertFalse(queue.hasNext());
  }

  @Test
  void clearEmptiesTheQueue() {
    FlixelInputEventQueue queue = new FlixelInputEventQueue(4);
    queue.pushButton(0, true);
    queue.pushButton(1, true);
    queue.clear();
    assertFalse(queue.hasNext());
  }
}
