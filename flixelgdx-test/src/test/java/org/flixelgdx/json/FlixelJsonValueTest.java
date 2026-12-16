package org.flixelgdx.json;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelJsonValueTest {

  @Test
  void setProperlyAppliesProvidedValueBasedOnNodeType() {
    FlixelJsonValue value = createTestValue();

    FlixelJsonValue position = value.get("position");
    FlixelJsonValue ids = value.get("ids");
    FlixelJsonValue godMode = value.get("god_mode");
    FlixelJsonValue lastSave = value.get("last_save");

    FlixelJsonValue newPosition = FlixelJson.parse(new FlixelJsonWriter()
        .beginObject()
        .name("dx").value(50)
        .name("dy").value(300)
        .endObject()
        .toString());
    FlixelJsonValue newIds = FlixelJson.parse(new FlixelJsonWriter()
        .beginArray()
        .value("stringdotjar")
        .value("justin bieber")
        .endArray()
        .toString());

    position.set(newPosition);
    ids.set(newIds);
    godMode.set(true);
    lastSave.set("new value");

    assertEquals(FlixelJsonValue.Kind.OBJECT, position.getKind());
    assertNull(position.get("x"));
    assertNull(position.get("y"));
    assertEquals(50, position.getInt("dx", -1));
    assertEquals(300, position.getInt("dy", -1));

    assertEquals(FlixelJsonValue.Kind.ARRAY, ids.getKind());
    assertEquals(2, ids.getSize());
    assertEquals("stringdotjar", ids.get(0).asString());
    assertEquals("justin bieber", ids.get(1).asString());
    assertNull(ids.get(0).getName());

    assertTrue(godMode.asBool());

    assertEquals(FlixelJsonValue.Kind.STRING, lastSave.getKind());
    assertEquals("new value", lastSave.asString());
  }

  @Test
  void primitiveNodeTypesHandleNullValues() {
    FlixelJsonValue value = createTestValue();
    FlixelJsonValue numberType = value.get("position").get("x");
    FlixelJsonValue booleanType = value.get("god_mode");
    FlixelJsonValue stringType = value.get("ids").get(0);

    numberType.set((FlixelJsonValue) null);
    booleanType.set((FlixelJsonValue) null);
    stringType.set((FlixelJsonValue) null);

    assertEquals(FlixelJsonValue.Kind.NULL, numberType.getKind());
    assertEquals(0, numberType.asDouble());
    assertEquals(FlixelJsonValue.Kind.NULL, booleanType.getKind());
    assertFalse(booleanType.asBool());
    assertEquals(FlixelJsonValue.Kind.NULL, stringType.getKind());
    assertNull(stringType.asString());
  }

  @Test
  void setDirectPrimitivesUpdatesValueAndKind() {
    FlixelJsonValue value = createTestValue();
    FlixelJsonValue x = value.get("position").get("x");
    FlixelJsonValue godMode = value.get("god_mode");
    FlixelJsonValue firstId = value.get("ids").get(0);

    x.set(42.5);
    godMode.set(false);
    firstId.set("updated");

    assertEquals(FlixelJsonValue.Kind.NUMBER, x.getKind());
    assertEquals(42.5, x.asDouble());
    assertEquals(FlixelJsonValue.Kind.BOOL, godMode.getKind());
    assertFalse(godMode.asBool());
    assertEquals(FlixelJsonValue.Kind.STRING, firstId.getKind());
    assertEquals("updated", firstId.asString());
  }

  @Test
  void setByIndexReplacesExistingAppendsAtEndAndHandlesNull() {
    FlixelJsonValue ids = createTestValue().get("ids");

    ids.set(0, "alpha");
    ids.set(1, 99.0);
    ids.set(2, true);
    ids.set(3, (FlixelJsonValue) null);

    assertEquals(4, ids.getSize());
    assertEquals("alpha", ids.get(0).asString());
    assertEquals(99.0, ids.get(1).asDouble());
    assertTrue(ids.get(2).asBool());
    assertTrue(ids.get(3).isNull());
    assertNull(ids.get(3).getName());

    assertThrows(IndexOutOfBoundsException.class, () -> ids.set(10, "oob"));
  }

  @Test
  void setByNameReplacesExistingAddsNewAndHandlesNull() {
    FlixelJsonValue root = createTestValue();

    root.set("god_mode", true);
    root.set("score", 1500.0);
    root.set("player_name", "Korben");
    root.set("extra_null", (FlixelJsonValue) null);

    assertTrue(root.getBool("god_mode", false));
    assertEquals(1500.0, root.get("score").asDouble());
    assertEquals("player_name", root.get("player_name").getName());
    assertEquals("Korben", root.getString("player_name", ""));

    FlixelJsonValue extraNull = root.get("extra_null");
    assertNotNull(extraNull);
    assertTrue(extraNull.isNull());
    assertEquals("extra_null", extraNull.getName());
  }

  @Test
  void invalidNodeTypesThrowException() {
    FlixelJsonValue value = createTestValue();
    FlixelJsonValue arrayType = value.get("ids");
    FlixelJsonValue nullType = value.get("last_save");
    FlixelJsonValue numberType = value.get("position").get("x");

    assertThrows(IllegalStateException.class, () -> arrayType.set("throws", "error"));
    assertThrows(IllegalStateException.class, () -> nullType.set("throws", "error"));
    assertThrows(IllegalStateException.class, () -> numberType.set(0, "throws"));
    assertThrows(IllegalArgumentException.class, () -> nullType.set(FlixelJsonValue.ofNull()));
  }

  @Test
  void arrayAddAndAddAllAppendElementsAndClearChildNames() {
    FlixelJsonValue ids = createTestValue().get("ids");
    FlixelJsonValue extra = FlixelJson.parse(new FlixelJsonWriter()
        .beginArray()
        .value("alpha")
        .value("beta")
        .endArray()
        .toString());
    FlixelJsonValue namedChild = createTestValue().get("position");

    ids.add("charlie");
    ids.add(7.0);
    ids.add(true);
    ids.add();
    ids.add(namedChild);
    ids.addAll(extra);

    assertEquals(9, ids.getSize());
    assertEquals("charlie", ids.get(2).asString());
    assertEquals(7.0, ids.get(3).asDouble());
    assertTrue(ids.get(4).asBool());
    assertTrue(ids.get(5).isNull());
    assertTrue(ids.get(6).isObject());
    assertNull(ids.get(6).getName());
    assertEquals("alpha", ids.get(7).asString());
    assertEquals("beta", ids.get(8).asString());
  }

  @Test
  void arrayInsertShiftsElementsAndValidatesBounds() {
    FlixelJsonValue ids = createTestValue().get("ids");

    ids.insert(1, "inserted");
    ids.insert(0, 42.0);
    ids.insert(ids.getSize(), false);

    assertEquals(5, ids.getSize());
    assertEquals(42.0, ids.get(0).asDouble());
    assertEquals("string", ids.get(1).asString());
    assertEquals("inserted", ids.get(2).asString());
    assertEquals("basket", ids.get(3).asString());
    assertFalse(ids.get(4).asBool());

    assertThrows(IndexOutOfBoundsException.class, () -> ids.insert(-1, "bad"));
    assertThrows(IndexOutOfBoundsException.class, () -> ids.insert(ids.getSize() + 1, "bad"));
  }

  @Test
  void arrayRemoveIndexRemoveValuePopAndClearWorkAsExpected() {
    FlixelJsonValue ids = createTestValue().get("ids");

    FlixelJsonValue removed = ids.removeIndex(0);
    assertEquals("string", removed.asString());
    assertEquals(1, ids.getSize());
    assertEquals("basket", ids.get(0).asString());

    assertTrue(ids.removeValue(FlixelJsonValue.ofString("basket"), false));
    assertEquals(0, ids.getSize());
    assertFalse(ids.removeValue(FlixelJsonValue.ofString("basket"), false));

    ids.add("first");
    ids.add("second");
    assertEquals("second", ids.pop().asString());
    assertEquals(1, ids.getSize());

    ids.clear();
    assertEquals(0, ids.getSize());
    assertThrows(IndexOutOfBoundsException.class, ids::pop);
    assertThrows(IndexOutOfBoundsException.class, () -> ids.removeIndex(0));
  }

  @Test
  void arrayMethodsRejectNonArrayNodes() {
    FlixelJsonValue root = createTestValue();
    FlixelJsonValue numberNode = root.get("position").get("x");
    FlixelJsonValue nullNode = root.get("last_save");

    assertThrows(IllegalStateException.class, () -> root.add("nope"));
    assertThrows(IllegalStateException.class, () -> numberNode.insert(0, 1.0));
    assertThrows(IllegalStateException.class, () -> nullNode.removeIndex(0));
    assertThrows(IllegalStateException.class, nullNode::pop);
    assertThrows(IllegalStateException.class, root::clear);
    assertThrows(IllegalArgumentException.class, () -> root.get("ids").addAll(root));
  }

  @Test
  void removeKeyRemovesMatchingEntriesAndRejectsNonObjectNodes() {
    FlixelJsonValue root = createTestValue();

    assertTrue(root.has("god_mode"));
    assertTrue(root.removeKey("god_mode"));
    assertFalse(root.has("god_mode"));
    assertFalse(root.removeKey("god_mode"));

    root.set("dup", "first");
    root.addChild(FlixelJsonValue.ofString("second"));
    root.get(root.getSize() - 1).setName("dup");

    assertTrue(root.removeKey("dup", true));
    assertFalse(root.has("dup"));
    assertFalse(root.removeKey("dup", true));

    FlixelJsonValue ids = root.get("ids");
    FlixelJsonValue nullNode = root.get("last_save");
    assertThrows(IllegalStateException.class, () -> ids.removeKey("x"));
    assertThrows(IllegalStateException.class, () -> nullNode.removeKey("x", true));
  }

  @NotNull
  private FlixelJsonValue createTestValue() {
    String data = new FlixelJsonWriter()
        .beginObject()
        .name("position")
        .beginObject()
        .name("x").value(200)
        .name("y").value(150)
        .endObject()
        .name("ids")
        .beginArray()
        .value("string")
        .value("basket")
        .endArray()
        .name("god_mode").value(false)
        .name("last_save").value(null)
        .endObject()
        .toString();
    return FlixelJson.parse(data);
  }
}
