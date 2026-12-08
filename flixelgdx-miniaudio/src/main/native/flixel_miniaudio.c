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
 * The flixelgdx wrapper over the single-file miniaudio engine (miniaudio.h). It implements the
 * plain C API declared in flixel_miniaudio.h. Each handle is a raw pointer into native memory,
 * passed around as a 64-bit integer.
 */
#include "flixel_miniaudio.h"

#include <math.h>
#include <stdlib.h>
#include <string.h>

#define MINIAUDIO_IMPLEMENTATION
#include "miniaudio.h"

// miniaudio has built-in decoders for WAV, MP3, and FLAC, but not Ogg Vorbis. We add Vorbis by
// fully decoding it to PCM with stb_vorbis and playing that back through an in-memory audio buffer.
// Decoding up front is a good fit here (these are game sound effects loaded whole into memory
// anyway) and keeps length, cursor, and seeking exact, which miniaudio's push-mode Vorbis path
// cannot guarantee. We only decode from memory, so the file-based stb_vorbis API is left out.
#define STB_VORBIS_NO_STDIO
#include "stb_vorbis.c"

// verblib (a Freeverb port, MIT-0 or public domain) ships with miniaudio's extras. Its buffers are
// sized for the highest sample rate it supports, so twice 44.1 kHz keeps each reverb near 200 KB
// while still covering every common output rate.
#define verblib_max_sample_rate_multiplier 2
#define VERBLIB_IMPLEMENTATION
#include "nodes/ma_reverb_node/verblib.h"

// The ma_sound inside a flixel_sound is its first member, and a ma_sound_group is a ma_sound, which
// itself starts with a ma_node_base. So a sound handle and a group handle both point at a miniaudio
// node and can be passed to the node API as they are.
//
// A loaded sound owns whichever data source is live for the voice's lifetime. WAV, MP3, and FLAC
// play from a miniaudio decoder over a private copy of the encoded bytes (the memory decoder
// references that buffer rather than copying it). Ogg Vorbis plays from an audio buffer over the
// PCM that stb_vorbis decoded. In both cases audioData holds the allocation that must outlive the
// sound: the encoded bytes for the decoder path, or the decoded PCM for the Vorbis path.
typedef struct {
  ma_sound        sound;
  ma_decoder      decoder;
  ma_audio_buffer buffer;
  void*           audioData;
  ma_uint32       sampleRate;
  int             isVorbis;
} flixel_sound;

#define FMA_ENGINE(handle) ((ma_engine*) (intptr_t) (handle))
#define FMA_GROUP(handle)  ((ma_sound_group*) (intptr_t) (handle))
#define FMA_SOUND(handle)  ((flixel_sound*) (intptr_t) (handle))
#define FMA_NODE(handle)   ((ma_node*) (intptr_t) (handle))
#define FMA_HANDLE(ptr)    ((int64_t) (intptr_t) (ptr))

FMA_API int64_t fma_engine_init(void) {
  ma_engine* engine = (ma_engine*) malloc(sizeof(ma_engine));
  if (engine == NULL) {
    return 0;
  }
  if (ma_engine_init(NULL, engine) != MA_SUCCESS) {
    free(engine);
    return 0;
  }
  return FMA_HANDLE(engine);
}

FMA_API void fma_engine_uninit(int64_t engineHandle) {
  ma_engine* engine = FMA_ENGINE(engineHandle);
  if (engine != NULL) {
    ma_engine_uninit(engine);
    free(engine);
  }
}

FMA_API void fma_engine_set_volume(int64_t engineHandle, float volume) {
  ma_engine* engine = FMA_ENGINE(engineHandle);
  if (engine != NULL) {
    ma_engine_set_volume(engine, volume);
  }
}

FMA_API int32_t fma_node_attach(int64_t engineHandle, int64_t nodeHandle, int64_t targetHandle) {
  return fma_node_attach_bus(engineHandle, nodeHandle, 0, targetHandle);
}

FMA_API int32_t fma_node_attach_bus(int64_t engineHandle, int64_t nodeHandle, int32_t outputBus, int64_t targetHandle) {
  ma_engine* engine = FMA_ENGINE(engineHandle);
  ma_node* node = FMA_NODE(nodeHandle);
  if (engine == NULL || node == NULL || outputBus < 0) {
    return 0;
  }
  ma_node* target = targetHandle != 0 ? FMA_NODE(targetHandle) : ma_engine_get_endpoint(engine);
  // Attaching replaces whatever the output was attached to before, and miniaudio makes it safe to
  // do while the audio thread is mixing.
  return ma_node_attach_output_bus(node, (ma_uint32) outputBus, target, 0) == MA_SUCCESS ? 1 : 0;
}

FMA_API void fma_node_set_output_volume(int64_t nodeHandle, int32_t outputBus, float volume) {
  ma_node* node = FMA_NODE(nodeHandle);
  if (node != NULL && outputBus >= 0) {
    ma_node_set_output_bus_volume(node, (ma_uint32) outputBus, volume);
  }
}

