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
package org.flixelgdx.debug;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelSprite;
import org.flixelgdx.FlixelState;
import org.flixelgdx.FlixelSubState;
import org.flixelgdx.debug.feeds.FlixelDebugProperties;
import org.flixelgdx.debug.remote.FlixelDebugProtocol;
import org.flixelgdx.group.FlixelSpriteGroup;
import org.flixelgdx.util.FlixelString;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelDebugPathsTest {

  private FlixelDebugProperties properties;
  private FlixelString path;
  private FlixelState state;

  @BeforeEach
  void setUp() {
    properties = new FlixelDebugProperties(new FlixelDebugObjectIds());
    path = new FlixelString();
    state = new TestState();
    Flixel.state = state;
  }

  @Test
  void theStateItselfIsJustState() {
    assertTrue(FlixelDebugPaths.build(properties, state, path));
    assertEquals("state", path.toString());
    assertSame(state, FlixelDebugPaths.resolve(properties, "state"));
  }

  @Test
  void membersAreNamedByTheirIndexAtEveryLevel() {
    FlixelSprite first = new FlixelSprite();
    FlixelSpriteGroup group = new FlixelSpriteGroup();
    FlixelSprite inner = new FlixelSprite();
    FlixelSprite second = new FlixelSprite();
    group.add(inner);
    group.add(second);
    state.add(first);
    state.add(group);

    assertTrue(FlixelDebugPaths.build(properties, first, path));
    assertEquals("state.0", path.toString());
    assertTrue(FlixelDebugPaths.build(properties, second, path));
    assertEquals("state.1.1", path.toString());
    assertSame(second, FlixelDebugPaths.resolve(properties, "state.1.1"));
    assertSame(group, FlixelDebugPaths.resolve(properties, "state.1"));
  }

  @Test
  void aFailedBuildLeavesTheStringEmptyAndReportsFalse() {
    path.concat("junk");
    assertFalse(FlixelDebugPaths.build(properties, new FlixelSprite(), path));
    assertEquals("", path.toString());
    assertFalse(FlixelDebugPaths.build(properties, null, path));
  }

  @Test
  void subStatesStartTheirOwnPaths() {
    FlixelSprite inState = new FlixelSprite();
    state.add(inState);
    TestSubState sub = new TestSubState();
    FlixelSprite inSub = new FlixelSprite();
    sub.add(new FlixelSprite());
    sub.add(inSub);
    state.openSubState(sub);
    TestSubState nested = new TestSubState();
    FlixelSprite inNested = new FlixelSprite();
    nested.add(inNested);
    sub.openSubState(nested);

    assertTrue(FlixelDebugPaths.build(properties, inState, path));
    assertEquals("state.0", path.toString());
    assertTrue(FlixelDebugPaths.build(properties, sub, path));
    assertEquals("substate", path.toString());
    assertTrue(FlixelDebugPaths.build(properties, inSub, path));
    assertEquals("substate.1", path.toString());
    assertTrue(FlixelDebugPaths.build(properties, inNested, path));
    assertEquals("substate.substate.0", path.toString());

    assertSame(inSub, FlixelDebugPaths.resolve(properties, "substate.1"));
    assertSame(inNested, FlixelDebugPaths.resolve(properties, "substate.substate.0"));
    assertSame(nested, FlixelDebugPaths.resolve(properties, "substate.substate"));
    assertSame(sub, FlixelDebugPaths.resolve(properties, "state.substate"));
    assertSame(inNested, FlixelDebugPaths.resolve(properties, "state.substate.substate.0"));
  }

  @Test
  void trackedRootsStartAtTheirLabel() {
    FlixelSpriteGroup manager = new FlixelSpriteGroup();
    FlixelSprite child = new FlixelSprite();
    manager.add(child);
    properties.track(manager, "managers.enemies");

    assertTrue(FlixelDebugPaths.build(properties, manager, path));
    assertEquals("managers.enemies", path.toString());
    assertTrue(FlixelDebugPaths.build(properties, child, path));
    assertEquals("managers.enemies.0", path.toString());
    assertSame(child, FlixelDebugPaths.resolve(properties, "managers.enemies.0"));
    assertSame(manager, FlixelDebugPaths.resolve(properties, "managers.enemies"));
    assertNull(FlixelDebugPaths.resolve(properties, "managers.enemie"));
  }

  @Test
  void badPathsResolveToNull() {
    state.add(new FlixelSprite());
    assertNull(FlixelDebugPaths.resolve(properties, null));
    assertNull(FlixelDebugPaths.resolve(properties, ""));
    assertNull(FlixelDebugPaths.resolve(properties, "nothing"));
    assertNull(FlixelDebugPaths.resolve(properties, "states"));
    assertNull(FlixelDebugPaths.resolve(properties, "state.5"), "index out of range");
    assertNull(FlixelDebugPaths.resolve(properties, "state.0.0"), "a sprite is not a group");
    assertNull(FlixelDebugPaths.resolve(properties, "state.x"));
    assertNull(FlixelDebugPaths.resolve(properties, "state.0x"));
    assertNull(FlixelDebugPaths.resolve(properties, "state."));
    assertNull(FlixelDebugPaths.resolve(properties, "state.-1"));
    assertNull(FlixelDebugPaths.resolve(properties, "substate"), "no sub state is open");
    assertNull(FlixelDebugPaths.resolve(properties, "state.substate"));
  }

  @Test
  void withoutAStateOnlyTrackedRootsResolve() {
    Flixel.state = null;
    assertNull(FlixelDebugPaths.resolve(properties, "state"));
    assertFalse(FlixelDebugPaths.build(properties, new FlixelSprite(), path));
  }

  @Test
  void selectPathSelectsTheObjectAndIgnoresBadPaths() {
    FlixelSprite sprite = new FlixelSprite();
    state.add(sprite);

    assertTrue(properties.selectPath("state.0"));
    assertSame(sprite, properties.getSelected());
    assertFalse(properties.selectPath("state.9"));
    assertSame(sprite, properties.getSelected(), "a failed select keeps the selection");

    sprite.kill();
    properties.clearSelection();
    assertTrue(properties.selectPath("state.0"), "a killed object that is still in the scene can be selected");
    assertSame(sprite, properties.getSelected());
  }

  @Test
  void thePropertiesStateCarriesThePathAndFollowsTheObject() {
    FlixelSprite a = new FlixelSprite();
    FlixelSprite b = new FlixelSprite();
    FlixelSpriteGroup group = new FlixelSpriteGroup();
    group.add(b);
    state.add(a);
    state.add(group);

    properties.select(b);
    assertEquals("state.1.0", PropertiesTestSupport.state(properties).path());

    group.remove(b);
    state.add(b);
    assertEquals("state.2", PropertiesTestSupport.state(properties).path(), "a moved object gets a new path");
  }

  @Test
  void selectPathActionSelectsTheObject() {
    FlixelSprite sprite = new FlixelSprite();
    state.add(new FlixelSprite());
    state.add(sprite);

    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_SELECT_PATH,
        w -> w.writeString("state.1"));

    assertSame(sprite, properties.getSelected());
  }

  private static final class TestState extends FlixelState {
  }

  private static final class TestSubState extends FlixelSubState {
  }
}
