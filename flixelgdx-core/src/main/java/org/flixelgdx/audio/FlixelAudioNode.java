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
package org.flixelgdx.audio;

import org.jetbrains.annotations.NotNull;

/**
 * Something audio flows through that can carry a chain of {@link FlixelAudioEffect}s: a
 * {@link FlixelSound} or a {@link FlixelSoundGroup}.
 *
 * <p>Effects work like guitar pedals plugged in a row: the audio runs through the first effect, then
 * the second, and so on, before it reaches the group above (or the speakers). The order you add them
 * in is the order they run in.
 *
 * <pre>{@code
 * FlixelLowPassEffect muffle = new FlixelLowPassEffect(800f);
 * Flixel.sound.getMusicGroup().addEffect(muffle);   // The music sounds like it is behind a wall.
 *
 * Flixel.sound.getMusicGroup().removeEffect(muffle); // Back to normal.
 * }</pre>
 *
 * <p>An effect can be attached to one node at a time. Remove it from one before adding it to
 * another. Destroying a sound or group detaches its effects, so they can be reused.
 */
public interface FlixelAudioNode {

  /**
   * Adds an effect at the end of the chain, so it runs after every effect already there.
   *
   * @param effect The effect to add.
   * @throws IllegalStateException If the effect is attached to a node already, or this node was
   *     destroyed.
   */
  void addEffect(@NotNull FlixelAudioEffect effect);

  /**
   * Adds an effect at a position in the chain. Index 0 runs first.
   *
   * @param effect The effect to add.
   * @param index Where to put it, from 0 to {@link #getEffectCount()}.
   * @throws IllegalStateException If the effect is attached to a node already, or this node was
   *     destroyed.
   * @throws IndexOutOfBoundsException If {@code index} is out of range.
   */
  void addEffect(@NotNull FlixelAudioEffect effect, int index);

  /**
   * Takes an effect out of the chain. The effect keeps its settings and can be added again.
   *
   * @param effect The effect to remove.
   * @return {@code true} if it was in this node's chain.
   */
  boolean removeEffect(@NotNull FlixelAudioEffect effect);

  /** Takes every effect out of the chain. */
  void clearEffects();

  /**
   * Returns how many effects are in the chain.
   *
   * @return The number of effects.
   */
  int getEffectCount();

  /**
   * Returns one effect of the chain.
   *
   * @param index The index, from 0 (runs first) to {@link #getEffectCount()} minus 1.
   * @return The effect.
   * @throws IndexOutOfBoundsException If {@code index} is out of range.
   */
  @NotNull
  FlixelAudioEffect getEffect(int index);
}
