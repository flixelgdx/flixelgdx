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

import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs real builds whose settings file has a {@code game} block, in the Kotlin DSL and in the Groovy DSL. */
class GameSettingsFunctionalTest extends PluginFunctionalTest {

  /** Prints where every module is and what the read-only extension says, while a task runs. */
  private static final String SHOW = """
      def lines = subprojects.collect { 'AT ' + it.path + ' ' + it.projectDir }
      def lists = 'LISTS ' + game.platforms + ' ' + game.modules
      tasks.register('show') {
        doLast {
          lines.each { println it }
          println lists
        }
      }
      """;

  private static final String LISTS = "platforms = [\"desktop\", \"switch\"]\nmodules = [\"engine\"]\n";

  private static final String GROOVY_SWITCH = """
      game {
        platforms {
          register('switch') {
            dir = file('platforms/switch')
            requires('The Switch SDK was not found. Set SWITCH_SDK.') {
              providers.environmentVariable('SWITCH_SDK').present
            }
          }
        }
        modules {
          register('engine')
        }
      }
      """;

  @Test
  void theKotlinBlockSetsUpEveryModule() throws IOException {
    write("settings.gradle.kts", """
        plugins {
          id("org.flixelgdx.project")
        }

        game {
          core = ":game"
          platforms {
            named("desktop") { dir = file("launchers/desktop") }
            register("switch") {
              dir = file("platforms/switch")
              requires("The Switch SDK was not found. Set SWITCH_SDK.") {
                providers.environmentVariable("SWITCH_SDK").isPresent
              }
              requires("The Switch tools are too old.") { true }
              runTask = "deploy"
              packageTask = "bundleRom"
            }
          }
          modules {
            register("engine") { runTask = "run" }
          }
        }

        rootProject.name = "my-game"
        """);
    write("project.toml", toml(LISTS) + "\n[profile.demo]\napp.title = \"Demo\"\n");
    write("build.gradle", SHOW);
    write("game/build.gradle", "plugins {\n  id 'java-library'\n}\n");
    write("launchers/desktop/build.gradle", task("run"));
    write("platforms/switch/build.gradle", task("deploy") + task("bundleRom"));
    write("engine/build.gradle", task("run"));
    Map<String, String> sdk = Map.of("SWITCH_SDK", "1");

    String show = runner(sdk, "show", ":game:generateProjectClass").build().getOutput();
    assertTrue(show.contains("AT :game " + at("game")), show);
    assertTrue(show.contains("AT :desktop " + at("launchers/desktop")), show);
    assertTrue(show.contains("AT :switch " + at("platforms/switch")), show);
    assertTrue(show.contains("AT :engine " + at("engine")), show);
    assertFalse(show.contains("AT :core"), show);
    assertTrue(show.contains("LISTS [desktop, switch] [engine]"), show);
    assertTrue(Files.isRegularFile(
        dir.resolve("game/build/generated/flixelgdx/project/com/example/mygame/Project.java")));

    String demo = runner(sdk, ":switch:demo", ":switch:demoPackage", ":engine:demo", ":desktop:demo").build()
        .getOutput();
    assertTrue(demo.contains("RAN :switch:deploy [demo]") && demo.contains("RAN :switch:bundleRom [demo]"), demo);
    assertTrue(demo.contains("RAN :engine:run [demo]") && demo.contains("RAN :desktop:run [demo]"), demo);

    String tasks = runner(sdk, ":engine:tasks", "--group", "profiles").build().getOutput();
    assertTrue(tasks.contains("demo - Starts the engine module (run)"), tasks);
    assertFalse(tasks.contains("demoPackage"), tasks);

    String doctor = runner(sdk, "doctor").build().getOutput();
    assertTrue(doctor.contains("Modules:  game, desktop, switch, engine"), doctor);
    assertTrue(doctor.contains("[ok] Everything the switch module requires was found"), doctor);
  }

