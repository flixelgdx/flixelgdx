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
package org.flixelgdx.debug;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.FlixelState;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.input.gamepad.FlixelDefaultGamepadInputManager;
import org.flixelgdx.input.keyboard.FlixelDefaultKeyInputManager;
import org.flixelgdx.input.mouse.FlixelDefaultMouseInputManager;
import org.flixelgdx.input.touch.FlixelDefaultTouchManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelGameStepFrameTest {

  private FlixelGame game;
  private CountingState state;
  private FlixelDebugManager debug;

  @BeforeEach
  void setUp() {
    state = new CountingState();
    game = new FlixelGame("Step test", () -> state) {
    };
    Flixel.game = game;
    Flixel.state = state;
    Flixel.keys = new FlixelDefaultKeyInputManager();
    Flixel.mouse = new FlixelDefaultMouseInputManager();
    Flixel.touches = new FlixelDefaultTouchManager();
    Flixel.gamepads = new FlixelDefaultGamepadInputManager();
    Flixel.sound = new FlixelDefaultSoundManager(FlixelDefaultSoundManager.defaultFactory);
    debug = new FlixelDebugManager();
    Flixel.debug = debug;
  }

  @AfterEach
  void tearDown() {
    game.setGamePaused(false);
  }

  @Test
  void aRunningGameUpdatesEveryFrame() {
    game.update(0.016f);
    game.update(0.016f);
    assertEquals(2, state.updates);
  }

  @Test
  void aPausedGameDoesNotUpdate() {
    game.setGamePaused(true);
    game.update(0.016f);
    game.update(0.016f);
    assertEquals(0, state.updates);
  }

  @Test
  void stepFrameRunsExactlyOneUpdateWhilePaused() {
    game.setGamePaused(true);
    game.stepFrame();
    game.update(0.016f);
    assertEquals(1, state.updates);
    game.update(0.016f);
    game.update(0.016f);
    assertEquals(1, state.updates, "the game stays paused after the step");
    assertTrue(game.isGamePaused());
  }

  @Test
  void callingStepFrameTwiceBeforeTheUpdateStillStepsOnce() {
    game.setGamePaused(true);
    game.stepFrame();
    game.stepFrame();
    game.update(0.016f);
    game.update(0.016f);
    assertEquals(1, state.updates);
  }

  @Test
  void stepFrameWhileRunningLeavesNoPendingStep() {
    game.stepFrame();
    game.update(0.016f);
    assertEquals(1, state.updates);
    game.setGamePaused(true);
    game.update(0.016f);
    assertEquals(1, state.updates, "a step requested while running must not carry over to a later pause");
  }

  @Test
  void theControlsPanelSteps() {
    assertFalse(debug.controls.stepFrame());
    debug.controls.setPaused(true);
    assertTrue(debug.controls.isPaused());
    assertTrue(debug.controls.stepFrame());
    game.update(0.016f);
    game.update(0.016f);
    assertEquals(1, state.updates);
  }

  private static final class CountingState extends FlixelState {

    int updates;

    @Override
    public void update(float elapsed) {
      updates++;
    }
  }
}