FMA_API int64_t fma_splitter_init(int64_t engineHandle, int32_t outputs) {
  ma_engine* engine = FMA_ENGINE(engineHandle);
  if (engine == NULL || outputs < 1 || outputs > MA_MAX_NODE_BUS_COUNT) {
    return 0;
  }
  ma_splitter_node* splitter = (ma_splitter_node*) malloc(sizeof(ma_splitter_node));
  if (splitter == NULL) {
    return 0;
  }
  ma_splitter_node_config config = ma_splitter_node_config_init(ma_engine_get_channels(engine));
  config.outputBusCount = (ma_uint32) outputs;
  if (ma_splitter_node_init(ma_engine_get_node_graph(engine), &config, NULL, splitter) != MA_SUCCESS) {
    free(splitter);
    return 0;
  }
  return FMA_HANDLE(splitter);
}

FMA_API void fma_splitter_uninit(int64_t splitterHandle) {
  ma_splitter_node* splitter = (ma_splitter_node*) (intptr_t) splitterHandle;
  if (splitter != NULL) {
    ma_splitter_node_uninit(splitter, NULL);
    free(splitter);
  }
}

// Effects.
//
// Every effect is one custom miniaudio node type. The game thread writes parameters into pending[]
// and raises the dirty flag; the audio thread swaps the flag back at the start of each block and,
// if it was raised, copies pending[] into params[] and recomputes whatever depends on them. Only
// the audio thread ever touches params[] and the DSP state, so changing a parameter never races
// with processing, and nothing is allocated on the audio thread.

#define FMA_MAX_CHANNELS 8

typedef struct {
  ma_node_base base;
  int32_t      type;
  ma_uint32    channels;
  ma_uint32    sampleRate;
  ma_uint32    dirty;
  float        pending[FMA_PARAM_COUNT];
  float        params[FMA_PARAM_COUNT];

  // FMA_EFFECT_BIQUAD: normalized coefficients and the transposed direct form II state.
  float b0, b1, b2, a1, a2;
  float z1[FMA_MAX_CHANNELS];
  float z2[FMA_MAX_CHANNELS];

  // FMA_EFFECT_DELAY: an interleaved ring buffer allocated once, at creation.
  float*    delayBuffer;
  ma_uint32 delayCapacity;  // In frames.
  ma_uint32 delayWrite;     // Next frame to write.
  ma_uint32 delayFrames;    // Current delay, in frames.
  float     delayFeedback;

  // FMA_EFFECT_ANALYZER: a mono ring buffer the audio thread fills, and FFT scratch space the game
  // thread uses when it reads. All of it is allocated once, at creation.
  float*    ring;
  ma_uint32 ringSize;       // The FFT size, a power of two.
  ma_uint32 ringWrite;      // Audio thread only.
  ma_uint32 ringPublished;  // The write position as of the last finished block.
  float*    fftRe;
  float*    fftIm;
  float*    smoothed;       // One value per frequency bin.

  // FMA_EFFECT_REVERB: allocated once, at creation, since it is large.
  verblib*  reverb;
  float*    reverbOut;      // Wet output for one block, before the mix.
  ma_uint32 reverbFrames;   // reverbOut's capacity, in frames.

  // FMA_EFFECT_COMPRESSOR: settings in decibels and smoothing coefficients, and the envelope.
  float compThreshold, compKnee, compRatio, compAttack, compRelease, compMakeup;
  float compEnvelope;       // Current gain reduction in dB, 0 or below.
} fma_effect;

#define FMA_EFFECT(handle) ((fma_effect*) (intptr_t) (handle))
#define FMA_PI 3.14159265358979323846

static float fma_clampf(float value, float min, float max) {
  return value < min ? min : (value > max ? max : value);
}

