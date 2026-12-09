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

import java.util.Objects;

/**
 * Names the program that is executing the game's code, using an open, extensible ID string.
 *
 * <p>FlixelGDX games are written in Java, but Java code can be run in very different ways. On a desktop, a Java
 * virtual machine ({@link #JVM}) runs it. On Android, the Android runtime ({@link #ART}) runs it. In a browser,
 * TeaVM has translated it ahead of time into JavaScript ({@link #TEAVM_JS}) or WebAssembly ({@link #TEAVM_WASM}).
 * A GraalVM native image ({@link #NATIVE_IMAGE}) has compiled it straight into machine code.
 *
 * <p>This is a different question from {@link FlixelRuntimeEnvironment}, which says how the game was packaged (an
 * IDE launch, a JAR, an installed app). For example, a packaged JAR and an IDE launch both run on the {@link #JVM}.
 *
 * <p>This is not an enum, so a custom backend with its own way of running Java can name itself with
 * {@link #of(String)}. Every ID is interned, so you can compare with {@code ==}:
 *
 * <pre>{@code
 * if (Flixel.runtime.getKind() == FlixelRuntimeKind.TEAVM_WASM) {
 *   // Running as WebAssembly in a browser.
 * }
 * }</pre>
 *
 * @see FlixelRuntimeDevice#getKind()
 */
public final class FlixelRuntimeKind {

  // Declared first on purpose: the constants below register themselves in it while the class initializes.
  private static final FlixelMap<String, FlixelRuntimeKind> REGISTRY = new FlixelMap<>();

  /** A Java virtual machine, such as HotSpot, running the game's bytecode. */
  public static final FlixelRuntimeKind JVM = of("JVM");

  /** The Android runtime, which runs the game's code on Android devices. */
  public static final FlixelRuntimeKind ART = of("ART");

  /** TeaVM's JavaScript output, running in a browser. */
  public static final FlixelRuntimeKind TEAVM_JS = of("TeaVM-JS");

  /** TeaVM's WebAssembly output, running in a browser. */
  public static final FlixelRuntimeKind TEAVM_WASM = of("TeaVM-Wasm");

  /** A GraalVM native image: the game's code compiled ahead of time into a native executable. */
  public static final FlixelRuntimeKind NATIVE_IMAGE = of("NativeImage");

  /** The runtime could not be identified. */
  public static final FlixelRuntimeKind UNKNOWN = of("Unknown");

  private final String id;

  private FlixelRuntimeKind(String id) {
    this.id = id;
  }

  /**
   * Returns the canonical runtime kind for the given ID, creating and interning it on first use.
   *
   * <p>Calling this twice with the same ID returns the very same instance, so results compare equal with
   * {@code ==}. Use this to define a custom runtime kind, or to look one up by ID.
   *
   * @param id The runtime kind ID, for example {@code "JVM"}; must not be {@code null}.
   * @return The one shared {@link FlixelRuntimeKind} for that ID.
   * @throws NullPointerException If {@code id} is {@code null}.
   */
  @NotNull
  public static FlixelRuntimeKind of(@NotNull String id) {
    Objects.requireNonNull(id, "The provided runtime kind ID cannot be null.");
    FlixelRuntimeKind existing = REGISTRY.get(id);
    if (existing != null) {
      return existing;
    }
    FlixelRuntimeKind created = new FlixelRuntimeKind(id);
    REGISTRY.put(id, created);
    return created;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof FlixelRuntimeKind)) {
      return false;
    }
    return id.equals(((FlixelRuntimeKind) other).id);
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
   * Returns the runtime kind's ID string (for example, {@code "JVM"}). Never {@code null}.
   *
   * @return The runtime kind ID string, never {@code null}.
   */
  @NotNull
  public String getId() {
    return id;
  }
}
