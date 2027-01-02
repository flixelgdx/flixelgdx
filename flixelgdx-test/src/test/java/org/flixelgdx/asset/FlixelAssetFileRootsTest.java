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
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.file.FlixelFileRoot;
import org.flixelgdx.file.FlixelMemoryArchive;
import org.flixelgdx.file.FlixelMemoryFile;
import org.flixelgdx.testing.FlixelMemoryFiles;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelAssetFileRootsTest {

  private static final String BUNDLED = "org/flixelgdx/bitmap/lsans-15.png";

  private DeferredAssets assets;
  private FlixelArray<String> read;

  @BeforeEach
  void setUp() {
    ((FlixelMemoryFiles) Flixel.files).clear();
    assets = new DeferredAssets();
    read = new FlixelArray<>();
    ReadingLoader loader = new ReadingLoader();
    assets.registerLoader(".cfg", loader);
    assets.registerLoader(".png", loader);
    assets.registerLoader(".ktx2", loader);
  }

  @Test
  void anAssetIsReadFromTheRootOfItsFile() {
    FlixelFile file = local("assets-roots/a.cfg", "from local");

    assertEquals("from local", assets.<String>get(file).get());
    assertSame(file, assets.get(file).getFile());
    assertEquals("local:assets-roots/a.cfg", assets.get(file).getKey());
  }

  @Test
  void theSamePathInTwoRootsIsTwoAssets() {
    FlixelFile local = local("assets-roots/same.cfg", "local");
    FlixelFile external = Flixel.files.external("assets-roots/same.cfg");
    external.writeString("external");

    assertEquals("local", assets.<String>get(local).get());
    assertEquals("external", assets.<String>get(external).get());
    assets.unload(local);

    assertFalse(assets.isLoaded(local));
    assertTrue(assets.isLoaded(external));
  }

  @Test
  void theSamePathInTwoArchivesIsTwoAssets() {
    FlixelFile first = new FlixelMemoryArchive("local:a.zip").add("hero.cfg", bytes("a"));
    FlixelFile second = new FlixelMemoryArchive("local:b.zip").add("hero.cfg", bytes("b"));

    assertEquals("a", assets.<String>get(first).get());
    assertEquals("b", assets.<String>get(second).get());
  }

  @Test
  void twoHandlesToOneFileShareTheAsset() {
    local("assets-roots/a.cfg", "x");

    assertSame(assets.get(Flixel.files.local("assets-roots/a.cfg")),
        assets.get(Flixel.files.local("assets-roots//a.cfg")));
  }

  @Test
  void aDotInAFolderIsNotAnExtension() {
    assertThrows(IllegalArgumentException.class, () -> assets.queue(Flixel.files.local("mods/v1.cfg/hero")));
    assertFalse(assets.hasLoader(Flixel.files.local("mods/v1.cfg/hero")));
    assertTrue(assets.hasLoader(Flixel.files.local("mods/hero.CFG")));
  }

  @Test
  void aResolverReplacesTheContentButNotTheIdentity() {
    local("mod/a.cfg", "modded");
    installMod();

    FlixelAsset<String> handle = assets.get(asset("a.cfg"));

    assertEquals("modded", handle.get());
    assertEquals("a.cfg", handle.getKey());
    assertTrue(assets.isLoaded(asset("a.cfg")));
    assertFalse(assets.isLoaded(Flixel.files.local("mod/a.cfg")));
  }

  @Test
  void theSourceFileIsRememberedFromTheLoad() {
    FlixelFile modded = local("mod/a.cfg", "modded");
    installMod();
    assertEquals(modded.getKey(), assets.getSourceFile(asset("a.cfg")).getKey());
    assets.get(asset("a.cfg")).get();

    assets.setFileResolver(null);

    assertEquals(modded.getKey(), assets.getSourceFile(asset("a.cfg")).getKey());
    assertEquals("b.cfg", assets.getSourceFile(asset("b.cfg")).getKey());
  }

  @Test
  void removingTheResolverTakesEffectOnTheNextLoad() {
    local("mod/" + BUNDLED, "modded");
    installMod();
    assets.get(asset(BUNDLED)).get();

    assets.setFileResolver(null);
    assertEquals("modded", assets.<String>get(asset(BUNDLED)).get());
    assets.unload(asset(BUNDLED));
    assets.get(asset(BUNDLED)).get();

    assertEquals(BUNDLED, read.get(read.getSize() - 1));
  }

  @Test
  void aReplacementWinsOverTheCompressedOriginal() {
    assets.setCompressedTexturesEnabled(true);
    FlixelFile original = local("base/hero.png", "png");
    local("base/hero.ktx2", "compressed");
    FlixelFile replacement = local("mod/hero.png", "mod png");
    assertEquals("local:base/hero.ktx2", assets.resolveTextureFile(original).getKey());

    assets.setFileResolver(file -> file.getKey().equals(original.getKey()) ? replacement : file);

    assertSame(replacement, assets.resolveTextureFile(original));
    assertEquals("mod png", assets.<String>get(original).get());
  }

  @Test
  void aCompressedReplacementIsPreferred() {
    assets.setCompressedTexturesEnabled(true);
    local("mod/hero.png", "png");
    local("mod/hero.ktx2", "compressed");
    installMod();

    assertEquals("compressed", assets.<String>get(asset("hero.png")).get());
  }

  @Test
  void theLoaderFollowsAResolverThatChangesTheKindOfFile() {
    assets.registerLoader(".alt", new ReadingLoader() {
      @NotNull
      @Override
      public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
        return "alt " + super.load(ctx, file);
      }
    });
    FlixelAsset<String> handle = assets.get(asset("a.cfg"));
    FlixelFile other = local("mod/a.alt", "x");

    assets.setFileResolver(_ -> other);

    assertEquals("alt x", handle.get());
  }

  @Test
  void aSiblingComesFromTheSameRoot() {
    local("mods/forest/hero.cfg", "x");
    local("mods/forest/hero.png", "x");

    assertEquals("local:mods/forest/hero.png",
        siblingOf(Flixel.files.local("mods/forest/hero.cfg"), "hero.png").getKey());
  }

  @Test
  void aSiblingComesFromTheSameArchive() {
    FlixelMemoryArchive archive = new FlixelMemoryArchive("local:mod.zip");
    FlixelFile atlas = archive.add("images/hero.cfg", bytes("x"));
    FlixelFile image = archive.add("images/hero.png", bytes("x"));

    assertSame(image, siblingOf(atlas, "hero.png"));
  }

  @Test
  void aSiblingMissingFromAnArchiveFallsBackToTheBundledAsset() {
    FlixelFile atlas = new FlixelMemoryArchive("local:mod.zip").add("org/flixelgdx/bitmap/a.cfg", bytes("x"));

    assertEquals(BUNDLED, siblingOf(atlas, "lsans-15.png").getKey());
    assertEquals("local:mod.zip!/org/flixelgdx/bitmap/none.png", siblingOf(atlas, "none.png").getKey());
  }

  @Test
  void aSiblingOfAFileWithoutARootIsLookedUpInTheBundledAssets() {
    assertEquals("hero.png", siblingOf(new FlixelMemoryFile("hero.cfg", bytes("x")), "hero.png").getKey());
  }

  @Test
  void aSiblingOfAnAbsoluteFileStaysThere() {
    Flixel.files.absolute("/mods/hero.cfg").writeString("x");

    assertEquals("absolute:/mods/hero.png", siblingOf(Flixel.files.absolute("/mods/hero.cfg"), "hero.png").getKey());
  }

  @Test
  void aReplacedFileFindsItsOwnNeighborFirst() {
    FlixelFile replacement = local("mod/tiles/hero.cfg", "x");
    local("mod/tiles/hero.png", "x");
    assets.setFileResolver(file -> file.getKey().equals("tiles/hero.cfg") ? replacement : file);

    assertEquals("local:mod/tiles/hero.png", siblingOf(asset("tiles/hero.cfg"), "hero.png").getKey());
    assertEquals("tiles/none.png", siblingOf(asset("tiles/hero.cfg"), "none.png").getKey());
  }

  @Test
  void aNeighborTheResolverAlreadyReplacesKeepsItsNormalIdentity() {
    local("mod/tiles/hero.cfg", "x");
    local("mod/tiles/hero.png", "x");
    installMod();

    assertEquals("tiles/hero.png", siblingOf(asset("tiles/hero.cfg"), "hero.png").getKey());
  }

  @Test
  void aCompressedNeighborCountsAsFound() {
    assets.setCompressedTexturesEnabled(true);
    FlixelFile replacement = local("mod/tiles/big.cfg", "x");
    local("mod/tiles/big.ktx2", "x");
    assets.setFileResolver(file -> file.getKey().equals("tiles/big.cfg") ? replacement : file);

    assertEquals("local:mod/tiles/big.png", siblingOf(asset("tiles/big.cfg"), "big.png").getKey());
  }

  @Test
  void aRegisteredAssetIsFoundAndUnloadedByItsHandle() {
    TestContent content = new TestContent("made");
    FlixelDefaultAsset<TestContent> handle =
        new FlixelDefaultAsset<>(assets, assets.allocateSyntheticKey(), content);
    assets.register(handle);
    FlixelAsset<?> loaded = assets.get(asset("a.cfg"));

    assertSame(handle, assets.getRegistered(handle.getKey()));
    assertNull(handle.getFile());
    assertNull(assets.getRegistered(loaded.getKey()));
    assertNull(assets.getRegistered("flixel://none"));

    assets.unload(handle);
    assertTrue(content.destroyed);
    assertNull(assets.getRegistered(handle.getKey()));
    assertThrows(IllegalStateException.class, handle::get);
  }

  @Test
  void unloadingAStaleHandleLeavesTheNewAssetAlone() {
    FlixelFile file = local("assets-roots/a.cfg", "x");
    FlixelAsset<?> old = assets.get(file);
    assets.unload(old);
    FlixelAsset<?> current = assets.get(file);

    assets.unload(old);

    assertNotSame(old, current);
    assertSame(current, assets.peek(file));
  }

  @Test
  void theNoopManagerLeavesFilesAlone() {
    FlixelNoopAssetManager noop = FlixelNoopAssetManager.INSTANCE;
    FlixelFile file = Flixel.files.local("a.png");

    assertSame(file, noop.resolveFile(file));
    assertSame(file, noop.resolveTextureFile(file));
    assertFalse(noop.hasLoader(file));
    assertNull(noop.getRegistered("a"));
    noop.unload(noop.get(file));
  }

  private void installMod() {
    assets.setFileResolver(file -> {
      if (file.getRoot() != FlixelFileRoot.INTERNAL) {
        return file;
      }
      FlixelFile modded = Flixel.files.local("mod/" + file.getPath());
      return modded.exists() ? modded : file;
    });
  }

  private FlixelFile siblingOf(FlixelFile file, String relative) {
    FlixelArray<FlixelFile> found = new FlixelArray<>();
    assets.registerLoader(".cfg", new ReadingLoader() {
      @NotNull
      @Override
      public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile source) {
        found.add(ctx.resolveSibling(relative));
        return "x";
      }
    });
    assets.unload(file);
    assets.get(file).get();
    return found.get(0);
  }

  private static FlixelFile local(String path, String content) {
    FlixelFile file = Flixel.files.local(path);
    file.writeString(content);
    return file;
  }

  private static byte[] bytes(String content) {
    return content.getBytes();
  }

  private class ReadingLoader implements FlixelAssetLoader<FlixelDefaultAsset<String>, String> {

    @NotNull
    @Override
    public FlixelDefaultAsset<String> createHandle(@NotNull FlixelAssetManager owner, @NotNull FlixelFile file) {
      return new FlixelDefaultAsset<>(owner, file);
    }

    @NotNull
    @Override
    public String load(@NotNull FlixelLoadContext ctx, @NotNull FlixelFile file) {
      assertSame(file, ctx.getSourceFile());
      read.add(file.getKey());
      return file.readString();
    }

    @Override
    public void finish(@NotNull FlixelLoadContext ctx, @NotNull FlixelDefaultAsset<String> handle,
        @NotNull String data) {
      handle.set(data);
    }
  }
}