  @Test
  void anUnmetRequirementFollowsTheConfigurationCache() throws IOException {
    setUp(toml(LISTS));
    write("settings.gradle", Files.readString(dir.resolve("settings.gradle")) + GROOVY_SWITCH);
    write("build.gradle", SHOW);
    Files.createDirectories(dir.resolve("platforms/switch"));
    Files.createDirectories(dir.resolve("engine"));

    String missing = runner("show", "--configuration-cache").build().getOutput();
    assertTrue(missing.contains("The 'switch' platform is listed in project.toml, but"), missing);
    assertTrue(missing.contains("The Switch SDK was not found. Set SWITCH_SDK."), missing);
    assertTrue(missing.contains("AT :engine") && !missing.contains("AT :switch"), missing);

    String again = runner("show", "--configuration-cache").build().getOutput();
    assertTrue(again.contains("Reusing configuration cache") && !again.contains("AT :switch"), again);

    Map<String, String> sdk = Map.of("SWITCH_SDK", "1");
    String found = runner(sdk, "show", "--configuration-cache").build().getOutput();
    assertFalse(found.contains("Reusing configuration cache"), found);
    assertTrue(found.contains("AT :switch " + at("platforms/switch")), found);

    String reused = runner(sdk, "show", "--configuration-cache").build().getOutput();
    assertTrue(reused.contains("Reusing configuration cache") && reused.contains("AT :switch"), reused);

    String doctor = runner("doctor", "--configuration-cache").build().getOutput();
    assertTrue(doctor.contains("[!!] The switch module was skipped: The Switch SDK was not found. Set SWITCH_SDK."),
        doctor);
    assertTrue(doctor.contains("1 problem found."), doctor);
  }

  @Test
  void unlistedModulesAreNeitherIncludedNorAsked() throws IOException {
    setUp(TOML);
    write("settings.gradle", Files.readString(dir.resolve("settings.gradle")) + """
        game {
          platforms {
            register('switch') {
              requires('Never shown.') { throw new IllegalStateException('asked') }
            }
          }
          modules { register('engine') }
        }
        """);
    write("build.gradle", SHOW);

    String output = runner("show").build().getOutput();

    assertTrue(output.contains("AT :core") && output.contains("AT :desktop"), output);
    assertFalse(output.contains("AT :switch") || output.contains("AT :engine"), output);
    assertTrue(output.contains("LISTS [desktop] []"), output);
  }

  @Test
  void aFailingConditionNamesTheModule() throws IOException {
    setUp(toml("modules = [\"engine\"]\n"));
    write("settings.gradle", Files.readString(dir.resolve("settings.gradle")) + """
        game {
          modules {
            register('engine') {
              requires('Never shown.') { throw new IllegalStateException('boom') }
            }
          }
        }
        """);
    Files.createDirectories(dir.resolve("engine"));

    String failed = runner("projects").buildAndFail().getOutput();
    assertTrue(failed.contains("Could not check what the 'engine' module requires") && failed.contains("boom"), failed);

    String doctor = runner("doctor").build().getOutput();
    assertTrue(doctor.contains("[!!] Could not check what the 'engine' module requires"), doctor);
    assertTrue(doctor.contains("Modules:  core, desktop"), doctor);
  }

  @Test
  void aMissingFolderShowsWhereItWasExpectedAndWhatToEdit() throws IOException {
    setUp(TOML + "\n[profile.demo]\nplatforms = [\"switch\"]\n");
    write("settings.gradle", Files.readString(dir.resolve("settings.gradle")) + GROOVY_SWITCH);
    Map<String, String> sdk = Map.of("SWITCH_SDK", "1");

    String platform = runner(sdk, "projects", "-Pflixel.profile=demo").buildAndFail().getOutput();
    assertTrue(platform.contains(at("platforms/switch") + " does not exist"), platform);
    assertTrue(platform.contains("remove \"switch\" from profile.demo.platforms in project.toml"), platform);
    assertTrue(platform.contains("set dir for \"switch\" under platforms"), platform);

    write("settings.gradle", "plugins {\n  id 'org.flixelgdx.project'\n}\ngame {\n  core = 'game'\n}\n");
    String core = runner("projects").buildAndFail().getOutput();
    assertTrue(core.contains(at("game") + " does not exist") && core.contains("set core in the game block"), core);
  }

