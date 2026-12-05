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
package org.flixelgdx.animation;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelSprite;
import org.flixelgdx.asset.FlixelAssetPaths;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelObjectIntMap;
import org.flixelgdx.file.FlixelFile;
import org.flixelgdx.graphics.FlixelFrame;
import org.flixelgdx.graphics.FlixelGraphic;
import org.flixelgdx.graphics.FlixelTexture;
import org.flixelgdx.json.FlixelJson;
import org.flixelgdx.json.FlixelJsonValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Helper class for spritemap-style JSON assets. Handles two separate shapes:
 *
 * <ol>
 *   <li><strong>Simple animation index</strong> - a top-level {@code "animations": { name: { "frames":
 *   [0, 1, 2] } }} block (with optional {@code framerate}). Frames may be declared as a JSON array of
 *   {@code [x, y, w, h, ...]} rows, as an object map of frame name to {@code {"frame": {"x", "y", "w",
 *   "h"}}}, or as an Adobe "TexturePacker" {@code ATLAS.SPRITES} block.</li>
 *   <li><strong>Adobe Animate texture atlas</strong>: the usual Animate export shape: top-level
 *   {@code "AN"} in {@code Animation.json} plus {@code ATLAS.SPRITES} in the spritemap file. Nested
 *   symbol rigs and flat document timelines are routed to {@link FlixelAnimateRigLoader}, which
 *   requires the owning sprite to be a {@link FlixelAnimateSprite}.</li>
 * </ol>
 *
 * <p>Game code does not usually call this helper directly. A {@link FlixelAnimateSprite} accepts an
 * Animate atlas triple through {@link FlixelAnimateSprite#addSpritemapAndAnimation}, and a plain
 * {@link FlixelSprite} accepts a simple-format pair through
 * {@link FlixelAnimationController#loadSpritemapFromJson}.
 */
public final class FlixelSpritemapJsonLoader {

  private FlixelSpritemapJsonLoader() {}

  /**
   * Resolves an asset path the same way the rest of FlixelGDX does: first
   * {@code Flixel.files.internal}, then {@code Flixel.files.classpath}. The first hit that exists
   * and is not a directory is returned.
   *
   * @param path The path to resolve. Must not be {@code null} or empty.
   * @return The resolved {@link FlixelFile}. Never {@code null}.
   * @throws IllegalArgumentException If the path resolves to nothing readable.
   */
  @NotNull
  public static FlixelFile resolveAssetPath(@NotNull String path) {
    Objects.requireNonNull(path, "path cannot be null.");
    if (path.isEmpty()) {
      throw new IllegalArgumentException("path cannot be empty.");
    }
    path = FlixelAssetPaths.normalizeAssetPath(path);
    FlixelFile f = Flixel.files.internal(path);
    if (f.exists() && !f.isDirectory()) {
      return f;
    }
    f = Flixel.files.classpath(path);
    if (f != null && f.exists() && !f.isDirectory()) {
      return f;
    }
    throw new IllegalArgumentException("No readable file for path: " + path);
  }

  /**
   * Reads a text file as UTF-8 and strips a leading byte-order mark if present. Use for XML and JSON so
   * the path does not fall back to the platform default charset.
   *
   * @param f The file handle to read from. Must not be {@code null}.
   * @return The text content; never {@code null} (an empty file yields the empty string).
   */
  @NotNull
  public static String readUtf8Text(@NotNull FlixelFile f) {
    String s = f.readString("UTF-8");
    if (s != null && s.length() > 0 && s.charAt(0) == '\uFEFF') {
      return s.substring(1);
    }
    return s != null ? s : "";
  }

  /**
   * Parses a spritemap JSON's {@code ATLAS.SPRITES} block (the Adobe Animate "BTA" shape) into a list of
   * {@link FlixelFrame} instances, and fills {@code nameToIndexOut} with a lookup from sprite name to
   * atlas index.
   *
   * <p>This method is shared between the simple and Animate loaders so that only one place knows how
   * to unpack Adobe's {@code name}/{@code x}/{@code y}/{@code w}/{@code h} fields.
   *
   * @param spritemapRoot The root JSON value of the spritemap file. Must not be {@code null}.
   * @param texture The backing texture to wrap each region around. Must not be {@code null}.
   * @param nameToIndexOut An output map. Cleared on entry and filled with sprite name to atlas index
   *   for each entry that has a non-empty {@code name}. Must not be {@code null}.
   * @return The list of built {@link FlixelFrame} regions, in declaration order.
   * @throws IllegalArgumentException If {@code ATLAS.SPRITES} is missing, not an array, or contains zero entries.
   */
  @NotNull
  public static FlixelArray<FlixelFrame> parseAtlasSprites(
      @NotNull FlixelJsonValue spritemapRoot,
      @NotNull FlixelTexture texture,
      @NotNull FlixelObjectIntMap<String> nameToIndexOut) {
    nameToIndexOut.clear();
    FlixelJsonValue atlas = spritemapRoot.get("ATLAS");
    FlixelJsonValue sprites = (atlas != null) ? atlas.get("SPRITES") : null;
    if (sprites == null || !sprites.isArray()) {
      throw new IllegalArgumentException("Spritemap JSON is missing an \"ATLAS.SPRITES\" array.");
    }
    FlixelArray<FlixelFrame> out = new FlixelArray<>();
    for (int i = 0; i < sprites.getSize(); i++) {
      FlixelJsonValue el = sprites.get(i);
      FlixelJsonValue sp = el.get("SPRITE");
      if (sp == null) {
        sp = el;
      }
      if (!sp.isObject()) {
        continue;
      }
      FlixelJsonValue nameNode = sp.get("name");
      String name = (nameNode != null) ? nameNode.asString() : "";
      int x = sp.getInt("x", 0);
      int y = sp.getInt("y", 0);
      int w = sp.getInt("w", 0);
      int h = sp.getInt("h", 0);
      boolean rotated = sp.getBool("rotated", false);
      int idx = out.getSize();
      out.add(buildFrame(texture, x, y, w, h, rotated, name));
      if (name != null && !name.isEmpty()) {
        nameToIndexOut.put(name, idx);
      }
    }
    if (out.getSize() == 0) {
      throw new IllegalArgumentException("ATLAS.SPRITES contained no valid SPRITE entries.");
    }
    return out;
  }

  /**
   * Top-level entry point used by {@link FlixelAnimationController#loadSpritemapFromJson}. Reads both
   * files, figures out which flavor the animation JSON is, and dispatches to the appropriate handler.
   *
   * @param controller The animation controller whose owning sprite should receive the loaded clips.
   * Must not be {@code null}.
   * @param textureKey The asset key of the backing PNG. Must not be {@code null}.
   * @param spritemapJsonPath The path to the spritemap JSON. Must not be {@code null}.
   * @param animationJsonPath The path to the animation JSON. Must not be {@code null}.
   * @throws IllegalArgumentException If either file is malformed, or if an Adobe Animate JSON is being
   * loaded onto a sprite that is not a {@link FlixelAnimateSprite}.
   */
  public static void load(
      @NotNull FlixelAnimationController controller,
      @NotNull String textureKey,
      @NotNull String spritemapJsonPath,
      @NotNull String animationJsonPath) {
    String animText = readUtf8Text(resolveAssetPath(animationJsonPath));
    FlixelJsonValue animRoot = FlixelJson.parse(animText);

    // Adobe Animate exports always expose an AN block. Route those through the rig loader, which also
    // handles the spritemap parsing itself (it needs the name-to-index map that stays local to the rig).
    if (animRoot.get("AN") != null) {
      if (controller.getOwner() instanceof FlixelAnimateSprite animateSprite) {
        FlixelAnimateRigLoader.load(animateSprite, controller, textureKey, spritemapJsonPath, animationJsonPath);
        return;
      }
      throw new IllegalArgumentException(
          "Adobe Animate texture-atlas JSON (with top-level \"AN\") can only be loaded onto a "
              + "FlixelAnimateSprite, because it requires multi-part compositing. The current owner is "
              + controller.getOwner().getClass().getName() + ".");
    }

    // Simple-format animation JSON. Parse the spritemap, apply it on the sprite, then register clips
    // declared in the "animations" block.
    String smText = readUtf8Text(resolveAssetPath(spritemapJsonPath));
    FlixelJsonValue spritemapRoot = FlixelJson.parse(smText);

    FlixelGraphic g = Flixel.assets.<FlixelGraphic>get(textureKey).retain().get();
    FlixelTexture texture = g.getTexture();

    FlixelArray<FlixelFrame> frames = buildSimpleFrames(spritemapRoot, texture);
    controller.getOwner().applySparrowAtlas(g, frames);

    if (animRoot.get("animations") == null) {
      throw new IllegalArgumentException(
          "Animation JSON has no \"animations\" object and no \"AN\" block. Unrecognized format.");
    }
    loadSimpleAnimationsJson(controller, animRoot);
  }

  /**
   * Registers clips from a simple {@code "animations"} JSON onto {@code controller}. Each entry must
   * have a {@code "frames"} array of integer indices into the atlas; optional per-clip {@code framerate}
   * and {@code loop} fields are honored.
   */
  private static void loadSimpleAnimationsJson(
      @NotNull FlixelAnimationController controller, @NotNull FlixelJsonValue animRoot) {
    float defaultFps = readFloat(animRoot, "framerate", 24f);
    FlixelJsonValue anims = animRoot.get("animations");
    if (anims == null || !anims.isObject()) {
      throw new IllegalArgumentException("Animation JSON must have an object \"animations\" field.");
    }
    for (int ai = 0; ai < anims.getSize(); ai++) {
      FlixelJsonValue anim = anims.get(ai);
      String name = anim.getName();
      if (name == null || name.isEmpty()) {
        continue;
      }
      float fps = readFloat(anim, "framerate", defaultFps);
      FlixelJsonValue framesNode = anim.get("frames");
      if (framesNode == null || !framesNode.isArray()) {
        throw new IllegalArgumentException(
            "Animation \"" + name + "\" needs a \"frames\" array of indices.");
      }
      int n = framesNode.getSize();
      // jlint:ignore hot-path-allocation -- each animation keeps its own index array, built once while loading
      int[] indices = new int[n];
      for (int fi = 0; fi < n; fi++) {
        indices[fi] = framesNode.get(fi).asInt();
      }
      boolean loop = readBoolean(anim, "loop", true);
      if (fps <= 0f) {
        fps = 24f;
      }
      controller.addFromAtlas(name, indices, 1f / fps, loop);
    }
  }

  /**
   * Builds an atlas frame list for the simple-format spritemap JSON (either an {@code ATLAS.SPRITES}
   * block, a top-level {@code frames} array, or a top-level {@code frames} object keyed by name).
   */
  @NotNull
  private static FlixelArray<FlixelFrame> buildSimpleFrames(@NotNull FlixelJsonValue root,
      @NotNull FlixelTexture texture) {
    FlixelJsonValue atlas = root.get("ATLAS");
    if (atlas != null) {
      FlixelObjectIntMap<String> ignore = new FlixelObjectIntMap<>();
      return parseAtlasSprites(root, texture, ignore);
    }
    FlixelJsonValue framesNode = root.get("frames");
    if (framesNode == null) {
      throw new IllegalArgumentException(
          "Spritemap JSON must contain \"ATLAS.SPRITES\" or a top-level \"frames\" field.");
    }
    FlixelArray<FlixelFrame> out = new FlixelArray<>();
    if (framesNode.isArray()) {
      for (int index = 0; index < framesNode.getSize(); index++) {
        FlixelJsonValue row = framesNode.get(index);
        if (!row.isArray() || row.getSize() < 4) {
          throw new IllegalArgumentException(
              "Each spritemap frame row must be an array with at least 4 numbers.");
        }
        int x = row.get(0).asInt();
        int y = row.get(1).asInt();
        int w = row.get(2).asInt();
        int h = row.get(3).asInt();
        // jlint:ignore hot-path-allocation -- each frame gets its name once while loading
        out.add(buildFrame(texture, x, y, w, h, false, "frame" + index));
      }
      return out;
    }
    if (framesNode.isObject()) {
      for (int vi = 0; vi < framesNode.getSize(); vi++) {
        FlixelJsonValue v = framesNode.get(vi);
        String fname = v.getName();
        if (fname == null || !v.isObject()) {
          continue;
        }
        FlixelJsonValue fr = v.get("frame");
        if (fr == null) {
          fr = v;
        }
        int x = getIntField(fr, "x");
        int y = getIntField(fr, "y");
        int w = getIntField(fr, "w", "width");
        int h = getIntField(fr, "h", "height");
        out.add(buildFrame(texture, x, y, w, h, false, fname));
      }
      return out;
    }
    throw new IllegalArgumentException("Spritemap \"frames\" must be a JSON array or object.");
  }

  private static float readFloat(@NotNull FlixelJsonValue o, @NotNull String key, float dflt) {
    FlixelJsonValue v = o.get(key);
    return (v == null) ? dflt : v.asFloat();
  }

  private static boolean readBoolean(@NotNull FlixelJsonValue o, @NotNull String key, boolean dflt) {
    FlixelJsonValue v = o.get(key);
    if (v == null) {
      return dflt;
    }
    return switch (v.getKind()) {
      case BOOL -> v.asBool();
      case NUMBER -> v.asInt() != 0;
      default -> dflt;
    };
  }

  private static int getIntField(@NotNull FlixelJsonValue o, @NotNull String a) {
    FlixelJsonValue u = o.get(a);
    if (u == null) {
      throw new IllegalArgumentException("Missing int field: " + a);
    }
    return u.asInt();
  }

  private static int getIntField(@NotNull FlixelJsonValue o, @NotNull String a, @NotNull String b) {
    FlixelJsonValue u = o.get(a);
    if (u == null) {
      u = o.get(b);
    }
    if (u == null) {
      throw new IllegalArgumentException("Missing int field: " + a);
    }
    return u.asInt();
  }

  @NotNull
  private static FlixelFrame buildFrame(
      @NotNull FlixelTexture texture, int x, int y, int w, int h, boolean rotated, @Nullable String name) {
    // When Adobe Animate packs a sprite 90 degrees CW, the w and h fields in the JSON are the
    // atlas-stored dimensions (w = logical height, h = logical width). The frame region must
    // cover exactly the atlas footprint (no swap), and originalWidth/Height must be restored to
    // the logical (pre-rotation) dimensions so the rig baker can place the sprite correctly in
    // Flash world space.
    FlixelFrame f = new FlixelFrame(texture, x, y, w, h);
    f.name = (name != null && !name.isEmpty()) ? name : "frame";
    f.offsetX = 0;
    f.offsetY = 0;
    f.originalWidth = rotated ? h : w;
    f.originalHeight = rotated ? w : h;
    f.rotated = rotated;
    return f;
  }
}
