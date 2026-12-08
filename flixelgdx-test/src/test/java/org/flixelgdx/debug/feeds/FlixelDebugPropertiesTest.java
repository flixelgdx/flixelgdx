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
package org.flixelgdx.debug.feeds;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelBasic;
import org.flixelgdx.FlixelCamera;
import org.flixelgdx.FlixelObject;
import org.flixelgdx.FlixelSprite;
import org.flixelgdx.FlixelState;
import org.flixelgdx.debug.DebugTestSupport;
import org.flixelgdx.debug.FlixelDebugManager;
import org.flixelgdx.debug.FlixelDebugObjectIds;
import org.flixelgdx.debug.PropertiesTestSupport;
import org.flixelgdx.debug.PropertiesTestSupport.Row;
import org.flixelgdx.debug.PropertiesTestSupport.State;
import org.flixelgdx.debug.remote.FlixelDebugMessageWriter;
import org.flixelgdx.debug.remote.FlixelDebugProtocol;
import org.flixelgdx.group.FlixelSpriteGroup;
import org.flixelgdx.logging.FlixelDefaultLogger;
import org.flixelgdx.logging.FlixelLogLevel;
import org.flixelgdx.logging.FlixelLogMode;
import org.flixelgdx.text.FlixelText;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelDebugPropertiesTest {

  private List<FlixelLogLevel> levels;
  private FlixelDebugObjectIds ids;
  private FlixelDebugProperties properties;

  @BeforeEach
  void setUp() {
    FlixelDefaultLogger log = new FlixelDefaultLogger(FlixelLogMode.SIMPLE);
    log.setConsoleSink(null);
    levels = new ArrayList<>();
    log.addSink(entry -> levels.add(entry.getLevel()));
    Flixel.log = log;
    ids = new FlixelDebugObjectIds();
    properties = new FlixelDebugProperties(ids);
  }

  @Test
  void sectionsFollowTheClassChainMostDerivedFirstAndSkipUnregisteredClasses() {
    properties.register(FlixelBasic.class, "Basic", b -> b.intProp("ID", o -> o.id));
    properties.register(FlixelObject.class, "Object", b -> b.floatProp("X", FlixelObject::getX));
    properties.register(FlixelSprite.class, "Sprite", b -> b.floatProp("Alpha", FlixelSprite::getAlpha));
    properties.register(Player.class, "Player", b -> b.intProp("Health", p -> p.health));
    Player player = new Player();
    properties.select(player);

    State state = PropertiesTestSupport.state(properties);

    assertEquals(FlixelDebugProtocol.PROPERTIES_STATE, state.subtype());
    assertEquals(List.of("Player", "FlixelSprite", "FlixelObject", "FlixelBasic"), state.typeNames());
    assertEquals("Player", state.sections().get(0).displayName());
    assertEquals("Sprite", state.sections().get(1).displayName());
    assertEquals("Health", state.row(0, 0).name());
    assertEquals("ID", state.row(3, 0).name());
    assertEquals(String.valueOf(player.id), state.row(3, 0).value());
  }

  @Test
  void aSubclassOfARegisteredClassStillGetsTheSectionOfItsAncestor() {
    properties.register(Player.class, "Player", b -> b.intProp("Health", p -> p.health));
    properties.select(new Boss());
    assertEquals(List.of("Player"), PropertiesTestSupport.state(properties).typeNames());
  }

  @Test
  void pathIsTypeNameAndId() {
    FlixelSprite sprite = new FlixelSprite();
    properties.select(sprite);
    State state = PropertiesTestSupport.state(properties);
    assertEquals(ids.idOf(sprite), state.selectedId());
    assertEquals("FlixelSprite#" + state.selectedId(), state.path());
  }

  @Test
  void reRegisteringAClassReplacesItsSection() {
    properties.register(Player.class, "Player", b -> b.intProp("Old", p -> 1));
    Player player = new Player();
    properties.select(player);
    assertEquals("Old", PropertiesTestSupport.state(properties).row(0, 0).name());

    properties.register(Player.class, "Hero", b -> b.intProp("New", p -> 2).intProp("Extra", p -> 3));

    State state = PropertiesTestSupport.state(properties);
    assertEquals(1, state.sections().size());
    assertEquals("Hero", state.sections().get(0).displayName());
    assertEquals(2, state.sections().get(0).rows().size());
    assertEquals("New", state.row(0, 0).name());
  }

  @Test
  void theCachedChainIsRebuiltWhenARegistrationChanges() {
    properties.register(Player.class, "Player", b -> b.intProp("Health", p -> 1));
    Player player = new Player();
    properties.select(player);
    assertEquals(List.of("Player"), PropertiesTestSupport.state(properties).typeNames());
    assertEquals(List.of("Player"), PropertiesTestSupport.state(properties).typeNames());

    properties.register(FlixelSprite.class, "Sprite", b -> b.floatProp("Alpha", FlixelSprite::getAlpha));
    assertEquals(List.of("Player", "FlixelSprite"), PropertiesTestSupport.state(properties).typeNames());

    assertTrue(properties.unregister(Player.class));
    assertFalse(properties.unregister(Player.class));
    assertEquals(List.of("FlixelSprite"), PropertiesTestSupport.state(properties).typeNames());
    assertFalse(properties.isRegistered(Player.class));
    assertTrue(properties.isRegistered(FlixelSprite.class));
  }

  @Test
  void onceRowsAreReadOncePerSelectionWhileOtherRowsAreReadEveryTime() {
    int[] once = new int[1];
    int[] live = new int[1];
    properties.register(Player.class, "Player", b -> b
        .intProp("Once", p -> ++once[0]).once()
        .intProp("Live", p -> ++live[0]));
    Player player = new Player();
    properties.select(player);

    PropertiesTestSupport.state(properties);
    PropertiesTestSupport.state(properties);
    State third = PropertiesTestSupport.state(properties);

    assertEquals(1, once[0]);
    assertEquals(3, live[0]);
    assertEquals("1", third.row(0, 0).value());
    assertEquals("3", third.row(0, 1).value());

    properties.select(new Player());
    State next = PropertiesTestSupport.state(properties);
    assertEquals(2, once[0]);
    assertEquals("2", next.row(0, 0).value());
  }

  @Test
  void onceMustFollowARow() {
    properties.register(Player.class, "Player", b -> {
      assertThrows(IllegalStateException.class, b::once);
      b.intProp("Health", p -> 1);
    });
  }

  @Test
  void findTargetsARelatedObjectAndHidesTheSectionWhenItReturnsNull() {
    Owner owner = new Owner();
    properties.register(Owner.class, "Weapon", b -> b
        .find(o -> o.weapon)
        .intProp("Ammo", w -> w.ammo, (w, v) -> w.ammo = v));
    properties.select(owner);

    assertTrue(PropertiesTestSupport.state(properties).sections().isEmpty());

    owner.weapon = new Weapon();
    owner.weapon.ammo = 12;
    State state = PropertiesTestSupport.state(properties);
    assertEquals(1, state.sections().size());
    assertEquals("12", state.row(0, 0).value());

    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_SET_PROPERTY,
        w -> w.writeI32(state.selectedId()).writeU16(0).writeU16(0).writeValue(30));
    assertEquals(30, owner.weapon.ammo);
  }

  @Test
  void findMustComeBeforeAnyRow() {
    properties.register(Owner.class, "Weapon", b -> {
      b.intProp("Anything", o -> 1);
      assertThrows(IllegalStateException.class, () -> b.find(o -> o.weapon));
    });
  }

  @Test
  void aFinderThatThrowsHidesTheSection() {
    properties.register(Owner.class, "Weapon", b -> b
        .find(o -> {
          throw new IllegalStateException("nope");
        })
        .intProp("Ammo", w -> 1));
    properties.select(new Owner());
    assertTrue(PropertiesTestSupport.state(properties).sections().isEmpty());
  }

  @Test
  void aGetterThatThrowsBecomesAnErrorValueAndOtherRowsKeepWorking() {
    properties.register(Player.class, "Player", b -> b
        .intProp("Bad", p -> {
          throw new IllegalStateException("boom");
        })
        .stringProp("Worse", (p, out) -> {
          out.concat("partial");
          throw new IllegalArgumentException();
        })
        .intProp("Good", p -> 7));
    properties.select(new Player());

    State state = PropertiesTestSupport.state(properties);

    assertEquals(FlixelDebugProtocol.VALUE_ERROR, state.row(0, 0).kind());
    assertEquals("boom", state.row(0, 0).value());
    assertEquals(FlixelDebugProtocol.VALUE_ERROR, state.row(0, 1).kind());
    assertEquals("java.lang.IllegalArgumentException", state.row(0, 1).value());
    assertEquals(FlixelDebugProtocol.VALUE_INT, state.row(0, 2).kind());
    assertEquals("7", state.row(0, 2).value());
  }

  @Test
  void everyKindIsWrittenWithItsOwnValueKind() {
    Thing thing = new Thing();
    thing.flag = true;
    thing.count = 4;
    thing.big = 1L << 40;
    thing.ratio = 1.5f;
    thing.precise = 2.25;
    thing.label = "hi";
    registerThing();
    properties.select(thing);

    State state = PropertiesTestSupport.state(properties);

    int[] kinds = {
        FlixelDebugProtocol.VALUE_BOOL, FlixelDebugProtocol.VALUE_INT, FlixelDebugProtocol.VALUE_LONG,
        FlixelDebugProtocol.VALUE_FLOAT, FlixelDebugProtocol.VALUE_DOUBLE, FlixelDebugProtocol.VALUE_STRING,
        FlixelDebugProtocol.VALUE_STRING, FlixelDebugProtocol.VALUE_INT
    };
    String[] values = { "true", "4", String.valueOf(1L << 40), "1.5", "2.25", "hi", "SECOND", "9" };
    for (int i = 0; i < kinds.length; i++) {
      assertEquals(kinds[i], state.row(0, i).kind(), "kind of row " + i);
      assertEquals(values[i], state.row(0, i).value(), "value of row " + i);
    }
    assertTrue(state.row(0, 0).editable());
    assertFalse(state.row(0, 6).editable(), "enum rows are read-only");
    assertFalse(state.row(0, 7).editable(), "rows without a setter are read-only");
  }

  @Test
  void setPropertyAppliesEachKind() {
    Thing thing = new Thing();
    registerThing();
    properties.select(thing);
    int id = PropertiesTestSupport.state(properties).selectedId();

    set(id, 0, 0, w -> w.writeValue(true));
    set(id, 0, 1, w -> w.writeValue(42));
    set(id, 0, 2, w -> w.writeValue(1L << 40));
    set(id, 0, 3, w -> w.writeValue(2.5f));
    set(id, 0, 4, w -> w.writeValue(0.125));
    set(id, 0, 5, w -> w.writeValue("hello"));

    assertTrue(thing.flag);
    assertEquals(42, thing.count);
    assertEquals(1L << 40, thing.big);
    assertEquals(2.5f, thing.ratio);
    assertEquals(0.125, thing.precise);
    assertEquals("hello", thing.label);
    assertTrue(levels.isEmpty(), "valid edits must not log warnings");
    assertEquals("42", PropertiesTestSupport.state(properties).row(0, 1).value());
  }

  @Test
  void setPropertyConvertsBetweenNumericKinds() {
    Thing thing = new Thing();
    registerThing();
    properties.select(thing);
    int id = PropertiesTestSupport.state(properties).selectedId();

    set(id, 0, 1, w -> w.writeValue(7.9));
    set(id, 0, 2, w -> w.writeValue(3));
    set(id, 0, 3, w -> w.writeValue(4));
    set(id, 0, 4, w -> w.writeValue(1.5f));

    assertEquals(7, thing.count);
    assertEquals(3L, thing.big);
    assertEquals(4f, thing.ratio);
    assertEquals(1.5, thing.precise);
    assertTrue(levels.isEmpty());
  }

  @Test
  void setPropertyIgnoresMismatchedKindsAndLogsAWarning() {
    Thing thing = new Thing();
    thing.flag = false;
    thing.count = 5;
    thing.label = "keep";
    registerThing();
    properties.select(thing);
    int id = PropertiesTestSupport.state(properties).selectedId();

    set(id, 0, 0, w -> w.writeValue(1));
    set(id, 0, 1, w -> w.writeValue("text"));
    set(id, 0, 1, w -> w.writeValue(true));
    set(id, 0, 5, w -> w.writeValue(3));

    assertFalse(thing.flag);
    assertEquals(5, thing.count);
    assertEquals("keep", thing.label);
    assertEquals(4, levels.size());
    assertTrue(levels.stream().allMatch(level -> level == FlixelLogLevel.WARN));
  }

  @Test
  void setPropertyIgnoresReadOnlyRowsStaleIdsAndOutOfRangeIndices() {
    Thing thing = new Thing();
    registerThing();
    properties.select(thing);
    int id = PropertiesTestSupport.state(properties).selectedId();

    set(id, 0, 7, w -> w.writeValue(100));
    set(id + 1, 0, 1, w -> w.writeValue(100));
    set(id, 5, 1, w -> w.writeValue(100));
    set(id, 0, 99, w -> w.writeValue(100));
    set(id, 0, 6, w -> w.writeValue("FIRST"));

    assertEquals(0, thing.count);
    assertEquals(9, thing.readOnly);
    assertEquals(Mode.SECOND, thing.mode);
  }

  @Test
  void setPropertyBeforeAnythingWasSentIsIgnored() {
    Thing thing = new Thing();
    registerThing();
    properties.select(thing);
    int id = ids.idOf(thing);

    set(id, 0, 1, w -> w.writeValue(100));

    assertEquals(0, thing.count);
  }

  @Test
  void setPropertyTargetsTheSectionByItsSentPosition() {
    properties.register(FlixelBasic.class, "Basic", b -> b.intProp("ID", o -> o.id));
    properties.register(FlixelObject.class, "Object", b -> b.floatProp("X", FlixelObject::getX, FlixelObject::setX));
    FlixelObject object = new FlixelObject();
    properties.select(object);
    State state = PropertiesTestSupport.state(properties);
    assertEquals(List.of("FlixelObject", "FlixelBasic"), state.typeNames());

    set(state.selectedId(), 0, 0, w -> w.writeValue(33f));

    assertEquals(33f, object.getX());
  }

  @Test
  void selectingAndClearingNotifiesListenersAndBumpsTheRevision() {
    List<Object> events = new ArrayList<>();
    properties.addSelectionListener(events::add);
    FlixelSprite sprite = new FlixelSprite();

    long before = properties.getRevision();
    properties.select(sprite);
    assertTrue(properties.getRevision() > before);
    properties.select(sprite);
    properties.clearSelection();
    properties.clearSelection();

    assertEquals(2, events.size());
    assertSame(sprite, events.get(0));
    assertNull(events.get(1));
    assertNull(properties.getSelected());
  }

  @Test
  void removedListenersAreNotCalled() {
    List<Object> events = new ArrayList<>();
    FlixelDebugProperties.SelectionListener listener = events::add;
    properties.addSelectionListener(listener);
    properties.addSelectionListener(listener);
    properties.removeSelectionListener(listener);
    properties.select(new FlixelSprite());
    assertTrue(events.isEmpty());
  }

  @Test
  void selectionClearsWhenTheObjectStopsExistingOutsideTheScene() {
    List<Object> events = new ArrayList<>();
    properties.addSelectionListener(events::add);

    FlixelSprite destroyed = new FlixelSprite();
    properties.select(destroyed);
    destroyed.destroy();
    properties.update(0f);
    assertNull(properties.getSelected());
    assertEquals(2, events.size());
    assertNull(events.get(1));

    FlixelSprite killed = new FlixelSprite();
    properties.select(killed);
    killed.kill();
    assertSame(killed, properties.getSelected(), "getSelected() itself never drops the selection");
    properties.update(0f);
    assertNull(properties.getSelected());

    State state = PropertiesTestSupport.state(properties);
    assertEquals(FlixelDebugObjectIds.NONE, state.selectedId());
  }

  @Test
  void aKilledObjectOutsideTheSceneIsDroppedOnTheNextUpdate() {
    FlixelSprite sprite = new FlixelSprite();
    sprite.kill();
    properties.select(sprite);
    assertSame(sprite, properties.getSelected());
    properties.update(0f);
    assertNull(properties.getSelected());
  }

  @Test
  void anObjectWithExistsOffStaysSelectableWhileItIsInTheScene() {
    FlixelState state = new TestState();
    FlixelSpriteGroup group = new FlixelSpriteGroup();
    FlixelSprite sprite = new FlixelSprite();
    group.add(sprite);
    state.add(group);
    Flixel.state = state;

    properties.select(sprite);
    int id = ids.peek(sprite);
    String path = PropertiesTestSupport.state(properties).path();
    sprite.exists = false;
    properties.update(0f);
    properties.update(2f);
    properties.update(2f);

    assertSame(sprite, properties.getSelected());
    assertEquals(id, properties.getSelectedId());
    assertSame(sprite, ids.get(id));

    properties.clearSelection();
    assertTrue(properties.selectPath(path));
    assertSame(sprite, properties.getSelected());
    assertEquals(id, properties.getSelectedId());

    group.exists = false;
    properties.update(2f);
    assertSame(sprite, properties.getSelected(), "members of a group with exists off are still in the scene");
    assertSame(sprite, ids.get(id));
  }

  @Test
  void anObjectRemovedFromTheSceneAndKilledIsForgottenAtTheNextSweep() {
    FlixelState state = new TestState();
    FlixelSpriteGroup group = new FlixelSpriteGroup();
    FlixelSprite sprite = new FlixelSprite();
    group.add(sprite);
    state.add(group);
    Flixel.state = state;

    properties.select(sprite);
    int id = ids.peek(sprite);
    sprite.kill();
    properties.update(0f);
    assertSame(sprite, properties.getSelected());

    group.remove(sprite);
    properties.update(2f);

    assertNull(properties.getSelected());
    assertNull(ids.get(id));
    assertEquals(FlixelDebugObjectIds.NONE, ids.peek(sprite));
  }

  @Test
  void nothingSelectedWritesAnEmptyState() {
    State state = PropertiesTestSupport.state(properties);
    assertEquals(FlixelDebugProtocol.PROPERTIES_STATE, state.subtype());
    assertEquals(-1, state.selectedId());
    assertEquals("", state.path());
    assertTrue(state.sections().isEmpty());
    assertFalse(state.hasTexture());
  }

  @Test
  void hasTextureComesFromTheOverridableHook() {
    FlixelSprite sprite = new FlixelSprite();
    properties.select(sprite);
    assertFalse(PropertiesTestSupport.state(properties).hasTexture(), "a sprite without a texture has no thumbnail");

    FlixelDebugProperties always = new FlixelDebugProperties(ids) {
      @Override
      protected boolean hasTexture(Object object) {
        return true;
      }
    };
    always.select(sprite);
    assertTrue(PropertiesTestSupport.state(always).hasTexture());
  }

  @Test
  void selectParentMovesToTheGroupThatHoldsTheObject() {
    FlixelSpriteGroup inner = new FlixelSpriteGroup();
    FlixelSpriteGroup outer = new FlixelSpriteGroup();
    FlixelSprite sprite = new FlixelSprite();
    inner.add(sprite);
    outer.add(inner);
    properties.track(outer, "Outer");

    properties.select(sprite);
    assertTrue(properties.selectParent());
    assertSame(inner, properties.getSelected());
    assertTrue(properties.selectParent());
    assertSame(outer, properties.getSelected());
    assertFalse(properties.selectParent(), "a root has no parent");
    assertSame(outer, properties.getSelected());
  }

  @Test
  void selectParentWalksTheCurrentStateTree() {
    FlixelState state = new TestState();
    FlixelSpriteGroup group = new FlixelSpriteGroup();
    FlixelSprite sprite = new FlixelSprite();
    group.add(sprite);
    state.add(group);
    Flixel.state = state;

    properties.select(sprite);
    assertTrue(properties.selectParent());
    assertSame(group, properties.getSelected());
    assertTrue(properties.selectParent());
    assertSame(state, properties.getSelected());
    assertFalse(properties.selectParent());
  }

  @Test
  void selectParentWithNothingSelectedReturnsFalse() {
    assertFalse(properties.selectParent());
  }

  @Test
  void goToCentersTheMainCameraOnTheSelection() {
    FlixelCamera camera = new FlixelCamera(400, 300);
    Flixel.cameras.add(camera);
    FlixelSprite sprite = new FlixelSprite(1000f, 500f);
    sprite.setSize(20f, 40f);
    FlixelCamera expected = new FlixelCamera(400, 300);
    expected.focusOn(sprite.getMidpointX(), sprite.getMidpointY());

    properties.select(sprite);

    assertTrue(properties.goTo());
    assertEquals(expected.scrollX, camera.scrollX, 0.001f);
    assertEquals(expected.scrollY, camera.scrollY, 0.001f);
    assertNotEquals(0f, camera.scrollX);
  }

  @Test
  void goToDoesNothingWithoutAPositionOrASelection() {
    assertFalse(properties.goTo());
    properties.select(new Object());
    assertFalse(properties.goTo());
  }

  @Test
  void trackedObjectsAreStoredLabeledAndCanBeRemoved() {
    Object manager = new Object();
    Object other = new Object();
    properties.track(manager, "Manager");
    properties.track(other, "Other");
    properties.track(manager, "Renamed");

    assertEquals(2, properties.getTrackedCount());
    assertSame(manager, properties.getTracked(0));
    assertEquals("Renamed", properties.getTrackedLabel(0));
    assertSame(other, properties.getTracked(1));
    assertTrue(ids.peek(manager) > 0, "tracked objects get an id so the scene can list them");

    properties.select(manager);
    assertTrue(properties.untrack(manager));
    assertFalse(properties.untrack(manager));
    assertEquals(1, properties.getTrackedCount());
    assertSame(other, properties.getTracked(0));
    assertNull(properties.getSelected(), "untracking the selected object clears the selection");
    assertEquals(FlixelDebugObjectIds.NONE, ids.peek(manager));
  }

  @Test
  void actionsSelectParentClearAndGoTo() {
    FlixelSpriteGroup group = new FlixelSpriteGroup();
    FlixelSprite sprite = new FlixelSprite();
    group.add(sprite);
    properties.track(group, "Group");
    int id = ids.idOf(sprite);

    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_SELECT, w -> w.writeI32(id));
    assertSame(sprite, properties.getSelected());

    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_SELECT_PARENT, w -> {
    });
    assertSame(group, properties.getSelected());

    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_SELECT, w -> w.writeI32(987654));
    assertSame(group, properties.getSelected(), "an unknown id is ignored");

    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_GO_TO, w -> {
    });

    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_CLEAR, w -> {
    });
    assertNull(properties.getSelected());
  }

  @Test
  void laterActionsAndUnknownActionsAreIgnored() {
    FlixelSprite sprite = new FlixelSprite();
    properties.select(sprite);

    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_SELECT_PATH, w -> w.writeString("Anything"));
    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_REQUEST_THUMBNAIL, w -> w.writeI32(1));
    DebugTestSupport.send(properties, 200, w -> {
    });

    assertSame(sprite, properties.getSelected());
  }

  @Test
  void updateBumpsTheRevisionOnlyWhileSomethingIsSelected() {
    long idle = properties.getRevision();
    properties.update(0.5f);
    assertEquals(idle, properties.getRevision());

    properties.select(new FlixelSprite());
    long selected = properties.getRevision();
    properties.update(0.5f);
    assertTrue(properties.getRevision() > selected);
  }

  @Test
  void updateSweepsIdsOfDestroyedObjects() {
    FlixelSprite sprite = new FlixelSprite();
    ids.idOf(sprite);
    sprite.destroy();
    properties.update(2f);
    assertEquals(FlixelDebugObjectIds.NONE, ids.peek(sprite));
  }

  @Test
  void builtInSectionsDescribeASprite() {
    FlixelDebugManager manager = new FlixelDebugManager();
    FlixelSprite sprite = new FlixelSprite(10f, 20f);
    manager.properties.select(sprite);

    State state = PropertiesTestSupport.state(manager.properties);

    assertEquals(List.of("FlixelSprite", "FlixelObject", "FlixelBasic"), state.typeNames());
    assertEquals(List.of("Sprite", "Object", "Basic"),
        state.sections().stream().map(PropertiesTestSupport.Section::displayName).toList());
    Row id = row(state, "Basic", "ID");
    assertEquals(String.valueOf(sprite.id), id.value());
    assertFalse(id.editable());
    Row x = row(state, "Object", "X");
    assertEquals(FlixelDebugProtocol.VALUE_FLOAT, x.kind());
    assertEquals("10.0", x.value());
    assertTrue(x.editable());
    assertEquals("#FFFFFFFF", row(state, "Sprite", "Color").value());
    assertEquals("", row(state, "Sprite", "Animation").value());
    assertTrue(row(state, "Basic", "Exists").editable());
  }

  @Test
  void builtInSectionsEditASprite() {
    FlixelDebugManager manager = new FlixelDebugManager();
    FlixelSprite sprite = new FlixelSprite(10f, 20f);
    manager.properties.select(sprite);
    State state = PropertiesTestSupport.state(manager.properties);
    int id = state.selectedId();
    int objectSection = state.typeNames().indexOf("FlixelObject");
    int spriteSection = state.typeNames().indexOf("FlixelSprite");
    int xIndex = indexOf(state, "Object", "X");
    int colorIndex = indexOf(state, "Sprite", "Color");
    int alphaIndex = indexOf(state, "Sprite", "Alpha");

    DebugTestSupport.send(manager.properties, FlixelDebugProtocol.PROPERTIES_SET_PROPERTY,
        w -> w.writeI32(id).writeU16(objectSection).writeU16(xIndex).writeValue(99f));
    DebugTestSupport.send(manager.properties, FlixelDebugProtocol.PROPERTIES_SET_PROPERTY,
        w -> w.writeI32(id).writeU16(spriteSection).writeU16(colorIndex).writeValue("#FF000080"));
    DebugTestSupport.send(manager.properties, FlixelDebugProtocol.PROPERTIES_SET_PROPERTY,
        w -> w.writeI32(id).writeU16(spriteSection).writeU16(alphaIndex).writeValue(0.5f));

    assertEquals(99f, sprite.getX());
    assertEquals(0.5f, sprite.getAlpha(), 0.001f);
    assertEquals(1f, sprite.getColor().getRed(), 0.01f);
    assertEquals(0f, sprite.getColor().getGreen(), 0.01f);
  }

  @Test
  void builtInSectionsDescribeTextAndCamera() {
    FlixelDebugManager manager = new FlixelDebugManager();
    FlixelText text = new FlixelText(0f, 0f, 100f, "Hello");
    manager.properties.select(text);

    State textState = PropertiesTestSupport.state(manager.properties);
    assertEquals(List.of("FlixelText", "FlixelSprite", "FlixelObject", "FlixelBasic"), textState.typeNames());
    assertEquals("Hello", row(textState, "Text", "Text").value());
    assertTrue(row(textState, "Text", "Text").editable());

    FlixelCamera camera = new FlixelCamera(400, 300);
    manager.properties.select(camera);
    State cameraState = PropertiesTestSupport.state(manager.properties);
    assertEquals(List.of("FlixelCamera", "FlixelBasic"), cameraState.typeNames());
    assertEquals("1.0", row(cameraState, "Camera", "Zoom").value());
    assertEquals("#000000FF", row(cameraState, "Camera", "Background").value());
  }

  @Test
  void managerRegistersThePropertiesAsKindProperties() {
    FlixelDebugManager manager = new FlixelDebugManager();
    assertSame(manager.properties, manager.getFeed("properties"));
    assertEquals(FlixelDebugProtocol.KIND_PROPERTIES, manager.properties.getKind());
    assertSame(manager.ids, manager.properties.getIds());
  }

  @Test
  void consoleCommandsClearAndMoveTheSelection() {
    FlixelDebugManager manager = new FlixelDebugManager();
    FlixelSpriteGroup group = new FlixelSpriteGroup();
    FlixelSprite sprite = new FlixelSprite();
    group.add(sprite);
    manager.properties.track(group, "Group");
    manager.properties.select(sprite);

    assertTrue(manager.console.execute("select.parent"));
    assertSame(group, manager.properties.getSelected());
    assertTrue(manager.console.execute("select.clear"));
    assertNull(manager.properties.getSelected());
    assertTrue(manager.console.has("select.clear"));
    assertTrue(manager.console.has("select.parent"));
  }

  private void set(int id, int section, int property,
      Consumer<FlixelDebugMessageWriter> value) {
    DebugTestSupport.send(properties, FlixelDebugProtocol.PROPERTIES_SET_PROPERTY, w -> {
      w.writeI32(id).writeU16(section).writeU16(property);
      value.accept(w);
    });
  }

  private void registerThing() {
    properties.register(Thing.class, "Thing", b -> b
        .boolProp("Flag", t -> t.flag, (t, v) -> t.flag = v)
        .intProp("Count", t -> t.count, (t, v) -> t.count = v)
        .longProp("Big", t -> t.big, (t, v) -> t.big = v)
        .floatProp("Ratio", t -> t.ratio, (t, v) -> t.ratio = v)
        .doubleProp("Precise", t -> t.precise, (t, v) -> t.precise = v)
        .stringProp("Label", (t, out) -> out.concat(t.label), (t, v) -> t.label = v.toString())
        .enumProp("Mode", t -> t.mode)
        .intProp("Read only", t -> t.readOnly));
  }

  private static Row row(State state, String sectionDisplayName, String rowName) {
    for (PropertiesTestSupport.Section section : state.sections()) {
      if (section.displayName().equals(sectionDisplayName)) {
        for (Row row : section.rows()) {
          if (row.name().equals(rowName)) {
            return row;
          }
        }
      }
    }
    throw new AssertionError("No row " + sectionDisplayName + "/" + rowName);
  }

  private static int indexOf(State state, String sectionDisplayName, String rowName) {
    for (PropertiesTestSupport.Section section : state.sections()) {
      if (section.displayName().equals(sectionDisplayName)) {
        for (int i = 0; i < section.rows().size(); i++) {
          if (section.rows().get(i).name().equals(rowName)) {
            return i;
          }
        }
      }
    }
    throw new AssertionError("No row " + sectionDisplayName + "/" + rowName);
  }

  private static class Mid extends FlixelSprite {
  }

  private static class Player extends Mid {

    int health = 100;
  }

  private static final class Boss extends Player {
  }

  private static final class Weapon {

    int ammo;
  }

  private static final class Owner {

    Weapon weapon;
  }

  private static final class Thing {

    long big;
    double precise;
    float ratio;
    int count;
    int readOnly = 9;
    String label = "";
    Mode mode = Mode.SECOND;
    boolean flag;
  }

  private static final class TestState extends FlixelState {
  }

  private enum Mode {
    FIRST,
    SECOND
  }
}