// Computes the biquad coefficients from the Audio EQ Cookbook, using the same variants as the Web
// Audio BiquadFilterNode so a filter sounds the same on every platform.
static void fma_biquad_apply(fma_effect* e) {
  double sampleRate = (double) e->sampleRate;
  double frequency = fma_clampf(e->params[FMA_BIQUAD_FREQUENCY], 1.0f, (float) (sampleRate * 0.49));
  double q = fma_clampf(e->params[FMA_BIQUAD_Q], 0.0001f, 1000.0f);
  double gain = e->params[FMA_BIQUAD_GAIN];
  int kind = (int) e->params[FMA_BIQUAD_KIND];

  double w0 = 2.0 * FMA_PI * frequency / sampleRate;
  double cosW = cos(w0);
  double sinW = sin(w0);
  double alpha = sinW / (2.0 * q);
  double a = pow(10.0, gain / 40.0);
  // The shelves use a fixed slope of 1, as the Web Audio API does.
  double alphaS = sinW / 2.0 * sqrt(2.0);
  double sqrtA2 = 2.0 * sqrt(a) * alphaS;

  double b0 = 1.0, b1 = 0.0, b2 = 0.0, a0 = 1.0, a1 = 0.0, a2 = 0.0;
  switch (kind) {
    case FMA_BIQUAD_HIGHPASS:
      b0 = (1.0 + cosW) / 2.0; b1 = -(1.0 + cosW); b2 = (1.0 + cosW) / 2.0;
      a0 = 1.0 + alpha; a1 = -2.0 * cosW; a2 = 1.0 - alpha;
      break;
    case FMA_BIQUAD_BANDPASS:
      b0 = alpha; b1 = 0.0; b2 = -alpha;
      a0 = 1.0 + alpha; a1 = -2.0 * cosW; a2 = 1.0 - alpha;
      break;
    case FMA_BIQUAD_NOTCH:
      b0 = 1.0; b1 = -2.0 * cosW; b2 = 1.0;
      a0 = 1.0 + alpha; a1 = -2.0 * cosW; a2 = 1.0 - alpha;
      break;
    case FMA_BIQUAD_PEAKING:
      b0 = 1.0 + alpha * a; b1 = -2.0 * cosW; b2 = 1.0 - alpha * a;
      a0 = 1.0 + alpha / a; a1 = -2.0 * cosW; a2 = 1.0 - alpha / a;
      break;
    case FMA_BIQUAD_LOWSHELF:
      b0 = a * ((a + 1.0) - (a - 1.0) * cosW + sqrtA2);
      b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW);
      b2 = a * ((a + 1.0) - (a - 1.0) * cosW - sqrtA2);
      a0 = (a + 1.0) + (a - 1.0) * cosW + sqrtA2;
      a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW);
      a2 = (a + 1.0) + (a - 1.0) * cosW - sqrtA2;
      break;
    case FMA_BIQUAD_HIGHSHELF:
      b0 = a * ((a + 1.0) + (a - 1.0) * cosW + sqrtA2);
      b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW);
      b2 = a * ((a + 1.0) + (a - 1.0) * cosW - sqrtA2);
      a0 = (a + 1.0) - (a - 1.0) * cosW + sqrtA2;
      a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW);
      a2 = (a + 1.0) - (a - 1.0) * cosW - sqrtA2;
      break;
    default:  // FMA_BIQUAD_LOWPASS
      b0 = (1.0 - cosW) / 2.0; b1 = 1.0 - cosW; b2 = (1.0 - cosW) / 2.0;
      a0 = 1.0 + alpha; a1 = -2.0 * cosW; a2 = 1.0 - alpha;
      break;
  }
  e->b0 = (float) (b0 / a0);
  e->b1 = (float) (b1 / a0);
  e->b2 = (float) (b2 / a0);
  e->a1 = (float) (a1 / a0);
  e->a2 = (float) (a2 / a0);
}

static void fma_biquad_process(fma_effect* e, const float* in, float* out, ma_uint32 frames, float mix) {
  ma_uint32 channels = e->channels;
  for (ma_uint32 i = 0; i < frames; i++) {
    for (ma_uint32 c = 0; c < channels; c++) {
      float x = in[i * channels + c];
      float y = e->b0 * x + e->z1[c];
      e->z1[c] = e->b1 * x - e->a1 * y + e->z2[c];
      e->z2[c] = e->b2 * x - e->a2 * y;
      out[i * channels + c] = x + (y - x) * mix;
    }
  }
}

static void fma_delay_apply(fma_effect* e) {
  float seconds = fma_clampf(e->params[FMA_DELAY_TIME], 0.0f, 3600.0f);
  ma_uint32 frames = (ma_uint32) (seconds * (float) e->sampleRate);
  // The ring buffer holds delayCapacity frames, so the longest delay it can give is one less.
  if (frames >= e->delayCapacity) {
    frames = e->delayCapacity - 1;
  }
  e->delayFrames = frames < 1 ? 1 : frames;
  e->delayFeedback = fma_clampf(e->params[FMA_DELAY_FEEDBACK], 0.0f, 0.95f);
}

static void fma_delay_process(fma_effect* e, const float* in, float* out, ma_uint32 frames, float mix) {
  ma_uint32 channels = e->channels;
  ma_uint32 capacity = e->delayCapacity;
  for (ma_uint32 i = 0; i < frames; i++) {
    ma_uint32 read = (e->delayWrite + capacity - e->delayFrames) % capacity;
    for (ma_uint32 c = 0; c < channels; c++) {
      float x = in[i * channels + c];
      float echo = e->delayBuffer[read * channels + c];
      e->delayBuffer[e->delayWrite * channels + c] = x + echo * e->delayFeedback;
      out[i * channels + c] = x + (echo - x) * mix;
    }
    e->delayWrite = (e->delayWrite + 1) % capacity;
  }
}

static void fma_analyzer_capture(fma_effect* e, const float* in, ma_uint32 frames) {
  ma_uint32 channels = e->channels;
  ma_uint32 mask = e->ringSize - 1;
  ma_uint32 write = e->ringWrite;
  for (ma_uint32 i = 0; i < frames; i++) {
    float sum = 0.0f;
    for (ma_uint32 c = 0; c < channels; c++) {
      sum += in[i * channels + c];
    }
    e->ring[write & mask] = sum / (float) channels;
    write++;
  }
  e->ringWrite = write;
  ma_atomic_exchange_32(&e->ringPublished, write);
}

