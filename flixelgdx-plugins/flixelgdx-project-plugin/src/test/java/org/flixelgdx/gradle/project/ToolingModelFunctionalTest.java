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

import org.flixelgdx.gradle.project.model.FlixelProjectModel;
import org.flixelgdx.gradle.project.model.FlixelRegisteredModule;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.tooling.GradleConnector;
import org.gradle.tooling.ProjectConnection;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fetches the model from a real build through the Tooling API, like an IDE does while it loads the project. */
class ToolingModelFunctionalTest extends PluginFunctionalTest {

  @Test
  void aToolSeesWhatTheSettingsFileRegisters() throws IOException {
    setUp("platforms = [\"desktop\", \"switch\"]\nmodules = [\"engine\"]\n"
        + TOML.replace("platforms = [\"desktop\"]\n", "") + "\n[profile.demo]\nplatforms = [\"desktop\"]\n");
    // The Tooling API has no withPluginClasspath(), so the settings file gets the plugin's files itself.
    write("settings.gradle", """
        buildscript {
          dependencies {
            classpath files(PLUGIN)
          }
        }

        apply plugin: 'org.flixelgdx.project'

        rootProject.name = 'game'

        game {
          platforms {
            register('switch') {
              dir = file('platforms/switch')
              requires('The Switch SDK was not found. Set SWITCH_SDK.') { false }
              runTask = 'deploy'
              debugTask = 'deployDebug'
              packageTask = 'bundleRom'
            }
          }
          modules {
            register('engine')
            register('tools')
          }
        }
        """.replace("PLUGIN", pluginFiles()));
    Files.createDirectories(dir.resolve("engine"));

    GradleConnector connector = GradleConnector.newConnector().forProjectDirectory(dir.toFile());
    String home = System.getProperty("flixel.test.gradleUserHome");
    if (home != null) {
      connector.useGradleUserHomeDir(new File(home));
    }
    try {
      // Closed by disconnect(), which also stops the Gradle process and only knows connections that are still open.
      ProjectConnection connection = connector.connect();

      check(connection.getModel(FlixelProjectModel.class));

      String included = connection.action(new ListModulesAction())
          .withArguments("-Pflixel.profile=demo", "--configuration-cache")
          .run();
      assertEquals("demo: desktop engine", included);
    } finally {
      connector.disconnect();
    }
  }

  private void check(FlixelProjectModel model) throws IOException {
    File root = dir.toFile().getCanonicalFile();
    assertEquals(":core", model.getCore().getPath());
    assertEquals(new File(root, "core"), model.getCore().getDir());
    assertEquals("", model.getProfile());
    assertEquals(List.of("demo"), model.getProfiles());

    List<String> ids = new ArrayList<>();
    for (FlixelRegisteredModule module : model.getModules()) {
      ids.add(module.getId());
    }
    assertEquals(List.of("desktop", "html5", "android", "switch", "engine", "tools"), ids);

    FlixelRegisteredModule desktop = model.getModules().get(0);
    assertTrue(desktop.isPlatform() && desktop.isBuiltIn() && desktop.isListed() && desktop.isIncluded());
    assertEquals("run", desktop.getRunTask());
    assertEquals("debug", desktop.getDebugTask());
    assertEquals(List.of("packageAll"), desktop.getPackageTasks());

    FlixelRegisteredModule console = model.getModules().get(3);
    assertEquals(":switch", console.getPath());
    assertEquals(new File(root, "platforms/switch"), console.getDir());
    assertTrue(console.isPlatform() && console.isListed());
    assertFalse(console.isBuiltIn() || console.isIncluded());
    assertEquals("The switch module was skipped: The Switch SDK was not found. Set SWITCH_SDK.",
        console.getSkipReason());
    assertEquals("deploy", console.getRunTask());
    assertEquals("deployDebug", console.getDebugTask());
    assertEquals(List.of("bundleRom"), console.getPackageTasks());

    FlixelRegisteredModule engine = model.getModules().get(4);
    assertTrue(engine.isIncluded() && !engine.isPlatform());
    assertNull(engine.getRunTask());
    assertNull(engine.getDebugTask());

    FlixelRegisteredModule tools = model.getModules().get(5);
    assertFalse(tools.isListed() || tools.isIncluded());
    assertNull(tools.getSkipReason());
  }

  /** Writes the plugin's class path as arguments for a Groovy script. */
  private static String pluginFiles() {
    List<String> files = new ArrayList<>();
    for (File file : GradleRunner.create().withPluginClasspath().getPluginClasspath()) {
      files.add("'" + file.getAbsolutePath().replace('\\', '/').replace("'", "\\'") + "'");
    }
    return String.join(", ", files);
  }
}
