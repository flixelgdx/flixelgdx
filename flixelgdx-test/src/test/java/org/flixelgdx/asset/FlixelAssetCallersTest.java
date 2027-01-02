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
package org.flixelgdx.asset;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelSprite;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.audio.FlixelNoopSoundFactory;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelMemoryArchive;
import org.flixelgdx.graphics.FlixelGraphic;
import org.flixelgdx.graphics.FlixelNoopTexture;
import org.flixelgdx.input.mouse.FlixelMouseCursor;
import org.flixelgdx.input.mouse.FlixelMouseIconManager;
import org.flixelgdx.testing.FlixelMemoryFiles;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetCallersTest {

  private static final String XML = """
      <TextureAtlas><SubTexture name="idle0000" x="0" y="0" width="8" height="8"/></TextureAtlas>""";

  private DeferredAssets assets;

  @BeforeEach
  void setUp() {
    ((FlixelMemoryFiles) Flixel.files).clear();
    assets = new DeferredAssets();
    assets.registerLoader(".png", new FakeImageLoader());
    Flixel.assets = assets;
  }

  @Test
  void aSpriteLoadsItsGraphicFromAnyRoot() {
    FlixelFile file = local("callers/hero.png", "x");

    FlixelSprite sprite = new FlixelSprite();
    sprite.loadGraphic(file);

    assertTrue(assets.isLoaded(file));
    assertEquals(1, assets.peek(file).getRefCount());
  }

  @Test
  void sparrowFramesLoadBothFilesFromTheRootOfTheBase() {
    local("callers/walk.png", "x");
    local("callers/walk.xml", XML);

    FlixelSprite sprite = new FlixelSprite();
    sprite.ensureAnimation().addSparrowFrames(Flixel.files.local("callers/walk"));

    assertEquals(1, sprite.getAtlasRegions().getSize());
    assertTrue(assets.isLoaded(Flixel.files.local("callers/walk.png")));
  }

  @Test
  void aModCanReplaceTheDataOfAnAtlas() {
    local("callers-mod/walk.png", "x");
    local("callers-mod/walk.xml", XML);
    assets.setFileResolver(file -> Flixel.files.local("callers-mod/" + file.getPath()));

    FlixelSprite sprite = new FlixelSprite();
    sprite.ensureAnimation().addSparrowFrames(asset("walk"));

    assertEquals(1, sprite.getAtlasRegions().getSize());
    assertTrue(assets.isLoaded(asset("walk.png")));
  }

  @Test
  void aMissingAtlasFileIsReportedWithItsRoot() {
    local("callers/alone.png", "x");
    FlixelSprite sprite = new FlixelSprite();

    IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
        () -> sprite.ensureAnimation().addSparrowFrames(Flixel.files.local("callers/alone")));

    assertTrue(thrown.getMessage().contains("local:callers/alone.xml"));
  }

  @Test
  void aSpritemapLoadsFromAnArchive() {
    FlixelMemoryArchive archive = new FlixelMemoryArchive("local:mod.zip");
    FlixelFile image = archive.add("hero.png", new byte[1]);
    FlixelFile frames = archive.add("hero.json", "{\"frames\": [[0, 0, 4, 4]]}".getBytes());
    FlixelFile clips = archive.add("clips.json", "{\"animations\": {\"idle\": {\"frames\": [0]}}}".getBytes());

    FlixelSprite sprite = new FlixelSprite();
    sprite.ensureAnimation().loadSpritemapFromJson(image, frames, clips);

    assertEquals(1, sprite.getAtlasRegions().getSize());
    assertTrue(assets.isLoaded(image));
  }

  @Test
  void aSoundFromAnyRootIsReadOnceAndShared() {
    FlixelDefaultSoundManager sound = new FlixelDefaultSoundManager(FlixelNoopSoundFactory.INSTANCE);
    Flixel.sound = sound;
    FlixelFile file = local("callers/beep.wav", "x");

    sound.play(file);
    FlixelAsset<?> source = assets.peek(file);
    sound.play(Flixel.files.local("callers/beep.wav"));

    assertTrue(source.isLoaded());
    assertSame(source, assets.peek(file));
    assertEquals(2, source.getRefCount());
  }

  @Test
  void aSoundWithoutALoaderIsStillRead() {
    FlixelDefaultSoundManager sound = new FlixelDefaultSoundManager(FlixelNoopSoundFactory.INSTANCE);
    Flixel.sound = sound;
    FlixelFile file = local("callers/beep.custom", "x");

    sound.play(file);

    assertEquals(0, assets.getLoadedAssetCount());
    assertThrows(IllegalStateException.class, () -> sound.play(Flixel.files.local("callers/none.custom")));
  }

  @Test
  void aCursorUsesTheReplacementOfItsGraphic() {
    FlixelFile replacement = local("callers-mod/pointer.png", "x");
    assets.setFileResolver(_ -> replacement);
    FlixelArray<FlixelFile> used = new FlixelArray<>();
    FlixelMouseIconManager icons = new RecordingIcons(used);

    icons.setCustomCursor(FlixelMouseCursor.ARROW, new FlixelGraphic(assets, asset("pointer.png")));
    icons.setCustomCursor(FlixelMouseCursor.ARROW, new FlixelGraphic(assets, "made", new FlixelNoopTexture(1, 1)));

    assertEquals(1, used.getSize());
    assertSame(replacement, used.get(0));
  }

  private static FlixelFile local(String path, String content) {
    FlixelFile file = Flixel.files.local(path);
    file.writeString(content);
    return file;
  }

  private record RecordingIcons(FlixelArray<FlixelFile> used) implements FlixelMouseIconManager {

    @Override
    public void setCustomCursor(@NotNull FlixelMouseCursor cursor, @NotNull FlixelFile file, int hotspotX,
        int hotspotY) {
      used.add(file);
    }

    @Override
    public void setCursor(@NotNull FlixelMouseCursor cursor) {}

    @Override
    public void resetCursor() {}

    @NotNull
    @Override
    public FlixelMouseCursor getCursor() {
      return FlixelMouseCursor.ARROW;
    }

    @Override
    public boolean supportsCursors() {
      return true;
    }
  }

  private static final class FakeImageLoader implements FlixelAssetLoader<FlixelGraphic, String> {

    @NotNull
    @Override
    public FlixelGraphic createHandle(@NotNull FlixelAssetManager owner, @NotNull FlixelFile file) {
      return new FlixelGraphic(owner, file);
    }

    @NotNull
    @Override
    public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
      if (!file.exists()) {
        throw new IllegalStateException("Missing " + file.getKey());
      }
      return "";
    }

    @Override
    public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelGraphic handle, @NotNull String data) {
      handle.setTexture(new FlixelNoopTexture(16, 16));
    }
  }
}
