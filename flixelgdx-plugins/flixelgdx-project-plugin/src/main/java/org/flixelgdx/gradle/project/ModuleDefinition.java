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
package org.flixelgdx.gradle.project;

import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.List;

/**
 * What the build knows about one registered platform or module once the settings file has run.
 *
 * <p>It is plain data on purpose. The conditions of a {@link GameModule} are code from the settings file, which must
 * not be kept around after the settings file ran because the configuration cache cannot store them.
 *
 * @param id The name used in {@code project.toml}, which is also the name of the module.
 * @param platform Whether it is a platform, {@code false} for an entry of {@code modules}.
 * @param dir The module's folder.
 * @param debugTask The module's own task that starts it in debug mode, or {@code null} when none is set.
 * @param tasks The tasks the module gets for each profile.
 */
record ModuleDefinition(String id, boolean platform, File dir, @Nullable String debugTask, List<ModuleTask> tasks) {

  ModuleDefinition {
    tasks = List.copyOf(tasks);
  }

  /** The key of {@code project.toml} and block of the settings file it belongs to. */
  String group() {
    return platform ? "platforms" : "modules";
  }

  /** What it is called in messages. */
  String kind() {
    return platform ? "platform" : "module";
  }
}