  @Test
  void mistakesInTheBlockAndTheListsAreReported() throws IOException {
    setUp(TOML + "\n[profile.dev]\nmodules = [\"desktop\"]\n\n[profile.demo]\nmodules = []\n");
    String settings = Files.readString(dir.resolve("settings.gradle"));
    write("settings.gradle", settings + "game {\n  modules {\n    register('engine')\n  }\n}\n");

    String left = runner(":engine:demo").buildAndFail().getOutput();
    assertTrue(left.contains("belongs to the engine module, but the 'demo' profile does not include it"), left);
    String profile = runner("doctor").build().getOutput();
    assertTrue(profile.contains("[!!] Profile 'dev': Invalid profile.dev.modules in project.toml: \"desktop\""),
        profile);

    write("settings.gradle", settings + "game {\n  modules {\n    register('desktop')\n  }\n}\n");
    String twice = runner("projects").buildAndFail().getOutput();
    assertTrue(twice.contains("registered under both platforms and modules"), twice);
    String doctor = runner("doctor").build().getOutput();
    assertTrue(doctor.contains("the game block of the settings file has a mistake"), doctor);
    assertTrue(doctor.contains("[!!] settings file: Invalid module \"desktop\""), doctor);
    assertTrue(doctor.contains("1 problem found."), doctor);
  }

  @Test
  void anotherSettingsPluginCanRegisterAPlatform() throws IOException {
    setUp(TOML.replace("[\"desktop\"]", "[\"desktop\", \"switch\"]"));
    write("settings.gradle", Files.readString(dir.resolve("settings.gradle")) + """
        class SwitchPlugin implements Plugin<Settings> {
          void apply(Settings settings) {
            settings.pluginManager.withPlugin('org.flixelgdx.project') {
              settings.extensions.getByName('game').platforms.register('switch') {
                it.dir = new File(settings.settingsDir, 'platforms/switch')
              }
            }
          }
        }

        apply plugin: SwitchPlugin
        """);
    write("build.gradle", SHOW);
    Files.createDirectories(dir.resolve("platforms/switch"));

    String output = runner("show").build().getOutput();

    assertTrue(output.contains("AT :switch " + at("platforms/switch")), output);
  }

  @Test
  void aTaskNameTheModuleDoesNotHaveIsReported() throws IOException {
    setUp(toml(LISTS));
    write("settings.gradle", Files.readString(dir.resolve("settings.gradle")) + """
        game {
          platforms {
            register('switch') {
              runTask = 'depoly'
              debugTask = 'deployDebgu'
              packageTask = 'bundleRom'
            }
          }
          modules {
            register('engine') { packageTask = 'zip' }
          }
        }
        """);
    write("switch/build.gradle", task("deploy") + task("bundleRom"));
    Files.createDirectories(dir.resolve("engine"));

    String output = runner("projects").build().getOutput();

    assertTrue(output.contains("The 'switch' platform sets runTask to 'depoly'"), output);
    assertTrue(output.contains("The 'switch' platform sets debugTask to 'deployDebgu'"), output);
    assertTrue(output.contains("but :switch has no task with that name"), output);
    assertTrue(output.contains("The 'engine' module sets packageTask to 'zip'"), output);
    assertFalse(output.contains("'bundleRom'"), output);
    // The desktop module has no tasks here either, but nobody asked for its default ones.
    assertFalse(output.contains("The 'desktop' platform sets"), output);
  }

  private static String toml(String lists) {
    return lists + TOML.replace("platforms = [\"desktop\"]\n", "");
  }

  private static String task(String name) {
    return """
        tasks.register('NAME') {
          def line = 'RAN ' + project.path + ':NAME [' + game.profile + ']'
          doLast { println line }
        }
        """.replace("NAME", name);
  }

  /** The folder as the plugin prints it. */
  private String at(String relative) throws IOException {
    return new File(dir.toFile().getCanonicalFile(), relative).getPath();
  }
}