// Copies the latest ringSize samples, oldest first. The audio thread may be writing the oldest end
// at the same moment; for a visualizer that is harmless.
static void fma_analyzer_snapshot(fma_effect* e, float* out) {
  ma_uint32 mask = e->ringSize - 1;
  ma_uint32 end = ma_atomic_load_32(&e->ringPublished);
  ma_uint32 start = end - e->ringSize;
  for (ma_uint32 n = 0; n < e->ringSize; n++) {
    out[n] = e->ring[(start + n) & mask];
  }
}

// An in-place radix-2 FFT. n must be a power of two.
static void fma_fft(float* re, float* im, ma_uint32 n) {
  for (ma_uint32 i = 1, j = 0; i < n; i++) {
    ma_uint32 bit = n >> 1;
    for (; j & bit; bit >>= 1) {
      j ^= bit;
    }
    j ^= bit;
    if (i < j) {
      float t = re[i]; re[i] = re[j]; re[j] = t;
      t = im[i]; im[i] = im[j]; im[j] = t;
    }
  }
  for (ma_uint32 length = 2; length <= n; length <<= 1) {
    double angle = -2.0 * FMA_PI / (double) length;
    double stepRe = cos(angle);
    double stepIm = sin(angle);
    ma_uint32 half = length / 2;
    for (ma_uint32 i = 0; i < n; i += length) {
      double wRe = 1.0;
      double wIm = 0.0;
      for (ma_uint32 k = 0; k < half; k++) {
        ma_uint32 a = i + k;
        ma_uint32 b = a + half;
        float vRe = (float) (re[b] * wRe - im[b] * wIm);
        float vIm = (float) (re[b] * wIm + im[b] * wRe);
        re[b] = re[a] - vRe;
        im[b] = im[a] - vIm;
        re[a] += vRe;
        im[a] += vIm;
        double nextRe = wRe * stepRe - wIm * stepIm;
        wIm = wRe * stepIm + wIm * stepRe;
        wRe = nextRe;
      }
    }
  }
}

static void fma_reverb_apply(fma_effect* e) {
  verblib_set_room_size(e->reverb, fma_clampf(e->params[FMA_REVERB_ROOM_SIZE], 0.0f, 1.0f));
  verblib_set_damping(e->reverb, fma_clampf(e->params[FMA_REVERB_DAMPING], 0.0f, 1.0f));
  verblib_set_width(e->reverb, fma_clampf(e->params[FMA_REVERB_WIDTH], 0.0f, 1.0f));
}

static void fma_reverb_process(fma_effect* e, const float* in, float* out, ma_uint32 frames, float mix) {
  ma_uint32 channels = e->channels;
  // The node graph hands over blocks of a fixed size, but split anyway in case one is larger than
  // the scratch buffer.
  ma_uint32 done = 0;
  while (done < frames) {
    ma_uint32 count = frames - done;
    if (count > e->reverbFrames) {
      count = e->reverbFrames;
    }
    const float* x = in + done * channels;
    float* y = out + done * channels;
    verblib_process(e->reverb, x, e->reverbOut, count);
    for (ma_uint32 i = 0; i < count * channels; i++) {
      y[i] = x[i] + (e->reverbOut[i] - x[i]) * mix;
    }
    done += count;
  }
}

// The static curve: how many decibels come out for a level going in, with a soft knee.
static float fma_compressor_curve(const fma_effect* e, float inputDb) {
  float over = inputDb - e->compThreshold;
  float knee = e->compKnee;
  if (2.0f * over < -knee) {
    return inputDb;
  }
  if (knee > 0.0f && 2.0f * fabsf(over) <= knee) {
    float x = over + knee / 2.0f;
    return inputDb + (1.0f / e->compRatio - 1.0f) * x * x / (2.0f * knee);
  }
  return e->compThreshold + over / e->compRatio;
}

static float fma_coefficient(float seconds, ma_uint32 sampleRate) {
  return seconds > 0.0f ? expf(-1.0f / (seconds * (float) sampleRate)) : 0.0f;
}

static void fma_compressor_apply(fma_effect* e) {
  e->compThreshold = fma_clampf(e->params[FMA_COMPRESSOR_THRESHOLD], -100.0f, 0.0f);
  e->compKnee = fma_clampf(e->params[FMA_COMPRESSOR_KNEE], 0.0f, 40.0f);
  e->compRatio = fma_clampf(e->params[FMA_COMPRESSOR_RATIO], 1.0f, 20.0f);
  e->compAttack = fma_coefficient(fma_clampf(e->params[FMA_COMPRESSOR_ATTACK], 0.0f, 1.0f), e->sampleRate);
  e->compRelease = fma_coefficient(fma_clampf(e->params[FMA_COMPRESSOR_RELEASE], 0.0f, 1.0f), e->sampleRate);
  // Like the Web Audio compressor, make up part of the reduction a full-scale signal would get.
  e->compMakeup = -0.6f * fma_compressor_curve(e, 0.0f);
}

