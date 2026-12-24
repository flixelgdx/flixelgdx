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
package org.flixelgdx.gradle.project.model;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A platform or another module that is registered in the settings file, see {@link FlixelProjectModel}.
 *
 * <p>It is always in one of three states:
 *
 * <ul>
 *   <li><b>Included:</b> {@link #isIncluded()} is {@code true}, so the build has a project for it.</li>
 *   <li><b>Skipped:</b> {@link #isListed()} is {@code true} but {@link #isIncluded()} is not, because this computer
 *       cannot build it. {@link #getSkipReason()} says why.</li>
 *   <li><b>Not listed:</b> {@link #isListed()} is {@code false}. The game could use it, but {@code project.toml} (or
 *       the selected profile) does not ask for it.</li>
 * </ul>
 */
public interface FlixelRegisteredModule extends FlixelModule {

  /**
   * Tells whether it is a platform the game runs on.
   *
   * @return {@code true} for a platform, {@code false} for any other module, such as a level editor.
   */
  boolean isPlatform();

  /**
   * Tells whether it is one of the platforms FlixelGDX registers itself, such as {@code desktop}.
   *
   * @return {@code true} for a built-in platform, even when the settings file changed it.
   */
  boolean isBuiltIn();

  /**
   * Tells whether {@code project.toml} lists it, with the selected profile applied.
   *
   * @return {@code true} when it is listed.
   */
  boolean isListed();

  /**
   * Tells whether it is part of the build.
   *
   * @return {@code true} when it is listed and this computer can build it.
   */
  boolean isIncluded();

  /**
   * Returns why it is listed but not included.
   *
   * @return The reason and how to fix it, in full sentences, or {@code null} when it was not skipped.
   */
  @Nullable
  String getSkipReason();

  /**
   * Returns the module's own task that starts it.
   *
   * @return The name of the task without a path, such as {@code run}, or {@code null} when there is none.
   */
  @Nullable
  String getRunTask();

  /**
   * Returns the module's own task that starts it in debug mode, which the FlixelGDX debugger can connect to.
   *
   * @return The name of the task without a path, such as {@code debug}, or {@code null} when there is none.
   */
  @Nullable
  String getDebugTask();

  /**
   * Returns the module's own tasks that package it.
   *
   * @return The names of the tasks without a path, such as {@code packageAll}. Empty when there are none.
   */
  List<String> getPackageTasks();
}
