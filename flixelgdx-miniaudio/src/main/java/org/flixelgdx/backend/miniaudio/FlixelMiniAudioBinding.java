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

/**
 * The calls the miniaudio backend makes into the native flixelgdx miniaudio library.
 *
 * <p>The native library exposes one plain C API (declared in {@code flixel_miniaudio.h}). How Java
 * reaches it differs per platform, so the backend talks to this interface and each platform
 * installs the binding that suits it: desktop calls the C functions directly through Java's foreign
 * function API, while Android uses {@link FlixelMiniAudioJni}, because Android's runtime has no
 * foreign function API. Think of it like a power adapter: the socket in the wall (the C library) is
 * the same, and each country (platform) plugs in with its own adapter.
 *
 * <p>Every handle is a native pointer stored in a {@code long}, and {@code 0} means "no object".
 * Every method must be called from one thread; the framework only ever calls audio from the main
 * thread.
 *
 * <p>Platform launchers pass their binding to {@link FlixelMiniAudioFactory#create(FlixelMiniAudioBinding)}:
 * <pre>{@code
 * FlixelDefaultSoundManager.defaultFactory = FlixelMiniAudioFactory.create(new FlixelMiniAudioJni());
 * }</pre>
 */
public interface FlixelMiniAudioBinding {

  /**
   * Loads the native library so the other methods can be called.
   *
   * <p>{@link FlixelMiniAudioFactory#create(FlixelMiniAudioBinding)} calls this once, before any other
   * method. If it throws, audio falls back to silent mode instead of crashing.
   *
   * @throws Exception If the library cannot be found or loaded.
   */
  void load() throws Exception;

  /**
   * Initializes the audio engine on the default output device.
   *
   * @return The engine handle, or {@code 0} on failure.
   */
  long engineInit();

  /**
   * Shuts the engine down and frees it.
   *
   * @param engine The engine handle.
   */
  void engineUninit(long engine);

  /**
   * Sets the engine's output volume.
   *
   * @param engine The engine handle.
   * @param volume The volume, where {@code 1} is unchanged.
   */
  void engineSetVolume(long engine, float volume);

  /**
   * Routes a node's output into another node, or into the output device.
   *
   * <p>Sound and group handles are nodes, so this moves a sound into another group or a group under
   * another parent. Whatever the node was routed into before is replaced. It is safe to call while
   * audio is playing.
   *
   * @param engine The engine handle.
   * @param node The node whose output moves.
   * @param target The node to route into, or {@code 0} for the output device.
   * @return {@code true} on success.
   */
  boolean nodeAttach(long engine, long node, long target);

  /**
   * Routes one output bus of a node with several outputs, such as a splitter.
   *
   * @param engine The engine handle.
   * @param node The node whose output moves.
   * @param outputBus Which of the node's outputs, starting at 0.
   * @param target The node to route into, or {@code 0} for the output device.
   * @return {@code true} on success.
   */
  boolean nodeAttachBus(long engine, long node, int outputBus, long target);

  /**
   * Sets the volume of one output bus of a node.
   *
   * @param node The node.
   * @param outputBus Which of the node's outputs, starting at 0.
   * @param volume The volume, where {@code 1} is unchanged.
   */
  void nodeSetOutputVolume(long node, int outputBus, float volume);

  /**
   * Creates a splitter, which copies its one input to every output. Sends use one.
   *
   * @param engine The engine handle.
   * @param outputs How many outputs, from 1 to 254.
   * @return The splitter handle, or {@code 0} on failure.
   */
  long splitterInit(long engine, int outputs);

  /**
   * Frees a splitter, detaching it from everything.
   *
   * @param splitter The splitter handle.
   */
  void splitterUninit(long splitter);

  /**
   * Creates an effect node. Route audio through it with {@link #nodeAttach(long, long, long)}.
   *
   * @param engine The engine handle.
   * @param type The effect type, such as {@code FMA_EFFECT_BIQUAD} in {@code flixel_miniaudio.h}.
   * @param size Sizes the effect's buffers: the longest delay in seconds for a delay, the FFT size for
   *     an analyzer. Other effects ignore it.
   * @return The effect handle, or {@code 0} if the type is unknown or creation failed.
   */
  long effectInit(long engine, int type, float size);

  /**
   * Frees an effect node, detaching it from wherever it was routed.
   *
   * @param effect The effect handle.
   */
  void effectUninit(long effect);

  /**
   * Sets one parameter of an effect. The audio thread picks it up at the start of its next block.
   *
   * @param effect The effect handle.
   * @param index The parameter, such as {@code FMA_PARAM_MIX} in {@code flixel_miniaudio.h}.
   * @param value The new value.
   */
  void effectSetParam(long effect, int index, float value);

  /**
   * Writes an analyzer's latest samples, mixed to mono, oldest first.
   *
   * @param effect An analyzer effect handle.
   * @param out Where to write, each value from -1 to 1.
   * @param count How many values to write, at most {@code out.length}.
   * @return How many values were written; {@code 0} if the handle is not an analyzer.
   */
  int analyzerGetWaveform(long effect, float[] out, int count);

