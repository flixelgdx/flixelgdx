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

import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelSoundGroupSendsTest {

  private SendGroup master;
  private SendGroup voices;
  private SendGroup reverb;

  @BeforeEach
  void setUp() {
    master = new SendGroup(null);
    voices = new SendGroup(master);
    reverb = new SendGroup(master);
  }

  @Test
  void addSendRecordsTheTargetAndAmount() {
    voices.addSend(reverb, 0.4f);
    assertEquals(1, voices.getSendCount());
    assertSame(reverb, voices.getSendTarget(0));
    assertEquals(0.4f, voices.getSendAmount(0));
    assertEquals(0.4f, voices.getSendAmount(reverb));
    assertEquals(1, voices.structuralChanges);
  }

  @Test
  void theAmountIsClamped() {
    voices.addSend(reverb, 3f);
    assertEquals(1f, voices.getSendAmount(reverb));
    voices.addSend(reverb, -1f);
    assertEquals(0f, voices.getSendAmount(reverb));
  }

  @Test
  void addingTheSameTargetAgainOnlyChangesTheAmount() {
    voices.addSend(reverb, 0.4f);
    voices.addSend(reverb, 0.7f);
    assertEquals(1, voices.getSendCount());
    assertEquals(0.7f, voices.getSendAmount(reverb));
    assertEquals(1, voices.structuralChanges);
    assertEquals(1, voices.amountChanges);
    assertEquals(0, voices.lastAmountIndex);
  }

  @Test
  void removeSendStopsTheSend() {
    voices.addSend(reverb, 0.4f);
    assertTrue(voices.removeSend(reverb));
    assertEquals(0, voices.getSendCount());
    assertEquals(0f, voices.getSendAmount(reverb));
    assertFalse(voices.removeSend(reverb));
    assertEquals(2, voices.structuralChanges);
  }

  @Test
  void sendsKeepTheirOrderWhenOneIsRemoved() {
    SendGroup delay = new SendGroup(master);
    SendGroup chorus = new SendGroup(master);
    voices.addSend(reverb, 0.1f);
    voices.addSend(delay, 0.2f);
    voices.addSend(chorus, 0.3f);
    voices.removeSend(reverb);
    assertSame(delay, voices.getSendTarget(0));
    assertEquals(0.2f, voices.getSendAmount(0));
    assertSame(chorus, voices.getSendTarget(1));
    assertEquals(0.3f, voices.getSendAmount(1));
  }

  @Test
  void aGroupCanSendToAGroupAboveIt() {
    voices.addSend(master, 0.5f);
    assertEquals(0.5f, voices.getSendAmount(master));
  }

  @Test
  void sendsThatWouldMakeALoopAreRefused() {
    SendGroup child = new SendGroup(voices);
    assertThrows(IllegalArgumentException.class, () -> voices.addSend(voices, 0.5f));
    assertThrows(IllegalArgumentException.class, () -> voices.addSend(child, 0.5f));
    reverb.addSend(voices, 0.5f);
    assertThrows(IllegalArgumentException.class, () -> voices.addSend(reverb, 0.5f));
    assertEquals(0, voices.getSendCount());
  }

  @Test
  void setParentRefusesALoopThroughASend() {
    voices.addSend(reverb, 0.5f);
    assertThrows(IllegalArgumentException.class, () -> reverb.setParent(voices));
    assertSame(master, reverb.getParent());
  }

  @Test
  void sendsToOrFromDestroyedGroupsAreRefused() {
    SendGroup gone = new SendGroup(master);
    gone.destroy();
    assertThrows(IllegalArgumentException.class, () -> voices.addSend(gone, 0.5f));
    assertThrows(IllegalStateException.class, () -> gone.addSend(reverb, 0.5f));
  }

  @Test
  void destroyingATargetRemovesTheSendsIntoIt() {
    voices.addSend(reverb, 0.5f);
    reverb.destroy();
    assertEquals(0, voices.getSendCount());
    assertEquals(2, voices.structuralChanges);
  }

  @Test
  void destroyingASourceForgetsItsSends() {
    voices.addSend(reverb, 0.5f);
    voices.destroy();
    assertEquals(0, voices.getSendCount());
    reverb.destroy();
    assertTrue(reverb.isDestroyed());
  }

  private static final class SendGroup extends FlixelSoundGroup {

    int structuralChanges;
    int amountChanges;
    int lastAmountIndex = -1;

    SendGroup(@Nullable FlixelSoundGroup parent) {
      super(parent);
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
    protected void onSendsChanged() {
      structuralChanges++;
    }

    @Override
    protected void onSendAmountChanged(int index) {
      amountChanges++;
      lastAmountIndex = index;
    }
  }
}