static void fma_compressor_process(fma_effect* e, const float* in, float* out, ma_uint32 frames, float mix) {
  ma_uint32 channels = e->channels;
  for (ma_uint32 i = 0; i < frames; i++) {
    // Detect on the loudest channel so a stereo image does not shift.
    float level = 0.0f;
    for (ma_uint32 c = 0; c < channels; c++) {
      float v = fabsf(in[i * channels + c]);
      if (v > level) {
        level = v;
      }
    }
    float inputDb = level > 1e-6f ? 20.0f * log10f(level) : -120.0f;
    float target = fma_compressor_curve(e, inputDb) - inputDb;
    float coefficient = target < e->compEnvelope ? e->compAttack : e->compRelease;
    e->compEnvelope = coefficient * e->compEnvelope + (1.0f - coefficient) * target;
    float gain = powf(10.0f, (e->compEnvelope + e->compMakeup) / 20.0f);
    for (ma_uint32 c = 0; c < channels; c++) {
      float x = in[i * channels + c];
      out[i * channels + c] = x + (x * gain - x) * mix;
    }
  }
}

static void fma_effect_apply(fma_effect* e) {
  if (e->type == FMA_EFFECT_BIQUAD) {
    fma_biquad_apply(e);
  } else if (e->type == FMA_EFFECT_DELAY) {
    fma_delay_apply(e);
  } else if (e->type == FMA_EFFECT_REVERB) {
    fma_reverb_apply(e);
  } else if (e->type == FMA_EFFECT_COMPRESSOR) {
    fma_compressor_apply(e);
  }
}

static void fma_effect_process(ma_node* node, const float** ppFramesIn, ma_uint32* pFrameCountIn,
                               float** ppFramesOut, ma_uint32* pFrameCountOut) {
  (void) pFrameCountIn;
  fma_effect* e = (fma_effect*) node;
  if (ma_atomic_exchange_32(&e->dirty, 0) != 0) {
    memcpy(e->params, e->pending, sizeof(e->params));
    fma_effect_apply(e);
  }

  ma_uint32 frames = *pFrameCountOut;
  const float* in = ppFramesIn[0];
  float* out = ppFramesOut[0];
  float mix = fma_clampf(e->params[FMA_PARAM_MIX], 0.0f, 1.0f);
  int enabled = e->params[FMA_PARAM_ENABLED] != 0.0f;

  if (e->type == FMA_EFFECT_ANALYZER) {
    // An analyzer never changes the audio; it only records it.
    ma_copy_pcm_frames(out, in, frames, ma_format_f32, e->channels);
    fma_analyzer_capture(e, in, frames);
    return;
  }
  if (e->type == FMA_EFFECT_COMPRESSOR) {
    // The envelope keeps following the input while disabled, so turning it back on does not pump.
    fma_compressor_process(e, in, out, frames, enabled ? mix : 0.0f);
    return;
  }
  if (e->type == FMA_EFFECT_REVERB) {
    // Like the delay, the reverb keeps running while silent so its tail is never frozen.
    fma_reverb_process(e, in, out, frames, enabled ? mix : 0.0f);
    return;
  }
  if (e->type == FMA_EFFECT_DELAY) {
    // The delay line keeps running while disabled or fully dry, so echoes already in flight are
    // not frozen and replayed later; only what is heard changes.
    fma_delay_process(e, in, out, frames, enabled ? mix : 0.0f);
    return;
  }
  if (enabled && mix > 0.0f && e->channels <= FMA_MAX_CHANNELS && e->type == FMA_EFFECT_BIQUAD) {
    fma_biquad_process(e, in, out, frames, mix);
    return;
  }
  ma_copy_pcm_frames(out, in, frames, ma_format_f32, e->channels);
}

static ma_node_vtable g_fma_effect_vtable = {
  fma_effect_process,
  NULL,
  1,  // One input bus.
  1,  // One output bus.
  // Keep processing while the input is silent, so tails (echoes, reverb) play out.
  MA_NODE_FLAG_CONTINUOUS_PROCESSING
};

static void fma_effect_free(fma_effect* e) {
  free(e->delayBuffer);
  free(e->ring);
  free(e->fftRe);
  free(e->fftIm);
  free(e->smoothed);
  free(e->reverb);
  free(e->reverbOut);
  free(e);
}

