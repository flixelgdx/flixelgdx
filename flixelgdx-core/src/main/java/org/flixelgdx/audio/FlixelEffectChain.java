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

import org.flixelgdx.audio.FlixelAudioEffect.Peer;
import org.flixelgdx.collections.FlixelArray;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The effect chain of one {@link FlixelSound} or {@link FlixelSoundGroup}, shared so both follow the
 * same rules.
 */
final class FlixelEffectChain {

  private final FlixelArray<FlixelAudioEffect> effects = new FlixelArray<>(true, 2);

  @NotNull
  private final FlixelAudioNode owner;

  /**
   * Creates an empty chain.
   *
   * @param owner The sound or group the chain belongs to.
   */
  FlixelEffectChain(@NotNull FlixelAudioNode owner) {
    this.owner = owner;
  }

  /**
   * Inserts an effect and lets the backend route it.
   *
   * @param effect The effect.
   * @param index Where to insert it.
   */
  void add(@NotNull FlixelAudioEffect effect, int index) {
    if (effect.getOwner() != null) {
      throw new IllegalStateException("The effect is already attached to a sound or group. Remove it there first.");
    }
    if (index < 0 || index > effects.getSize()) {
      throw new IndexOutOfBoundsException("index " + index + " is outside 0 to " + effects.getSize());
    }
    effects.insert(index, effect);
    effect.attach(owner, createPeer(effect));
    reroute();
  }

  /**
   * Removes an effect, reroutes around it, and frees its backend node.
   *
   * @param effect The effect.
   * @return {@code true} if it was in this chain.
   */
  boolean remove(@NotNull FlixelAudioEffect effect) {
    if (effect.getOwner() != owner || !effects.removeValue(effect, true)) {
      return false;
    }
    // Route around the effect first, so its node is never freed while audio still flows through it.
    reroute();
    effect.detach();
    return true;
  }

  /** Removes every effect. */
  void clear() {
    for (int i = effects.getSize() - 1; i >= 0; i--) {
      remove(effects.get(i));
    }
  }

  /** Detaches every effect without rerouting. Used when the owner is being destroyed. */
  void detachAll() {
    for (int i = 0; i < effects.getSize(); i++) {
      effects.get(i).detach();
    }
    effects.clear();
  }

  int size() {
    return effects.getSize();
  }

  @NotNull
  FlixelAudioEffect get(int index) {
    return effects.get(index);
  }

  @Nullable
  private Peer createPeer(@NotNull FlixelAudioEffect effect) {
    if (owner instanceof FlixelSound sound) {
      return sound.createEffectPeer(effect);
    }
    return ((FlixelSoundGroup) owner).createEffectPeer(effect);
  }

  private void reroute() {
    if (owner instanceof FlixelSound sound) {
      sound.onEffectsChanged();
    } else {
      ((FlixelSoundGroup) owner).onEffectsChanged();
    }
  }
}
