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
package org.flixelgdx.input;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelButtonStatesTest {

  @Test
  void rejectsACountBelowOne() {
    assertThrows(IllegalArgumentException.class, () -> new FlixelButtonStates(0));
  }

  @Test
  void pressIsJustPressedForOneFrameThenHeld() {
    FlixelButtonStates states = new FlixelButtonStates(4);
    assertTrue(states.set(2, true));

    assertTrue(states.pressed(2));
    assertTrue(states.justPressed(2));
    assertFalse(states.justReleased(2));

    states.endFrame();
    assertTrue(states.pressed(2));
    assertFalse(states.justPressed(2));
  }

  @Test
  void releaseIsJustReleasedForOneFrame() {
    FlixelButtonStates states = new FlixelButtonStates(4);
    states.set(1, true);
    states.endFrame();
    states.set(1, false);

    assertFalse(states.pressed(1));
    assertTrue(states.justReleased(1));
    assertFalse(states.justPressed(1));

    states.endFrame();
    assertFalse(states.justReleased(1));
  }

  @Test
  void settingTheSameStateReportsNoChange() {
    FlixelButtonStates states = new FlixelButtonStates(2);
    assertFalse(states.set(0, false));
    states.set(0, true);
    assertFalse(states.set(0, true));
  }

  @Test
  void tapInsideOneFrameIsBothJustPressedAndJustReleased() {
    FlixelButtonStates states = new FlixelButtonStates(2);
    states.set(0, true);
    states.set(0, false);

    assertFalse(states.pressed(0));
    assertTrue(states.justPressed(0));
    assertTrue(states.justReleased(0));

    states.endFrame();
    assertFalse(states.justPressed(0));
    assertFalse(states.justReleased(0));
  }

  @Test
  void outOfRangeCodesAreNeverPressedAndIgnored() {
    FlixelButtonStates states = new FlixelButtonStates(2);
    assertFalse(states.set(-1, true));
    assertFalse(states.set(2, true));
    assertFalse(states.pressed(2));
    assertFalse(states.rawJustPressed(-1));
    assertFalse(states.rawJustReleased(5));
    assertFalse(states.isValid(2));
    assertTrue(states.isValid(1));
    states.block(9);
    states.unblock(9);
    states.setInjected(9, true);
    assertFalse(states.isBlocked(9));
    assertFalse(states.isInjected(9));
  }

  @Test
  void blockedButtonIsHiddenButStillRaw() {
    FlixelButtonStates states = new FlixelButtonStates(3);
    states.block(1);
    states.set(1, true);

    assertTrue(states.isBlocked(1));
    assertTrue(states.isHidden(1));
    assertFalse(states.pressed(1));
    assertFalse(states.justPressed(1));
    assertTrue(states.rawPressed(1));
    assertTrue(states.rawJustPressed(1));
    assertFalse(states.anyPressed());

    states.unblock(1);
    assertTrue(states.pressed(1));
    assertTrue(states.anyPressed());
  }

  @Test
  void injectedButtonIsNeverHidden() {
    FlixelButtonStates states = new FlixelButtonStates(3);
    states.block(0);
    states.setInjected(0, true);
    states.set(0, true);

    assertTrue(states.isBlocked(0));
    assertFalse(states.isHidden(0));
    assertTrue(states.pressed(0));
    assertTrue(states.isInjected(0));
    assertTrue(states.anyInjected());

    states.setInjected(0, false);
    assertFalse(states.anyInjected());
    assertFalse(states.pressed(0));
  }

  @Test
  void unblockAllShowsEveryButton() {
    FlixelButtonStates states = new FlixelButtonStates(3);
    states.block(0);
    states.block(2);
    states.unblockAll();
    assertFalse(states.isBlocked(0));
    assertFalse(states.isBlocked(2));
  }

  @Test
  void firstPressedFollowsPressOrderAndSkipsHidden() {
    FlixelButtonStates states = new FlixelButtonStates(5);
    assertEquals(FlixelButtonStates.NONE, states.firstPressed());
    states.set(3, true);
    states.set(1, true);
    assertEquals(3, states.firstPressed());

    states.block(3);
    assertEquals(1, states.firstPressed());

    states.set(1, false);
    assertEquals(FlixelButtonStates.NONE, states.firstPressed());
  }

  @Test
  void firstJustHelpersReturnTheLowestVisibleCode() {
    FlixelButtonStates states = new FlixelButtonStates(5);
    states.set(4, true);
    states.set(2, true);
    assertEquals(2, states.firstJustPressed());
    assertTrue(states.anyJustPressed());
    assertEquals(FlixelButtonStates.NONE, states.firstJustReleased());
    assertFalse(states.anyJustReleased());

    states.endFrame();
    assertEquals(FlixelButtonStates.NONE, states.firstJustPressed());
    states.set(4, false);
    states.set(2, false);
    states.block(2);
    assertEquals(4, states.firstJustReleased());
    assertTrue(states.anyJustReleased());
  }

  @Test
  void clearReleasesWithoutAnEdgeAndKeepsBlocks() {
    FlixelButtonStates states = new FlixelButtonStates(2);
    states.block(1);
    states.setInjected(0, true);
    states.set(0, true);
    states.endFrame();

    states.clear();
    assertFalse(states.rawPressed(0));
    assertFalse(states.rawJustReleased(0));
    assertFalse(states.anyInjected());
    assertEquals(FlixelButtonStates.NONE, states.firstPressed());
    assertTrue(states.isBlocked(1));
  }

  @Test
  void countMatchesTheConstructor() {
    assertEquals(7, new FlixelButtonStates(7).getCount());
  }
}
