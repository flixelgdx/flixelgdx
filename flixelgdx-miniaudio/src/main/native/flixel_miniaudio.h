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
 * The plain C API of the flixelgdx miniaudio wrapper.
 *
 * Every function takes and returns plain numbers, so any foreign function interface can call it
 * directly: the desktop backend calls it through Java's foreign function API, and the JNI shim in
 * flixel_miniaudio_jni.c forwards to it on Android. Every handle is a native pointer stored in a
 * 64-bit integer, and 0 means "no object". Booleans are 32-bit integers where 0 is false.
 *
 * Sound and group handles are also miniaudio nodes, so fma_node_attach() can route either one.
 *
 * All functions must be called from one thread. The framework only calls audio from the main
 * thread; miniaudio mixes on its own audio thread behind the scenes.
 */
#ifndef FLIXEL_MINIAUDIO_H
#define FLIXEL_MINIAUDIO_H

#include <stdint.h>

#if defined(_WIN32)
  #define FMA_API __declspec(dllexport)
#else
  #define FMA_API __attribute__((visibility("default")))
#endif

#ifdef __cplusplus
extern "C" {
#endif

/* Engine. */
FMA_API int64_t fma_engine_init(void);
FMA_API void    fma_engine_uninit(int64_t engine);
FMA_API void    fma_engine_set_volume(int64_t engine, float volume);

/* Nodes. Routes node's output into target's input, or into the output device when target is 0. */
FMA_API int32_t fma_node_attach(int64_t engine, int64_t node, int64_t target);

/* Sound groups. parent is the group this one plays through, or 0 for the output device. */
FMA_API int64_t fma_group_init(int64_t engine, int64_t parent);
FMA_API void    fma_group_uninit(int64_t group);
FMA_API void    fma_group_stop(int64_t group);
FMA_API void    fma_group_start(int64_t group);
FMA_API float   fma_group_get_volume(int64_t group);
FMA_API void    fma_group_set_volume(int64_t group, float volume);

/* Sounds. data is copied, so the caller may free it as soon as the call returns. */
FMA_API int64_t fma_sound_load(int64_t engine, const void* data, int32_t length, int64_t group);
FMA_API void    fma_sound_uninit(int64_t sound);
FMA_API void    fma_sound_start(int64_t sound);
FMA_API void    fma_sound_stop(int64_t sound);
FMA_API int32_t fma_sound_is_playing(int64_t sound);
FMA_API int32_t fma_sound_is_at_end(int64_t sound);
FMA_API float   fma_sound_get_volume(int64_t sound);
FMA_API void    fma_sound_set_volume(int64_t sound, float volume);
FMA_API void    fma_sound_set_pitch(int64_t sound, float pitch);
FMA_API void    fma_sound_set_pan(int64_t sound, float pan);
FMA_API float   fma_sound_get_cursor(int64_t sound);
FMA_API void    fma_sound_seek(int64_t sound, float seconds);
FMA_API float   fma_sound_get_length(int64_t sound);
FMA_API int32_t fma_sound_is_looping(int64_t sound);
FMA_API void    fma_sound_set_looping(int64_t sound, int32_t looping);
FMA_API void    fma_sound_set_position(int64_t sound, float x, float y, float z);

#ifdef __cplusplus
}
#endif

#endif /* FLIXEL_MINIAUDIO_H */
