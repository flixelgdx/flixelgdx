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
import org.flixelgdx.FlixelSprite;
import org.flixelgdx.FlixelState;
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.debug.FlixelDebugObjectIds;
import org.flixelgdx.debug.FlixelDebugThumbnails;
import org.flixelgdx.debug.ReadbackTestSupport.FakeTexture;
import org.flixelgdx.debug.ReadbackTestSupport.ReadbackGraphics;
import org.flixelgdx.debug.assets.AssetTestSupport.TestAsset;
import org.flixelgdx.debug.feeds.FlixelDebugTextures;
import org.flixelgdx.debug.remote.FlixelDebugProtocol;
import org.flixelgdx.debug.ui.FlixelDebugImage;
import org.flixelgdx.debug.ui.FlixelDebugPanel;
import org.flixelgdx.debug.ui.FlixelDebugSlider;
import org.flixelgdx.debug.ui.UiTestSupport;
import org.flixelgdx.debug.ui.UiTestSupport.Node;
import org.flixelgdx.graphics.FlixelFrame;
import org.flixelgdx.graphics.FlixelGraphic;
import org.flixelgdx.logging.FlixelDefaultLogger;
import org.flixelgdx.logging.FlixelLogMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.flixelgdx.debug.assets.AssetTestSupport.find;
import static org.flixelgdx.debug.assets.AssetTestSupport.rows;
import static org.flixelgdx.debug.assets.AssetTestSupport.text;
import static org.flixelgdx.testing.FlixelMemoryFiles.asset;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelDebugTextureViewerTest {

  private FlixelAssetManager assets;
  private ReadbackGraphics graphics;
  private FlixelDebugTextureViewer viewer;
  private FlixelDebugPanel panel;

  @BeforeEach
  void setUp() {
    FlixelDefaultLogger log = new FlixelDefaultLogger(FlixelLogMode.SIMPLE);
    log.setConsoleSink(null);
    Flixel.log = log;
    assets = new FlixelAssetManager() {
    };
    Flixel.assets = assets;
    graphics = new ReadbackGraphics();
    Flixel.graphics = graphics;
    Flixel.state = null;
    viewer = new FlixelDebugTextureViewer(new FlixelDebugTextures(new FlixelDebugObjectIds()));
    panel = new FlixelDebugPanel("test", "Test", viewer.createView());
  }

  private FlixelGraphic graphic(FakeTexture texture) {
    FlixelGraphic graphic = new FlixelGraphic(assets, assets.allocateSyntheticKey(), texture);
    assets.register(graphic);
    return graphic;
  }

  private Node tree() {
    return UiTestSupport.tree(panel);
  }

  private FlixelDebugImage image() {
    return (FlixelDebugImage) panel.find("preview");
  }

  @Test
  void itAcceptsGraphicsOnly() {
    FlixelGraphic graphic = graphic(new FakeTexture(4, 4));
    assertTrue(viewer.accepts(graphic, graphic));
    assertFalse(viewer.accepts(graphic, "text"));
    assertEquals(FlixelDebugTextureViewer.KIND, viewer.getKind());
  }

  @Test
  void theSizeIsTheTexturesGpuMemory() {
    FlixelGraphic graphic = graphic(new FakeTexture(1024, 512, 600_000L, "BC7"));
    assertEquals(600_000L, viewer.getBytes(graphic, graphic));
  }

  @Test
  void aGraphicWithoutATextureHasAnUnknownSizeAndSaysSo() {
    FlixelGraphic missing = new FlixelGraphic(assets, asset("missing.png"));
    assertEquals(-1L, viewer.getBytes(missing, missing));
    viewer.show(missing, missing);
    assertEquals("This picture has no texture right now.", text(find(tree(), "status")));
    assertTrue(rows(tree()).isEmpty());
    assertEquals(0, graphics.requests);
  }

  @Test
  void showingAPictureListsItsDetailsAndReadsAPreview() {
    FakeTexture texture = new FakeTexture(64, 32);
    FlixelGraphic graphic = graphic(texture);

    viewer.show(graphic, graphic);

    Map<String, Object> rows = rows(tree());
    assertEquals("64 x 32", rows.get("Size"));
    assertEquals("RGBA8", rows.get("Format"));
    assertEquals("0.01 MB", rows.get("GPU memory"));
    assertEquals(0, rows.get("Sprites showing it"));
    assertEquals(false, rows.get("Loaded more than once"));
    assertEquals(1, graphics.requests);
    assertSame(texture, graphics.lastTexture);
    assertEquals(64, graphics.lastWidth);
    assertEquals(32, graphics.lastHeight);
    assertEquals("Reading the picture from the GPU...", text(find(tree(), "status")));

    graphics.answer(0);

    assertTrue(image().hasPng());
    assertEquals("64 x 32 preview", text(find(tree(), "status")));
  }

  @Test
  void theSpriteCountComesFromTheTextureFeed() {
    FakeTexture texture = new FakeTexture(16, 16);
    FlixelGraphic graphic = graphic(texture);
    FlixelState state = new FlixelState() {
    };
    state.add(sprite(texture));
    state.add(sprite(texture));
    Flixel.state = state;
    viewer.show(graphic, graphic);
    assertEquals(2, rows(tree()).get("Sprites showing it"));
  }

  @Test
  void aPreviewThatArrivesAfterHideIsIgnored() {
    FlixelGraphic graphic = graphic(new FakeTexture(8, 8));
    viewer.show(graphic, graphic);
    viewer.hide();
    graphics.answer(0);
    assertFalse(image().hasPng());
    assertEquals("Reading the picture from the GPU...", text(find(tree(), "status")));
  }

  @Test
  void aBackendThatCannotReadPixelsShowsNoPreview() {
    graphics.supported = false;
    FlixelGraphic graphic = graphic(new FakeTexture(8, 8));
    viewer.show(graphic, graphic);
    assertEquals(0, graphics.requests);
    assertEquals("This graphics backend cannot show a preview of the picture.", text(find(tree(), "status")));
  }

  @Test
  void tooManyUnansweredReadsAskThePersonToTryAgain() {
    FlixelGraphic graphic = graphic(new FakeTexture(8, 8));
    for (int i = 0; i < FlixelDebugThumbnails.MAX_PENDING; i++) {
      viewer.show(graphic, graphic);
    }
    viewer.show(graphic, graphic);
    assertEquals(FlixelDebugThumbnails.MAX_PENDING, graphics.requests);
    assertEquals("The picture cannot be read right now. Select it again in a moment.",
        text(find(tree(), "status")));
  }

  @Test
  void theZoomSliderScalesThePreview() {
    FlixelDebugSlider zoom = (FlixelDebugSlider) panel.find("zoom");
    assertNotNull(zoom);
    UiTestSupport.event(panel, zoom, FlixelDebugProtocol.EVENT_CHANGE, 2.0);
    assertEquals(2f, image().getScale());
  }

  @Test
  void aGraphicThatIsNotAPictureIsNotAccepted() {
    TestAsset<String> asset = new TestAsset<>("a.txt", "a");
    assertFalse(viewer.accepts(asset, asset.get()));
  }

  private static FlixelSprite sprite(FakeTexture texture) {
    FlixelSprite sprite = new FlixelSprite();
    sprite.setRegion(new FlixelFrame(texture));
    return sprite;
  }
}