  /**
   * Writes an analyzer's frequency levels, each from 0 to 1.
   *
   * @param effect An analyzer effect handle.
   * @param out Where to write. Index 0 is the lowest frequency.
   * @param count How many values to write, at most {@code out.length}.
   * @param smoothing How much to smooth over time, from 0 to just under 1.
   * @return How many values were written; {@code 0} if the handle is not an analyzer.
   */
  int analyzerGetFrequencies(long effect, float[] out, int count, float smoothing);

  /**
   * Returns the loudest of an analyzer's latest samples.
   *
   * @param effect An analyzer effect handle.
   * @return The peak, from 0; {@code 0} if the handle is not an analyzer.
   */
  float analyzerGetPeak(long effect);

  /**
   * Creates a sound group.
   *
   * @param engine The engine handle.
   * @param parent The group the new one plays through, or {@code 0} for the output device.
   * @return The group handle, or {@code 0} on failure.
   */
  long groupInit(long engine, long parent);

  /**
   * Frees a group.
   *
   * @param group The group handle.
   */
  void groupUninit(long group);

  /**
   * Stops a group, which silences every sound routed through it.
   *
   * @param group The group handle.
   */
  void groupStop(long group);

  /**
   * Starts a group again after {@link #groupStop(long)}.
   *
   * @param group The group handle.
   */
  void groupStart(long group);

  /**
   * Returns a group's volume.
   *
   * @param group The group handle.
   * @return The volume, or {@code 0} for a {@code 0} handle.
   */
  float groupGetVolume(long group);

  /**
   * Sets a group's volume.
   *
   * @param group The group handle.
   * @param volume The volume, where {@code 1} is unchanged.
   */
  void groupSetVolume(long group, float volume);

  /**
   * Decodes encoded audio (WAV, MP3, FLAC, or Ogg Vorbis) into a new sound.
   *
   * <p>The bytes are copied, so the array may be reused as soon as this returns.
   *
   * @param engine The engine handle.
   * @param data The encoded audio bytes.
   * @param length How many bytes of {@code data} to use.
   * @param group The group to play through, or {@code 0} for none.
   * @return The sound handle, or {@code 0} if the audio could not be decoded.
   */
  long soundLoad(long engine, byte[] data, int length, long group);

  /**
   * Frees a sound.
   *
   * @param sound The sound handle.
   */
  void soundUninit(long sound);

  /**
   * Starts or resumes a sound from its cursor.
   *
   * @param sound The sound handle.
   */
  void soundStart(long sound);

  /**
   * Stops a sound, keeping its cursor where it is.
   *
   * @param sound The sound handle.
   */
  void soundStop(long sound);

  /**
   * Tells whether a sound is playing.
   *
   * @param sound The sound handle.
   * @return {@code true} while the sound plays.
   */
  boolean soundIsPlaying(long sound);

  /**
   * Tells whether a sound's cursor reached its end.
   *
   * @param sound The sound handle.
   * @return {@code true} at the end, and for a {@code 0} handle.
   */
  boolean soundIsAtEnd(long sound);

  /**
   * Returns a sound's volume.
   *
   * @param sound The sound handle.
   * @return The volume.
   */
  float soundGetVolume(long sound);

  /**
   * Sets a sound's volume.
   *
   * @param sound The sound handle.
   * @param volume The volume, where {@code 1} is unchanged.
   */
  void soundSetVolume(long sound, float volume);

  /**
   * Sets a sound's pitch.
   *
   * @param sound The sound handle.
   * @param pitch The pitch multiplier, where {@code 1} is unchanged.
   */
  void soundSetPitch(long sound, float pitch);

  /**
   * Sets a sound's stereo pan.
   *
   * @param sound The sound handle.
   * @param pan The pan, from {@code -1} (left) to {@code 1} (right).
   */
  void soundSetPan(long sound, float pan);

  /**
   * Returns a sound's playback position.
   *
   * @param sound The sound handle.
   * @return The position in seconds.
   */
  float soundGetCursor(long sound);

  /**
   * Moves a sound's playback position.
   *
   * @param sound The sound handle.
   * @param seconds The new position in seconds.
   */
  void soundSeek(long sound, float seconds);

  /**
   * Returns a sound's length.
   *
   * @param sound The sound handle.
   * @return The length in seconds.
   */
  float soundGetLength(long sound);

  /**
   * Tells whether a sound loops.
   *
   * @param sound The sound handle.
   * @return {@code true} if the sound loops.
   */
  boolean soundIsLooping(long sound);

  /**
   * Turns looping on or off.
   *
   * @param sound The sound handle.
   * @param looping {@code true} to loop.
   */
  void soundSetLooping(long sound, boolean looping);

  /**
   * Sets a sound's position for spatial audio.
   *
   * @param sound The sound handle.
   * @param x The x position.
   * @param y The y position.
   * @param z The z position.
   */
  void soundSetPosition(long sound, float x, float y, float z);
}
