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
import org.flixelgdx.audio.FlixelSound;
import org.flixelgdx.audio.FlixelSoundBuffer;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.flixelgdx.audio.FlixelSoundSource;
import org.flixelgdx.debug.ui.FlixelDebugButton;
import org.flixelgdx.debug.ui.FlixelDebugCheckbox;
import org.flixelgdx.debug.ui.FlixelDebugProgress;
import org.flixelgdx.debug.ui.FlixelDebugPropertyGrid;
import org.flixelgdx.debug.ui.FlixelDebugSlider;
import org.flixelgdx.debug.ui.FlixelDebugUi;
import org.flixelgdx.debug.ui.FlixelDebugWidget;
import org.flixelgdx.util.FlixelString;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Shows a loaded sound file ({@link FlixelSoundSource}): its size and format, with buttons that play it in the game.
 *
 * <p>Its kind is {@value #KIND}. The preview plays on the device the game runs on, through the game's own sound
 * system, so it works with every format the game can play and works the same on desktop, Android, and the web. On a
 * phone, that means the sound comes out of the phone, not the computer running the debugger app.
 *
 * <p>The preview is a {@link FlixelSound} of its own, made the first time the person presses Play and destroyed when
 * the person selects another asset or closes the panel, so it never touches the sounds the game is playing. It plays
 * in a {@linkplain #getGroup() group of its own} that is not under the master group. That way it is heard while the
 * game is paused or has lost focus to the debugger app (which pauses every sound when {@link Flixel#autoPause} is
 * on), but it also skips the master volume and the master group's effects.
 */
public class FlixelDebugSoundViewer implements FlixelDebugAssetViewer {

  /** The kind name of sound files. */
  public static final String KIND = "Sound";

  private static final float MS_PER_SECOND = 1000f;

  private final FlixelDebugPropertyGrid info = new FlixelDebugPropertyGrid();
  private final FlixelDebugProgress progress = new FlixelDebugProgress();
  private final FlixelString text = new FlixelString(32);
  private FlixelSoundSource source;
  private FlixelSound preview;
  private FlixelSoundGroup group;
  private float volume = 1f;

  private boolean looped;

  /** Creates the viewer. */
  public FlixelDebugSoundViewer() {}

  @Override
  public boolean accepts(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    return content instanceof FlixelSoundSource;
  }

  @NotNull
  @Override
  public FlixelDebugWidget<?> createView() {
    progress.setName("time");
    FlixelDebugCheckbox loop = FlixelDebugUi.checkbox("Loop", () -> looped, this::setLooped);
    loop.setName("loop");
    FlixelDebugSlider level = FlixelDebugUi.slider(0.0, 1.0, () -> volume, v -> setVolume((float) v));
    level.setStep(0.05).setGrow(1f).setName("volume");
    return FlixelDebugUi.column(
        info,
        FlixelDebugUi.row(
            new FlixelDebugButton("Play", this::play).setName("play"),
            new FlixelDebugButton("Pause", this::pause).setName("pause"),
            new FlixelDebugButton("Stop", this::stop).setName("stop"),
            loop),
        FlixelDebugUi.row(FlixelDebugUi.label("Volume"), level),
        progress,
        FlixelDebugUi.hint("The sound plays on the device the game runs on."));
  }

  @Override
  public void show(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    destroyPreview();
    source = (FlixelSoundSource) content;
    String path = asset.getPath();
    info.beginSections();
    info.beginSection("Sound", true);
    long bytes = getBytes(asset, content);
    if (bytes >= 0L) {
      info.row("File size", bytes, false);
    }
    int dot = path.lastIndexOf('.');
    info.row("Format", dot >= 0 ? path.substring(dot + 1) : "unknown", false);
    info.endSections();
    updateProgress();
  }

  @Override
  public void hide() {
    destroyPreview();
    source = null;
  }

  @Override
  public void update(float elapsed) {
    updateProgress();
  }

  /**
   * Plays the selected sound from where it was paused, or from the start when it was stopped or has ended. Does
   * nothing when no sound is shown.
   */
  public void play() {
    if (source == null) {
      return;
    }
    if (preview == null) {
      if (group == null || group.isDestroyed()) {
        group = Flixel.sound.createGroup();
        group.setParent(null); // Outside the master group, so pausing the game does not silence the preview.
      }
      preview = source.create(group);
      preview.setVolume(volume);
      preview.setLooped(looped);
    }
    float length = preview.getLength();
    boolean ended = length > 0f && preview.getTime() >= length;
    preview.play(ended, 0f);
  }

  /** Pauses the preview at its current position. */
  public void pause() {
    if (preview != null) {
      preview.pause();
    }
  }

  /** Stops the preview and moves it back to the start. */
  public void stop() {
    if (preview != null) {
      preview.stop();
    }
  }

  /**
   * Sets the volume of the preview, now and for the next one.
   *
   * @param volume A volume from 0 (silent) to 1 (full).
   */
  public void setVolume(float volume) {
    this.volume = volume;
    if (preview != null) {
      preview.setVolume(volume);
    }
  }

  /**
   * Sets whether the preview starts again when it ends, now and for the next one.
   *
   * @param looped {@code true} to loop.
   */
  public void setLooped(boolean looped) {
    this.looped = looped;
    if (preview != null) {
      preview.setLooped(looped);
    }
  }

  private void destroyPreview() {
    if (preview != null) {
      preview.destroy();
      preview = null;
    }
  }

  private void updateProgress() {
    if (preview == null) {
      progress.setValue(0.0);
      progress.setText(source != null ? "Press Play to hear it." : "");
      return;
    }
    float time = preview.getTime();
    float length = preview.getLength();
    progress.setValue(length > 0f ? time / length : 0.0);
    text.setLength(0).concatFloatRounded(time / MS_PER_SECOND, 1).concat(" / ");
    if (length > 0f) {
      text.concatFloatRounded(length / MS_PER_SECOND, 1).concat(" s");
    } else {
      text.concat("? s");
    }
    progress.setText(text);
  }

  /**
   * Returns the size of the sound file as stored in memory, before it is decoded.
   *
   * @param asset The asset handle.
   * @param content The {@link FlixelSoundSource}.
   * @return The size in bytes, or {@code -1} when the file bytes are not in memory.
   */
  @Override
  public long getBytes(@NotNull FlixelAsset<?> asset, @NotNull Object content) {
    Object raw = Flixel.assets.getRaw(asset.getPath());
    return raw instanceof FlixelSoundBuffer buffer ? buffer.data().length : -1L;
  }

  @NotNull
  @Override
  public String getKind() {
    return KIND;
  }

  /**
   * Returns the sound the viewer is playing.
   *
   * @return The preview, or {@code null} before the first press of Play.
   */
  @Nullable
  public FlixelSound getPreview() {
    return preview;
  }

  /**
   * Returns the group the preview plays in, which is not under the master group.
   *
   * @return The group, or {@code null} before the first press of Play.
   */
  @Nullable
  public FlixelSoundGroup getGroup() {
    return group;
  }

  public float getVolume() {
    return volume;
  }

  public boolean isLooped() {
    return looped;
  }
}
