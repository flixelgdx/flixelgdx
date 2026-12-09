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
package org.flixelgdx;

import org.flixelgdx.asset.FlixelBaseAssetManager;
import org.flixelgdx.asset.FlixelNoopAssetManager;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.audio.FlixelNoopSoundManager;
import org.flixelgdx.backend.FlixelBootManager;
import org.flixelgdx.graphics.FlixelOverlayManager;
import org.flixelgdx.input.action.FlixelActionSets;
import org.flixelgdx.input.gamepad.FlixelDefaultGamepadInputManager;
import org.flixelgdx.input.gamepad.FlixelNoopGamepadInputManager;
import org.flixelgdx.input.keyboard.FlixelDefaultKeyInputManager;
import org.flixelgdx.input.keyboard.FlixelNoopKeyInputManager;
import org.flixelgdx.input.mouse.FlixelDefaultMouseInputManager;
import org.flixelgdx.input.mouse.FlixelNoopMouseInputManager;
import org.flixelgdx.input.touch.FlixelDefaultTouchManager;
import org.flixelgdx.input.touch.FlixelNoopTouchManager;
import org.flixelgdx.logging.FlixelDefaultLogger;
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.manager.FlixelManagersTest;
import org.flixelgdx.signal.FlixelSignal;
import org.flixelgdx.signal.FlixelSignalData.StateSwitchSignalData;
import org.flixelgdx.text.FlixelFontRegistry;
import org.flixelgdx.timer.FlixelTimer;
import org.flixelgdx.tween.FlixelTween;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelBuiltInManagersTest {

  private FlixelManagersTest.Recorder recorder;

  @AfterEach
  void tearDown() {
    if (recorder != null) {
      Flixel.managers.remove(recorder);
    }
  }

  @Test
  void theBuiltInOrdersAreSpacedFromInputToSound() {
    int[] orders = {
        FlixelManager.ORDER_ASSETS, FlixelManager.ORDER_FONTS, FlixelManager.ORDER_KEYS, FlixelManager.ORDER_MOUSE,
        FlixelManager.ORDER_TOUCHES,
        FlixelManager.ORDER_GAMEPADS, FlixelManager.ORDER_ACTIONS, FlixelManager.ORDER_DEBUG,
        FlixelManager.ORDER_TWEENS, FlixelManager.ORDER_TIMERS,
        FlixelManager.ORDER_SOUND, FlixelManager.ORDER_DEFAULT
    };
    for (int i = 1; i < orders.length; i++) {
      assertTrue(orders[i] - orders[i - 1] > 1, "there must be room for a manager between two built-in orders");
    }
  }

  @Test
  void everyBuiltInManagerReportsItsOwnOrder() {
    assertEquals(FlixelManager.ORDER_KEYS, new FlixelDefaultKeyInputManager().getOrder());
    assertEquals(FlixelManager.ORDER_MOUSE, new FlixelDefaultMouseInputManager().getOrder());
    assertEquals(FlixelManager.ORDER_TOUCHES, new FlixelDefaultTouchManager().getOrder());
    assertEquals(FlixelManager.ORDER_GAMEPADS, new FlixelDefaultGamepadInputManager().getOrder());
    assertEquals(FlixelManager.ORDER_ACTIONS, FlixelActionSets.MANAGER.getOrder());
    assertEquals(FlixelManager.ORDER_FONTS, FlixelFontRegistry.MANAGER.getOrder());
    assertEquals(FlixelManager.ORDER_TWEENS, FlixelTween.getGlobalManager().getOrder());
    assertEquals(FlixelManager.ORDER_TIMERS, FlixelTimer.getGlobalManager().getOrder());
    assertEquals(FlixelManager.ORDER_SOUND,
        new FlixelDefaultSoundManager(FlixelDefaultSoundManager.defaultFactory).getOrder());
  }

  @Test
  void inputKeepsUpdatingWhileTheGameIsPausedButTheGameSystemsStop() {
    assertFalse(new FlixelDefaultKeyInputManager().isPausable());
    assertFalse(FlixelActionSets.MANAGER.isPausable());
    assertTrue(FlixelTween.getGlobalManager().isPausable());
    assertTrue(FlixelTimer.getGlobalManager().isPausable());
    assertTrue(new FlixelDefaultSoundManager(FlixelDefaultSoundManager.defaultFactory).isPausable());
  }

  @Test
  void theSoundSlotAlwaysReachesTheCurrentField() {
    CountingSound first = new CountingSound();
    CountingSound second = new CountingSound();
    Flixel.sound = first;
    Flixel.managers.update(0.1f, false);
    Flixel.sound = second;
    Flixel.managers.update(0.1f, false);
    assertEquals(1, first.updates);
    assertEquals(1, second.updates);
  }

  @Test
  void pausableBuiltInsSkipTheUpdateWhileThePauseIsOn() {
    CountingSound sound = new CountingSound();
    Flixel.sound = sound;
    Flixel.managers.update(0.1f, true);
    assertEquals(0, sound.updates);
  }

  @Test
  void noopAndEmptyBuiltInFieldsAreSafeToRun() {
    Flixel.keys = FlixelNoopKeyInputManager.INSTANCE;
    Flixel.mouse = FlixelNoopMouseInputManager.INSTANCE;
    Flixel.touches = FlixelNoopTouchManager.INSTANCE;
    Flixel.gamepads = FlixelNoopGamepadInputManager.INSTANCE;
    Flixel.sound = FlixelNoopSoundManager.INSTANCE;
    Flixel.debug = null;
    assertDoesNotThrow(() -> {
      Flixel.managers.preUpdate(0f, false);
      Flixel.managers.update(0f, false);
      Flixel.managers.postUpdate(0f, false);
      Flixel.managers.endFrame();
    });
  }

  @Test
  void aThirdPartyManagerSeesThisFramesInputBeforeTheDebugger() {
    StringBuilder log = new StringBuilder();
    Flixel.keys = new FlixelDefaultKeyInputManager() {
      @Override
      public void update() {
        log.append("keys ");
      }
    };
    recorder = new FlixelManagersTest.Recorder("between", FlixelManager.ORDER_ACTIONS + 50, log);
    Flixel.managers.add(recorder);
    Flixel.managers.update(0f, false);
    assertTrue(log.toString().startsWith("keys between.update"), log.toString());
  }

  @Test
  void switchingStatesTellsTheManagersWhatTheSwitchClears() {
    Flixel.game = new FlixelGame("Flags", TestState::new) {
    };
    Flixel.boot = new FlixelBootManager();
    Flixel.boot.markInitialized();
    Flixel.sound = new FlixelDefaultSoundManager(FlixelDefaultSoundManager.defaultFactory);
    recorder = new FlixelManagersTest.Recorder("m", 0, new StringBuilder());
    Flixel.managers.add(recorder);
    Flixel.switchState(TestState::new, false, true, false);
    assertFalse(recorder.lastData.clearTweens());
    assertTrue(recorder.lastData.clearTimers());
  }

  @Test
  void closingTheGameRetiresTheAssetsAndStopsFileLoggingAfterEveryListener() {
    StringBuilder order = new StringBuilder();
    Flixel.log = new FlixelDefaultLogger() {
      @Override
      public void stopFileLogging() {
        order.append("stop ");
      }
    };
    Flixel.assets = new FlixelBaseAssetManager();
    Flixel.registerShutdownListeners();
    FlixelSignal.SignalHandler<Void> late = data -> order.append("listener ");
    Flixel.Signals.postGameClose.add(late);
    try {
      Flixel.Signals.preGameClose.dispatch();
      Flixel.Signals.postGameClose.dispatch();
    } finally {
      Flixel.Signals.postGameClose.remove(late);
    }
    assertTrue(order.toString().startsWith("listener "), order.toString());
    assertTrue(order.toString().endsWith("stop "), order.toString());
    assertSame(FlixelNoopAssetManager.INSTANCE, Flixel.assets);
  }

  @Test
  void theSceneManagersHaveSlotsInTheRegistry() {
    CountingOverlay overlay = new CountingOverlay();
    Flixel.overlay = overlay;
    overlay.setEnabled(true);
    Flixel.managers.postUpdate(0f, false);
    assertEquals(1, overlay.updates);
  }

  @Test
  void stateSwitchDataClearsEverythingByDefault() {
    StateSwitchSignalData data = new StateSwitchSignalData(null);
    assertTrue(data.clearTweens());
    assertTrue(data.clearTimers());
  }

  @Test
  void theFontManagerDisposesTheRegistryWhenDestroyed() {
    FlixelFontRegistry.MANAGER.destroy();
    assertEquals(0, FlixelFontRegistry.getRegisteredIds().getSize());
  }

  private static final class CountingSound extends FlixelDefaultSoundManager {

    int updates;

    CountingSound() {
      super(FlixelDefaultSoundManager.defaultFactory);
    }

    @Override
    public void update(float elapsed) {
      updates++;
    }
  }

  private static final class TestState extends FlixelState {
  }

  private static final class CountingOverlay extends FlixelOverlayManager {

    int updates;

    @Override
    public void postUpdate(float elapsed) {
      updates++;
    }
  }
}
