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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelSoundGroupTest {

  private final FlixelSoundFactory factory = FlixelNoopSoundFactory.INSTANCE;

  private FlixelSoundGroup root;
  private FlixelSoundGroup child;
  private FlixelSoundGroup grandchild;

  @BeforeEach
  void setUp() {
    root = factory.createGroup(null);
    child = factory.createGroup(root);
    grandchild = factory.createGroup(child);
  }

  private FlixelSound sound(FlixelSoundGroup group) {
    return factory.createSound(new FlixelSoundBuffer("sound", new byte[] { 1 }), group);
  }

  @Test
  void aNewGroupJoinsItsParent() {
    assertNull(root.getParent());
    assertSame(root, child.getParent());
    assertEquals(1, root.getChildCount());
    assertSame(child, root.getChild(0));
    assertSame(grandchild, child.getChild(0));
  }

  @Test
  void aGroupKnowsWhatIsBelowIt() {
    assertTrue(root.isAncestorOf(grandchild));
    assertTrue(child.isAncestorOf(grandchild));
    assertFalse(grandchild.isAncestorOf(root));
    assertFalse(root.isAncestorOf(root));
  }

  @Test
  void setParentMovesTheGroupWithEverythingBelowIt() {
    FlixelSoundGroup other = factory.createGroup(root);
    child.setParent(other);
    assertSame(other, child.getParent());
    assertEquals(1, root.getChildCount());
    assertSame(other, root.getChild(0));
    assertSame(child, other.getChild(0));
    assertTrue(other.isAncestorOf(grandchild));
  }

  @Test
  void setParentToNullDetachesTheGroup() {
    child.setParent(null);
    assertNull(child.getParent());
    assertEquals(0, root.getChildCount());
  }

  @Test
  void setParentToTheSameParentChangesNothing() {
    child.setParent(root);
    assertEquals(1, root.getChildCount());
  }

  @Test
  void setParentRejectsLoops() {
    assertThrows(IllegalArgumentException.class, () -> child.setParent(child));
    assertThrows(IllegalArgumentException.class, () -> root.setParent(grandchild));
    assertSame(root, child.getParent());
  }

  @Test
  void setParentRejectsDestroyedGroups() {
    FlixelSoundGroup gone = factory.createGroup(null);
    gone.destroy();
    assertThrows(IllegalArgumentException.class, () -> child.setParent(gone));
    assertThrows(IllegalStateException.class, () -> gone.setParent(root));
  }

  @Test
  void aGroupCannotBeCreatedUnderADestroyedGroup() {
    child.destroy();
    assertThrows(IllegalArgumentException.class, () -> factory.createGroup(child));
  }

  @Test
  void pausingAGroupPausesTheTreeBelowIt() {
    child.pause();
    assertTrue(child.isPaused());
    assertFalse(grandchild.isPaused());
    assertTrue(grandchild.isPausedInTree());
    assertFalse(root.isPausedInTree());
    child.resume();
    assertFalse(child.isPaused());
    assertFalse(grandchild.isPausedInTree());
  }

  @Test
  void aGroupPausedOnItsOwnStaysPausedWhenItsParentResumes() {
    grandchild.pause();
    root.pause();
    root.resume();
    assertTrue(grandchild.isPausedInTree());
  }

  @Test
  void stopStopsTheSoundsOfTheWholeSubtree() {
    FlixelSound top = sound(child);
    FlixelSound deep = sound(grandchild);
    top.play(true, 500f);
    deep.play(true, 500f);
    child.stop();
    assertFalse(top.isPlaying());
    assertFalse(deep.isPlaying());
    assertEquals(0f, top.getTime());
    assertEquals(0f, deep.getTime());
  }

  @Test
  void destroyTakesTheSubtreeAndItsSoundsAlong() {
    FlixelSound top = sound(child);
    FlixelSound deep = sound(grandchild);
    child.destroy();
    assertTrue(child.isDestroyed());
    assertTrue(grandchild.isDestroyed());
    assertFalse(top.exists);
    assertFalse(deep.exists);
    assertEquals(0, root.getChildCount());
    assertNull(child.getParent());
    assertEquals(0, child.getSoundCount());
  }

  @Test
  void destroyingTwiceDoesNothing() {
    child.destroy();
    child.destroy();
    assertTrue(child.isDestroyed());
  }

  @Test
  void aDestroyedGroupIgnoresPauseAndResume() {
    child.destroy();
    child.pause();
    assertFalse(child.isPaused());
    child.resume();
    assertFalse(child.isPaused());
  }

  @Test
  void aNewSoundJoinsItsGroup() {
    FlixelSound s = sound(child);
    assertSame(child, s.getGroup());
    assertTrue(child.contains(s));
    assertEquals(1, child.getSoundCount());
    assertSame(s, child.getSound(0));
  }

  @Test
  void setGroupMovesTheSound() {
    FlixelSound s = sound(child);
    s.setGroup(grandchild);
    assertSame(grandchild, s.getGroup());
    assertFalse(child.contains(s));
    assertEquals(0, child.getSoundCount());
    assertTrue(grandchild.contains(s));
  }

  @Test
  void addAndRemoveMoveTheSoundInAndOut() {
    FlixelSound s = sound(child);
    grandchild.add(s);
    assertSame(grandchild, s.getGroup());
    child.remove(s);
    assertSame(grandchild, s.getGroup());
    grandchild.remove(s);
    assertNull(s.getGroup());
    assertEquals(0, grandchild.getSoundCount());
  }

  @Test
  void setGroupRejectsADestroyedGroup() {
    FlixelSound s = sound(root);
    child.destroy();
    assertThrows(IllegalArgumentException.class, () -> s.setGroup(child));
    assertSame(root, s.getGroup());
  }

  @Test
  void aSoundCannotBeCreatedInADestroyedGroup() {
    child.destroy();
    assertThrows(IllegalArgumentException.class, () -> sound(child));
  }

  @Test
  void destroyingASoundTakesItOutOfItsGroup() {
    FlixelSound s = sound(child);
    s.destroy();
    assertNull(s.getGroup());
    assertEquals(0, child.getSoundCount());
  }

  @Test
  void aGroupRemembersItsVolume() {
    assertEquals(1f, child.getVolume());
    child.setVolume(0.25f);
    assertEquals(0.25f, child.getVolume());
  }
}
