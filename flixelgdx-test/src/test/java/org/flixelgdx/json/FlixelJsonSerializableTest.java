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
package org.flixelgdx.json;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelJsonSerializableTest {

  @Test
  void scalarFieldsRoundTrip() {
    SaveData save = new SaveData();
    save.highScore = 1200;
    save.playerName = "Ada";
    save.volume = 0.75f;
    save.tutorialDone = true;

    String json = SaveDataJsonSerializer.toJson(save);
    SaveData back = SaveDataJsonSerializer.fromJson(FlixelJson.parse(json));

    assertEquals(1200, back.highScore);
    assertEquals("Ada", back.playerName);
    assertEquals(0.75f, back.volume, 1e-6f);
    assertTrue(back.tutorialDone);
  }

  @Test
  void nestedTypeRoundTrips() {
    Profile profile = new Profile();
    profile.name = "Grace";
    profile.best = new SaveData();
    profile.best.highScore = 999;
    profile.best.playerName = "Grace";

    String json = ProfileJsonSerializer.toJson(profile);
    Profile back = ProfileJsonSerializer.fromJson(FlixelJson.parse(json));

    assertEquals("Grace", back.name);
    assertNotNull(back.best);
    assertEquals(999, back.best.highScore);
    assertEquals("Grace", back.best.playerName);
  }

  @Test
  void arraysAndEnumsRoundTrip() {
    Loadout loadout = new Loadout();
    loadout.scores = new int[] { 10, 20, 30 };
    loadout.tags = new String[] { "fire", "ice" };
    loadout.rarity = Loadout.Rarity.LEGENDARY;
    loadout.unlocked = new Loadout.Rarity[] { Loadout.Rarity.COMMON, Loadout.Rarity.RARE };

    SaveData first = new SaveData();
    first.highScore = 5;
    first.playerName = "A";
    SaveData second = new SaveData();
    second.highScore = 9;
    second.playerName = "B";
    loadout.saves = new SaveData[] { first, second };

    String json = LoadoutJsonSerializer.toJson(loadout);
    Loadout back = LoadoutJsonSerializer.fromJson(FlixelJson.parse(json));

    assertArrayEquals(new int[] { 10, 20, 30 }, back.scores);
    assertArrayEquals(new String[] { "fire", "ice" }, back.tags);
    assertEquals(Loadout.Rarity.LEGENDARY, back.rarity);
    assertArrayEquals(new Loadout.Rarity[] { Loadout.Rarity.COMMON, Loadout.Rarity.RARE }, back.unlocked);
    assertEquals(2, back.saves.length);
    assertEquals(5, back.saves[0].highScore);
    assertEquals("A", back.saves[0].playerName);
    assertEquals(9, back.saves[1].highScore);
    assertEquals("B", back.saves[1].playerName);
  }

  @Test
  void nestedArraysRoundTrip() {
    NestedArrayData data = new NestedArrayData();
    data.grid = new int[][] { { 1, 2, 3 }, { 4, 5 }, { 6 } };
    data.labels = new String[][] { { "a", "b" }, { "c", "d", "e" } };

    String json = NestedArrayDataJsonSerializer.toJson(data);
    NestedArrayData back = NestedArrayDataJsonSerializer.fromJson(FlixelJson.parse(json));

    assertEquals(3, back.grid.length);
    assertArrayEquals(new int[] { 1, 2, 3 }, back.grid[0]);
    assertArrayEquals(new int[] { 4, 5 }, back.grid[1]);
    assertArrayEquals(new int[] { 6 }, back.grid[2]);

    assertEquals(2, back.labels.length);
    assertArrayEquals(new String[] { "a", "b" }, back.labels[0]);
    assertArrayEquals(new String[] { "c", "d", "e" }, back.labels[1]);
  }

  @Test
  void stringEscapingSurvivesRoundTrip() {
    SaveData save = new SaveData();
    save.playerName = "line1\n\"quoted\"\tend";

    SaveData back = SaveDataJsonSerializer.fromJson(FlixelJson.parse(SaveDataJsonSerializer.toJson(save)));
    assertEquals("line1\n\"quoted\"\tend", back.playerName);
  }

  @Test
  void missingFieldsPreserveStartingDefaults() {
    DefaultsData back = DefaultsDataJsonSerializer.fromJson(FlixelJson.parse("{}"));

    assertEquals(30, back.score);
    assertEquals((short) 5, back.level);
    assertEquals((byte) 3, back.lives);
    assertEquals('B', back.rank);
    assertEquals(5000L, back.playTime);
    assertEquals(0.85f, back.volume, 1e-6f);
    assertEquals(1.5, back.difficulty, 1e-6);
    assertTrue(back.soundEnabled);
    assertEquals("Player1", back.playerName);
    assertEquals(Loadout.Rarity.RARE, back.rarity);
    assertArrayEquals(new int[] { 101, 102 }, back.startingItems);
    assertNotNull(back.fallbackSave);
    assertEquals(100, back.fallbackSave.highScore);
    assertEquals("Default", back.fallbackSave.playerName);
  }

  @Test
  void partialJsonOverridesOnlyProvidedFields() {
    String json = """
        {
          "score": 999,
          "playerName": "Sam",
          "startingItems": [7, 8, 9]
        }
        """;

    DefaultsData back = DefaultsDataJsonSerializer.fromJson(FlixelJson.parse(json));

    assertEquals(999, back.score);
    assertEquals("Sam", back.playerName);
    assertArrayEquals(new int[] { 7, 8, 9 }, back.startingItems);

    assertEquals((short) 5, back.level);
    assertEquals((byte) 3, back.lives);
    assertEquals('B', back.rank);
    assertEquals(5000L, back.playTime);
    assertEquals(0.85f, back.volume, 1e-6f);
    assertEquals(1.5, back.difficulty, 1e-6);
    assertTrue(back.soundEnabled);
    assertEquals(Loadout.Rarity.RARE, back.rarity);
    assertNotNull(back.fallbackSave);
    assertEquals(100, back.fallbackSave.highScore);
  }

  @Test
  void constructorDefaultsAndNestedArraysArePreserved() {
    ConstructorDefaultsData back =
      ConstructorDefaultsDataJsonSerializer.fromJson(FlixelJson.parse("{}"));

    assertEquals(250, back.hp);
    assertEquals("Knight", back.title);
    assertEquals(2, back.matrix.length);
    assertArrayEquals(new int[] { 1, 2 }, back.matrix[0]);
    assertArrayEquals(new int[] { 3, 4 }, back.matrix[1]);
    assertNotNull(back.nested);
    assertEquals(77, back.nested.score);
    assertEquals("Player1", back.nested.playerName);
  }

  @Test
  void nestedObjectPartialJsonPreservesInnerDefaults() {
    String json = """
        {
          "hp": 500,
          "nested": {
            "playerName": "Hero"
          }
        }
        """;

    ConstructorDefaultsData back =
      ConstructorDefaultsDataJsonSerializer.fromJson(FlixelJson.parse(json));

    assertEquals(500, back.hp);
    assertEquals("Knight", back.title);
    assertNotNull(back.nested);
    assertEquals("Hero", back.nested.playerName);
    // Inner field initializer on DefaultsData is preserved even though ConstructorDefaultsData
    // reassigned nested = new DefaultsData()
    assertEquals(30, back.nested.score);
    assertEquals(Loadout.Rarity.RARE, back.nested.rarity);
  }

  @Test
  void explicitNullOverridesReferenceDefaults() {
    String json = """
        {
          "playerName": null,
          "rarity": null,
          "startingItems": null,
          "fallbackSave": null
        }
        """;

    DefaultsData back = DefaultsDataJsonSerializer.fromJson(FlixelJson.parse(json));

    assertNull(back.playerName);
    assertNull(back.rarity);
    assertArrayEquals(new int[0], back.startingItems);
    assertNull(back.fallbackSave);
    // Unmentioned primitives still keep their defaults
    assertEquals(30, back.score);
    assertTrue(back.soundEnabled);
  }

  @Test
  void defaultsRoundTripAfterSerialization() {
    DefaultsData original = new DefaultsData();
    original.score = 42;

    String json = DefaultsDataJsonSerializer.toJson(original);
    DefaultsData back = DefaultsDataJsonSerializer.fromJson(FlixelJson.parse(json));

    assertEquals(42, back.score);
    assertEquals("Player1", back.playerName);
    assertEquals(Loadout.Rarity.RARE, back.rarity);
    assertArrayEquals(new int[] { 101, 102 }, back.startingItems);
    assertNotNull(back.fallbackSave);
    assertEquals(100, back.fallbackSave.highScore);
  }
}
