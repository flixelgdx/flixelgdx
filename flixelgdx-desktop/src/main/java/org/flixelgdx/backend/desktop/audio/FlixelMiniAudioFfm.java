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
package org.flixelgdx.backend.desktop.audio;

import org.flixelgdx.backend.miniaudio.FlixelMiniAudioBinding;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

/**
 * The desktop {@link FlixelMiniAudioBinding}: calls the native miniaudio library through Java's
 * foreign function API.
 *
 * <p>The desktop module ships prebuilt libraries as classpath resources under
 * {@code org/flixelgdx/natives/}. {@link #load()} picks the one for the running OS and CPU, copies
 * it to a temporary file, and opens it. Every other method calls the matching function of the
 * library's plain C API ({@code flixel_miniaudio.h}) with no JNI glue in between.
 *
 * <p>Each C function is bound once, the first time any audio call is made, and kept in a
 * {@code static final} method handle so the JIT compiler can inline the call. The arguments are all
 * numbers, so a call never allocates.
 *
 * <p>The desktop launcher installs it for you:
 * <pre>{@code
 * FlixelDefaultSoundManager.defaultFactory = FlixelMiniAudioFactory.create(new FlixelMiniAudioFfm());
 * }</pre>
 *
 * <p>Like the WebGPU backend, this needs native access, which the game's Gradle {@code run} task and
 * packaged builds enable with {@code --enable-native-access=ALL-UNNAMED}.
 */
public class FlixelMiniAudioFfm implements FlixelMiniAudioBinding {

  /** Resource root holding the platform-specific subdirectories. */
  private static final String NATIVES_ROOT = "/org/flixelgdx/natives/";

  private static final FunctionDescriptor J = FunctionDescriptor.of(JAVA_LONG);
  private static final FunctionDescriptor J_JI = FunctionDescriptor.of(JAVA_LONG, JAVA_LONG, JAVA_INT);
  private static final FunctionDescriptor J_JIF = FunctionDescriptor.of(JAVA_LONG, JAVA_LONG, JAVA_INT, JAVA_FLOAT);
  private static final FunctionDescriptor J_JJ = FunctionDescriptor.of(JAVA_LONG, JAVA_LONG, JAVA_LONG);
  private static final FunctionDescriptor J_JAIJ =
      FunctionDescriptor.of(JAVA_LONG, JAVA_LONG, ADDRESS, JAVA_INT, JAVA_LONG);
  private static final FunctionDescriptor F_J = FunctionDescriptor.of(JAVA_FLOAT, JAVA_LONG);
  private static final FunctionDescriptor I_JAI = FunctionDescriptor.of(JAVA_INT, JAVA_LONG, ADDRESS, JAVA_INT);
  private static final FunctionDescriptor I_JAIF =
      FunctionDescriptor.of(JAVA_INT, JAVA_LONG, ADDRESS, JAVA_INT, JAVA_FLOAT);
  private static final FunctionDescriptor I_J = FunctionDescriptor.of(JAVA_INT, JAVA_LONG);
  private static final FunctionDescriptor I_JJIJ =
      FunctionDescriptor.of(JAVA_INT, JAVA_LONG, JAVA_LONG, JAVA_INT, JAVA_LONG);
  private static final FunctionDescriptor I_JJJ = FunctionDescriptor.of(JAVA_INT, JAVA_LONG, JAVA_LONG, JAVA_LONG);
  private static final FunctionDescriptor V_J = FunctionDescriptor.ofVoid(JAVA_LONG);
  private static final FunctionDescriptor V_JF = FunctionDescriptor.ofVoid(JAVA_LONG, JAVA_FLOAT);
  private static final FunctionDescriptor V_JI = FunctionDescriptor.ofVoid(JAVA_LONG, JAVA_INT);
  private static final FunctionDescriptor V_JIF = FunctionDescriptor.ofVoid(JAVA_LONG, JAVA_INT, JAVA_FLOAT);
  private static final FunctionDescriptor V_JFFF =
      FunctionDescriptor.ofVoid(JAVA_LONG, JAVA_FLOAT, JAVA_FLOAT, JAVA_FLOAT);

  /** Every function shape this binding calls, for {@link #getDescriptors()}. */
  private static final FunctionDescriptor[] DESCRIPTORS =
      { J, J_JI, J_JIF, J_JJ, J_JAIJ, F_J, I_J, I_JAI, I_JAIF, I_JJIJ, I_JJJ, V_J, V_JF, V_JI, V_JIF, V_JFFF };

