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

import org.flixelgdx.collections.FlixelList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Helpers that backends share when they implement {@link FlixelRuntimeDevice#requestSingleInstance(String)}.
 *
 * <p>Game code never uses this class directly. A backend checks the game's ID with {@link #checkId(String)}, turns
 * it into a safe file name with {@link #toFileName(String)}, and sends launch arguments from the second copy of the
 * game to the first with {@link #toArgs(FlixelLaunchArgs)}, which the first copy reads back with
 * {@link FlixelLaunchArgs#parse(String...)}.
 */
public final class FlixelSingleInstance {

  private FlixelSingleInstance() {}

  /**
   * Checks that a single-instance ID can be used.
   *
   * @param id The ID to check.
   * @throws NullPointerException If {@code id} is {@code null}.
   * @throws IllegalArgumentException If {@code id} is empty or only whitespace.
   */
  public static void checkId(@NotNull String id) {
    Objects.requireNonNull(id, "The single-instance ID cannot be null.");
    if (id.trim().isEmpty()) {
      throw new IllegalArgumentException("The single-instance ID cannot be blank.");
    }
  }

  /**
   * Turns a single-instance ID into a name that is safe to use for files on every operating system.
   *
   * <p>Letters, digits, dots, hyphens, and underscores are kept; every other character becomes an underscore. For
   * example, {@code "com.example/My Game"} becomes {@code "com.example_My_Game"}.
   *
   * @param id The ID; must not be {@code null} or blank.
   * @return The safe file name.
   * @throws NullPointerException If {@code id} is {@code null}.
   * @throws IllegalArgumentException If {@code id} is empty or only whitespace.
   */
  @NotNull
  public static String toFileName(@NotNull String id) {
    checkId(id);
    char[] chars = id.trim().toCharArray();
    for (int i = 0; i < chars.length; i++) {
      char c = chars[i];
      boolean safe = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
          || c == '.' || c == '-' || c == '_';
      if (!safe) {
        chars[i] = '_';
      }
    }
    return new String(chars);
  }

  /**
   * Writes launch arguments back out as command-line arguments, so they can be sent to another copy of the game.
   *
   * <p>Each option becomes {@code --name=value}, then a lone {@code --}, then the positional arguments. Reading the
   * result with {@link FlixelLaunchArgs#parse(String...)} gives back the same options and positional arguments, as
   * long as no option name contains {@code =} (names read by {@link FlixelLaunchArgs#parse(String...)} never do).
   *
   * @param args The launch arguments to write.
   * @return The arguments as strings; never {@code null}.
   * @throws NullPointerException If {@code args} is {@code null}.
   */
  @NotNull
  public static String[] toArgs(@NotNull FlixelLaunchArgs args) {
    Objects.requireNonNull(args, "The launch arguments cannot be null.");
    FlixelList<String> keys = args.getKeys();
    int positional = args.getPositionalCount();
    String[] out = new String[keys.getSize() + 1 + positional];
    int n = 0;
    for (int i = 0; i < keys.getSize(); i++) {
      String key = keys.get(i);
      out[n++] = option(key, args.get(key, ""));
    }
    out[n++] = "--";
    for (int i = 0; i < positional; i++) {
      out[n++] = args.getPositional(i);
    }
    return out;
  }

  private static String option(String key, String value) {
    return "--" + key + "=" + value;
  }
}
