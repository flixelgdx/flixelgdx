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
import org.flixelgdx.host.FlixelAlerter;
import org.flixelgdx.runtime.FlixelCrashHandler;
import org.flixelgdx.runtime.FlixelNoopRuntimeDevice;
import org.flixelgdx.runtime.FlixelRuntimeDevice;
import org.flixelgdx.tween.FlixelTween;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlixelBootFailureTest {

  private final StringBuilder log = new StringBuilder();
  private final RuntimeException broken = new RuntimeException("broken");
  private FlixelCrashHandler crashHandler;
  private FlixelGame game;
  private boolean breakState;

  @BeforeEach
  void setUp() {
    FlixelTween.resetRegistry();
    Flixel.boot = new FlixelBootManager();
    Flixel.state = null;
    Flixel.runtime = (FlixelRuntimeDevice) Proxy.newProxyInstance(getClass().getClassLoader(),
        new Class<?>[] { FlixelRuntimeDevice.class }, (proxy, method, args) -> {
          if (method.getName().equals("setCrashHandler")) {
            crashHandler = (FlixelCrashHandler) args[0];
            return null;
          }
          return method.invoke(FlixelNoopRuntimeDevice.INSTANCE, args);
        });
    Flixel.alert = (FlixelAlerter) Proxy.newProxyInstance(getClass().getClassLoader(),
        new Class<?>[] { FlixelAlerter.class }, (proxy, method, args) -> {
          log.append("alert ");
          return null;
        });
    game = new FlixelGame("Boot", () -> new FlixelState() {
      @Override
      public void create() {
        if (breakState) {
          throw broken;
        }
      }
    }) {
    };
  }

  @AfterEach
  void tearDown() {
    if (Flixel.managers.isCreated()) {
      game.destroy();
    }
    FlixelTween.resetRegistry();
  }

  @Test
  void anExceptionInABeforeStartCallbackIsABootFailure() {
    Flixel.boot.beforeStart(this::explode);
    crashWhileStarting(false);
    assertEquals("BEFORE_START alert ", log.toString());
  }

  @Test
  void anExceptionInAnAfterStartCallbackIsABootFailure() {
    Flixel.boot.afterStart(this::explode);
    crashWhileStarting(false);
    assertEquals("AFTER_START alert ", log.toString());
  }

  @Test
  void anExceptionInTheRunnerFailsInTheStageItWasIn() {
    startAndCrash(started -> {
      Flixel.boot.enter(FlixelBootStage.GPU);
      explode();
    }, false);
    assertEquals("GPU alert ", log.toString());
  }

  @Test
  void anExceptionInAReadyCallbackIsABootFailure() {
    Flixel.boot.onReady(this::explode);
    crashWhileStarting(false);
    assertEquals("READY alert ", log.toString());
  }

  @Test
  void anExceptionInTheFirstStateIsABootFailure() {
    breakState = true;
    crashWhileStarting(false);
    assertEquals("FIRST_STATE alert ", log.toString());
  }

  @Test
  void anExceptionBeforeTheFirstFrameIsShownIsABootFailure() {
    startAndCrash(started -> {
      started.create();
      explode();
    }, false);
    assertEquals("FIRST_FRAME alert ", log.toString());
  }

  @Test
  void aListenerThatToldThePlayerReplacesTheCrashAlert() {
    breakState = true;
    crashWhileStarting(true);
    assertEquals("FIRST_STATE ", log.toString());
  }

  @Test
  void aCrashAfterTheFirstFrameIsNotABootFailure() {
    startAndCrash(started -> {
      started.create();
      Flixel.boot.markFramePresented();
      explode();
    }, true);
    assertEquals("alert ", log.toString());
    assertFalse(Flixel.boot.isFailed());
  }

  private void crashWhileStarting(boolean handled) {
    startAndCrash(FlixelGame::create, handled);
  }

  private void startAndCrash(FlixelGameRunner runner, boolean handled) {
    Flixel.boot.onFailure((stage, reason, cause) -> {
      assertSame(broken, cause);
      log.append(stage).append(' ');
      return handled;
    });
    assertSame(broken, assertThrows(RuntimeException.class, () -> Flixel.start(game, runner)));
    crashHandler.onCrash(Thread.currentThread(), broken);
  }

  private void explode() {
    throw broken;
  }
}
