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
 * Describes how the game's code is being loaded, using an open, extensible ID string.
 *
 * <p>This describes the shape of the running program (is it a loose classpath, a packaged JAR, an
 * IDE launch, a native executable), which is a separate question from {@link FlixelRuntimeMode}. {@code FlixelRuntimeMode}
 * says whether the game was started in test, debug, or release; this class says how the classes and
 * assets are physically laid out on the current platform.
 *
 * <p>This is intentionally not an enum. An enum is a fixed, closed set: it can only ever hold the
 * layouts the framework hard-codes, so a power user shipping their own backend or packaging format
 * could never name theirs. An ID-string identity has no such ceiling. The framework provides the
 * common environments as constants, and anyone can mint a new one with {@link #of(String)} without
 * the framework needing to know it exists.
 *
 * <p>Read the current environment from {@link FlixelRuntimeDevice#getEnvironment() Flixel.runtime.getEnvironment()}. Every ID is
 * interned, so the same ID always yields the exact same instance, and you can compare with
 * {@code ==}:
 *
 * <pre>{@code
 * if (Flixel.runtime.getEnvironment() == FlixelRuntimeEnvironment.BUNDLED) {
 *   // Running from a self-contained build that ships its own Java runtime.
 * }
 * }</pre>
 *
 * <p>To define a custom environment, hold a constant your backend returns:
 *
 * <pre>{@code
 * public static final FlixelRuntimeEnvironment MY_LAUNCHER = FlixelRuntimeEnvironment.of("MyLauncher");
 * }</pre>
 *
 * <p>Platforms that cannot classify their layout report {@link #UNKNOWN}.
 *
 * @see FlixelRuntimeDevice#getEnvironment()
 */
public final class FlixelRuntimeEnvironment {

  // Declared first on purpose: the constants below register themselves in it while the class initializes.
  private static final FlixelMap<String, FlixelRuntimeEnvironment> REGISTRY = new FlixelMap<>();

  /** The game is running from an IDE launch (IntelliJ, Eclipse, and similar). */
  public static final FlixelRuntimeEnvironment IDE = of("IDE");

  /** The game is running from a packaged distribution JAR on a Java runtime installed separately. */
  public static final FlixelRuntimeEnvironment JAR = of("JAR");

  /**
   * The game is running from a self-contained build that ships its own Java runtime next to the game
   * JAR, such as the output of the {@code packagr} Gradle plugin.
   */
  public static final FlixelRuntimeEnvironment BUNDLED = of("Bundled");

  /** The game was compiled ahead of time into a native executable, such as a GraalVM native image. */
  public static final FlixelRuntimeEnvironment NATIVE_IMAGE = of("NativeImage");

  /** The game is running as an installed Android app package. */
  public static final FlixelRuntimeEnvironment APK = of("APK");

  /** The game is running from a plain classpath (loose class output, no packaging). */
  public static final FlixelRuntimeEnvironment CLASSPATH = of("Classpath");

  /** The game is running inside a browser tab. */
  public static final FlixelRuntimeEnvironment BROWSER = of("Browser");

  /** The layout could not be classified, typically because the platform cannot report it. */
  public static final FlixelRuntimeEnvironment UNKNOWN = of("Unknown");

  private final String id;

  private FlixelRuntimeEnvironment(String id) {
    this.id = id;
  }

  /**
   * Returns the canonical environment for the given ID, creating and interning it on first use.
   *
   * <p>Calling this twice with the same ID returns the very same instance, so results compare equal
   * with {@code ==}. Use this to define a custom environment, or to look one up by ID.
   *
   * @param id The environment ID, for example {@code "JAR"}; must not be {@code null}.
   * @return The one shared {@link FlixelRuntimeEnvironment} for that ID.
   * @throws NullPointerException If {@code id} is {@code null}.
   */
  @NotNull
  public static FlixelRuntimeEnvironment of(@NotNull String id) {
    Objects.requireNonNull(id, "The provided runtime environment ID cannot be null.");
    FlixelRuntimeEnvironment existing = REGISTRY.get(id);
    if (existing != null) {
      return existing;
    }
    FlixelRuntimeEnvironment created = new FlixelRuntimeEnvironment(id);
    REGISTRY.put(id, created);
    return created;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof FlixelRuntimeEnvironment)) {
      return false;
    }
    return id.equals(((FlixelRuntimeEnvironment) other).id);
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
   * Returns the environment's ID string (for example, {@code "JAR"}). Never {@code null}.
   *
   * @return The environment ID string, never {@code null}.
   */
  @NotNull
  public String getId() {
    return id;
  }
}
