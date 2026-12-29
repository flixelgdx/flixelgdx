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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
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
  void preloadProgressReachesEveryListenerEachTime() {
    boot.onPreloadProgress((loaded, total) -> log.append(loaded).append('/').append(total).append(' '));
    boot.onPreloadProgress((loaded, total) -> log.append("b "));
    boot.reportPreloadProgress(0, 2);
    boot.reportPreloadProgress(2, 2);
    assertEquals("0/2 b 2/2 b ", log.toString());
    assertThrows(NullPointerException.class, () -> boot.onPreloadProgress(null));
  }

  @Test
  void stagesOnlyMoveForward() {
    assertEquals(FlixelBootStage.LAUNCH, boot.getStage());
    boot.enter(FlixelBootStage.GPU);
    boot.enter(FlixelBootStage.WINDOW);
    assertEquals(FlixelBootStage.GPU, boot.getStage());
    boot.markFramePresented();
    boot.enter(FlixelBootStage.GPU);
    assertEquals(FlixelBootStage.RUNNING, boot.getStage());
  }

  @ParameterizedTest
  @EnumSource(value = FlixelBootStage.class, names = "RUNNING", mode = EnumSource.Mode.EXCLUDE)
  void aFailureInAnyStageReachesTheListeners(FlixelBootStage failing) {
    RuntimeException cause = new RuntimeException("broken");
    boot.onFailure((stage, reason, error) -> {
      assertSame(cause, error);
      log.append(stage).append(' ').append(reason);
      return false;
    });
    boot.enter(failing);
    assertFalse(boot.fail("no luck", cause));
    assertEquals(failing + " no luck", log.toString());
    assertTrue(boot.isFailed());
    boot.enter(FlixelBootStage.RUNNING);
    assertEquals(failing, boot.getStage());
  }

  @Test
  void aFailureIsHandledWhenAnyListenerToldThePlayer() {
    boot.onFailure((stage, reason, cause) -> {
      log.append("a ");
      return true;
    });
    boot.onFailure((stage, reason, cause) -> {
      log.append("b ");
      return false;
    });
    assertTrue(boot.fail("no GPU", null));
    assertEquals("a b ", log.toString());
  }

  @Test
  void reportingTheSameExceptionAgainGivesTheSameAnswerWithoutTellingTheListenersTwice() {
    RuntimeException cause = new RuntimeException("broken");
    boot.onFailure((stage, reason, error) -> {
      log.append(reason);
      return true;
    });
    assertTrue(boot.fail(cause));
    assertTrue(boot.fail(cause));
    assertFalse(boot.fail(new RuntimeException("another")));
    assertFalse(boot.fail("another", null));
    assertEquals(cause.toString(), log.toString());
  }

  @Test
  void aBrokenFailureListenerDoesNotStopTheOthers() {
    boot.onFailure((stage, reason, cause) -> {
      throw new IllegalStateException("broken listener");
    });
    boot.onFailure((stage, reason, cause) -> {
      log.append("told");
      return true;
    });
    assertTrue(boot.fail("no GPU", null));
    assertEquals("told", log.toString());
  }

  @Test
  void failuresAreNotReportedOnceTheGameRuns() {
    boot.onFailure((stage, reason, cause) -> {
      log.append("told");
      return true;
    });
    boot.markFramePresented();
    assertFalse(boot.fail(new RuntimeException("a regular crash")));
    assertFalse(boot.isFailed());
    assertEquals("", log.toString());
  }

  @Test
  void aNullFailureListenerIsRejected() {
    assertThrows(NullPointerException.class, () -> boot.onFailure(null));
  }

  @Test
  void stageListenersHearEveryMoveInOrder() {
    boot.onStageChanged((previous, current) -> log.append(previous).append('>').append(current).append(' '));
    boot.onStageChanged((previous, current) -> log.append(boot.getStage() == current).append(' '));
    boot.enter(FlixelBootStage.BEFORE_START);
    boot.enter(FlixelBootStage.GPU);
    boot.enter(FlixelBootStage.GPU);
    boot.enter(FlixelBootStage.WINDOW);
    assertEquals("LAUNCH>BEFORE_START true BEFORE_START>GPU true ", log.toString());
  }

  @Test
  void stageListenersRunBeforeTheCallbacksOfTheStage() {
    boot.onReady(() -> log.append("ready "));
    boot.onFirstFrame(() -> log.append("frame "));
    boot.onStageChanged((previous, current) -> log.append(current).append(' '));
    boot.markReady();
    boot.enter(FlixelBootStage.FIRST_FRAME);
    boot.markFramePresented();
    assertEquals("READY ready FIRST_FRAME frame RUNNING ", log.toString());
  }

  @Test
  void aLateStageListenerDoesNotHearEarlierStages() {
    boot.enter(FlixelBootStage.GPU);
    boot.onStageChanged((previous, current) -> log.append(previous).append('>').append(current));
    assertEquals("", log.toString());
    boot.enter(FlixelBootStage.MANAGERS);
    assertEquals("GPU>MANAGERS", log.toString());
  }

  @Test
  void stageListenersHearNothingAfterAFailure() {
    boot.onStageChanged((previous, current) -> log.append(current));
    boot.fail("No GPU", null);
    boot.enter(FlixelBootStage.READY);
    assertEquals("", log.toString());
  }

  @Test
  void aBrokenStageListenerStopsNeitherTheOthersNorTheStartup() {
    boot.onStageChanged((previous, current) -> {
      throw new IllegalStateException("Broken listener");
    });
    boot.onStageChanged((previous, current) -> log.append(current));
    boot.enter(FlixelBootStage.GPU);
    assertEquals("GPU", log.toString());
    assertEquals(FlixelBootStage.GPU, boot.getStage());
    assertFalse(boot.isFailed());
  }

  @Test
  void aNullStageListenerIsRejected() {
    assertThrows(NullPointerException.class, () -> boot.onStageChanged(null));
  }

  @Test
  void theGettersReturnWhatWasRegistered() {
    Runnable ready = () -> log.append("ready ");
    Runnable frame = () -> log.append("frame ");
    FlixelBootFailureListener failure = (stage, reason, cause) -> true;
    FlixelBootProgressListener progress = (loaded, total) -> log.append(loaded);
    FlixelBootStageListener stage = (previous, current) -> log.append(current).append(' ');
    boot.onReady(ready);
    boot.onFirstFrame(frame);
    boot.onFailure(failure);
    boot.onPreloadProgress(progress);
    boot.onStageChanged(stage);
    assertSame(ready, boot.getOnReady().get(0));
    assertSame(frame, boot.getOnFirstFrame().get(0));
    assertSame(failure, boot.getOnFailure().get(0));
    assertSame(progress, boot.getOnPreloadProgress().get(0));
    assertSame(stage, boot.getOnStageChanged().get(0));

    boot.markReady();
    assertEquals(0, boot.getOnReady().getSize());
    assertEquals(1, boot.getOnFirstFrame().getSize());
    boot.markFramePresented();
    assertEquals(0, boot.getOnFirstFrame().getSize());
    assertEquals(1, boot.getOnStageChanged().getSize());
  }

  @Test
  void callbacksRunInTheStageNamedAfterThem() {
    boot.onReady(() -> log.append(boot.getStage()).append(' '));
    boot.onFirstFrame(() -> log.append(boot.getStage()));
    boot.markReady();
    boot.enter(FlixelBootStage.FIRST_STATE);
    boot.enter(FlixelBootStage.FIRST_FRAME);
    boot.markFramePresented();
    assertEquals("READY FIRST_FRAME", log.toString());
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
