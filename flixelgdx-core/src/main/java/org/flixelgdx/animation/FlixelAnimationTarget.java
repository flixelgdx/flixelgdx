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
import org.flixelgdx.graphics.FlixelGraphic;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Something a {@link FlixelAnimationController} can animate: an object that holds frames and shows one of them.
 *
 * <p>The controller only decides <em>which</em> frame is showing and when; the target decides how that frame is
 * drawn. {@link FlixelSprite} is the usual target, but any object that shows {@link FlixelFrame}s can be one, such
 * as a sprite drawn somewhere other than the 2D batch. Think of the controller as a film projector and the target
 * as the screen: the projector picks the next picture, and the screen shows it however it was built to.
 *
 * <p>A target that is not a {@link FlixelSprite} creates its own controller:
 *
 * <pre>{@code
 * public class MyAnimatedThing implements FlixelAnimationTarget {
 *
 *   public final FlixelAnimationController animation = new FlixelAnimationController(this);
 *
 *   // Implement the methods below, then call animation.update(elapsed) every frame.
 * }
 * }</pre>
 *
 * <p>Most methods here are hooks the controller calls; game code rarely calls them directly.
 *
 * @see FlixelAnimationController
 * @see FlixelSprite
 */
public interface FlixelAnimationTarget {

  /**
   * Returns the frames of the target's Sparrow or packed atlas, if it has one.
   *
   * @return The atlas frames, or {@code null} when the target has no atlas (for example a plain sprite sheet).
   */
  @Nullable
  FlixelArray<FlixelFrame> getAtlasRegions();

  /**
   * Returns the frames of the target's sprite sheet, cut into a grid.
   *
   * @return The grid of frames indexed {@code [row][column]}, or {@code null} when there is no sprite sheet.
   */
  FlixelFrame @Nullable [][] getFrames();

  /**
   * Returns the frame the target is showing right now.
   *
   * @return The displayed frame, or {@code null} when nothing is showing.
   */
  @Nullable
  FlixelFrame getCurrentFrame();

  /**
   * Called by the controller when the displayed keyframe changes.
   *
   * @param frame The frame to show, or {@code null} to keep what the target shows when it has no animation frame.
   */
  void setCurrentFrameForAnimation(@Nullable FlixelFrame frame);

  /**
   * Replaces the target's atlas with a newly loaded one. Called when atlas frames are loaded into the controller.
   *
   * @param newGraphic The graphic backing {@code parsedFrames}, already retained by its loader.
   * @param parsedFrames The parsed atlas frames, which may be empty.
   */
  void applySparrowAtlas(@NotNull FlixelGraphic newGraphic, @NotNull FlixelArray<FlixelFrame> parsedFrames);

  /**
   * Adds more atlas frames to the target's existing atlas, keeping the frames and clips it already has.
   *
   * @param newGraphic The graphic backing {@code parsedFrames}, already retained by its loader.
   * @param parsedFrames The frames to append, which may be empty.
   */
  void mergeSparrowAtlas(@NotNull FlixelGraphic newGraphic, @NotNull FlixelArray<FlixelFrame> parsedFrames);

  /**
   * Sets how far the target's art is drawn from its position, in pixels of the frame.
   *
   * <p>The controller calls this when a clip with a registered per-animation offset starts.
   *
   * @param x The horizontal offset.
   * @param y The vertical offset.
   */
  void setOffset(float x, float y);

  /**
   * Resizes the target's hitbox to fit the frame it is showing.
   *
   * <p>The controller calls this when an atlas clip starts, so the hitbox follows whichever animation is playing.
   * A target without a hitbox can leave this empty.
   */
  void fitHitboxToFrame();

  /**
   * Centers the target's art on its hitbox, using the frame it is showing.
   *
   * <p>{@link FlixelAnimationController#centerOffsets(boolean)} calls this with the current frame. It is useful when a
   * trimmed atlas frame draws smaller than the hitbox (or the other way around), so the art would otherwise sit off
   * center. {@link FlixelAnimationController#centeredOffset(float, float)} does the math for one axis.
   *
   * <p>It does nothing by default. A target with a hitbox should override it; {@link FlixelSprite} does, in pixels:
   *
   * <pre>{@code
   * @Override
   * public void centerOnFrame(FlixelFrame frame, boolean adjustPosition) {
   *   setOffset(
   *       FlixelAnimationController.centeredOffset(frame.originalWidth, getWidth()),
   *       FlixelAnimationController.centeredOffset(frame.originalHeight, getHeight()));
   * }
   * }</pre>
   *
   * @param frame The frame the target is showing; never {@code null}.
   * @param adjustPosition Whether to also move the target so its origin stays on the frame's center.
   */
  default void centerOnFrame(@NotNull FlixelFrame frame, boolean adjustPosition) {}
}
