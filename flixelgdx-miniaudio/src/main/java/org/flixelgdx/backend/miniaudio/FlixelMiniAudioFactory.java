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
package org.flixelgdx.backend.miniaudio;

import org.flixelgdx.Flixel;
import org.flixelgdx.audio.FlixelNoopSoundFactory;
import org.flixelgdx.audio.FlixelSound;
import org.flixelgdx.audio.FlixelSoundBuffer;
import org.flixelgdx.audio.FlixelSoundFactory;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.flixelgdx.logging.FlixelLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The miniaudio audio backend used on desktop and Android: creates miniaudio-backed sounds and
 * groups.
 *
 * <p>Install it with {@link #create(FlixelMiniAudioBinding)}, passing the platform's
 * {@link FlixelMiniAudioBinding}. That loads the native library and initializes the engine. If the
 * library cannot be loaded, {@code create(...)} returns the silent {@link FlixelNoopSoundFactory}
 * instead, so a missing or incompatible native never crashes the game; it just plays no sound.
 *
 * <p>Sounds are created from in-memory {@link FlixelSoundBuffer}s (the encoded file bytes read
 * through the file seam), which miniaudio decodes internally. This keeps audio working the same
 * from a folder, a packaged JAR, or any other file root.
 */
public class FlixelMiniAudioFactory implements FlixelSoundFactory {

  private static final FlixelLogger LOG = Flixel.log.tagged("Audio/MiniAudio");

  /** Native miniaudio engine handle. */
  private final long engine;

  @NotNull
  private final FlixelMiniAudioBinding binding;

  private FlixelMiniAudioFactory(@NotNull FlixelMiniAudioBinding binding, long engine) {
    this.binding = binding;
    this.engine = engine;
  }

  /**
   * Loads the native library through {@code binding}, initializes the engine, and returns the
   * factory.
   *
   * @param binding How this platform calls the native library.
   * @return A miniaudio factory, or the silent {@link FlixelNoopSoundFactory} when the native
   *     library or engine could not be brought up.
   */
  @NotNull
  public static FlixelSoundFactory create(@NotNull FlixelMiniAudioBinding binding) {
    try {
      binding.load();
    } catch (Exception | LinkageError e) {
      // A missing or incompatible binary surfaces as UnsatisfiedLinkError, which is not an
      // Exception, so linkage errors are caught too to keep the silent-audio fallback working.
      LOG.error("Could not load the miniaudio native library; audio is disabled.", e);
      return FlixelNoopSoundFactory.INSTANCE;
    }
    long engine = binding.engineInit();
    if (engine == 0L) {
      LOG.warn("miniaudio engine failed to initialize; audio is disabled.");
      return FlixelNoopSoundFactory.INSTANCE;
    }
    return new FlixelMiniAudioFactory(binding, engine);
  }

  @NotNull
  @Override
  public FlixelSound createSound(@NotNull FlixelSoundBuffer buffer, @Nullable FlixelSoundGroup group) {
    FlixelMiniAudioGroup miniGroup = group instanceof FlixelMiniAudioGroup g ? g : null;
    long groupHandle = miniGroup != null ? miniGroup.getHandle() : 0L;
    byte[] data = buffer.data();
    long handle = binding.soundLoad(engine, data, data.length, groupHandle);
    if (handle == 0L) {
      LOG.warn("Could not decode audio '{}'.", buffer.path());
    }
    return new FlixelMiniAudioSound(binding, handle, miniGroup);
  }

  @NotNull
  @Override
  public FlixelSoundGroup createGroup() {
    return new FlixelMiniAudioGroup(binding, binding.groupInit(engine));
  }

  @Override
  public void setMasterVolume(float volume) {
    binding.engineSetVolume(engine, volume);
  }

  @Override
  public void destroyEngine() {
    binding.engineUninit(engine);
  }

  /**
   * Returns the native engine handle, for platform code that calls the binding directly.
   *
   * @return The {@code ma_engine} pointer.
   */
  public long getEngine() {
    return engine;
  }

  /**
   * Returns the binding this factory calls the native library through.
   *
   * @return The binding passed to {@link #create(FlixelMiniAudioBinding)}.
   */
  @NotNull
  public FlixelMiniAudioBinding getBinding() {
    return binding;
  }
}
