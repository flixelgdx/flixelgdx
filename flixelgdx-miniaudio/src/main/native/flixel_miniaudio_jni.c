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

/*
 * The JNI shim over the plain C API in flixel_miniaudio.h, used on platforms without Java's
 * foreign function API (Android). Each function here only forwards to its fma_ counterpart; the
 * Java side is org.flixelgdx.backend.miniaudio.FlixelMiniAudioJni. Desktop calls the C API
 * directly through the foreign function API, so it never compiles this file.
 */
#include <jni.h>

#include "flixel_miniaudio.h"

#define FMA_JNI(name) Java_org_flixelgdx_backend_miniaudio_FlixelMiniAudioJni_##name

JNIEXPORT jlong JNICALL FMA_JNI(nEngineInit)(JNIEnv* env, jclass clazz) {
  (void) env;
  (void) clazz;
  return (jlong) fma_engine_init();
}

JNIEXPORT void JNICALL FMA_JNI(nEngineUninit)(JNIEnv* env, jclass clazz, jlong engine) {
  (void) env;
  (void) clazz;
  fma_engine_uninit(engine);
}

JNIEXPORT void JNICALL FMA_JNI(nEngineSetVolume)(JNIEnv* env, jclass clazz, jlong engine, jfloat volume) {
  (void) env;
  (void) clazz;
  fma_engine_set_volume(engine, volume);
}

JNIEXPORT jboolean JNICALL FMA_JNI(nNodeAttach)(JNIEnv* env, jclass clazz, jlong engine, jlong node, jlong target) {
  (void) env;
  (void) clazz;
  return fma_node_attach(engine, node, target) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL FMA_JNI(nNodeAttachBus)(JNIEnv* env, jclass clazz, jlong engine, jlong node, jint outputBus, jlong target) {
  (void) env;
  (void) clazz;
  return fma_node_attach_bus(engine, node, outputBus, target) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL FMA_JNI(nNodeSetOutputVolume)(JNIEnv* env, jclass clazz, jlong node, jint outputBus, jfloat volume) {
  (void) env;
  (void) clazz;
  fma_node_set_output_volume(node, outputBus, volume);
}

JNIEXPORT jlong JNICALL FMA_JNI(nSplitterInit)(JNIEnv* env, jclass clazz, jlong engine, jint outputs) {
  (void) env;
  (void) clazz;
  return (jlong) fma_splitter_init(engine, outputs);
}

JNIEXPORT void JNICALL FMA_JNI(nSplitterUninit)(JNIEnv* env, jclass clazz, jlong splitter) {
  (void) env;
  (void) clazz;
  fma_splitter_uninit(splitter);
}

JNIEXPORT jlong JNICALL FMA_JNI(nEffectInit)(JNIEnv* env, jclass clazz, jlong engine, jint type, jfloat size) {
  (void) env;
  (void) clazz;
  return (jlong) fma_effect_init(engine, type, size);
}

JNIEXPORT jint JNICALL FMA_JNI(nAnalyzerGetWaveform)(JNIEnv* env, jclass clazz, jlong effect, jfloatArray out, jint count) {
  (void) clazz;
  if (out == NULL || count > (*env)->GetArrayLength(env, out)) {
    return 0;
  }
  // The call is short and never calls back into Java, so the array is pinned rather than copied.
  float* values = (float*) (*env)->GetPrimitiveArrayCritical(env, out, NULL);
  if (values == NULL) {
    return 0;
  }
  int32_t written = fma_analyzer_get_waveform(effect, values, count);
  (*env)->ReleasePrimitiveArrayCritical(env, out, values, 0);
  return written;
}

JNIEXPORT jint JNICALL FMA_JNI(nAnalyzerGetFrequencies)(JNIEnv* env, jclass clazz, jlong effect, jfloatArray out, jint count, jfloat smoothing) {
  (void) clazz;
  if (out == NULL || count > (*env)->GetArrayLength(env, out)) {
    return 0;
  }
  float* values = (float*) (*env)->GetPrimitiveArrayCritical(env, out, NULL);
  if (values == NULL) {
    return 0;
  }
  int32_t written = fma_analyzer_get_frequencies(effect, values, count, smoothing);
  (*env)->ReleasePrimitiveArrayCritical(env, out, values, 0);
  return written;
}

JNIEXPORT jfloat JNICALL FMA_JNI(nAnalyzerGetPeak)(JNIEnv* env, jclass clazz, jlong effect) {
  (void) env;
  (void) clazz;
  return fma_analyzer_get_peak(effect);
}

JNIEXPORT void JNICALL FMA_JNI(nEffectUninit)(JNIEnv* env, jclass clazz, jlong effect) {
  (void) env;
  (void) clazz;
  fma_effect_uninit(effect);
}

JNIEXPORT void JNICALL FMA_JNI(nEffectSetParam)(JNIEnv* env, jclass clazz, jlong effect, jint index, jfloat value) {
  (void) env;
  (void) clazz;
  fma_effect_set_param(effect, index, value);
}

JNIEXPORT jlong JNICALL FMA_JNI(nGroupInit)(JNIEnv* env, jclass clazz, jlong engine, jlong parent) {
  (void) env;
  (void) clazz;
  return (jlong) fma_group_init(engine, parent);
}

JNIEXPORT void JNICALL FMA_JNI(nGroupUninit)(JNIEnv* env, jclass clazz, jlong group) {
  (void) env;
  (void) clazz;
  fma_group_uninit(group);
}

JNIEXPORT void JNICALL FMA_JNI(nGroupStop)(JNIEnv* env, jclass clazz, jlong group) {
  (void) env;
  (void) clazz;
  fma_group_stop(group);
}

JNIEXPORT void JNICALL FMA_JNI(nGroupStart)(JNIEnv* env, jclass clazz, jlong group) {
  (void) env;
  (void) clazz;
  fma_group_start(group);
}

JNIEXPORT jfloat JNICALL FMA_JNI(nGroupGetVolume)(JNIEnv* env, jclass clazz, jlong group) {
  (void) env;
  (void) clazz;
  return (jfloat) fma_group_get_volume(group);
}

JNIEXPORT void JNICALL FMA_JNI(nGroupSetVolume)(JNIEnv* env, jclass clazz, jlong group, jfloat volume) {
  (void) env;
  (void) clazz;
  fma_group_set_volume(group, volume);
}

JNIEXPORT void JNICALL FMA_JNI(nSoundUninit)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  fma_sound_uninit(sound);
}

JNIEXPORT void JNICALL FMA_JNI(nSoundStart)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  fma_sound_start(sound);
}

