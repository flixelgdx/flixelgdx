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
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAudioEffectTest {

  private RecordingGroup group;

  @BeforeEach
  void setUp() {
    group = new RecordingGroup();
  }

  @Test
  void addingAnEffectAttachesItAndReroutes() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    group.addEffect(effect);
    assertSame(group, effect.getOwner());
    assertTrue(effect.getPeer() instanceof RecordingPeer);
    assertEquals(1, ((RecordingPeer) effect.getPeer()).updates);
    assertEquals(1, group.reroutes);
    assertEquals(1, group.getEffectCount());
    assertSame(effect, group.getEffect(0));
  }

  @Test
  void effectsRunInTheOrderTheyAreAdded() {
    FlixelLowPassEffect first = new FlixelLowPassEffect(800f);
    FlixelHighPassEffect second = new FlixelHighPassEffect(200f);
    FlixelBandPassEffect front = new FlixelBandPassEffect(1000f);
    group.addEffect(first);
    group.addEffect(second);
    group.addEffect(front, 0);
    assertSame(front, group.getEffect(0));
    assertSame(first, group.getEffect(1));
    assertSame(second, group.getEffect(2));
  }

  @Test
  void addingAtAnIndexOutOfRangeThrows() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    assertThrows(IndexOutOfBoundsException.class, () -> group.addEffect(effect, 1));
    assertThrows(IndexOutOfBoundsException.class, () -> group.addEffect(effect, -1));
    assertNull(effect.getOwner());
  }

  @Test
  void anEffectCanOnlyBeAttachedOnce() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    group.addEffect(effect);
    RecordingGroup other = new RecordingGroup();
    assertThrows(IllegalStateException.class, () -> other.addEffect(effect));
    assertThrows(IllegalStateException.class, () -> group.addEffect(effect));
    assertEquals(1, group.getEffectCount());
  }

  @Test
  void removingAnEffectReroutesThenFreesItsPeer() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    group.addEffect(effect);
    RecordingPeer peer = (RecordingPeer) effect.getPeer();
    assertTrue(group.removeEffect(effect));
    assertEquals(2, group.reroutes);
    assertEquals(1, peer.disposes);
    assertTrue(peer.disposedAfterReroute);
    assertNull(effect.getOwner());
    assertNull(effect.getPeer());
    assertEquals(0, group.getEffectCount());
  }

  @Test
  void removingAnEffectFromTheWrongNodeDoesNothing() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    assertFalse(group.removeEffect(effect));
    RecordingGroup other = new RecordingGroup();
    other.addEffect(effect);
    assertFalse(group.removeEffect(effect));
    assertSame(other, effect.getOwner());
  }

  @Test
  void aRemovedEffectCanBeAddedElsewhere() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    group.addEffect(effect);
    group.removeEffect(effect);
    RecordingGroup other = new RecordingGroup();
    other.addEffect(effect);
    assertSame(other, effect.getOwner());
  }

  @Test
  void clearEffectsRemovesEveryEffect() {
    FlixelLowPassEffect a = new FlixelLowPassEffect(800f);
    FlixelHighPassEffect b = new FlixelHighPassEffect(200f);
    group.addEffect(a);
    group.addEffect(b);
    group.clearEffects();
    assertEquals(0, group.getEffectCount());
    assertNull(a.getOwner());
    assertNull(b.getOwner());
  }

  @Test
  void destroyingTheNodeDetachesItsEffects() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    group.addEffect(effect);
    RecordingPeer peer = (RecordingPeer) effect.getPeer();
    group.destroy();
    assertEquals(1, peer.disposes);
    assertNull(effect.getOwner());
    assertThrows(IllegalStateException.class, () -> group.addEffect(new FlixelLowPassEffect(100f)));
  }

  @Test
  void destroyingASoundDetachesItsEffects() {
    FlixelSound sound = FlixelNoopSoundFactory.INSTANCE.createSound(new FlixelSoundBuffer("s", new byte[] { 1 }), null);
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    sound.addEffect(effect);
    assertSame(sound, effect.getOwner());
    assertNull(effect.getPeer());
    assertEquals(1, sound.getEffectCount());
    assertSame(effect, sound.getEffect(0));
    sound.destroy();
    assertNull(effect.getOwner());
    assertEquals(0, sound.getEffectCount());
  }

  @Test
  void aSoundCanRemoveAndClearItsEffects() {
    FlixelSound sound = FlixelNoopSoundFactory.INSTANCE.createSound(new FlixelSoundBuffer("s", new byte[] { 1 }), null);
    FlixelLowPassEffect a = new FlixelLowPassEffect(800f);
    FlixelLowPassEffect b = new FlixelLowPassEffect(900f);
    sound.addEffect(a);
    sound.addEffect(b, 0);
    assertSame(b, sound.getEffect(0));
    assertTrue(sound.removeEffect(a));
    sound.clearEffects();
    assertEquals(0, sound.getEffectCount());
  }

  @Test
  void settersPushTheirValuesToThePeer() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    group.addEffect(effect);
    RecordingPeer peer = (RecordingPeer) effect.getPeer();
    effect.setCutoff(400f).setResonance(2f);
    effect.setMix(0.5f);
    effect.setEnabled(false);
    assertEquals(5, peer.updates);
  }

  @Test
  void settersOnADetachedEffectOnlyStoreTheValue() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    effect.setCutoff(400f);
    assertEquals(400f, effect.getCutoff());
  }

  @Test
  void theSharedSettingsHaveDefaultsAndAreClamped() {
    FlixelLowPassEffect effect = new FlixelLowPassEffect(800f);
    assertTrue(effect.isEnabled());
    assertEquals(1f, effect.getMix());
    effect.setMix(2f);
    assertEquals(1f, effect.getMix());
    effect.setMix(-1f);
    assertEquals(0f, effect.getMix());
    effect.setEnabled(false);
    assertFalse(effect.isEnabled());
  }

  @Test
  void passFiltersClampTheirSettings() {
    FlixelLowPassEffect low = new FlixelLowPassEffect(1f, 0f);
    assertEquals(FlixelAudioEffect.MIN_FREQUENCY, low.getCutoff());
    assertEquals(FlixelAudioEffect.MIN_Q, low.getResonance());
    low.setCutoff(100000f).setResonance(5000f);
    assertEquals(FlixelAudioEffect.MAX_FREQUENCY, low.getCutoff());
    assertEquals(FlixelAudioEffect.MAX_Q, low.getResonance());
    FlixelHighPassEffect high = new FlixelHighPassEffect(500f);
    assertEquals(FlixelHighPassEffect.DEFAULT_RESONANCE, high.getResonance());
    high.setCutoff(5f).setResonance(3f);
    assertEquals(FlixelAudioEffect.MIN_FREQUENCY, high.getCutoff());
    assertEquals(3f, high.getResonance());
    assertEquals(FlixelLowPassEffect.DEFAULT_RESONANCE, new FlixelLowPassEffect(500f).getResonance());
  }

  @Test
  void bandPassClampsItsSettings() {
    FlixelBandPassEffect band = new FlixelBandPassEffect(1000f);
    assertEquals(FlixelBandPassEffect.DEFAULT_Q, band.getQ());
    band.setFrequency(50000f).setQ(-1f);
    assertEquals(FlixelAudioEffect.MAX_FREQUENCY, band.getFrequency());
    assertEquals(FlixelAudioEffect.MIN_Q, band.getQ());
  }

  @Test
  void eqClampsItsSettingsAndRejectsANullType() {
    FlixelEqEffect eq = new FlixelEqEffect(FlixelEqEffect.Type.PEAKING, 1000f, 100f);
    assertEquals(FlixelAudioEffect.MAX_GAIN_DB, eq.getGain());
    assertEquals(FlixelEqEffect.DEFAULT_Q, eq.getQ());
    eq.setGain(-100f).setFrequency(1f).setQ(2f).setType(FlixelEqEffect.Type.LOW_SHELF);
    assertEquals(-FlixelAudioEffect.MAX_GAIN_DB, eq.getGain());
    assertEquals(FlixelAudioEffect.MIN_FREQUENCY, eq.getFrequency());
    assertEquals(2f, eq.getQ());
    assertSame(FlixelEqEffect.Type.LOW_SHELF, eq.getType());
    assertThrows(NullPointerException.class, () -> eq.setType(null));
    assertThrows(NullPointerException.class, () -> new FlixelEqEffect(null, 100f, 0f));
  }

  private static final class RecordingGroup extends FlixelSoundGroup {

    int reroutes;

    RecordingGroup() {
      super(null);
    }

    @Override
    public float getVolume() {
      return 1f;
    }

    @Override
    public void setVolume(float volume) {}

    @Override
    protected void onPause() {}

    @Override
    protected void onResume() {}

    @Override
    protected void onParentChanged(@Nullable FlixelSoundGroup oldParent) {}

    @Override
    protected void disposeGroup() {}

    @Override
    protected FlixelAudioEffect.Peer createEffectPeer(@NotNull FlixelAudioEffect effect) {
      return new RecordingPeer(this);
    }

    @Override
    protected void onEffectsChanged() {
      reroutes++;
    }
  }

  private static final class RecordingPeer implements FlixelAudioEffect.Peer {

    final RecordingGroup group;
    int updates;
    int disposes;
    boolean disposedAfterReroute;

    RecordingPeer(RecordingGroup group) {
      this.group = group;
    }

    @Override
    public void update() {
      updates++;
    }

    @Override
    public void dispose() {
      disposes++;
      disposedAfterReroute = group.reroutes == 2;
    }
  }
}
