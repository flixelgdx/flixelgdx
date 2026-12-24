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

import org.gradle.api.GradleException;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The platforms a game can list in its {@code project.toml}, looked up by their ID.
 *
 * <p>Think of it as the menu the {@code platforms} list orders from: the file only names a platform, and the registry
 * says what that name stands for. Every part of the plugin that treats platforms differently asks the registry, so a
 * platform is described in one place.
 */
final class PlatformRegistry {

  private final Map<String, PlatformDefinition> platforms = new LinkedHashMap<>();

  /**
   * Creates a registry.
   *
   * @param definitions The platforms, in the order error messages list them.
   */
  PlatformRegistry(List<PlatformDefinition> definitions) {
    for (PlatformDefinition definition : definitions) {
      platforms.put(definition.id(), definition);
    }
  }

  /**
   * Creates the registry of the platforms FlixelGDX itself supports.
   *
   * @param androidSdk The Android SDK folder that was found, or {@code null} when there is none.
   * @return The registry with {@code desktop}, {@code html5} and {@code android}.
   */
  static PlatformRegistry builtIn(@Nullable String androidSdk) {
    PlatformRequirement sdk = new PlatformRequirement(() -> androidSdk != null, "no Android SDK was found",
        "Install the Android SDK (for example through Android Studio) and set sdk.dir in local.properties next to the "
            + "settings file, or set the ANDROID_HOME environment variable.",
        "Android SDK at " + androidSdk,
        "Android SDK: not found, so the android module was skipped. Install Android Studio, then set sdk.dir in "
            + "local.properties next to the settings file, or set the ANDROID_HOME environment variable.");
    return new PlatformRegistry(List.of(
        new PlatformDefinition("desktop",
            List.of(new PlatformTask("run", "", false), new PlatformTask("packageAll", "Package", true)), List.of()),
        new PlatformDefinition("html5",
            List.of(new PlatformTask("run", "", false), new PlatformTask("package", "Package", true)), List.of()),
        new PlatformDefinition("android",
            List.of(new PlatformTask("installDebug", "", false), new PlatformTask("assembleRelease", "Package", true),
                new PlatformTask("bundleRelease", "Bundle", true)),
            List.of(sdk))));
  }

  /**
   * Finds a platform.
   *
   * @param id The platform's ID, such as {@code desktop}.
   * @return The platform, or {@code null} when none has that ID.
   */
  @Nullable
  PlatformDefinition find(String id) {
    return platforms.get(id);
  }

  /**
   * Checks that every listed platform exists.
   *
   * @param field The key the list was read from, named in the error message.
   * @param ids The listed platform IDs.
   * @throws GradleException if one of the IDs is not a platform.
   */
  void check(String field, List<String> ids) {
    for (String id : ids) {
      if (platforms.containsKey(id)) {
        continue;
      }
      throw new GradleException("Invalid " + field + " in project.toml: \"" + id + "\" is not "
          + (id.equals("ios") ? "supported yet" : "a platform") + ". Use " + choices() + ".");
    }
  }

  /** Lists the known IDs the way a sentence does, such as {@code "desktop", "html5" or "android"}. */
  private String choices() {
    StringBuilder out = new StringBuilder();
    int left = platforms.size();
    for (String id : platforms.keySet()) {
      out.append('"').append(id).append('"');
      left--;
      if (left > 0) {
        out.append(left == 1 ? " or " : ", ");
      }
    }
    return out.toString();
  }
}
