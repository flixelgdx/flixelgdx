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

import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelNoopFile;
import org.flixelgdx.manager.FlixelManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelNoopSoundManagerTest {

  private final FlixelSoundManager sound = FlixelNoopSoundManager.INSTANCE;
  private final FlixelFile file = FlixelNoopFile.INSTANCE;

  @Test
  void playingReturnsASilentSoundWithTheRequestedSettings() {
    FlixelSound quiet = sound.play(file, 0.25f, true);
    assertEquals(0.25f, quiet.getVolume());
    assertTrue(quiet.isLooped());
    FlixelSound plain = sound.play(file);
    assertEquals(1f, plain.getVolume());
    assertFalse(plain.isLooped());
    assertNotSame(quiet, plain);
    assertEquals(0.5f, sound.play(file, 0.5f).getVolume());
    assertEquals(0.5f, sound.play(file, 0.5f, false, sound.getSfxGroup()).getVolume());
  }

  @Test
  void musicIsNeverRemembered() {
    FlixelSound music = sound.playMusic(file);
    assertTrue(music.isLooped());
    assertEquals(0.4f, sound.playMusic(file, 0.4f).getVolume());
    assertFalse(sound.playMusic(file, 1f, false).isLooped());
    assertNull(sound.getMusic());
  }

  @Test
  void createdSoundsAreNewAndIdle() {
    FlixelSound first = sound.create(file);
    FlixelSound second = sound.create(file, null);
    assertNotSame(first, second);
    assertFalse(first.isPlaying());
  }

  @Test
  void theMasterVolumeStaysAtFull() {
    assertEquals(1f, sound.setMasterVolume(0.2f));
    assertEquals(1f, sound.changeMasterVolume(-0.5f));
    assertEquals(1f, sound.getMasterVolume());
  }

  @Test
  void sessionCallsAreIgnoredAndTheBackendIsSilent() {
    sound.pause();
    sound.resume();
    sound.clearNonPersist();
    sound.resetSession();
    assertSame(FlixelNoopSoundFactory.INSTANCE, sound.getFactory());
    assertSame(sound.getSfxGroup(), sound.getSfxGroup());
    assertEquals(FlixelManager.ORDER_SOUND, sound.getOrder());
    assertEquals("flixel.sound", sound.getName());
  }
}