  /** The opened library, or {@code null} before {@link #load()}. */
  private static volatile SymbolLookup library;

  /**
   * Native memory analyzer reads write into before they are copied to the caller's array. It only
   * grows, so reading every frame does not allocate. Audio is only called from one thread.
   */
  private MemorySegment scratch = MemorySegment.NULL;

  /**
   * Extracts the bundled library for this OS and CPU and opens it.
   *
   * <p>Loading more than once is harmless: later calls return right away.
   *
   * @throws IOException If the platform has no bundled library or it cannot be extracted.
   */
  @Override
  public void load() throws IOException {
    synchronized (FlixelMiniAudioFfm.class) {
      if (library == null) {
        library = SymbolLookup.libraryLookup(extract(), Arena.global());
      }
    }
  }

  @Override
  public long soundLoad(long engine, byte[] data, int length, long group) {
    // The C side copies the bytes, so they only need to live in native memory for this one call.
    try (Arena arena = Arena.ofConfined()) {
      MemorySegment bytes = arena.allocate(Math.max(1, length));
      MemorySegment.copy(data, 0, bytes, ValueLayout.JAVA_BYTE, 0L, length);
      return (long) Handles.SOUND_LOAD.invokeExact(engine, bytes, length, group);
    } catch (Throwable t) {
      throw fail("fma_sound_load", t);
    }
  }

  @Override
  public long engineInit() {
    try {
      return (long) Handles.ENGINE_INIT.invokeExact();
    } catch (Throwable t) {
      throw fail("fma_engine_init", t);
    }
  }

  @Override
  public void engineUninit(long engine) {
    try {
      Handles.ENGINE_UNINIT.invokeExact(engine);
    } catch (Throwable t) {
      throw fail("fma_engine_uninit", t);
    }
  }

  @Override
  public void engineSetVolume(long engine, float volume) {
    try {
      Handles.ENGINE_SET_VOLUME.invokeExact(engine, volume);
    } catch (Throwable t) {
      throw fail("fma_engine_set_volume", t);
    }
  }

  @Override
  public boolean nodeAttach(long engine, long node, long target) {
    try {
      return (int) Handles.NODE_ATTACH.invokeExact(engine, node, target) != 0;
    } catch (Throwable t) {
      throw fail("fma_node_attach", t);
    }
  }

  @Override
  public boolean nodeAttachBus(long engine, long node, int outputBus, long target) {
    try {
      return (int) Handles.NODE_ATTACH_BUS.invokeExact(engine, node, outputBus, target) != 0;
    } catch (Throwable t) {
      throw fail("fma_node_attach_bus", t);
    }
  }

  @Override
  public void nodeSetOutputVolume(long node, int outputBus, float volume) {
    try {
      Handles.NODE_SET_OUTPUT_VOLUME.invokeExact(node, outputBus, volume);
    } catch (Throwable t) {
      throw fail("fma_node_set_output_volume", t);
    }
  }

  @Override
  public long splitterInit(long engine, int outputs) {
    try {
      return (long) Handles.SPLITTER_INIT.invokeExact(engine, outputs);
    } catch (Throwable t) {
      throw fail("fma_splitter_init", t);
    }
  }

  @Override
  public void splitterUninit(long splitter) {
    try {
      Handles.SPLITTER_UNINIT.invokeExact(splitter);
    } catch (Throwable t) {
      throw fail("fma_splitter_uninit", t);
    }
  }

  @Override
  public long effectInit(long engine, int type, float size) {
    try {
      return (long) Handles.EFFECT_INIT.invokeExact(engine, type, size);
    } catch (Throwable t) {
      throw fail("fma_effect_init", t);
    }
  }

  @Override
  public void effectUninit(long effect) {
    try {
      Handles.EFFECT_UNINIT.invokeExact(effect);
    } catch (Throwable t) {
      throw fail("fma_effect_uninit", t);
    }
  }

  @Override
  public void effectSetParam(long effect, int index, float value) {
    try {
      Handles.EFFECT_SET_PARAM.invokeExact(effect, index, value);
    } catch (Throwable t) {
      throw fail("fma_effect_set_param", t);
    }
  }

  @Override
  public int analyzerGetWaveform(long effect, float[] out, int count) {
    int length = Math.min(count, out.length);
    try {
      int written = (int) Handles.ANALYZER_GET_WAVEFORM.invokeExact(effect, scratch(length), length);
      MemorySegment.copy(scratch, JAVA_FLOAT, 0L, out, 0, written);
      return written;
    } catch (Throwable t) {
      throw fail("fma_analyzer_get_waveform", t);
    }
  }