FMA_API int64_t fma_effect_init(int64_t engineHandle, int32_t type, float size) {
  ma_engine* engine = FMA_ENGINE(engineHandle);
  if (engine == NULL || type < FMA_EFFECT_BIQUAD || type > FMA_EFFECT_COMPRESSOR) {
    return 0;
  }
  if (type == FMA_EFFECT_ANALYZER) {
    ma_uint32 n = (ma_uint32) size;
    if (n < 32 || n > 32768 || (n & (n - 1)) != 0) {
      return 0;
    }
  }
  fma_effect* e = (fma_effect*) calloc(1, sizeof(fma_effect));
  if (e == NULL) {
    return 0;
  }
  e->type = type;
  e->channels = ma_engine_get_channels(engine);
  e->sampleRate = ma_engine_get_sample_rate(engine);
  e->pending[FMA_PARAM_MIX] = 1.0f;
  e->pending[FMA_PARAM_ENABLED] = 1.0f;
  if (type == FMA_EFFECT_BIQUAD) {
    e->pending[FMA_BIQUAD_FREQUENCY] = 1000.0f;
    e->pending[FMA_BIQUAD_Q] = 0.7071f;
    e->pending[FMA_BIQUAD_KIND] = (float) FMA_BIQUAD_LOWPASS;
  } else if (type == FMA_EFFECT_DELAY) {
    // Allocate the whole ring buffer up front: the audio thread never allocates.
    float seconds = fma_clampf(size, 0.01f, 60.0f);
    e->delayCapacity = (ma_uint32) (seconds * (float) e->sampleRate) + 2;
    e->delayBuffer = (float*) calloc((size_t) e->delayCapacity * e->channels, sizeof(float));
    if (e->delayBuffer == NULL) {
      fma_effect_free(e);
      return 0;
    }
    e->pending[FMA_DELAY_TIME] = 0.25f;
    e->pending[FMA_DELAY_FEEDBACK] = 0.4f;
  } else if (type == FMA_EFFECT_COMPRESSOR) {
    e->pending[FMA_COMPRESSOR_THRESHOLD] = -24.0f;
    e->pending[FMA_COMPRESSOR_KNEE] = 30.0f;
    e->pending[FMA_COMPRESSOR_RATIO] = 12.0f;
    e->pending[FMA_COMPRESSOR_ATTACK] = 0.003f;
    e->pending[FMA_COMPRESSOR_RELEASE] = 0.25f;
  } else if (type == FMA_EFFECT_REVERB) {
    e->reverb = (verblib*) malloc(sizeof(verblib));
    e->reverbFrames = 4096;
    e->reverbOut = (float*) malloc((size_t) e->reverbFrames * e->channels * sizeof(float));
    if (e->reverb == NULL || e->reverbOut == NULL
        || verblib_initialize(e->reverb, e->sampleRate, e->channels) == 0) {
      fma_effect_free(e);
      return 0;
    }
    // The node mixes dry and wet itself, so verblib outputs only the wet signal.
    verblib_set_dry(e->reverb, 0.0f);
    verblib_set_wet(e->reverb, verblib_initialwet);
    e->pending[FMA_REVERB_ROOM_SIZE] = 0.5f;
    e->pending[FMA_REVERB_DAMPING] = 0.25f;
    e->pending[FMA_REVERB_WIDTH] = 1.0f;
  } else {
    e->ringSize = (ma_uint32) size;
    e->ring = (float*) calloc(e->ringSize, sizeof(float));
    e->fftRe = (float*) calloc(e->ringSize, sizeof(float));
    e->fftIm = (float*) calloc(e->ringSize, sizeof(float));
    e->smoothed = (float*) calloc(e->ringSize / 2, sizeof(float));
    if (e->ring == NULL || e->fftRe == NULL || e->fftIm == NULL || e->smoothed == NULL) {
      fma_effect_free(e);
      return 0;
    }
  }
  // Compute the starting state here, before the audio thread can see the node.
  memcpy(e->params, e->pending, sizeof(e->params));
  fma_effect_apply(e);

  ma_node_config config = ma_node_config_init();
  config.vtable = &g_fma_effect_vtable;
  config.pInputChannels = &e->channels;
  config.pOutputChannels = &e->channels;
  if (ma_node_init(ma_engine_get_node_graph(engine), &config, NULL, &e->base) != MA_SUCCESS) {
    fma_effect_free(e);
    return 0;
  }
  return FMA_HANDLE(e);
}

FMA_API void fma_effect_uninit(int64_t effectHandle) {
  fma_effect* e = FMA_EFFECT(effectHandle);
  if (e != NULL) {
    ma_node_uninit(&e->base, NULL);
    fma_effect_free(e);
  }
}

FMA_API void fma_effect_set_param(int64_t effectHandle, int32_t index, float value) {
  fma_effect* e = FMA_EFFECT(effectHandle);
  if (e == NULL || index < 0 || index >= FMA_PARAM_COUNT) {
    return;
  }
  e->pending[index] = value;
  // The exchange is a full barrier, so the audio thread sees the new value once it sees the flag.
  ma_atomic_exchange_32(&e->dirty, 1);
}

FMA_API int32_t fma_analyzer_get_waveform(int64_t effectHandle, float* out, int32_t count) {
  fma_effect* e = FMA_EFFECT(effectHandle);
  if (e == NULL || e->type != FMA_EFFECT_ANALYZER || out == NULL || count <= 0) {
    return 0;
  }
  fma_analyzer_snapshot(e, e->fftRe);
  ma_uint32 n = (ma_uint32) count < e->ringSize ? (ma_uint32) count : e->ringSize;
  // Hand back the newest samples when fewer than a full window are asked for.
  memcpy(out, e->fftRe + (e->ringSize - n), n * sizeof(float));
  return (int32_t) n;
}

