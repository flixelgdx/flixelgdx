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
 * The {@link FlixelMiniAudioBinding} that reaches the native library through JNI.
 *
 * <p>This is the binding for platforms without Java's foreign function API, which today means
 * Android. Every method forwards to a {@code native} method that the JNI shim
 * ({@code flixel_miniaudio_jni.c}) implements by calling the matching function of the plain C API.
 * Desktop does not use this class; it calls the C API through the foreign function API instead.
 *
 * <p>{@link #load()} calls {@code System.loadLibrary("flixel_miniaudio")}, which finds the library
 * an Android app packages under {@code jniLibs}. Override it to load the library from somewhere
 * else:
 * <pre>{@code
 * FlixelDefaultSoundManager.defaultFactory = FlixelMiniAudioFactory.create(new FlixelMiniAudioJni());
 * }</pre>
 */
public class FlixelMiniAudioJni implements FlixelMiniAudioBinding {

  /** Loads the library with {@code System.loadLibrary("flixel_miniaudio")}. */
  @Override
  public void load() {
    System.loadLibrary("flixel_miniaudio");
  }

  @Override
  public long engineInit() {
    return nEngineInit();
  }

  @Override
  public void engineUninit(long engine) {
    nEngineUninit(engine);
  }

  @Override
  public void engineSetVolume(long engine, float volume) {
    nEngineSetVolume(engine, volume);
  }

  @Override
  public boolean nodeAttach(long engine, long node, long target) {
    return nNodeAttach(engine, node, target);
  }

  @Override
  public boolean nodeAttachBus(long engine, long node, int outputBus, long target) {
    return nNodeAttachBus(engine, node, outputBus, target);
  }

  @Override
  public void nodeSetOutputVolume(long node, int outputBus, float volume) {
    nNodeSetOutputVolume(node, outputBus, volume);
  }

  @Override
  public long splitterInit(long engine, int outputs) {
    return nSplitterInit(engine, outputs);
  }

  @Override
  public void splitterUninit(long splitter) {
    nSplitterUninit(splitter);
  }

  @Override
  public long effectInit(long engine, int type, float size) {
    return nEffectInit(engine, type, size);
  }

  @Override
  public void effectUninit(long effect) {
    nEffectUninit(effect);
  }

  @Override
  public void effectSetParam(long effect, int index, float value) {
    nEffectSetParam(effect, index, value);
  }

  @Override
  public int analyzerGetWaveform(long effect, float[] out, int count) {
    return nAnalyzerGetWaveform(effect, out, count);
  }

  @Override
  public int analyzerGetFrequencies(long effect, float[] out, int count, float smoothing) {
    return nAnalyzerGetFrequencies(effect, out, count, smoothing);
  }

  @Override
  public float analyzerGetPeak(long effect) {
    return nAnalyzerGetPeak(effect);
  }

  @Override
  public long groupInit(long engine, long parent) {
    return nGroupInit(engine, parent);
  }

  @Override
  public void groupUninit(long group) {
    nGroupUninit(group);
  }

  @Override
  public void groupStop(long group) {
    nGroupStop(group);
  }

  @Override
  public void groupStart(long group) {
    nGroupStart(group);
  }

  @Override
  public float groupGetVolume(long group) {
    return nGroupGetVolume(group);
  }

  @Override
  public void groupSetVolume(long group, float volume) {
    nGroupSetVolume(group, volume);
  }

  @Override
  public long soundLoad(long engine, byte[] data, int length, long group) {
    return nSoundLoad(engine, data, length, group);
  }

  @Override
  public void soundUninit(long sound) {
    nSoundUninit(sound);
  }

  @Override
  public void soundStart(long sound) {
    nSoundStart(sound);
  }

  @Override
  public void soundStop(long sound) {
    nSoundStop(sound);
  }

  @Override
  public boolean soundIsPlaying(long sound) {
    return nSoundIsPlaying(sound);
  }

  @Override
  public boolean soundIsAtEnd(long sound) {
    return nSoundIsAtEnd(sound);
  }

  @Override
  public float soundGetVolume(long sound) {
    return nSoundGetVolume(sound);
  }

  @Override
  public void soundSetVolume(long sound, float volume) {
    nSoundSetVolume(sound, volume);
  }

  @Override
  public void soundSetPitch(long sound, float pitch) {
    nSoundSetPitch(sound, pitch);
  }

  @Override
  public void soundSetPan(long sound, float pan) {
    nSoundSetPan(sound, pan);
  }

  @Override
  public float soundGetCursor(long sound) {
    return nSoundGetCursor(sound);
  }

  @Override
  public void soundSeek(long sound, float seconds) {
    nSoundSeek(sound, seconds);
  }

  @Override
  public float soundGetLength(long sound) {
    return nSoundGetLength(sound);
  }

  @Override
  public boolean soundIsLooping(long sound) {
    return nSoundIsLooping(sound);
  }

  @Override
  public void soundSetLooping(long sound, boolean looping) {
    nSoundSetLooping(sound, looping);
  }

  @Override
  public void soundSetPosition(long sound, float x, float y, float z) {
    nSoundSetPosition(sound, x, y, z);
  }

  private static native long nEngineInit();

  private static native void nEngineUninit(long engine);

  private static native void nEngineSetVolume(long engine, float volume);

  private static native boolean nNodeAttach(long engine, long node, long target);

  private static native boolean nNodeAttachBus(long engine, long node, int outputBus, long target);

  private static native void nNodeSetOutputVolume(long node, int outputBus, float volume);

  private static native long nSplitterInit(long engine, int outputs);

  private static native void nSplitterUninit(long splitter);

  private static native long nEffectInit(long engine, int type, float size);

  private static native void nEffectUninit(long effect);

  private static native void nEffectSetParam(long effect, int index, float value);

  private static native int nAnalyzerGetWaveform(long effect, float[] out, int count);

  private static native int nAnalyzerGetFrequencies(long effect, float[] out, int count, float smoothing);

  private static native float nAnalyzerGetPeak(long effect);

  private static native long nGroupInit(long engine, long parent);

  private static native void nGroupUninit(long group);

  private static native void nGroupStop(long group);

  private static native void nGroupStart(long group);

  private static native float nGroupGetVolume(long group);

  private static native void nGroupSetVolume(long group, float volume);

  private static native long nSoundLoad(long engine, byte[] data, int length, long group);

  private static native void nSoundUninit(long sound);

  private static native void nSoundStart(long sound);

  private static native void nSoundStop(long sound);

  private static native boolean nSoundIsPlaying(long sound);

  private static native boolean nSoundIsAtEnd(long sound);

  private static native float nSoundGetVolume(long sound);

  private static native void nSoundSetVolume(long sound, float volume);

  private static native void nSoundSetPitch(long sound, float pitch);

  private static native void nSoundSetPan(long sound, float pan);

  private static native float nSoundGetCursor(long sound);

  private static native void nSoundSeek(long sound, float seconds);

  private static native float nSoundGetLength(long sound);

  private static native boolean nSoundIsLooping(long sound);

  private static native void nSoundSetLooping(long sound, boolean looping);

  private static native void nSoundSetPosition(long sound, float x, float y, float z);
}
