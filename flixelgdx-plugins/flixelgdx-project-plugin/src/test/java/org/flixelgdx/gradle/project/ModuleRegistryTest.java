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
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleRegistryTest {

  @TempDir
  File root;

  @Test
  void builtInPlatformsAreKnown() {
    ModuleRegistry registry = ModuleRegistry.of(game(null), root);

    for (String id : List.of("desktop", "html5", "android")) {
      assertEquals(id, registry.find(id).id());
      assertTrue(registry.find(id).platform());
      assertEquals(new File(root, id), registry.find(id).dir());
    }
    assertNull(registry.find("switch"));
    assertNull(registry.find("core"));
    assertEquals("core", registry.core());

    registry.checkPlatforms("platforms", List.of("android", "desktop", "html5"));
    registry.checkPlatforms("platforms", List.of());
    registry.checkModules("modules", List.of());
  }

  @Test
  void anUnknownPlatformNamesTheFieldAndTheChoices() {
    GameSettings game = game(null);

    assertEquals("Invalid platforms in project.toml: \"switch\" is not a platform. "
        + "Use \"desktop\", \"html5\" or \"android\".", platforms(game, "platforms", "switch"));
    assertEquals("Invalid profile.dev.platforms in project.toml: \"Desktop\" is not a platform. "
        + "Use \"desktop\", \"html5\" or \"android\".", platforms(game, "profile.dev.platforms", "Desktop"));

    game.getPlatforms().register("console");
    game.getModules().register("engine");
    assertEquals("Invalid platforms in project.toml: \"switch\" is not a platform. "
        + "Use \"desktop\", \"html5\", \"android\" or \"console\".", platforms(game, "platforms", "switch"));
  }

  @Test
  void iosIsNotSupportedUntilItIsRegistered() {
    GameSettings game = game(null);
    assertEquals("Invalid platforms in project.toml: \"ios\" is not supported yet. "
        + "Use \"desktop\", \"html5\" or \"android\".", platforms(game, "platforms", "ios"));

    game.getPlatforms().register("ios");
    ModuleRegistry.of(game, root).checkPlatforms("platforms", List.of("ios"));
  }

  @Test
  void anUnknownModuleNamesTheChoicesOrHowToAddOne() {
    GameSettings game = game(null);
    String none = modules(game, "modules", "engine");
    assertTrue(none.contains("Invalid modules in project.toml: \"engine\" is not a registered module."), none);
    assertTrue(none.contains("game { modules { register(\"engine\") } }"), none);

    game.getModules().register("engine");
    game.getModules().register("tools");
    assertEquals("Invalid profile.dev.modules in project.toml: \"editor\" is not a registered module. "
        + "Use \"engine\" or \"tools\".", modules(game, "profile.dev.modules", "editor"));
    ModuleRegistry.of(game, root).checkModules("modules", List.of("engine", "tools"));
  }

  @Test
  void anIdInTheWrongListPointsAtTheRightOne() {
    GameSettings game = game(null);
    game.getModules().register("engine");

    assertEquals("Invalid platforms in project.toml: \"engine\" is not a platform, it is registered as a module. "
        + "List it under modules instead.", platforms(game, "platforms", "engine"));
    assertEquals("Invalid profile.dev.modules in project.toml: \"desktop\" is not a module, it is registered as a "
        + "platform. List it under profile.dev.platforms instead.", modules(game, "profile.dev.modules", "desktop"));
  }

  @Test
  void theCoreModuleIsNeverListed() {
    assertTrue(modules(game(null), "modules", "core").contains("the core module is always included"));
  }

  @Test
  void theCoreModuleCanBeReplaced() {
    GameSettings game = game(null);
    game.getCore().set(":game");
    assertEquals("game", ModuleRegistry.of(game, root).core());

    game.getCore().set("game");
    game.getModules().register("core");
    ModuleRegistry registry = ModuleRegistry.of(game, root);
    assertEquals("game", registry.core());
    assertEquals("core", registry.find("core").id());
  }

  @Test
  void aNestedOrBrokenCorePathIsRejected() {
    for (String path : List.of(":shared:game", "shared:game", ":", "", "my game", "a/b")) {
      GameSettings game = game(null);
      game.getCore().set(path);
      String message = invalid(game);
      assertTrue(message.contains("Invalid core \"" + path + "\"") && message.contains("\":game\""), message);
    }
  }

  @Test
  void idsMustBePlainNames() {
    for (String id : List.of("my platform", "a.b", "a:b", "a/b", "caf\u00e9")) {
      GameSettings game = game(null);
      game.getPlatforms().register(id);
      String message = invalid(game);
      assertTrue(message.contains("Invalid platform \"" + id + "\"") && message.contains("letters, digits"), message);
    }
    GameSettings plain = game(null);
    plain.getModules().register("Level-Editor_2");
    assertFalse(ModuleRegistry.of(plain, root).find("Level-Editor_2").platform());
  }

  @Test
  void anIdCanOnlyBeUsedOnce() {
    GameSettings both = game(null);
    both.getPlatforms().register("tools");
    both.getModules().register("tools");
    String twice = invalid(both);
    assertTrue(twice.contains("\"tools\"") && twice.contains("both platforms and modules"), twice);

    GameSettings core = game(null);
    core.getCore().set(":game");
    core.getModules().register("game");
    String same = invalid(core);
    assertTrue(same.contains("Invalid core") && same.contains("\"game\" is also registered under modules"), same);
  }

  @Test
  void registeredValuesAreCopied() {
    GameSettings game = game(null);
    File folder = new File(root, "platforms/switch");
    game.platforms(platforms -> {
      platforms.register("switch", platform -> {
        platform.getDir().set(folder);
        platform.getRunTask().set("deploy");
        platform.getDebugTask().set("deployDebug");
        platform.getPackageTask().set("bundleRom");
      });
      platforms.named("desktop", platform -> platform.getRunTask().set("debug"));
    });
    game.modules(modules -> modules.register("engine"));

    ModuleRegistry registry = ModuleRegistry.of(game, root);

    assertEquals(new ModuleDefinition("switch", true, folder, "deployDebug",
        List.of(new ModuleTask("deploy", "", false), new ModuleTask("bundleRom", "Package", true))),
        registry.find("switch"));
    assertEquals(new ModuleTask("debug", "", false), registry.find("desktop").tasks().get(0));
    assertEquals(new ModuleDefinition("engine", false, new File(root, "engine"), null, List.of()),
        registry.find("engine"));
    assertEquals(List.of("desktop", "html5", "android", "switch", "engine"),
        registry.definitions().stream().map(ModuleDefinition::id).toList());
  }

  @Test
  void eachBuiltInPlatformHasItsTasks() {
    ModuleRegistry registry = ModuleRegistry.of(game(null), root);

    assertEquals(List.of(new ModuleTask("run", "", false), new ModuleTask("packageAll", "Package", true)),
        registry.find("desktop").tasks());
    assertEquals(List.of(new ModuleTask("run", "", false), new ModuleTask("package", "Package", true)),
        registry.find("html5").tasks());
    assertEquals(List.of(new ModuleTask("installDebug", "", false),
        new ModuleTask("assembleRelease", "Package", true), new ModuleTask("bundleRelease", "Bundle", true)),
        registry.find("android").tasks());
    assertEquals("debug", registry.find("desktop").debugTask());
    assertEquals("debug", registry.find("html5").debugTask());
    assertNull(registry.find("android").debugTask());
  }

  @Test
  void onlyAndroidHasARequirement() {
    GameSettings game = game(null);

    assertEquals(List.of(), game.getPlatforms().getByName("desktop").requirements());
    assertEquals(List.of(), game.getPlatforms().getByName("html5").requirements());
    assertEquals(1, game.getPlatforms().getByName("android").requirements().size());
  }

  @Test
  void theAndroidRequirementIsMetWithAnSdk() {
    ModuleRequirement sdk = game("/opt/sdk").getPlatforms().getByName("android").requirements().get(0);

    assertTrue(sdk.check().getAsBoolean());
    assertEquals("Android SDK at /opt/sdk", sdk.passed());
  }

  @Test
  void theAndroidRequirementExplainsAMissingSdk() {
    ModuleRequirement sdk = game(null).getPlatforms().getByName("android").requirements().get(0);

    assertFalse(sdk.check().getAsBoolean());
    assertEquals("no Android SDK was found", sdk.reason());
    assertTrue(sdk.help().contains("sdk.dir") && sdk.help().contains("ANDROID_HOME"), sdk.help());
    assertTrue(sdk.failed().startsWith("Android SDK: not found, so the android module was skipped."), sdk.failed());
  }

  /** Creates the game block the way the plugin does. */
  static GameSettings game(String androidSdk) {
    GameSettings game = ProjectBuilder.builder().build().getObjects().newInstance(GameSettings.class);
    BuiltInPlatforms.register(game.getPlatforms(), androidSdk);
    return game;
  }

  private String platforms(GameSettings game, String field, String id) {
    ModuleRegistry registry = ModuleRegistry.of(game, root);
    return assertThrows(GradleException.class, () -> registry.checkPlatforms(field, List.of(id))).getMessage();
  }

  private String modules(GameSettings game, String field, String id) {
    ModuleRegistry registry = ModuleRegistry.of(game, root);
    return assertThrows(GradleException.class, () -> registry.checkModules(field, List.of(id))).getMessage();
  }

  private String invalid(GameSettings game) {
    return assertThrows(GradleException.class, () -> ModuleRegistry.of(game, root)).getMessage();
  }
}
