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

import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Sets up a small game in a temporary folder and runs real Gradle builds of it. */
abstract class PluginFunctionalTest {

  static final String TOML = """
      platforms = ["desktop"]

      [app]
      title = "My Game"
      package = "com.example.mygame"
      company = "My Studio"
      version = "0.1.0"
      """;

  @TempDir
  Path dir;

  void setUp(String toml) throws IOException {
    write("settings.gradle", "plugins {\n  id 'org.flixelgdx.project'\n}\nrootProject.name = 'game'\n");
    write("project.toml", toml);
    write("core/build.gradle", "plugins {\n  id 'java-library'\n}\n");
    Files.createDirectories(dir.resolve("desktop"));
  }

  GradleRunner runner(String... arguments) {
    return runner(Map.of(), arguments);
  }

  GradleRunner runner(Map<String, String> variables, String... arguments) {
    Map<String, String> environment = new HashMap<>(System.getenv());
    environment.remove("ANDROID_HOME");
    environment.remove("ANDROID_SDK_ROOT");
    environment.putAll(variables);
    GradleRunner runner = GradleRunner.create()
        .withProjectDir(dir.toFile())
        .withPluginClasspath()
        .withEnvironment(environment)
        .withArguments(arguments);
    String home = System.getProperty("flixel.test.gradleUserHome");
    if (home != null) {
      runner.withTestKitDir(Path.of(home).toFile());
    }
    return runner;
  }

  void write(String relative, String text) throws IOException {
    Path file = dir.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text, StandardCharsets.UTF_8);
  }
}