  @Override
  public int analyzerGetFrequencies(long effect, float[] out, int count, float smoothing) {
    int length = Math.min(count, out.length);
    try {
      int written = (int) Handles.ANALYZER_GET_FREQUENCIES.invokeExact(effect, scratch(length), length, smoothing);
      MemorySegment.copy(scratch, JAVA_FLOAT, 0L, out, 0, written);
      return written;
    } catch (Throwable t) {
      throw fail("fma_analyzer_get_frequencies", t);
    }
  }

  @Override
  public float analyzerGetPeak(long effect) {
    try {
      return (float) Handles.ANALYZER_GET_PEAK.invokeExact(effect);
    } catch (Throwable t) {
      throw fail("fma_analyzer_get_peak", t);
    }
  }

  @Override
  public long groupInit(long engine, long parent) {
    try {
      return (long) Handles.GROUP_INIT.invokeExact(engine, parent);
    } catch (Throwable t) {
      throw fail("fma_group_init", t);
    }
  }

  @Override
  public void groupUninit(long group) {
    try {
      Handles.GROUP_UNINIT.invokeExact(group);
    } catch (Throwable t) {
      throw fail("fma_group_uninit", t);
    }
  }

  @Override
  public void groupStop(long group) {
    try {
      Handles.GROUP_STOP.invokeExact(group);
    } catch (Throwable t) {
      throw fail("fma_group_stop", t);
    }
  }

  @Override
  public void groupStart(long group) {
    try {
      Handles.GROUP_START.invokeExact(group);
    } catch (Throwable t) {
      throw fail("fma_group_start", t);
    }
  }

  @Override
  public float groupGetVolume(long group) {
    try {
      return (float) Handles.GROUP_GET_VOLUME.invokeExact(group);
    } catch (Throwable t) {
      throw fail("fma_group_get_volume", t);
    }
  }

  @Override
  public void groupSetVolume(long group, float volume) {
    try {
      Handles.GROUP_SET_VOLUME.invokeExact(group, volume);
    } catch (Throwable t) {
      throw fail("fma_group_set_volume", t);
    }
  }

  @Override
  public void soundUninit(long sound) {
    try {
      Handles.SOUND_UNINIT.invokeExact(sound);
    } catch (Throwable t) {
      throw fail("fma_sound_uninit", t);
    }
  }

  @Override
  public void soundStart(long sound) {
    try {
      Handles.SOUND_START.invokeExact(sound);
    } catch (Throwable t) {
      throw fail("fma_sound_start", t);
    }
  }

  @Override
  public void soundStop(long sound) {
    try {
      Handles.SOUND_STOP.invokeExact(sound);
    } catch (Throwable t) {
      throw fail("fma_sound_stop", t);
    }
  }

  @Override
  public boolean soundIsPlaying(long sound) {
    try {
      return (int) Handles.SOUND_IS_PLAYING.invokeExact(sound) != 0;
    } catch (Throwable t) {
      throw fail("fma_sound_is_playing", t);
    }
  }

  @Override
  public boolean soundIsAtEnd(long sound) {
    try {
      return (int) Handles.SOUND_IS_AT_END.invokeExact(sound) != 0;
    } catch (Throwable t) {
      throw fail("fma_sound_is_at_end", t);
    }
  }

  @Override
  public float soundGetVolume(long sound) {
    try {
      return (float) Handles.SOUND_GET_VOLUME.invokeExact(sound);
    } catch (Throwable t) {
      throw fail("fma_sound_get_volume", t);
    }
  }

  @Override
  public void soundSetVolume(long sound, float volume) {
    try {
      Handles.SOUND_SET_VOLUME.invokeExact(sound, volume);
    } catch (Throwable t) {
      throw fail("fma_sound_set_volume", t);
    }
  }

  @Override
  public void soundSetPitch(long sound, float pitch) {
    try {
      Handles.SOUND_SET_PITCH.invokeExact(sound, pitch);
    } catch (Throwable t) {
      throw fail("fma_sound_set_pitch", t);
    }
  }

  @Override
  public void soundSetPan(long sound, float pan) {
    try {
      Handles.SOUND_SET_PAN.invokeExact(sound, pan);
    } catch (Throwable t) {
      throw fail("fma_sound_set_pan", t);
    }
  }