FMA_API int32_t fma_analyzer_get_frequencies(int64_t effectHandle, float* out, int32_t count, float smoothing) {
  fma_effect* e = FMA_EFFECT(effectHandle);
  if (e == NULL || e->type != FMA_EFFECT_ANALYZER || out == NULL || count <= 0) {
    return 0;
  }
  ma_uint32 size = e->ringSize;
  fma_analyzer_snapshot(e, e->fftRe);
  // A Blackman window, as the Web Audio AnalyserNode uses.
  for (ma_uint32 i = 0; i < size; i++) {
    double phase = 2.0 * FMA_PI * (double) i / (double) size;
    e->fftRe[i] *= (float) (0.42 - 0.5 * cos(phase) + 0.08 * cos(2.0 * phase));
    e->fftIm[i] = 0.0f;
  }
  fma_fft(e->fftRe, e->fftIm, size);

  float keep = fma_clampf(smoothing, 0.0f, 0.999f);
  ma_uint32 bins = size / 2;
  ma_uint32 n = (ma_uint32) count < bins ? (ma_uint32) count : bins;
  for (ma_uint32 k = 0; k < bins; k++) {
    float magnitude = sqrtf(e->fftRe[k] * e->fftRe[k] + e->fftIm[k] * e->fftIm[k]) / (float) size;
    e->smoothed[k] = keep * e->smoothed[k] + (1.0f - keep) * magnitude;
    if (k < n) {
      float decibels = e->smoothed[k] > 0.0f ? 20.0f * log10f(e->smoothed[k]) : -1000.0f;
      out[k] = fma_clampf((decibels + 100.0f) / 70.0f, 0.0f, 1.0f);
    }
  }
  return (int32_t) n;
}

FMA_API float fma_analyzer_get_peak(int64_t effectHandle) {
  fma_effect* e = FMA_EFFECT(effectHandle);
  if (e == NULL || e->type != FMA_EFFECT_ANALYZER) {
    return 0.0f;
  }
  fma_analyzer_snapshot(e, e->fftRe);
  float peak = 0.0f;
  for (ma_uint32 i = 0; i < e->ringSize; i++) {
    float value = fabsf(e->fftRe[i]);
    if (value > peak) {
      peak = value;
    }
  }
  return peak;
}

FMA_API int64_t fma_group_init(int64_t engineHandle, int64_t parentHandle) {
  ma_engine* engine = FMA_ENGINE(engineHandle);
  if (engine == NULL) {
    return 0;
  }
  ma_sound_group* group = (ma_sound_group*) malloc(sizeof(ma_sound_group));
  if (group == NULL) {
    return 0;
  }
  if (ma_sound_group_init(engine, 0, FMA_GROUP(parentHandle), group) != MA_SUCCESS) {
    free(group);
    return 0;
  }
  return FMA_HANDLE(group);
}

FMA_API void fma_group_uninit(int64_t groupHandle) {
  ma_sound_group* group = FMA_GROUP(groupHandle);
  if (group != NULL) {
    ma_sound_group_uninit(group);
    free(group);
  }
}

FMA_API void fma_group_stop(int64_t groupHandle) {
  ma_sound_group* group = FMA_GROUP(groupHandle);
  if (group != NULL) {
    ma_sound_group_stop(group);
  }
}

FMA_API void fma_group_start(int64_t groupHandle) {
  ma_sound_group* group = FMA_GROUP(groupHandle);
  if (group != NULL) {
    ma_sound_group_start(group);
  }
}

FMA_API float fma_group_get_volume(int64_t groupHandle) {
  ma_sound_group* group = FMA_GROUP(groupHandle);
  return group != NULL ? ma_sound_group_get_volume(group) : 0.0f;
}

FMA_API void fma_group_set_volume(int64_t groupHandle, float volume) {
  ma_sound_group* group = FMA_GROUP(groupHandle);
  if (group != NULL) {
    ma_sound_group_set_volume(group, volume);
  }
}

