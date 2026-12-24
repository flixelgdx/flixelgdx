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

import org.flixelgdx.gradle.project.model.FlixelModule;
import org.flixelgdx.gradle.project.model.FlixelProjectModel;
import org.flixelgdx.gradle.project.model.FlixelRegisteredModule;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.Serializable;
import java.util.List;

/**
 * The values behind the interfaces of the tooling model, see {@link FlixelProjectModel}.
 *
 * <p>Gradle sends them from its own process to the tool, so they are plain and serializable. The tool may have to load
 * these classes, which is why they use nothing from Gradle or the rest of the plugin.
 */
final class ToolingModels {

  private ToolingModels() {}

  /**
   * The answer to a tool.
   *
   * @param core The core module.
   * @param modules The registered platforms and modules.
   * @param profile The selected profile, or an empty string.
   * @param profiles The profile names of the file.
   */
  record Game(FlixelModule core, List<FlixelRegisteredModule> modules, String profile, List<String> profiles)
      implements FlixelProjectModel, Serializable {

    @Override
    public FlixelModule getCore() {
      return core;
    }

    @Override
    public List<FlixelRegisteredModule> getModules() {
      return modules;
    }

    @Override
    public String getProfile() {
      return profile;
    }

    @Override
    public List<String> getProfiles() {
      return profiles;
    }
  }

  /**
   * The core module.
   *
   * @param id The module's ID.
   * @param dir The module's folder.
   */
  record Core(String id, File dir) implements FlixelModule, Serializable {

    @Override
    public String getId() {
      return id;
    }

    @Override
    public String getPath() {
      return ":" + id;
    }

    @Override
    public File getDir() {
      return dir;
    }
  }

  /**
   * A registered platform or module.
   *
   * @param id The module's ID.
   * @param dir The module's folder.
   * @param skipReason Why it was skipped, or {@code null} when it was not.
   * @param runTask The task that starts it, or {@code null} when there is none.
   * @param debugTask The task that starts it in debug mode, or {@code null} when there is none.
   * @param packageTasks The tasks that package it.
   * @param isPlatform Whether it is a platform.
   * @param isBuiltIn Whether FlixelGDX registers it.
   * @param isListed Whether {@code project.toml} lists it.
   * @param isIncluded Whether it is part of the build.
   */
  record Registered(String id, File dir, @Nullable String skipReason, @Nullable String runTask,
      @Nullable String debugTask, List<String> packageTasks, boolean isPlatform, boolean isBuiltIn, boolean isListed,
      boolean isIncluded)
      implements FlixelRegisteredModule, Serializable {

    @Override
    public String getId() {
      return id;
    }

    @Override
    public String getPath() {
      return ":" + id;
    }

    @Override
    public File getDir() {
      return dir;
    }

    @Override
    public String getSkipReason() {
      return skipReason;
    }

    @Override
    public String getRunTask() {
      return runTask;
    }

    @Override
    public String getDebugTask() {
      return debugTask;
    }

    @Override
    public List<String> getPackageTasks() {
      return packageTasks;
    }
  }
}
