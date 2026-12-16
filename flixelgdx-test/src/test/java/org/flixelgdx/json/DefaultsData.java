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

@JsonSerializable
public class DefaultsData {

  public int score = 30;
  public short level = 5;
  public byte lives = 3;
  public char rank = 'B';
  public long playTime = 5000L;
  public float volume = 0.85f;
  public double difficulty = 1.5;
  public boolean soundEnabled = true;
  public String playerName = "Player1";
  public Loadout.Rarity rarity = Loadout.Rarity.RARE;
  public int[] startingItems = new int[] { 101, 102 };
  public SaveData fallbackSave = createDefaultSave();

  private static SaveData createDefaultSave() {
    SaveData save = new SaveData();
    save.highScore = 100;
    save.playerName = "Default";
    return save;
  }
}