FMA_API int64_t fma_sound_load(int64_t engineHandle, const void* data, int32_t length, int64_t groupHandle) {
  ma_engine* engine = FMA_ENGINE(engineHandle);
  ma_sound_group* group = FMA_GROUP(groupHandle);
  if (engine == NULL || data == NULL || length <= 0) {
    return 0;
  }

  flixel_sound* s = (flixel_sound*) calloc(1, sizeof(flixel_sound));
  if (s == NULL) {
    return 0;
  }
  s->audioData = malloc((size_t) length);
  if (s->audioData == NULL) {
    free(s);
    return 0;
  }
  memcpy(s->audioData, data, (size_t) length);

  // Ogg streams begin with the "OggS" capture pattern. Route those through stb_vorbis, since
  // miniaudio cannot decode Vorbis on its own; everything else goes to the built-in decoders.
  if (length >= 4 && memcmp(s->audioData, "OggS", 4) == 0) {
    int channels = 0;
    int sampleRate = 0;
    short* pcm = NULL;
    int frameCount = stb_vorbis_decode_memory((const unsigned char*) s->audioData, length,
                                              &channels, &sampleRate, &pcm);
    free(s->audioData);
    s->audioData = NULL;
    if (frameCount < 0 || pcm == NULL) {
      free(s);
      return 0;
    }
    s->audioData = pcm;
    s->sampleRate = (ma_uint32) sampleRate;
    s->isVorbis = 1;

    ma_audio_buffer_config cfg = ma_audio_buffer_config_init(
        ma_format_s16, (ma_uint32) channels, (ma_uint64) frameCount, pcm, NULL);
    // The config initializer does not take a sample rate, so it defaults to zero. Without the
    // real rate the engine would not resample the decoded PCM to its own rate, and the sound
    // would play back at the wrong speed.
    cfg.sampleRate = (ma_uint32) sampleRate;
    if (ma_audio_buffer_init(&cfg, &s->buffer) != MA_SUCCESS) {
      free(pcm);
      free(s);
      return 0;
    }
    if (ma_sound_init_from_data_source(engine, &s->buffer, 0, group, &s->sound) != MA_SUCCESS) {
      ma_audio_buffer_uninit(&s->buffer);
      free(pcm);
      free(s);
      return 0;
    }
    return FMA_HANDLE(s);
  }

  if (ma_decoder_init_memory(s->audioData, (size_t) length, NULL, &s->decoder) != MA_SUCCESS) {
    free(s->audioData);
    free(s);
    return 0;
  }
  if (ma_sound_init_from_data_source(engine, &s->decoder, 0, group, &s->sound) != MA_SUCCESS) {
    ma_decoder_uninit(&s->decoder);
    free(s->audioData);
    free(s);
    return 0;
  }
  s->sampleRate = s->decoder.outputSampleRate;
  return FMA_HANDLE(s);
}

FMA_API void fma_sound_uninit(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s != NULL) {
    ma_sound_uninit(&s->sound);
    if (s->isVorbis) {
      ma_audio_buffer_uninit(&s->buffer);
    } else {
      ma_decoder_uninit(&s->decoder);
    }
    free(s->audioData);
    free(s);
  }
}

FMA_API void fma_sound_start(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s != NULL) {
    ma_sound_start(&s->sound);
  }
}

FMA_API void fma_sound_stop(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s != NULL) {
    ma_sound_stop(&s->sound);
  }
}

FMA_API int32_t fma_sound_is_playing(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  return (s != NULL && ma_sound_is_playing(&s->sound)) ? 1 : 0;
}

FMA_API int32_t fma_sound_is_at_end(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  return (s == NULL || ma_sound_at_end(&s->sound)) ? 1 : 0;
}

FMA_API float fma_sound_get_volume(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  return s != NULL ? ma_sound_get_volume(&s->sound) : 0.0f;
}

FMA_API void fma_sound_set_volume(int64_t soundHandle, float volume) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s != NULL) {
    ma_sound_set_volume(&s->sound, volume);
  }
}

FMA_API void fma_sound_set_pitch(int64_t soundHandle, float pitch) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s != NULL) {
    ma_sound_set_pitch(&s->sound, pitch);
  }
}

FMA_API void fma_sound_set_pan(int64_t soundHandle, float pan) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s != NULL) {
    ma_sound_set_pan(&s->sound, pan);
  }
}

FMA_API float fma_sound_get_cursor(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s == NULL) {
    return 0.0f;
  }
  float cursor = 0.0f;
  ma_sound_get_cursor_in_seconds(&s->sound, &cursor);
  return cursor;
}

FMA_API void fma_sound_seek(int64_t soundHandle, float seconds) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s == NULL) {
    return;
  }
  ma_uint32 sampleRate = s->sampleRate;
  if (sampleRate == 0) {
    sampleRate = 48000;
  }
  ma_uint64 frame = (ma_uint64) (seconds * (float) sampleRate);
  ma_sound_seek_to_pcm_frame(&s->sound, frame);
}

FMA_API float fma_sound_get_length(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s == NULL) {
    return 0.0f;
  }
  float length = 0.0f;
  ma_sound_get_length_in_seconds(&s->sound, &length);
  return length;
}

FMA_API int32_t fma_sound_is_looping(int64_t soundHandle) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  return (s != NULL && ma_sound_is_looping(&s->sound)) ? 1 : 0;
}

FMA_API void fma_sound_set_looping(int64_t soundHandle, int32_t looping) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s != NULL) {
    ma_sound_set_looping(&s->sound, looping != 0 ? MA_TRUE : MA_FALSE);
  }
}

FMA_API void fma_sound_set_position(int64_t soundHandle, float x, float y, float z) {
  flixel_sound* s = FMA_SOUND(soundHandle);
  if (s != NULL) {
    ma_sound_set_position(&s->sound, x, y, z);
  }
}
