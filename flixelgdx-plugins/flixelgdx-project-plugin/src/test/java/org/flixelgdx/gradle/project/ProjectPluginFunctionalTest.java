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

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectPluginFunctionalTest {

  private static final String TOML = """
      platforms = ["desktop"]

      [app]
      title = "My Game"
      package = "com.example.mygame"
      company = "My Studio"
      version = "0.1.0"
      """;

  private static final String CONFIG_STUB = """
      package org.flixelgdx;

      public final class FlixelConfig {
        public final String title;
        public int width;

        private FlixelConfig(String title) {
          this.title = title;
        }

        public static final class Builder {
          private final FlixelConfig config;

          public Builder(String title) { config = new FlixelConfig(title); }
          public Builder company(String company) { return this; }
          public Builder version(String version) { return this; }
          public Builder size(int width, int height) { config.width = width; return this; }
          public Builder framerate(int framerate) { return this; }
          public Builder vsync(boolean vsync) { return this; }
          public Builder fullscreen(boolean fullscreen) { return this; }
          public Builder renderResolution(int width, int height, boolean smooth) { return this; }
          public Builder disableRenderResolution() { return this; }
          public Builder renderScale(float scale, boolean smooth) { return this; }
          public Builder transparentFramebuffer(boolean transparent) { return this; }
          public Builder mode(Object mode) { return this; }
          public FlixelConfig build() { return config; }
        }
      }
      """;

  @TempDir
  Path dir;

  @Test
  void gameCodeCompilesAgainstTheGeneratedClass() throws IOException {
    setUp(TOML + "[render]\nresolution = [0, 0]\nscale = 0.5\n");
    write("core/src/main/java/org/flixelgdx/FlixelConfig.java", CONFIG_STUB);
    write("core/src/main/java/com/example/mygame/Game.java", """
        package com.example.mygame;

        public class Game {
          public static final String NAME = Project.config().build().title;
        }
        """);

    BuildResult result = runner(":core:compileJava").build();

    assertEquals(TaskOutcome.SUCCESS, result.task(":core:generateProjectClass").getOutcome());
    assertEquals(TaskOutcome.SUCCESS, result.task(":core:compileJava").getOutcome());
    assertTrue(Files.isRegularFile(dir.resolve("core/build/classes/java/main/com/example/mygame/Project.class")));
    assertTrue(Files.readString(dir.resolve(
        "core/build/generated/flixelgdx/project/com/example/mygame/Project.java"))
        .contains("TITLE = \"My Game\""));
  }

  @Test
  void generationIsUpToDateUntilTheFileChanges() throws IOException {
    setUp(TOML);

    assertEquals(TaskOutcome.SUCCESS, runner(":core:generateProjectClass").build()
        .task(":core:generateProjectClass").getOutcome());
    assertEquals(TaskOutcome.UP_TO_DATE, runner(":core:generateProjectClass").build()
        .task(":core:generateProjectClass").getOutcome());

    write("project.toml", TOML.replace("0.1.0", "0.2.0"));
    assertEquals(TaskOutcome.SUCCESS, runner(":core:generateProjectClass").build()
        .task(":core:generateProjectClass").getOutcome());
  }

  @Test
  void ideReloadWritesTheClassWithoutRunningATask() throws IOException {
    setUp(TOML);

    BuildResult result = runner().build();

    assertTrue(result.task(":core:generateProjectClass") == null, result.getOutput());
    assertTrue(generated().contains("TITLE = \"My Game\""), generated());
  }

  @Test
  void intellijSyncWritesTheClass() throws IOException {
    setUp(TOML);

    runner("help", "-Didea.sync.active=true").build();

    assertTrue(generated().contains("TITLE = \"My Game\""), generated());
  }

  @Test
  void androidWithoutAnSdkIsSkippedWithAWarning() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"desktop\", \"android\"]"));
    Files.createDirectories(dir.resolve("android"));

    BuildResult result = runner("projects").build();

    assertTrue(result.getOutput().contains("no Android SDK was found"), result.getOutput());
    assertTrue(result.getOutput().contains("ANDROID_HOME"), result.getOutput());
    assertTrue(result.getOutput().contains("':desktop'"), result.getOutput());
    assertFalse(result.getOutput().contains("':android'"), result.getOutput());
  }

  @Test
  void androidIsIncludedWhenTheSdkIsFound() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"desktop\", \"android\"]"));
    Files.createDirectories(dir.resolve("android"));
    Path sdk = Files.createDirectories(dir.resolve("sdk"));
    write("local.properties", "sdk.dir=" + sdk.toString().replace("\\", "\\\\") + "\n");

    BuildResult result = runner("projects").build();

    assertTrue(result.getOutput().contains("':android'"), result.getOutput());
    assertFalse(result.getOutput().contains("no Android SDK"), result.getOutput());
  }

  @Test
  void invalidTitleFailsWithTheFieldName() throws IOException {
    setUp(TOML.replace("My Game", "My/Game"));

    BuildResult result = runner("projects").buildAndFail();

    assertTrue(result.getOutput().contains("app.title"), result.getOutput());
    assertTrue(result.getOutput().contains("'/'"), result.getOutput());
  }

  @Test
  void missingFileSaysWhereItIsExpected() throws IOException {
    setUp(TOML);
    Files.delete(dir.resolve("project.toml"));

    BuildResult result = runner("projects").buildAndFail();

    assertTrue(result.getOutput().contains("project.toml"), result.getOutput());
    assertTrue(result.getOutput().contains(dir.toString()), result.getOutput());
  }

  @Test
  void missingPlatformFolderFails() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"desktop\", \"html5\"]"));

    BuildResult result = runner("projects").buildAndFail();

    assertTrue(result.getOutput().contains("'html5'"), result.getOutput());
  }

  @Test
  void anUnknownPlatformFailsTheBuild() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"desktop\", \"switch\"]"));

    String output = runner("projects").buildAndFail().getOutput();

    assertTrue(output.contains("Invalid platforms in project.toml: \"switch\" is not a platform."), output);
  }

  @Test
  void groupAndVersionAreSetOnEveryProject() throws IOException {
    setUp(TOML);
    write("build.gradle",
        """
            allprojects {
              tasks.register('show') {
                def line = "${project.path} ${project.group} ${project.version} ${game.title} ${game.width}"
                doLast { println 'INFO ' + line }
              }
            }
            """);

    BuildResult result = runner("show").build();

    String output = result.getOutput();
    assertTrue(output.contains("INFO : com.example.mygame 0.1.0 My Game 640"), output);
    assertTrue(output.contains("INFO :core com.example.mygame 0.1.0 My Game 640"), output);
    assertTrue(output.contains("INFO :desktop com.example.mygame 0.1.0 My Game 640"), output);
  }

  @Test
  void gameCodeCompilesAgainstTheDefines() throws IOException {
    setUp(TOML + "\n[defines]\ndemo = false\nmax_saves = 3\nbig = 5_000_000_000\ngravity = 9.8\n"
        + "text = \"a\\nb\\tc \\\\ \\\"d\\\" caf\\u00e9 \\u0007 \\U0001F600\"\n");
    write("core/src/main/java/org/flixelgdx/FlixelConfig.java", CONFIG_STUB);
    write("core/src/main/java/com/example/mygame/Game.java", """
        package com.example.mygame;

        public class Game {
          public static final int SLOTS = Project.Defines.MAX_SAVES * 2;
          public static final long BIG = Project.Defines.BIG;
          public static final float GRAVITY = Project.Defines.GRAVITY;
          public static final int TEXT_LENGTH = Project.Defines.TEXT.length();

          public static boolean demo() {
            if (Project.Defines.DEMO) {
              return true;
            }
            return false;
          }
        }
        """);

    BuildResult result = runner(":core:compileJava").build();

    assertEquals(TaskOutcome.SUCCESS, result.task(":core:compileJava").getOutcome());
  }

  @Test
  void gameCodeCompilesWithAProfileMode() throws IOException {
    setUp(TOML + "\n[profile.dev]\napp.mode = \"debug\"\n");
    write("core/src/main/java/org/flixelgdx/FlixelConfig.java", CONFIG_STUB);
    write("core/src/main/java/org/flixelgdx/runtime/FlixelRuntimeMode.java",
        "package org.flixelgdx.runtime;\n\npublic enum FlixelRuntimeMode { TEST, DEBUG, RELEASE }\n");

    BuildResult result = runner(":core:compileJava", "-Pflixel.profile=dev").build();

    assertEquals(TaskOutcome.SUCCESS, result.task(":core:compileJava").getOutcome());
    assertTrue(generated().contains(".mode(FlixelRuntimeMode.DEBUG)"), generated());
  }

  @Test
  void definesReachBuildScripts() throws IOException {
    setUp(TOML + "\n[defines]\ndemo = true\nmax_saves = 3\n");
    write("desktop/build.gradle.kts", """
        if (game.defines["demo"] == true) {
          println("INFO demo " + game.defines["max_saves"])
        }
        """);

    BuildResult result = runner("projects").build();

    assertTrue(result.getOutput().contains("INFO demo 3"), result.getOutput());
  }

  @Test
  void aSelectedProfileChangesTheClassAndRerunsTheTask() throws IOException {
    setUp(TOML + "\n[window]\nfullscreen = true\n\n[profile.dev]\nwindow.fullscreen = false\n");

    assertEquals(TaskOutcome.SUCCESS, runner(":core:generateProjectClass").build()
        .task(":core:generateProjectClass").getOutcome());
    assertTrue(generated().contains("PROFILE = \"\";") && generated().contains("FULLSCREEN = true;"), generated());

    BuildResult dev = runner(":core:generateProjectClass", "-Pflixel.profile=dev").build();

    assertEquals(TaskOutcome.SUCCESS, dev.task(":core:generateProjectClass").getOutcome());
    assertTrue(generated().contains("PROFILE = \"dev\";") && generated().contains("FULLSCREEN = false;"),
        generated());
  }

  @Test
  void aProfileFromGradlePropertiesIsUsed() throws IOException {
    setUp(TOML + "\n[profile.demo]\napp.title = \"My Game Demo\"\nplatforms = []\n");
    write("gradle.properties", "flixel.profile=demo\n");
    write("build.gradle", "println 'INFO ' + game.title + ' ' + game.profile\n");

    BuildResult result = runner("projects").build();

    assertTrue(result.getOutput().contains("INFO My Game Demo demo"), result.getOutput());
    assertFalse(result.getOutput().contains("':desktop'"), result.getOutput());
  }

  @Test
  void anUnknownProfileFailsTheBuild() throws IOException {
    setUp(TOML + "\n[profile.dev]\nwindow.fullscreen = false\n");

    BuildResult result = runner("projects", "-Pflixel.profile=release").buildAndFail();

    assertTrue(result.getOutput().contains("'release'") && result.getOutput().contains("dev"), result.getOutput());
  }

  @Test
  void doctorReportsAHealthyProject() throws IOException {
    setUp(TOML
        + "build = 14\n\n[defines]\ndemo = false\n\n[profile.dev]\napp.mode = \"debug\"\nwindow.fullscreen = false\n");
    Files.createDirectories(dir.resolve("assets"));

    String output = runner("doctor", "-Pflixel.profile=dev").build().getOutput();

    assertTrue(output.contains("FlixelGDX project: My Game 0.1.0 (build 14)"), output);
    assertTrue(output.contains("Profile:  dev, starts in debug mode"), output);
    assertTrue(output.contains("Modules:  core, desktop"), output);
    assertTrue(output.contains("[ok] Gradle "), output);
    assertTrue(output.contains("[ok] assets folder found"), output);
    assertTrue(output.contains("[ok] project.toml: 1 define, 1 profile (dev)"), output);
    assertTrue(output.contains("Everything looks good."), output);
    assertTrue(output.contains("issues/new?template=bug_report.yml"), output);
  }

  @Test
  void doctorExplainsAMissingAndroidSdk() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"desktop\", \"android\"]"));
    Files.createDirectories(dir.resolve("android"));

    String output = runner("doctor").build().getOutput();

    assertTrue(output.contains("[!!] Android SDK: not found"), output);
    assertTrue(output.contains("ANDROID_HOME"), output);
    assertTrue(output.contains("1 problem found."), output);

    Files.createDirectories(dir.resolve("sdk"));
    write("local.properties", "sdk.dir=" + dir.resolve("sdk").toString().replace("\\", "\\\\") + "\n");
    String found = runner("doctor").build().getOutput();
    assertTrue(found.contains("[ok] Android SDK at " + dir.resolve("sdk")), found);
  }

  @Test
  void doctorReportsABrokenFileInsteadOfFailing() throws IOException {
    setUp(TOML.replace("My Game", "My/Game"));
    write("project.toml", TOML.replace("My Game", "My/Game").replace("[\"desktop\"]", "[\"desktop\", \"html5\"]"));

    runner("projects").buildAndFail();
    String output = runner("doctor").build().getOutput();

    assertTrue(output.contains("project.toml could not be read"), output);
    assertTrue(output.contains("[!!] project.toml: Invalid app.title"), output);
    assertTrue(output.contains("1 problem found."), output);
  }

  @Test
  void doctorReportsMissingModuleFoldersAndBrokenProfiles() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"desktop\", \"html5\"]") + "\n[profile.bad]\nwindow.width = 0\n");

    String output = runner("doctor").build().getOutput();

    assertTrue(output.contains("[!!] The module 'html5' is needed"), output);
    assertTrue(output.contains("[!!] Profile 'bad': Invalid profile.bad.window.width"), output);
    assertTrue(output.contains("2 problems found."), output);
  }

  @Test
  void doctorReportsUnknownPlatforms() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"switch\"]"));

    String file = runner("doctor").build().getOutput();
    assertTrue(file.contains("[!!] project.toml: Invalid platforms in project.toml: \"switch\" is not a"), file);

    write("project.toml", TOML + "\n[profile.phone]\nplatforms = [\"ios\"]\n");
    String profile = runner("doctor").build().getOutput();
    assertTrue(profile.contains("[!!] Profile 'phone': Invalid profile.phone.platforms in project.toml: \"ios\" is "
        + "not supported yet."), profile);
    assertTrue(profile.contains("1 problem found."), profile);
  }

  @Test
  void doctorReportsAMissingJavaToolchain() throws IOException {
    setUp(TOML);
    write("core/build.gradle", """
        plugins {
          id 'java-library'
        }
        java {
          toolchain {
            languageVersion = JavaLanguageVersion.of(99)
          }
        }
        """);

    String output = runner("doctor", "-Porg.gradle.java.installations.auto-download=false").build().getOutput();

    assertTrue(output.contains("[!!] Java 99 toolchain: not found"), output);
  }

  @Test
  void doctorWorksWithTheConfigurationCache() throws IOException {
    setUp(TOML);

    String first = runner("doctor", "--configuration-cache").build().getOutput();
    String second = runner("doctor", "--configuration-cache").build().getOutput();

    assertTrue(first.contains("Everything looks good."), first);
    assertTrue(second.contains("Everything looks good."), second);
    assertTrue(second.contains("Reusing configuration cache"), second);
  }

  @Test
  void aGamesOwnDoctorTaskWins() throws IOException {
    setUp(TOML);
    write("build.gradle", "tasks.register('doctor') {\n  doLast { println 'MINE' }\n}\n");

    String output = runner("doctor").build().getOutput();

    assertTrue(output.contains("MINE"), output);
    assertFalse(output.contains("FlixelGDX project:"), output);
  }

  private static final String DESKTOP_TASKS = """
      def profile = game.profile
      def mode = game.mode
      tasks.register('run') {
        doLast { println 'RUN [' + profile + '] [' + mode + ']' }
      }
      tasks.register('debug') {
        doLast { println 'DEBUG [' + profile + ']' }
      }
      tasks.register('packageAll') {
        doLast { println 'PACKAGE [' + profile + '] [' + mode + ']' }
      }
      """;

  private static final String PROFILES = "\n[profile.playtest]\napp.mode = \"debug\"\nwindow.fullscreen = false\n"
      + "\n[profile.demo]\napp.title = \"My Game Demo\"\n";

  @Test
  void aProfileTaskStartsTheGameWithThatProfileAndItsMode() throws IOException {
    setUp(TOML + PROFILES);
    write("desktop/build.gradle", DESKTOP_TASKS);

    assertTrue(runner(":desktop:playtest").build().getOutput().contains("RUN [playtest] [debug]"));
    assertTrue(runner(":desktop:demo").build().getOutput().contains("RUN [demo] []"));
    assertTrue(runner(":desktop:run").build().getOutput().contains("RUN [] []"));
  }

  @Test
  void eachProfileGetsOneTaskNamedAfterIt() throws IOException {
    setUp(TOML + PROFILES);
    write("desktop/build.gradle", DESKTOP_TASKS);

    String output = runner(":desktop:tasks", "--group", "profiles").build().getOutput();

    assertTrue(output.contains("playtest - Starts the game (run)") && output.contains("demo - Starts the game"),
        output);
    assertTrue(output.contains("demoPackage - Packages the game (packageAll)"), output);
    assertTrue(output.contains("playtestPackage - Packages the game (packageAll)"), output);
    assertFalse(output.contains("runPlaytest") || output.contains("debugPlaytest"), output);
  }

  @Test
  void aPackagingTaskPackagesWithThatProfile() throws IOException {
    setUp(TOML + PROFILES);
    write("desktop/build.gradle", DESKTOP_TASKS);

    String demo = runner(":desktop:demoPackage").build().getOutput();
    assertTrue(demo.contains("PACKAGE [demo] []"), demo);
    assertFalse(demo.contains("so this package starts in"), demo);

    String playtest = runner(":desktop:playtestPackage").build().getOutput();
    assertTrue(playtest.contains("PACKAGE [playtest] [debug]"), playtest);
    assertTrue(playtest.contains("so this package starts in debug mode"), playtest);
  }

  @Test
  void aShortenedProfileTaskNameFailsBeforeTheGameStarts() throws IOException {
    setUp(TOML + PROFILES);
    write("desktop/build.gradle", DESKTOP_TASKS);

    BuildResult result = runner(":desktop:playt").buildAndFail();

    assertTrue(result.getOutput().contains("needs the 'playtest' profile"), result.getOutput());
    assertTrue(result.getOutput().contains(":desktop:playtest"), result.getOutput());
    assertFalse(result.getOutput().contains("RUN ["), result.getOutput());
  }

  @Test
  void aProfileTaskAndADifferentProfilePropertyFail() throws IOException {
    setUp(TOML + PROFILES);
    write("desktop/build.gradle", DESKTOP_TASKS);

    String both = runner(":desktop:playtest", "-Pflixel.profile=demo").buildAndFail().getOutput();
    assertTrue(both.contains("'playtest'") && both.contains("'demo'"), both);

    String two = runner(":desktop:playtest", ":desktop:demo").buildAndFail().getOutput();
    assertTrue(two.contains("one Gradle run can only use one profile"), two);

    String same = runner(":desktop:playtest", "-Pflixel.profile=playtest").build().getOutput();
    assertTrue(same.contains("RUN [playtest]"), same);
  }

  @Test
  void aProfileTaskOfALeftOutPlatformExplainsWhy() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"desktop\", \"android\"]")
        + "\n[profile.demo]\nplatforms = [\"desktop\"]\n");
    Files.createDirectories(dir.resolve("android"));
    Path sdk = Files.createDirectories(dir.resolve("sdk"));
    write("local.properties", "sdk.dir=" + sdk.toString().replace("\\", "\\\\") + "\n");

    String output = runner(":android:demo").buildAndFail().getOutput();

    assertTrue(output.contains("does not include it"), output);
  }

  @Test
  void profilesNamedLikeCommonTasksGetNoTask() throws IOException {
    setUp(TOML + "\n[profile.build]\nwindow.fullscreen = false\n");
    write("desktop/build.gradle", DESKTOP_TASKS);

    String output = runner(":desktop:run").build().getOutput();

    assertTrue(output.contains("gets no task") && output.contains("RUN [] []"), output);
  }

  @Test
  void profileTasksWorkWithTheConfigurationCache() throws IOException {
    setUp(TOML + PROFILES);
    write("desktop/build.gradle", DESKTOP_TASKS);

    assertTrue(runner(":desktop:demo", "--configuration-cache").build().getOutput().contains("RUN [demo]"));
    String second = runner(":desktop:demo", "--configuration-cache").build().getOutput();
    assertTrue(second.contains("RUN [demo]") && second.contains("Reusing configuration cache"), second);
  }

  @Test
  void aGamesOwnTaskWithAProfileNameWins() throws IOException {
    setUp(TOML + PROFILES);
    write("desktop/build.gradle", DESKTOP_TASKS + "tasks.register('demo') {\n  doLast { println 'MINE' }\n}\n");

    String output = runner(":desktop:demo").build().getOutput();

    assertTrue(output.contains("MINE") && output.contains("already has a task named 'demo'"), output);
    assertFalse(output.contains("RUN ["), output);
  }

  @Test
  void bumpBuildRaisesTheNumberInTheFile() throws IOException {
    setUp(TOML + "build = 14 # keep me\n");

    BuildResult result = runner("bumpBuild").build();

    assertTrue(result.getOutput().contains("app.build 14 -> 15"), result.getOutput());
    assertTrue(result.getOutput().contains("app.version 0.1.0 -> 0.1.1"), result.getOutput());
    String toml = Files.readString(dir.resolve("project.toml"));
    assertTrue(toml.contains("build = 15 # keep me"), toml);
    assertTrue(toml.contains("version = \"0.1.1\""), toml);
  }

  @Test
  void bumpBuildSetsAGivenVersion() throws IOException {
    setUp(TOML + "build = 3\n");

    BuildResult result = runner("bumpBuild", "--new-version=1.0.0").build();

    assertTrue(result.getOutput().contains("app.version 0.1.0 -> 1.0.0"), result.getOutput());
    String toml = Files.readString(dir.resolve("project.toml"));
    assertTrue(toml.contains("build = 4"), toml);
    assertTrue(toml.contains("version = \"1.0.0\""), toml);
  }

  @Test
  void aGamesOwnBumpBuildTaskWins() throws IOException {
    setUp(TOML);
    write("build.gradle", "tasks.register('bumpBuild') {\n  doLast { println 'MINE' }\n}\n");

    BuildResult result = runner("bumpBuild").build();

    assertTrue(result.getOutput().contains("MINE"), result.getOutput());
    assertFalse(Files.readString(dir.resolve("project.toml")).contains("build ="));
  }

  @Test
  void buildNumberReachesBuildScripts() throws IOException {
    setUp(TOML + "build = 7\n");
    write("desktop/build.gradle.kts", "println(\"INFO build \" + game.build)\n");

    BuildResult result = runner("projects").build();

    assertTrue(result.getOutput().contains("INFO build 7"), result.getOutput());
  }

  @Test
  void gameExtensionWorksInKotlinScripts() throws IOException {
    setUp(TOML);
    write("desktop/build.gradle.kts",
        """
            println("INFO " + game.title + " " + game.packageName + " " + game.version + " " + game.isVsync)
            """);

    BuildResult result = runner("projects").build();

    assertTrue(result.getOutput().contains("INFO My Game com.example.mygame 0.1.0 true"), result.getOutput());
  }

  @Test
  void theOldExtensionNameIsGone() throws IOException {
    setUp(TOML);
    write("build.gradle", "println 'OLD ' + extensions.findByName('flixelProject')\n");

    BuildResult result = runner("projects").build();

    assertTrue(result.getOutput().contains("OLD null"), result.getOutput());
  }

  @Test
  void otherPluginsCanReadTheTitleAndVersion() throws IOException {
    setUp(TOML);
    write("desktop/build.gradle",
        """
            println 'INFO ' + project.findProperty('flixel.project.title') + ' ' + project.findProperty('flixel.project.version')
            """);

    BuildResult result = runner("projects").build();

    assertTrue(result.getOutput().contains("INFO My Game 0.1.0"), result.getOutput());
  }

  private String generated() throws IOException {
    return Files.readString(dir.resolve(
        "core/build/generated/flixelgdx/project/com/example/mygame/Project.java"));
  }

  private void setUp(String toml) throws IOException {
    write("settings.gradle", "plugins {\n  id 'org.flixelgdx.project'\n}\nrootProject.name = 'game'\n");
    write("project.toml", toml);
    write("core/build.gradle", "plugins {\n  id 'java-library'\n}\n");
    Files.createDirectories(dir.resolve("desktop"));
  }

  private GradleRunner runner(String... arguments) {
    Map<String, String> environment = new HashMap<>(System.getenv());
    environment.remove("ANDROID_HOME");
    environment.remove("ANDROID_SDK_ROOT");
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

  private void write(String relative, String text) throws IOException {
    Path file = dir.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text, StandardCharsets.UTF_8);
  }
}
