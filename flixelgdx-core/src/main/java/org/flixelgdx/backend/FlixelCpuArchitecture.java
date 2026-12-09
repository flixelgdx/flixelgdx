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
package org.flixelgdx.backend;

import org.flixelgdx.collections.FlixelMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Names the kind of processor (CPU) the machine has, using an open, extensible ID string.
 *
 * <p>Different processors understand different machine code. Most desktops use {@link #X86_64}, while
 * phones, Apple Silicon Macs, and many single-board computers use {@link #AARCH64}. Games rarely need to
 * know this, but it is useful in bug reports, and when a game ships its own native libraries for each
 * kind of processor.
 *
 * <p>This is not an enum because new processor families keep appearing. The framework provides the
 * common ones as constants, and {@link #parse(String)} turns any other name the system reports (such as
 * {@code "ppc64le"}) into its own interned ID, so nothing is lost. Every ID is interned, so you can compare
 * with {@code ==}:
 *
 * <pre>{@code
 * if (Flixel.host.getCpuArchitecture() == FlixelCpuArchitecture.AARCH64) {
 *   // Running on a 64-bit ARM processor.
 * }
 * }</pre>
 *
 * <p>This describes the machine's processor, not how the game's code runs. A game compiled to WebAssembly
 * still runs on a real processor underneath; the browser simply does not say which one, so the web reports
 * {@link #UNKNOWN}.
 *
 * @see FlixelHostIntegration#getCpuArchitecture()
 */
public final class FlixelCpuArchitecture {

  // Declared first on purpose: the constants below register themselves in it while the class initializes.
  private static final FlixelMap<String, FlixelCpuArchitecture> REGISTRY = new FlixelMap<>();

  /** 64-bit Intel and AMD processors, used by most desktop and laptop computers. */
  public static final FlixelCpuArchitecture X86_64 = of("x86_64");

  /** 32-bit Intel and AMD processors, found on older computers. */
  public static final FlixelCpuArchitecture X86 = of("x86");

  /** 64-bit ARM processors, used by phones, tablets, and Apple Silicon Macs. */
  public static final FlixelCpuArchitecture AARCH64 = of("aarch64");

  /** 32-bit ARM processors, found on older phones and small boards. */
  public static final FlixelCpuArchitecture ARM = of("arm");

  /** 64-bit RISC-V processors. */
  public static final FlixelCpuArchitecture RISCV64 = of("riscv64");

  /** The processor could not be identified, typically because the platform cannot report it. */
  public static final FlixelCpuArchitecture UNKNOWN = of("Unknown");

  private final String id;

  private FlixelCpuArchitecture(String id) {
    this.id = id;
  }

  /**
   * Returns the canonical architecture for the given ID, creating and interning it on first use.
   *
   * <p>Calling this twice with the same ID returns the very same instance, so results compare equal with
   * {@code ==}. The ID is used exactly as given. To turn a name reported by the system (which may use one of
   * several spellings) into the right constant, use {@link #parse(String)} instead.
   *
   * @param id The architecture ID, for example {@code "aarch64"}; must not be {@code null}.
   * @return The one shared {@link FlixelCpuArchitecture} for that ID.
   * @throws NullPointerException If {@code id} is {@code null}.
   */
  @NotNull
  public static FlixelCpuArchitecture of(@NotNull String id) {
    Objects.requireNonNull(id, "The provided CPU architecture ID cannot be null.");
    FlixelCpuArchitecture existing = REGISTRY.get(id);
    if (existing != null) {
      return existing;
    }
    FlixelCpuArchitecture created = new FlixelCpuArchitecture(id);
    REGISTRY.put(id, created);
    return created;
  }

  /**
   * Converts a processor name reported by the system into an architecture.
   *
   * <p>Systems spell the same processor in different ways: Java on Windows says {@code "amd64"} where Linux
   * says {@code "x86_64"}, and Android lists ABIs such as {@code "arm64-v8a"}. This method knows the common
   * spellings and returns the matching constant. Matching ignores case and surrounding whitespace. A name it
   * does not recognize is returned as its own interned architecture, so the information is kept. A
   * {@code null} or blank name returns {@link #UNKNOWN}.
   *
   * <p>Example:
   *
   * <pre>{@code
   * FlixelCpuArchitecture arch = FlixelCpuArchitecture.parse(System.getProperty("os.arch"));
   * }</pre>
   *
   * @param name The name to convert, or {@code null}.
   * @return The matching architecture; never {@code null}.
   */
  @NotNull
  public static FlixelCpuArchitecture parse(@Nullable String name) {
    if (name == null) {
      return UNKNOWN;
    }
    String n = name.trim();
    if (n.isEmpty()) {
      return UNKNOWN;
    }
    if (matches(n, "x86_64", "amd64", "x64", "x86-64")) {
      return X86_64;
    }
    if (matches(n, "x86", "i386", "i486", "i586", "i686")) {
      return X86;
    }
    if (matches(n, "aarch64", "arm64", "arm64-v8a")) {
      return AARCH64;
    }
    if (matches(n, "arm", "armv7", "armv7l", "armv7a", "armeabi", "armeabi-v7a")) {
      return ARM;
    }
    if (matches(n, "riscv64", "riscv")) {
      return RISCV64;
    }
    return of(n);
  }

  private static boolean matches(String name, String... options) {
    for (String option : options) {
      if (name.equalsIgnoreCase(option)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof FlixelCpuArchitecture)) {
      return false;
    }
    return id.equals(((FlixelCpuArchitecture) other).id);
  }

  @Override
  public int hashCode() {
    return id.hashCode();
  }

  @Override
  public String toString() {
    return id;
  }

  /**
   * Returns the architecture's ID string (for example, {@code "aarch64"}). Never {@code null}.
   *
   * @return The architecture ID string, never {@code null}.
   */
  @NotNull
  public String getId() {
    return id;
  }
}