  @Override
  public float soundGetCursor(long sound) {
    try {
      return (float) Handles.SOUND_GET_CURSOR.invokeExact(sound);
    } catch (Throwable t) {
      throw fail("fma_sound_get_cursor", t);
    }
  }

  @Override
  public void soundSeek(long sound, float seconds) {
    try {
      Handles.SOUND_SEEK.invokeExact(sound, seconds);
    } catch (Throwable t) {
      throw fail("fma_sound_seek", t);
    }
  }

  @Override
  public float soundGetLength(long sound) {
    try {
      return (float) Handles.SOUND_GET_LENGTH.invokeExact(sound);
    } catch (Throwable t) {
      throw fail("fma_sound_get_length", t);
    }
  }

  @Override
  public boolean soundIsLooping(long sound) {
    try {
      return (int) Handles.SOUND_IS_LOOPING.invokeExact(sound) != 0;
    } catch (Throwable t) {
      throw fail("fma_sound_is_looping", t);
    }
  }

  @Override
  public void soundSetLooping(long sound, boolean looping) {
    try {
      Handles.SOUND_SET_LOOPING.invokeExact(sound, looping ? 1 : 0);
    } catch (Throwable t) {
      throw fail("fma_sound_set_looping", t);
    }
  }

  @Override
  public void soundSetPosition(long sound, float x, float y, float z) {
    try {
      Handles.SOUND_SET_POSITION.invokeExact(sound, x, y, z);
    } catch (Throwable t) {
      throw fail("fma_sound_set_position", t);
    }
  }

  /**
   * Returns native memory that holds at least {@code floats} floats, growing it if needed.
   *
   * @param floats How many floats the next call writes.
   * @return The scratch segment.
   */
  @NotNull
  private MemorySegment scratch(int floats) {
    long bytes = Math.max(1L, floats) * Float.BYTES;
    if (scratch.byteSize() < bytes) {
      scratch = Arena.ofAuto().allocate(bytes, Float.BYTES);
    }
    return scratch;
  }

  /**
   * Returns every function shape this binding calls.
   *
   * <p>GraalVM native images only allow foreign calls whose shapes were registered at build time,
   * so the desktop backend's native-image feature registers each of these. Game code never needs
   * it.
   *
   * @return A new array holding each distinct descriptor once.
   */
  @NotNull
  public static FunctionDescriptor[] getDescriptors() {
    return DESCRIPTORS.clone();
  }

  /**
   * Copies the bundled library for this OS and CPU to a temporary file.
   *
   * @return The path of the extracted library.
   * @throws IOException If there is no library for this platform or it cannot be copied.
   */
  @NotNull
  private static Path extract() throws IOException {
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
    boolean arm64 = arch.equals("aarch64") || arch.equals("arm64");
    String subdir;
    String libName;
    if (os.contains("win")) {
      subdir = arm64 ? "windows-arm64" : "windows-x86_64";
      libName = "flixel_miniaudio.dll";
    } else if (os.contains("mac") || os.contains("darwin")) {
      subdir = "macos";
      libName = "libflixel_miniaudio.dylib";
    } else {
      subdir = arm64 ? "linux-arm64" : "linux-x86_64";
      libName = "libflixel_miniaudio.so";
    }
    String resource = NATIVES_ROOT + subdir + "/" + libName;
    try (InputStream in = FlixelMiniAudioFfm.class.getResourceAsStream(resource)) {
      if (in == null) {
        throw new IOException("Bundled miniaudio native not found at '" + resource + "'.");
      }
      String suffix = libName.substring(libName.lastIndexOf('.'));
      Path temp = Files.createTempFile("flixel_miniaudio", suffix);
      temp.toFile().deleteOnExit();
      Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
      return temp.toAbsolutePath();
    }
  }

  /**
   * Binds one C function of the opened library.
   *
   * @param name The C function name.
   * @param descriptor The function's shape.
   * @return A method handle to call with {@code invokeExact}.
   */
  @NotNull
  private static MethodHandle bind(@NotNull String name, @NotNull FunctionDescriptor descriptor) {
    SymbolLookup lookup = library;
    if (lookup == null) {
      throw new IllegalStateException("The miniaudio library is not loaded. Call load() first.");
    }
    MemorySegment symbol = lookup.find(name)
        .orElseThrow(() -> new IllegalStateException("The miniaudio library has no function " + name + "."));
    return Linker.nativeLinker().downcallHandle(symbol, descriptor);
  }

