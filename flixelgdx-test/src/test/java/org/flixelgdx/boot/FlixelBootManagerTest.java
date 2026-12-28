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
package org.flixelgdx.boot;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.FlixelState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelBootManagerTest {

  private final StringBuilder log = new StringBuilder();
  private FlixelBootManager boot;

  @BeforeEach
  void createBootManager() {
    boot = new FlixelBootManager();
  }

  @Test
  void startCallbacksAreRejectedOnceTheFrameworkHasStarted() {
    boot.beforeStart(() -> {
    });
    boot.afterStart(() -> {
    });
    assertEquals(1, boot.getBeforeStart().getSize());
    assertEquals(1, boot.getAfterStart().getSize());
    boot.markInitialized();
    assertThrows(RuntimeException.class, () -> boot.beforeStart(() -> {
    }));
    assertThrows(RuntimeException.class, () -> boot.afterStart(() -> {
    }));
  }

  @Test
  void readyCallbacksRunOnceInTheOrderTheyWereAdded() {
    boot.onReady(() -> log.append("a "));
    boot.onReady(() -> log.append("b "));
    assertEquals("", log.toString());
    assertFalse(boot.isReady());
    boot.markReady();
    boot.markReady();
    assertEquals("a b ", log.toString());
    assertTrue(boot.isReady());
  }

  @Test
  void aLateReadyCallbackRunsImmediately() {
    boot.markInitialized();
    boot.markReady();
    boot.onReady(() -> log.append("late "));
    assertEquals("late ", log.toString());
  }

  @Test
  void aReadyCallbackMayRegisterAnotherOne() {
    boot.onReady(() -> boot.onReady(() -> log.append("nested ")));
    boot.markReady();
    assertEquals("nested ", log.toString());
  }

  @Test
  void aNullReadyCallbackIsRejected() {
    assertThrows(NullPointerException.class, () -> boot.onReady(null));
    boot.markReady();
    assertThrows(NullPointerException.class, () -> boot.onReady(null));
  }

  @Test
  void firstFrameCallbacksRunOnlyForTheFirstFrame() {
    boot.onFirstFrame(() -> log.append("a "));
    boot.onFirstFrame(() -> log.append("b "));
    boot.markReady();
    assertEquals("", log.toString());
    assertFalse(boot.isFirstFramePresented());
    boot.markFramePresented();
    boot.markFramePresented();
    assertEquals("a b ", log.toString());
    assertTrue(boot.isFirstFramePresented());
  }

  @Test
  void aLateFirstFrameCallbackRunsImmediately() {
    boot.markFramePresented();
    boot.onFirstFrame(() -> log.append("late "));
    assertEquals("late ", log.toString());
    assertThrows(NullPointerException.class, () -> boot.onFirstFrame(null));
  }

  @Test
  void creatingTheGameRunsReadyCallbacksBetweenTheManagersAndTheFirstState() {
    Flixel.boot = boot;
    Flixel.state = null;
    boot.markInitialized();
    FlixelGame game = new FlixelGame("Boot", () -> new FlixelState() {
      @Override
      public void create() {
        log.append("state ");
      }
    }) {
    };
    Flixel.game = game;
    boot.onReady(() -> {
      assertTrue(Flixel.managers.isCreated());
      log.append(Flixel.state == null ? "ready " : "too late ");
    });
    try {
      game.create();
      assertEquals("ready state ", log.toString());
    } finally {
      game.destroy();
    }
  }
}
