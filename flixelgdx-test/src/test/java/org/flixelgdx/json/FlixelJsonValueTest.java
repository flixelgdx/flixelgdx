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
