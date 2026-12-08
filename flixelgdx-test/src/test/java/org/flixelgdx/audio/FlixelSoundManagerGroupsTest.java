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

import org.flixelgdx.Flixel;
import org.flixelgdx.file.FlixelFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelSoundManagerGroupsTest {

  private FlixelDefaultSoundManager sound;
  private FlixelFile file;

  @BeforeEach
  void setUp() {
    sound = new FlixelDefaultSoundManager(FlixelNoopSoundFactory.INSTANCE);
    file = Flixel.files.absolute("/sounds/beep.wav");
    file.writeBytes(new byte[] { 1, 2, 3 });
  }

  @Test
  void musicAndSfxSitUnderTheMasterGroup() {
    FlixelSoundGroup master = sound.getMasterGroup();
    assertNull(master.getParent());
    assertSame(master, sound.getMusicGroup().getParent());
    assertSame(master, sound.getSfxGroup().getParent());
  }

  @Test
  void createGroupDefaultsToTheMasterGroup() {
    assertSame(sound.getMasterGroup(), sound.createGroup().getParent());
    assertSame(sound.getMasterGroup(), sound.createGroup(null).getParent());
    assertSame(sound.getSfxGroup(), sound.createGroup(sound.getSfxGroup()).getParent());
  }

  @Test
  void soundsGoToTheSfxGroupAndMusicToTheMusicGroup() {
    assertSame(sound.getSfxGroup(), sound.play(file).getGroup());
    assertSame(sound.getSfxGroup(), sound.create(file).getGroup());
    assertSame(sound.getMusicGroup(), sound.playMusic(file).getGroup());
  }

  @Test
  void soundsGoToTheGroupTheyAreGiven() {
    FlixelSoundGroup voices = sound.createGroup();
    assertSame(voices, sound.play(file, 1f, false, voices).getGroup());
    assertSame(voices, sound.create(file, voices).getGroup());
  }

  @Test
  void theMasterVolumeIsTheMasterGroupsVolume() {
    assertEquals(0.5f, sound.setMasterVolume(0.5f));
    assertEquals(0.5f, sound.getMasterGroup().getVolume());
    sound.getMasterGroup().setVolume(0.25f);
    assertEquals(0.25f, sound.getMasterVolume());
    assertEquals(1f, sound.setMasterVolume(3f));
  }

  @Test
  void pauseAndResumeActOnTheMasterGroup() {
    sound.pause();
    assertTrue(sound.getMasterGroup().isPaused());
    assertTrue(sound.getSfxGroup().isPausedInTree());
    sound.resume();
    assertFalse(sound.getMasterGroup().isPaused());
  }

  @Test
  void resetSessionRebuildsTheMusicAndSfxGroups() {
    FlixelSoundGroup oldMusic = sound.getMusicGroup();
    FlixelSoundGroup oldSfx = sound.getSfxGroup();
    FlixelSoundGroup underSfx = sound.createGroup(oldSfx);
    FlixelSoundGroup underMaster = sound.createGroup();
    sound.setMasterVolume(0.5f);
    sound.pause();
    sound.resetSession();
    assertTrue(oldMusic.isDestroyed());
    assertTrue(oldSfx.isDestroyed());
    assertTrue(underSfx.isDestroyed());
    assertFalse(underMaster.isDestroyed());
    assertNotSame(oldSfx, sound.getSfxGroup());
    assertSame(sound.getMasterGroup(), sound.getMusicGroup().getParent());
    assertSame(sound.getMasterGroup(), sound.getSfxGroup().getParent());
    assertFalse(sound.getMasterGroup().isPaused());
    assertEquals(0.5f, sound.getMasterVolume());
  }

  @Test
  void destroyTearsDownTheWholeTree() {
    FlixelSoundGroup voices = sound.createGroup();
    FlixelSound s = sound.play(file);
    sound.destroy();
    assertTrue(sound.getMasterGroup().isDestroyed());
    assertTrue(voices.isDestroyed());
    assertFalse(s.exists);
  }

  @Test
  void theNoopManagerAlsoDefaultsToItsMasterGroup() {
    FlixelSoundManager noop = FlixelNoopSoundManager.INSTANCE;
    FlixelSoundGroup group = noop.createGroup();
    assertSame(noop.getMasterGroup(), group.getParent());
    assertSame(noop.getMasterGroup(), noop.getMusicGroup().getParent());
    assertSame(noop.getMasterGroup(), noop.getSfxGroup().getParent());
    group.destroy();
  }
}
