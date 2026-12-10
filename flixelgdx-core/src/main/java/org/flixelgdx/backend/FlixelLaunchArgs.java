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

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelList;
import org.flixelgdx.collections.FlixelMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * The options the game was launched with, the same way on every platform.
 *
 * <p>Each platform hands a game its launch options differently: a desktop game gets command-line arguments, an
 * Android game gets extras on the intent that opened it, and a web game gets the query string at the end of its
 * URL. This class gathers all of them into one shape, so game code reads them the same way everywhere. Read it
 * through {@link FlixelRuntimeDevice#getLaunchArgs() Flixel.runtime.getLaunchArgs()}.
 *
 * <p>There are two kinds of values:
 *
 * <ul>
 *   <li><b>Options</b> have a name and a value, such as {@code level} set to {@code "3"}. An option given with
 *       no value, such as a plain {@code --fullscreen}, has the value {@code "true"}.</li>
 *   <li><b>Positional arguments</b> have no name, only a place in the list, such as a file path given on the
 *       command line.</li>
 * </ul>
 *
 * <p>Example (a desktop game started with {@code --level=3 --fullscreen save1.json}, or a web game opened with
 * {@code ?level=3&fullscreen}):
 *
 * <pre>{@code
 * FlixelLaunchArgs args = Flixel.runtime.getLaunchArgs();
 * int level = Integer.parseInt(args.get("level", "1"));
 * boolean fullscreen = args.has("fullscreen");
 * String saveFile = args.getPositionalCount() > 0 ? args.getPositional(0) : null;
 * }</pre>
 *
 * <p>Instances never change after they are built. Backends create them with {@link #parse(String...)} or a
 * {@link Builder}.
 */
public final class FlixelLaunchArgs {

  /** Launch arguments with no options and no positional arguments. */
  public static final FlixelLaunchArgs EMPTY = new Builder().build();

  private final FlixelMap<String, String> options;
  private final FlixelArray<String> keys;
  private final FlixelArray<String> positional;

  private FlixelLaunchArgs(
      FlixelMap<String, String> options, FlixelArray<String> keys, FlixelArray<String> positional) {
    this.options = options;
    this.keys = keys;
    this.positional = positional;
  }

  /**
   * Reads command-line style arguments.
   *
   * <p>The rules are:
   *
   * <ul>
   *   <li>{@code --name=value} sets the option {@code name} to {@code value}. The value may be empty.</li>
   *   <li>{@code --name} on its own sets the option {@code name} to {@code "true"}.</li>
   *   <li>A lone {@code --} ends the options: everything after it is positional, even if it starts with
   *       {@code --}.</li>
   *   <li>Anything else, including a single-dash argument such as {@code -v} and a nameless {@code --=value}, is
   *       positional.</li>
   *   <li>When an option is given twice, the last value wins. {@code null} entries are skipped.</li>
   * </ul>
   *
   * @param args The arguments, for example the ones passed to {@code main}; may be {@code null}.
   * @return The parsed launch arguments; never {@code null}.
   */
  @NotNull
  public static FlixelLaunchArgs parse(@Nullable String... args) {
    Builder builder = new Builder();
    if (args == null) {
      return builder.build();
    }
    boolean optionsEnded = false;
    for (String arg : args) {
      if (arg == null) {
        continue;
      }
      if (optionsEnded || !arg.startsWith("--")) {
        builder.addPositional(arg);
        continue;
      }
      if (arg.length() == 2) {
        optionsEnded = true;
        continue;
      }
      int equals = arg.indexOf('=');
      if (equals < 0) {
        builder.put(arg.substring(2), "true");
      } else if (equals == 2) {
        builder.addPositional(arg);
      } else {
        builder.put(arg.substring(2, equals), arg.substring(equals + 1));
      }
    }
    return builder.build();
  }

  /**
   * Returns the value of an option.
   *
   * @param key The option's name, without any leading dashes.
   * @return The option's value, or {@code null} when it was not given.
   */
  @Nullable
  public String get(@NotNull String key) {
    return options.get(key);
  }

  /**
   * Returns the value of an option, or a fallback when it was not given.
   *
   * @param key The option's name, without any leading dashes.
   * @param fallback The value to return when the option was not given.
   * @return The option's value, or {@code fallback}.
   */
  @NotNull
  public String get(@NotNull String key, @NotNull String fallback) {
    String value = options.get(key);
    return value != null ? value : fallback;
  }

  /**
   * Returns {@code true} when the option was given, with or without a value.
   *
   * @param key The option's name, without any leading dashes.
   * @return {@code true} if the option was given, {@code false} otherwise.
   */
  public boolean has(@NotNull String key) {
    return options.containsKey(key);
  }

  /**
   * Returns how many positional arguments were given.
   *
   * @return The number of positional arguments.
   */
  public int getPositionalCount() {
    return positional.getSize();
  }

  /**
   * Returns a positional argument.
   *
   * @param index The argument's place in the list, starting at {@code 0}.
   * @return The argument.
   * @throws IndexOutOfBoundsException If {@code index} is negative or not less than
   *     {@link #getPositionalCount()}.
   */
  @NotNull
  public String getPositional(int index) {
    if (index < 0 || index >= positional.getSize()) {
      throw new IndexOutOfBoundsException(
          "Positional argument " + index + " does not exist; there are " + positional.getSize() + ".");
    }
    return positional.get(index);
  }

  /**
   * Lists the names of every option that was given, in the order they first appeared.
   *
   * @return The option names; never {@code null}. Do not modify it.
   */
  @NotNull
  public FlixelList<String> getKeys() {
    return keys;
  }

  /**
   * Collects options and positional arguments, for backends that read them from somewhere other than a
   * command line, such as an Android intent or a URL query string.
   *
   * <p>Example:
   *
   * <pre>{@code
   * FlixelLaunchArgs args = new FlixelLaunchArgs.Builder()
   *     .put("level", "3")
   *     .addPositional("save1.json")
   *     .build();
   * }</pre>
   */
  public static final class Builder {

    private FlixelMap<String, String> options = new FlixelMap<>();
    private FlixelArray<String> keys = new FlixelArray<>(String[]::new);
    private FlixelArray<String> positional = new FlixelArray<>(String[]::new);

    /**
     * Sets an option. Setting the same option again replaces its value but keeps its original place in
     * {@link FlixelLaunchArgs#getKeys()}.
     *
     * @param key The option's name.
     * @param value The option's value.
     * @return This builder, for chaining.
     * @throws NullPointerException If {@code key} or {@code value} is {@code null}.
     */
    @NotNull
    public Builder put(@NotNull String key, @NotNull String value) {
      Objects.requireNonNull(key, "The launch option name cannot be null.");
      Objects.requireNonNull(value, "The launch option value cannot be null.");
      if (options.put(key, value) == null) {
        keys.add(key);
      }
      return this;
    }

    /**
     * Adds a positional argument at the end of the list.
     *
     * @param value The argument.
     * @return This builder, for chaining.
     * @throws NullPointerException If {@code value} is {@code null}.
     */
    @NotNull
    public Builder addPositional(@NotNull String value) {
      Objects.requireNonNull(value, "The positional launch argument cannot be null.");
      positional.add(value);
      return this;
    }

    /**
     * Creates the launch arguments. The builder starts empty again afterward, so the result never changes.
     *
     * @return The launch arguments; never {@code null}.
     */
    @NotNull
    public FlixelLaunchArgs build() {
      FlixelLaunchArgs args = new FlixelLaunchArgs(options, keys, positional);
      options = new FlixelMap<>();
      keys = new FlixelArray<>(String[]::new);
      positional = new FlixelArray<>(String[]::new);
      return args;
    }
  }
}
