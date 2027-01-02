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
import org.flixelgdx.asset.FlixelAssetManager;
import org.flixelgdx.audio.FlixelDefaultSoundManager;
import org.flixelgdx.audio.FlixelNoopSoundFactory;
import org.flixelgdx.audio.FlixelSound;
import org.flixelgdx.audio.FlixelSoundBuffer;
import org.flixelgdx.audio.FlixelSoundFactory;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.flixelgdx.audio.FlixelSoundSource;
import org.flixelgdx.debug.assets.AssetTestSupport.TestAsset;
import org.flixelgdx.debug.remote.FlixelDebugProtocol;
import org.flixelgdx.debug.ui.FlixelDebugPanel;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.flixelgdx.debug.ui.UiTestSupport;
import org.flixelgdx.debug.ui.UiTestSupport.Node;
import org.flixelgdx.logging.FlixelDefaultLogger;
import org.flixelgdx.logging.FlixelLogMode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelDebugSoundViewerTest {

  private FlixelDefaultSoundManager sound;
  private FlixelDebugSoundViewer viewer;
  private FlixelAsset<FlixelSoundSource> beep;
  private FlixelDebugPanel panel;
  private TestFactory factory;

  @BeforeEach
  void setUp() {
    FlixelDefaultLogger log = new FlixelDefaultLogger(FlixelLogMode.SIMPLE);
    log.setConsoleSink(null);
    Flixel.log = log;
    FlixelAssetManager assets = new FlixelAssetManager() {
    };
    assets.setFileResolver(file -> Flixel.files.absolute("/sounds/" + file.getPath()));
    Flixel.assets = assets;
    factory = new TestFactory();
    sound = new FlixelDefaultSoundManager(factory);
    Flixel.sound = sound;
    Flixel.files.absolute("/sounds/beep.wav").writeBytes(new byte[] { 1, 2, 3, 4, 5 });
    assets.queue(asset("beep.wav"));
    assets.finishLoading();
    beep = assets.get(asset("beep.wav"));
    viewer = new FlixelDebugSoundViewer();
    FlixelDebugWidget<?> view = viewer.createView();
    panel = new FlixelDebugPanel("test", "Test", view);
  }

  private Node tree() {
    return UiTestSupport.tree(panel);
  }

  private TestSound preview() {
    return (TestSound) viewer.getPreview();
  }

  @Test
  void itAcceptsSoundSourcesOnly() {
    assertTrue(viewer.accepts(beep, beep.get()));
    assertFalse(viewer.accepts(beep, "text"));
    assertEquals(FlixelDebugSoundViewer.KIND, viewer.getKind());
  }

  @Test
  void theSizeIsTheFileSizeInMemory() {
    assertEquals(5L, viewer.getBytes(beep, beep.get()));
    assertEquals(-1L, viewer.getBytes(new TestAsset<>("never-loaded.wav", "x"), "x"));
  }

  @Test
  void showingASoundListsItsSizeAndFormatAndWaitsForPlay() {
    viewer.show(beep, beep.get());
    Node root = tree();
    Map<String, Object> rows = rows(root);
    assertEquals(5L, rows.get("File size"));
    assertEquals("wav", rows.get("Format"));
    assertEquals("Press Play to hear it.", text(find(root, "time")));
    assertNull(viewer.getPreview(), "nothing is made before Play");
  }

  @Test
  void aPathWithoutAnExtensionHasAnUnknownFormat() {
    viewer.show(new TestAsset<>("beep", beep.get()), beep.get());
    assertEquals("unknown", rows(tree()).get("Format"));
  }

  @Test
  void playMakesAPreviewInAGroupOutsideTheMasterGroup() {
    viewer.show(beep, beep.get());
    viewer.play();
    FlixelSound preview = viewer.getPreview();
    assertNotNull(preview);
    assertTrue(preview.isPlaying());
    FlixelSoundGroup group = viewer.getGroup();
    assertNotNull(group);
    assertSame(group, preview.getGroup());
    assertNull(group.getParent());
    sound.pause();
    assertFalse(group.isPausedInTree(), "pausing the game's sound does not silence the preview");
  }

  @Test
  void thePlayButtonPlaysTheSound() {
    viewer.show(beep, beep.get());
    UiTestSupport.event(panel, panel.find("play"), FlixelDebugProtocol.EVENT_CLICK);
    assertTrue(viewer.getPreview().isPlaying());
    UiTestSupport.event(panel, panel.find("pause"), FlixelDebugProtocol.EVENT_CLICK);
    assertFalse(viewer.getPreview().isPlaying());
    UiTestSupport.event(panel, panel.find("stop"), FlixelDebugProtocol.EVENT_CLICK);
    assertEquals(0f, viewer.getPreview().getTime());
  }

  @Test
  void volumeAndLoopApplyBeforeAndAfterThePreviewExists() {
    viewer.setVolume(0.25f);
    viewer.setLooped(true);
    viewer.show(beep, beep.get());
    viewer.play();
    assertEquals(0.25f, viewer.getPreview().getVolume());
    assertTrue(viewer.getPreview().isLooped());
    viewer.setVolume(0.75f);
    viewer.setLooped(false);
    assertEquals(0.75f, viewer.getPreview().getVolume());
    assertFalse(viewer.getPreview().isLooped());
    assertEquals(0.75f, viewer.getVolume());
    assertFalse(viewer.isLooped());
  }

  @Test
  void playResumesWhereThePreviewWasPaused() {
    viewer.show(beep, beep.get());
    viewer.play();
    preview().setTime(800f);
    viewer.pause();
    assertFalse(preview().isPlaying());
    viewer.play();
    assertTrue(preview().isPlaying());
    assertEquals(800f, preview().getTime());
  }

  @Test
  void playStartsOverOnceThePreviewHasEnded() {
    factory.length = 2000f;
    viewer.show(beep, beep.get());
    viewer.play();
    preview().setTime(2000f);
    preview().pause();
    viewer.play();
    assertEquals(0f, preview().getTime());
    assertTrue(preview().isPlaying());
  }

  @Test
  void stopRewindsThePreview() {
    viewer.show(beep, beep.get());
    viewer.play();
    preview().setTime(400f);
    viewer.stop();
    assertFalse(preview().isPlaying());
    assertEquals(0f, preview().getTime());
  }

  @Test
  void theProgressShowsTheTimeAndLength() {
    factory.length = 2000f;
    viewer.show(beep, beep.get());
    viewer.play();
    preview().setTime(1500f);
    viewer.update(0.016f);
    Node time = find(tree(), "time");
    assertEquals("1.5 / 2.0 s", text(time));
    assertEquals(0.75, (double) time.props().get(FlixelDebugProtocol.PROP_VALUE), 1e-6);
  }

  @Test
  void anUnknownLengthShowsAQuestionMark() {
    viewer.show(beep, beep.get());
    viewer.play();
    preview().setTime(1000f);
    viewer.update(0.016f);
    assertEquals("1.0 / ? s", text(find(tree(), "time")));
  }

  @Test
  void hidingDestroysThePreviewAndForgetsTheSound() {
    viewer.show(beep, beep.get());
    viewer.play();
    TestSound preview = preview();
    viewer.hide();
    assertTrue(preview.disposed);
    assertNull(viewer.getPreview());
    viewer.play();
    assertNull(viewer.getPreview(), "with nothing shown, Play does nothing");
    viewer.pause();
    viewer.stop();
    viewer.update(0.016f);
    assertEquals("", text(find(tree(), "time")));
  }

  @Test
  void showingAnotherSoundDestroysThePreviousPreview() {
    viewer.show(beep, beep.get());
    viewer.play();
    TestSound first = preview();
    viewer.show(beep, beep.get());
    assertTrue(first.disposed);
    assertNull(viewer.getPreview());
  }

  @Test
  void theGroupIsReusedAndMadeAgainAfterItIsDestroyed() {
    viewer.show(beep, beep.get());
    viewer.play();
    FlixelSoundGroup group = viewer.getGroup();
    viewer.show(beep, beep.get());
    viewer.play();
    assertSame(group, viewer.getGroup());
    group.destroy();
    viewer.show(beep, beep.get());
    viewer.play();
    assertNotSame(group, viewer.getGroup());
    assertNull(viewer.getGroup().getParent());
  }

  private static final class TestFactory implements FlixelSoundFactory {

    float length;

    @NotNull
    @Override
    public FlixelSound createSound(@NotNull FlixelSoundBuffer buffer, @Nullable FlixelSoundGroup group) {
      return new TestSound(group, length);
    }

    @NotNull
    @Override
    public FlixelSoundGroup createGroup(@Nullable FlixelSoundGroup parent) {
      return FlixelNoopSoundFactory.INSTANCE.createGroup(parent);
    }

    @Override
    public void destroyEngine() {}
  }

  private static final class TestSound extends FlixelSound {

    private final float length;
    private float volume = 1f;
    private float pitch = 1f;
    private float pan;
    private float time;

    private boolean looped;
    private boolean playing;
    private boolean disposed;

    TestSound(@Nullable FlixelSoundGroup group, float length) {
      super(group);
      this.length = length;
    }

    @Override
    public float getVolume() {
      return volume;
    }

    @NotNull
    @Override
    public FlixelSound setVolume(float volume) {
      this.volume = volume;
      return this;
    }

    @Override
    public float getPitch() {
      return pitch;
    }

    @NotNull
    @Override
    public FlixelSound setPitch(float pitch) {
      this.pitch = pitch;
      return this;
    }

    @Override
    public float getPan() {
      return pan;
    }

    @NotNull
    @Override
    public FlixelSound setPan(float pan) {
      this.pan = pan;
      return this;
    }

    @Override
    public float getTime() {
      return time;
    }

    @NotNull
    @Override
    public FlixelSound setTime(float timeMs) {
      time = timeMs;
      return this;
    }

    @Override
    public float getLength() {
      return length;
    }

    @Override
    public boolean isLooped() {
      return looped;
    }

    @NotNull
    @Override
    public FlixelSound setLooped(boolean looped) {
      this.looped = looped;
      return this;
    }

    @Override
    public boolean isPlaying() {
      return playing;
    }

    @NotNull
    @Override
    public FlixelSound pause() {
      playing = false;
      return this;
    }

    @NotNull
    @Override
    public FlixelSound resume() {
      playing = true;
      return this;
    }

    @Override
    protected boolean isEnd() {
      return !playing;
    }

    @Override
    protected void applyPosition(float x, float y, float z) {}

    @Override
    protected void disposeAudio() {
      disposed = true;
    }
  }
}
