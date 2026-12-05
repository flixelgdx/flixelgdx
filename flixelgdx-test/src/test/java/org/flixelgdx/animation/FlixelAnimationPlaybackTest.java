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
package org.flixelgdx.animation;

import org.flixelgdx.FlixelSprite;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.graphics.FlixelFrame;
import org.flixelgdx.graphics.FlixelImage;
import org.flixelgdx.graphics.FlixelTexture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAnimationPlaybackTest {

  @Test
  void finishedNonLoopingClipHoldsItsLastFrame() {
    assertEquals(2, FlixelAnimationController.keyframeIndex(0.35f, 0.1f, 3, false));
    assertEquals(2, FlixelAnimationController.keyframeIndex(100f, 0.1f, 3, false));
    assertEquals(0, FlixelAnimationController.keyframeIndex(0.05f, 0.1f, 3, false));
    assertEquals(1, FlixelAnimationController.keyframeIndex(0.15f, 0.1f, 3, false));
  }

  @Test
  void loopingClipWrapsBackIntoRange() {
    assertEquals(0, FlixelAnimationController.keyframeIndex(0.35f, 0.1f, 3, true));
    assertEquals(1, FlixelAnimationController.keyframeIndex(0.45f, 0.1f, 3, true));
  }

  @Test
  void degenerateClipsReturnZeroSafely() {
    assertEquals(0, FlixelAnimationController.keyframeIndex(1f, 0f, 3, false));
    assertEquals(0, FlixelAnimationController.keyframeIndex(1f, 0.1f, 0, false));
  }

  @Test
  void replayRulesAllowReplayingAFinishedClip() {
    assertTrue(FlixelAnimationController.shouldRestart(true, true, false));
    assertTrue(FlixelAnimationController.shouldRestart(false, false, false));
    assertTrue(FlixelAnimationController.shouldRestart(false, true, true));
    assertFalse(FlixelAnimationController.shouldRestart(false, true, false));
  }

  @Test
  void playingAndUpdatingAClipDoesNotThrow() {
    FlixelSprite sprite = new FlixelSprite();
    FlixelAnimationController controller = sprite.ensureAnimation();

    FlixelTexture texture = new StubTexture();
    FlixelArray<FlixelFrame> frames = new FlixelArray<>();
    for (int i = 0; i < 3; i++) {
      frames.add(new FlixelFrame(texture));
    }
    controller.getAnimations().put("test", new FlixelAnimation<>(0.1f, frames, FlixelAnimation.PlayMode.NORMAL));

    assertDoesNotThrow(() -> {
      controller.play("test", false);
      controller.update(0.05f);
      controller.update(0.5f);
    });
    assertNotNull(sprite.getCurrentFrame());
  }

  @Test
  void finishingAClipDispatchesItsLastFrameOnceWithReusedData() {
    FlixelSprite sprite = new FlixelSprite();
    FlixelAnimationController controller = sprite.ensureAnimation();
    FlixelTexture texture = new StubTexture();
    FlixelArray<FlixelFrame> frames = new FlixelArray<>();
    for (int i = 0; i < 3; i++) {
      frames.add(new FlixelFrame(texture));
    }
    controller.getAnimations().put("test", new FlixelAnimation<>(0.1f, frames, FlixelAnimation.PlayMode.NORMAL));

    FlixelArray<FlixelAnimationFrameSignalData> dispatched = new FlixelArray<>();
    FlixelArray<String> names = new FlixelArray<>();
    int[] indices = new int[4];
    FlixelFrame[] seenFrames = new FlixelFrame[4];
    controller.onAnimationFinished.add(data -> {
      indices[dispatched.getSize()] = data.getFrameIndex();
      seenFrames[dispatched.getSize()] = data.getFrame();
      names.add(data.getAnimationName());
      dispatched.add(data);
    });

    controller.play("test", false);
    controller.update(0.5f);
    controller.update(0.5f);
    assertEquals(1, dispatched.getSize());
    assertEquals("test", names.get(0));
    assertEquals(2, indices[0]);
    assertSame(frames.get(2), seenFrames[0]);

    controller.play("test", false, true);
    controller.update(0.5f);
    assertEquals(2, dispatched.getSize());
    assertSame(dispatched.get(0), dispatched.get(1));
  }

  private static final class StubTexture implements FlixelTexture {

    private boolean smooth;

    @Override
    public long getHandle() {
      return 0L;
    }

    @Override
    public int getWidth() {
      return 1;
    }

    @Override
    public int getHeight() {
      return 1;
    }

    @Override
    public boolean isSmooth() {
      return smooth;
    }

    @Override
    public void setSmooth(boolean smooth) {
      this.smooth = smooth;
    }

    @Override
    public void update(int x, int y, @NotNull FlixelImage image) {}

    @Override
    public void destroy() {}
  }
}
