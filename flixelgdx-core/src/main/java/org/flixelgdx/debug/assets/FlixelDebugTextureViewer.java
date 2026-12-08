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
package org.flixelgdx.debug.assets;

import org.flixelgdx.Flixel;
import org.flixelgdx.asset.FlixelAsset;
import org.flixelgdx.debug.FlixelDebugThumbnails;
import org.flixelgdx.debug.feeds.FlixelDebugTextures;
import org.flixelgdx.debug.ui.FlixelDebugImage;
import org.flixelgdx.debug.ui.FlixelDebugLabel;
import org.flixelgdx.debug.ui.FlixelDebugPropertyGrid;
import org.flixelgdx.debug.ui.FlixelDebugSlider;
import org.flixelgdx.debug.ui.FlixelDebugUi;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.flixelgdx.graphics.FlixelGraphic;
import org.flixelgdx.graphics.FlixelTexture;
import org.flixelgdx.util.FlixelString;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Shows a loaded picture ({@link FlixelGraphic}): its size, pixel format, GPU memory, how many sprites show it, and a
 * preview read back from the GPU.
 *
 * <p>Its kind is {@value #KIND}. The size and memory come from the texture itself, and the sprite count and duplicate
 * mark come from the {@linkplain FlixelDebugTextures texture feed}. The preview is at most
 * {@value FlixelDebugThumbnails#MAX_SIDE} pixels on its longest side, and it is only read when the person selects the
 * picture. A graphics backend that cannot read textures back shows no preview.
 */
public class FlixelDebugTextureViewer implements FlixelDebugAssetViewer {

  /** The kind name of pictures. */
  public static final String KIND = "Texture";

  private static final float BYTES_PER_MB = 1024f * 1024f;

  private final FlixelDebugTextures textures;
  private final FlixelDebugThumbnails thumbnails = new FlixelDebugThumbnails();
  private final FlixelDebugPropertyGrid info = new FlixelDebugPropertyGrid();
  private final FlixelDebugImage image = new FlixelDebugImage();
  private final FlixelDebugLabel status = FlixelDebugUi.hint("");
  private final FlixelString text = new FlixelString(32);
  private int token;

  /**
   * Creates the viewer.
   *
   * @param textures The texture feed that counts the sprites showing each texture.
   */
  public FlixelDebugTextureViewer(@NotNull FlixelDebugTextures textures) {
    this.textures = textures;
    thumbnails.setListener((id, width, height, png, length) -> {
      if (id == token) {
        image.setPng(png, 0, length);
        status.setText(text.setLength(0).concat(width).concat(" x ").concat(height).concat(" preview"));
      }
    });
  }

  @Override
  public boolean accepts(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    return content instanceof FlixelGraphic;
  }

  @NotNull
  @Override
  public FlixelDebugWidget<?> createView() {
    image.setScale(1f).setName("preview");
    status.setWrap(true).setName("status");
    FlixelDebugSlider zoom = FlixelDebugUi.slider(0.5, 4.0, () -> image.getScale(), v -> image.setScale((float) v));
    zoom.setStep(0.25).setGrow(1f).setName("zoom");
    return FlixelDebugUi.column(
        info,
        FlixelDebugUi.row(FlixelDebugUi.label("Zoom"), zoom),
        status,
        FlixelDebugUi.scroll(image).setHeight(220f));
  }

  @Override
  public void show(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    token++;
    image.clearPng();
    FlixelTexture texture = textureOf(content);
    if (texture == null) {
      writeInfo(null);
      status.setText("This picture has no texture right now.");
      return;
    }
    textures.refresh();
    writeInfo(texture);
    if (!Flixel.graphics.supportsReadPixels()) {
      status.setText("This graphics backend cannot show a preview of the picture.");
    } else if (thumbnails.requestPreview(token, texture, 0, 0, texture.getWidth(), texture.getHeight())) {
      status.setText("Reading the picture from the GPU...");
    } else {
      status.setText("The picture cannot be read right now. Select it again in a moment.");
    }
  }

  @Override
  public void hide() {
    token++; // A preview still being read is ignored when it arrives.
    image.clearPng();
  }

  private void writeInfo(@Nullable FlixelTexture texture) {
    info.beginSections();
    info.beginSection("Texture", true);
    if (texture != null) {
      info.row("Size", text.setLength(0).concat(texture.getWidth()).concat(" x ").concat(texture.getHeight()), false);
      info.row("Format", texture.getFormat(), false);
      info.row("GPU memory",
          text.setLength(0).concatFloatRounded(texture.getByteSize() / BYTES_PER_MB, 2).concat(" MB"), false);
      int index = indexOf(texture);
      info.row("Sprites showing it", index >= 0 ? textures.getUsers(index) : 0, false);
      info.row("Loaded more than once", index >= 0 && textures.isDuplicate(index), false);
    }
    info.endSections();
  }

  private int indexOf(FlixelTexture texture) {
    for (int i = 0, n = textures.getTextureCount(); i < n; i++) {
      if (textures.getTexture(i) == texture) {
        return i;
      }
    }
    return -1;
  }

  @Nullable
  private static FlixelTexture textureOf(Object content) {
    try {
      return ((FlixelGraphic) content).getTexture();
    } catch (RuntimeException e) {
      return null; // It was unloaded a moment ago.
    }
  }

  /**
   * Returns the GPU memory of the picture's texture, or {@code -1} when it has none right now.
   *
   * @param asset The asset handle.
   * @param content The {@link FlixelGraphic}.
   * @return The size in bytes.
   */
  @Override
  public long getBytes(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    FlixelTexture texture = textureOf(content);
    return texture != null ? texture.getByteSize() : -1L;
  }

  @NotNull
  @Override
  public String getKind() {
    return KIND;
  }
}
