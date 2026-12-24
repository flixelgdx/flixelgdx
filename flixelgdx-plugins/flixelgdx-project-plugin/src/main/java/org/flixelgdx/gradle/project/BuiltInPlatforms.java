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

import org.gradle.api.NamedDomainObjectContainer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The platforms FlixelGDX itself supports, which every game can list without registering them.
 *
 * <p>They are ordinary entries of the {@link GameSettings} block, so a settings file can change them the same way it
 * sets up its own.
 */
final class BuiltInPlatforms {

  /** The IDs, in the order error messages list them. */
  static final List<String> IDS = List.of("desktop", "html5", "android");

  /**
   * The tasks each platform names by default. A game does not have to have them, such as {@code packageAll} without the
   * packagr plugin, so a missing one is not a mistake.
   */
  private static final Map<String, Set<String>> DEFAULT_TASKS = Map.of(
      "desktop", Set.of("run", "debug", "packageAll"),
      "html5", Set.of("run", "debug", "package"),
      "android", Set.of("installDebug", "assembleRelease", "bundleRelease"));

  private BuiltInPlatforms() {}

  /**
   * Registers the platforms.
   *
   * @param platforms The platforms of the settings file.
   * @param androidSdk The Android SDK folder that was found, or {@code null} when there is none.
   */
  static void register(NamedDomainObjectContainer<GameModule> platforms, @Nullable String androidSdk) {
    platforms.register("desktop", platform -> {
      platform.getRunTask().convention("run");
      platform.getDebugTask().convention("debug");
      platform.getPackageTask().convention("packageAll");
    });
    platforms.register("html5", platform -> {
      platform.getRunTask().convention("run");
      platform.getDebugTask().convention("debug");
      platform.getPackageTask().convention("package");
    });
    platforms.register("android", platform -> {
      platform.getRunTask().convention("installDebug");
      platform.getPackageTask().convention("assembleRelease");
      platform.addTask(new ModuleTask("bundleRelease", "Bundle", true));
      platform.require(androidSdk(androidSdk));
    });
  }

  /**
   * Tells whether a task name is one a platform has by default, instead of one the settings file chose.
   *
   * @param id The ID of a platform or module.
   * @param task The task name.
   * @return {@code true} for a default of a built-in platform.
   */
  static boolean isDefaultTask(String id, String task) {
    return DEFAULT_TASKS.getOrDefault(id, Set.of()).contains(task);
  }

  private static ModuleRequirement androidSdk(@Nullable String folder) {
    return new ModuleRequirement(() -> folder != null, "no Android SDK was found",
        "Install the Android SDK (for example through Android Studio) and set sdk.dir in local.properties next to the "
            + "settings file, or set the ANDROID_HOME environment variable.",
        "Android SDK at " + folder,
        "Android SDK: not found, so the android module was skipped. Install Android Studio, then set sdk.dir in "
            + "local.properties next to the settings file, or set the ANDROID_HOME environment variable.");
  }
}