JNIEXPORT void JNICALL FMA_JNI(nSoundStop)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  fma_sound_stop(sound);
}

JNIEXPORT jboolean JNICALL FMA_JNI(nSoundIsPlaying)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  return fma_sound_is_playing(sound) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL FMA_JNI(nSoundIsAtEnd)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  return fma_sound_is_at_end(sound) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL FMA_JNI(nSoundGetVolume)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  return (jfloat) fma_sound_get_volume(sound);
}

JNIEXPORT void JNICALL FMA_JNI(nSoundSetVolume)(JNIEnv* env, jclass clazz, jlong sound, jfloat volume) {
  (void) env;
  (void) clazz;
  fma_sound_set_volume(sound, volume);
}

JNIEXPORT void JNICALL FMA_JNI(nSoundSetPitch)(JNIEnv* env, jclass clazz, jlong sound, jfloat pitch) {
  (void) env;
  (void) clazz;
  fma_sound_set_pitch(sound, pitch);
}

JNIEXPORT void JNICALL FMA_JNI(nSoundSetPan)(JNIEnv* env, jclass clazz, jlong sound, jfloat pan) {
  (void) env;
  (void) clazz;
  fma_sound_set_pan(sound, pan);
}

JNIEXPORT jfloat JNICALL FMA_JNI(nSoundGetCursor)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  return (jfloat) fma_sound_get_cursor(sound);
}

JNIEXPORT void JNICALL FMA_JNI(nSoundSeek)(JNIEnv* env, jclass clazz, jlong sound, jfloat seconds) {
  (void) env;
  (void) clazz;
  fma_sound_seek(sound, seconds);
}

JNIEXPORT jfloat JNICALL FMA_JNI(nSoundGetLength)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  return (jfloat) fma_sound_get_length(sound);
}

JNIEXPORT jboolean JNICALL FMA_JNI(nSoundIsLooping)(JNIEnv* env, jclass clazz, jlong sound) {
  (void) env;
  (void) clazz;
  return fma_sound_is_looping(sound) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL FMA_JNI(nSoundSetLooping)(JNIEnv* env, jclass clazz, jlong sound, jboolean looping) {
  (void) env;
  (void) clazz;
  fma_sound_set_looping(sound, looping == JNI_TRUE ? 1 : 0);
}

JNIEXPORT void JNICALL FMA_JNI(nSoundSetPosition)(JNIEnv* env, jclass clazz, jlong sound, jfloat x, jfloat y, jfloat z) {
  (void) env;
  (void) clazz;
  fma_sound_set_position(sound, x, y, z);
}

JNIEXPORT jlong JNICALL FMA_JNI(nSoundLoad)(JNIEnv* env, jclass clazz, jlong engine, jbyteArray data, jint length, jlong group) {
  (void) clazz;
  if (data == NULL || length <= 0) {
    return 0;
  }
  // fma_sound_load() copies the bytes, so the Java array is released right after the call. The
  // array is not pinned with GetPrimitiveArrayCritical() because decoding Ogg Vorbis can take a
  // while, and a critical region would hold up the garbage collector for that long.
  jbyte* bytes = (*env)->GetByteArrayElements(env, data, NULL);
  if (bytes == NULL) {
    return 0;
  }
  int64_t sound = fma_sound_load(engine, bytes, length, group);
  (*env)->ReleaseByteArrayElements(env, data, bytes, JNI_ABORT);
  return (jlong) sound;
}
