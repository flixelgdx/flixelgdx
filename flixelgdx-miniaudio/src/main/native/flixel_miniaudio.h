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
/* The same for one output bus of a node with several, such as a splitter. */
FMA_API int32_t fma_node_attach_bus(int64_t engine, int64_t node, int32_t outputBus, int64_t target);
FMA_API void    fma_node_set_output_volume(int64_t node, int32_t outputBus, float volume);

/* Splitters copy their one input to every output bus. Used for sends. outputs is 1 to 254. */
FMA_API int64_t fma_splitter_init(int64_t engine, int32_t outputs);
FMA_API void    fma_splitter_uninit(int64_t splitter);

/*
 * Effects. An effect is a miniaudio node that sits between a sound or group and where it plays
 * into; fma_node_attach() places it. Parameters are written from the game thread and picked up by
 * the audio thread at the start of its next block, so every parameter can change while audio
 * plays. Unknown types and indices are ignored.
 */
#define FMA_EFFECT_BIQUAD 1
#define FMA_EFFECT_DELAY  2
#define FMA_EFFECT_ANALYZER 3 /* Passes audio through untouched and records it for the fma_analyzer_* calls. */
#define FMA_EFFECT_REVERB   4 /* Freeverb, through verblib. Needs 1 or 2 channels at 22050 Hz to 88200 Hz. */
#define FMA_EFFECT_COMPRESSOR 5 /* Follows the Web Audio DynamicsCompressorNode, including its automatic makeup gain. */

/* Shared parameters of every effect. */
#define FMA_PARAM_MIX     14 /* Wet amount, 0 (dry only) to 1 (wet only). Default 1. */
#define FMA_PARAM_ENABLED 15 /* 0 passes audio through untouched. Default 1. */
#define FMA_PARAM_COUNT   16

/* FMA_EFFECT_BIQUAD parameters. The kinds and formulas follow the Web Audio BiquadFilterNode. */
#define FMA_BIQUAD_FREQUENCY 0 /* Hz. Default 1000. */
#define FMA_BIQUAD_Q         1 /* Linear Q. Default 0.7071. Ignored by the shelves. */
#define FMA_BIQUAD_GAIN      2 /* dB. Default 0. Used by peaking and the shelves. */
#define FMA_BIQUAD_KIND      3 /* One of the FMA_BIQUAD_* kinds below. Default low-pass. */

#define FMA_BIQUAD_LOWPASS   0
#define FMA_BIQUAD_HIGHPASS  1
#define FMA_BIQUAD_BANDPASS  2
#define FMA_BIQUAD_NOTCH     3
#define FMA_BIQUAD_PEAKING   4
#define FMA_BIQUAD_LOWSHELF  5
#define FMA_BIQUAD_HIGHSHELF 6

/* FMA_EFFECT_DELAY parameters. The effect output is the echoes only; the mix blends in the dry signal. */
#define FMA_DELAY_TIME     0 /* Seconds, up to the maxSeconds given at creation. Default 0.25. */
#define FMA_DELAY_FEEDBACK 1 /* How much of each echo feeds the next, 0 to 0.95. Default 0.4. */

/* FMA_EFFECT_REVERB parameters, each 0 to 1. The effect output is the reverb only; the mix blends in the dry signal. */
#define FMA_REVERB_ROOM_SIZE 0 /* How long the reverb rings. Default 0.5. */
#define FMA_REVERB_DAMPING   1 /* How quickly the highs fade from the tail. Default 0.25. */
#define FMA_REVERB_WIDTH     2 /* Stereo spread. Default 1. */

/* FMA_EFFECT_COMPRESSOR parameters. Defaults match the Web Audio API. */
#define FMA_COMPRESSOR_THRESHOLD 0 /* dB, -100 to 0. Default -24. */
#define FMA_COMPRESSOR_KNEE      1 /* dB, 0 to 40. Default 30. */
#define FMA_COMPRESSOR_RATIO     2 /* 1 to 20. Default 12. */
#define FMA_COMPRESSOR_ATTACK    3 /* Seconds, 0 to 1. Default 0.003. */
#define FMA_COMPRESSOR_RELEASE   4 /* Seconds, 0 to 1. Default 0.25. */

/*
 * size sizes an effect's buffers: the longest delay in seconds for FMA_EFFECT_DELAY, and the FFT
 * size in frames (a power of two from 32 to 32768) for FMA_EFFECT_ANALYZER. Others ignore it.
 */
FMA_API int64_t fma_effect_init(int64_t engine, int32_t type, float size);
FMA_API void    fma_effect_uninit(int64_t effect);
FMA_API void    fma_effect_set_param(int64_t effect, int32_t index, float value);

/*
 * Analyzer reads, made on the game thread from the latest FFT-size frames the audio thread recorded
 * (mixed to mono). Each writes up to count values into out and returns how many it wrote.
 * The waveform is in -1 to 1. Frequencies are levels in 0 to 1, mapped from -100 dB to -30 dB like
 * the Web Audio AnalyserNode's byte data, after a Blackman window and smoothing over time (0 to just
 * under 1; 0.8 matches the Web Audio default). The peak is the largest absolute sample.
 */
FMA_API int32_t fma_analyzer_get_waveform(int64_t effect, float* out, int32_t count);
FMA_API int32_t fma_analyzer_get_frequencies(int64_t effect, float* out, int32_t count, float smoothing);
FMA_API float   fma_analyzer_get_peak(int64_t effect);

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