  /**
   * Wraps a failed native call in an unchecked exception, rethrowing an {@link Error} as it is.
   *
   * @param name The C function that failed.
   * @param cause What went wrong.
   * @return The exception to throw.
   */
  @NotNull
  private static IllegalStateException fail(@NotNull String name, @NotNull Throwable cause) {
    if (cause instanceof Error error) {
      throw error;
    }
    return new IllegalStateException("Native call " + name + " failed.", cause);
  }

  /**
   * Holds the bound C functions.
   *
   * <p>It is a separate class so the functions are bound when audio is first used, which is after
   * {@link #load()} opened the library. Keeping them {@code static final} lets the JIT compiler
   * treat each one as a constant.
   */
  private static final class Handles {
    static final MethodHandle ENGINE_INIT = bind("fma_engine_init", J);
    static final MethodHandle ENGINE_UNINIT = bind("fma_engine_uninit", V_J);
    static final MethodHandle ENGINE_SET_VOLUME = bind("fma_engine_set_volume", V_JF);
    static final MethodHandle NODE_ATTACH = bind("fma_node_attach", I_JJJ);
    static final MethodHandle NODE_ATTACH_BUS = bind("fma_node_attach_bus", I_JJIJ);
    static final MethodHandle NODE_SET_OUTPUT_VOLUME = bind("fma_node_set_output_volume", V_JIF);
    static final MethodHandle SPLITTER_INIT = bind("fma_splitter_init", J_JI);
    static final MethodHandle SPLITTER_UNINIT = bind("fma_splitter_uninit", V_J);
    static final MethodHandle EFFECT_INIT = bind("fma_effect_init", J_JIF);
    static final MethodHandle EFFECT_UNINIT = bind("fma_effect_uninit", V_J);
    static final MethodHandle EFFECT_SET_PARAM = bind("fma_effect_set_param", V_JIF);
    static final MethodHandle ANALYZER_GET_WAVEFORM = bind("fma_analyzer_get_waveform", I_JAI);
    static final MethodHandle ANALYZER_GET_FREQUENCIES = bind("fma_analyzer_get_frequencies", I_JAIF);
    static final MethodHandle ANALYZER_GET_PEAK = bind("fma_analyzer_get_peak", F_J);
    static final MethodHandle GROUP_INIT = bind("fma_group_init", J_JJ);
    static final MethodHandle GROUP_UNINIT = bind("fma_group_uninit", V_J);
    static final MethodHandle GROUP_STOP = bind("fma_group_stop", V_J);
    static final MethodHandle GROUP_START = bind("fma_group_start", V_J);
    static final MethodHandle GROUP_GET_VOLUME = bind("fma_group_get_volume", F_J);
    static final MethodHandle GROUP_SET_VOLUME = bind("fma_group_set_volume", V_JF);
    static final MethodHandle SOUND_UNINIT = bind("fma_sound_uninit", V_J);
    static final MethodHandle SOUND_START = bind("fma_sound_start", V_J);
    static final MethodHandle SOUND_STOP = bind("fma_sound_stop", V_J);
    static final MethodHandle SOUND_IS_PLAYING = bind("fma_sound_is_playing", I_J);
    static final MethodHandle SOUND_IS_AT_END = bind("fma_sound_is_at_end", I_J);
    static final MethodHandle SOUND_GET_VOLUME = bind("fma_sound_get_volume", F_J);
    static final MethodHandle SOUND_SET_VOLUME = bind("fma_sound_set_volume", V_JF);
    static final MethodHandle SOUND_SET_PITCH = bind("fma_sound_set_pitch", V_JF);
    static final MethodHandle SOUND_SET_PAN = bind("fma_sound_set_pan", V_JF);
    static final MethodHandle SOUND_GET_CURSOR = bind("fma_sound_get_cursor", F_J);
    static final MethodHandle SOUND_SEEK = bind("fma_sound_seek", V_JF);
    static final MethodHandle SOUND_GET_LENGTH = bind("fma_sound_get_length", F_J);
    static final MethodHandle SOUND_IS_LOOPING = bind("fma_sound_is_looping", I_J);
    static final MethodHandle SOUND_SET_LOOPING = bind("fma_sound_set_looping", V_JI);
    static final MethodHandle SOUND_SET_POSITION = bind("fma_sound_set_position", V_JFFF);
    static final MethodHandle SOUND_LOAD = bind("fma_sound_load", J_JAIJ);
  }
}
