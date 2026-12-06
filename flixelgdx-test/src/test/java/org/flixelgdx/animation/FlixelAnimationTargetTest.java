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
import org.flixelgdx.asset.FlixelBaseAssetManager;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.graphics.FlixelFrame;
import org.flixelgdx.graphics.FlixelGraphic;
import org.flixelgdx.graphics.FlixelNoopTexture;
import org.flixelgdx.graphics.FlixelTexture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAnimationTargetTest {

  @Test
  void spriteIsAnAnimationTarget() {
    FlixelSprite sprite = new FlixelSprite();
    FlixelAnimationTarget target = sprite;

    assertSame(sprite, sprite.ensureAnimation().getOwner());
    assertNull(target.getAtlasRegions());
    assertNull(target.getCurrentFrame());
  }

  @Test
  void controllerShowsFramesOnACustomTarget() {
    TestTarget target = atlasTarget("idle0000", "idle0001", "idle0002");
    FlixelAnimationController anim = target.animation;
    anim.addByPrefix("idle", "idle", 10, true);

    anim.play("idle");

    assertSame(target.atlas.get(0), target.current);
    assertEquals(1, target.hitboxFits, "An atlas clip should fit the hitbox when it starts.");

    anim.update(0.1f);
    assertSame(target.atlas.get(1), target.current);
    anim.update(0.1f);
    assertSame(target.atlas.get(2), target.current);
  }

  @Test
  void controllerAppliesPerAnimationOffsetsToACustomTarget() {
    TestTarget target = atlasTarget("walk0000", "walk0001");
    FlixelAnimationController anim = target.animation;
    anim.addByPrefix("walk", "walk", 10, true);
    anim.addOffset("walk", 6f, -2f);

    anim.play("walk");

    assertEquals(6f, target.offsetX, 0f);
    assertEquals(-2f, target.offsetY, 0f);
  }

  @Test
  void centerOffsetsHandsTheCurrentFrameToTheTarget() {
    TestTarget target = atlasTarget("idle0000");
    target.centers = true;
    target.animation.addByPrefix("idle", "idle", 10, true);
    target.animation.play("idle");

    target.animation.centerOffsets(true);

    assertSame(target.atlas.get(0), target.centeredFrame);
    assertTrue(target.centeredWithPosition);
  }

  @Test
  void centerOffsetsSkipsATargetShowingNoFrame() {
    TestTarget target = new TestTarget();
    target.centers = true;

    target.animation.centerOffsets();

    assertNull(target.centeredFrame);
  }

  @Test
  void spriteCentersItsArtOnItsHitbox() {
    FlixelTexture texture = new FlixelNoopTexture(64, 64);
    FlixelArray<FlixelFrame> frames = new FlixelArray<>();
    FlixelFrame frame = new FlixelFrame(texture, 0, 0, 8, 8);
    frame.name = "idle0000";
    frame.originalWidth = 20;
    frame.originalHeight = 12;
    frames.add(frame);
    FlixelSprite sprite = new FlixelSprite();
    sprite.ensureAnimation();
    sprite.applySparrowAtlas(graphic(texture), frames);
    sprite.setSize(10f, 4f);
    sprite.setCurrentFrameForAnimation(frame);

    sprite.animation.centerOffsets();

    assertEquals(5f, sprite.getOffsetX(), 0f);
    assertEquals(4f, sprite.getOffsetY(), 0f);
  }

  @Test
  void centerOffsetsLeavesATargetWithoutTheHookAlone() {
    TestTarget target = atlasTarget("idle0000");
    target.animation.addByPrefix("idle", "idle", 10, true);
    target.animation.play("idle");
    target.offsetX = 3f;
    target.offsetY = 5f;

    target.animation.centerOffsets(true);

    assertEquals(3f, target.offsetX, 0f);
    assertEquals(5f, target.offsetY, 0f);
  }

  @Test
  void mergeAddsFramesToACustomTarget() {
    TestTarget target = atlasTarget("idle0000");
    FlixelTexture texture = new FlixelNoopTexture(16, 16);
    FlixelArray<FlixelFrame> more = new FlixelArray<>();
    FlixelFrame frame = new FlixelFrame(texture, 0, 0, 8, 8);
    frame.name = "jump0000";
    more.add(frame);

    target.mergeSparrowAtlas(graphic(texture), more);
    target.animation.addByPrefix("jump", "jump", 10, false);
    target.animation.play("jump");

    assertSame(frame, target.current);
  }

  private static TestTarget atlasTarget(String... names) {
    FlixelTexture texture = new FlixelNoopTexture(64, 64);
    FlixelArray<FlixelFrame> frames = new FlixelArray<>();
    for (String name : names) {
      FlixelFrame frame = new FlixelFrame(texture, 0, 0, 8, 8);
      frame.name = name;
      frames.add(frame);
    }
    TestTarget target = new TestTarget();
    target.applySparrowAtlas(graphic(texture), frames);
    return target;
  }

  private static FlixelGraphic graphic(FlixelTexture texture) {
    FlixelBaseAssetManager assets = new FlixelBaseAssetManager();
    return new FlixelGraphic(assets, assets.allocateSyntheticKey(), texture);
  }

  private static final class TestTarget implements FlixelAnimationTarget {

    final FlixelAnimationController animation = new FlixelAnimationController(this);
    FlixelArray<FlixelFrame> atlas;
    FlixelFrame current;
    float offsetX;
    float offsetY;
    int hitboxFits;
    boolean centers;
    FlixelFrame centeredFrame;
    boolean centeredWithPosition;

    @Override
    public @Nullable FlixelArray<FlixelFrame> getAtlasRegions() {
      return atlas;
    }

    @Override
    public FlixelFrame @Nullable [][] getFrames() {
      return null;
    }

    @Override
    public @Nullable FlixelFrame getCurrentFrame() {
      return current;
    }

    @Override
    public void setCurrentFrameForAnimation(@Nullable FlixelFrame frame) {
      current = frame;
    }

    @Override
    public void applySparrowAtlas(@NotNull FlixelGraphic newGraphic, @NotNull FlixelArray<FlixelFrame> parsedFrames) {
      atlas = parsedFrames;
      current = parsedFrames.isEmpty() ? null : parsedFrames.get(0);
    }

    @Override
    public void mergeSparrowAtlas(@NotNull FlixelGraphic newGraphic, @NotNull FlixelArray<FlixelFrame> parsedFrames) {
      atlas.addAll(parsedFrames);
    }

    @Override
    public void setOffset(float x, float y) {
      offsetX = x;
      offsetY = y;
    }

    @Override
    public void fitHitboxToFrame() {
      hitboxFits++;
    }

    @Override
    public void centerOnFrame(@NotNull FlixelFrame frame, boolean adjustPosition) {
      if (!centers) {
        FlixelAnimationTarget.super.centerOnFrame(frame, adjustPosition);
        return;
      }
      centeredFrame = frame;
      centeredWithPosition = adjustPosition;
    }
  }
}
