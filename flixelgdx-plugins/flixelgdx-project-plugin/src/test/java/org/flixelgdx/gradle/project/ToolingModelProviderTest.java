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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolingModelProviderTest {

  private static final String LISTS = "platforms = [\"desktop\", \"switch\"]\nmodules = [\"engine\"]\n";

  @TempDir
  File root;

  @Test
  void onlyTheModelInterfaceIsAnswered() {
    ToolingModelProvider provider = provider(ModuleRegistryTest.game(null), "", "", List.of("core"), Map.of());

    assertTrue(provider.canBuild("org.flixelgdx.gradle.project.model.FlixelProjectModel"));
    assertFalse(provider.canBuild("org.flixelgdx.gradle.project.model.FlixelModule"));
    assertFalse(provider.canBuild("org.gradle.tooling.model.GradleProject"));
  }

  @Test
  void aGameWithoutABlockHasTheBuiltInPlatforms() {
    FlixelProjectModel model = provider(ModuleRegistryTest.game(null), "platforms = [\"desktop\"]\n", "",
        List.of("core", "desktop"), Map.of()).build();

    assertEquals("core", model.getCore().getId());
    assertEquals(":core", model.getCore().getPath());
    assertEquals(new File(root, "core"), model.getCore().getDir());
    assertEquals("", model.getProfile());
    assertEquals(List.of(), model.getProfiles());
    assertEquals(List.of("desktop", "html5", "android"),
        model.getModules().stream().map(FlixelRegisteredModule::getId).toList());

    FlixelRegisteredModule desktop = module(model, "desktop");
    assertEquals(":desktop", desktop.getPath());
    assertEquals(new File(root, "desktop"), desktop.getDir());
    assertTrue(desktop.isPlatform() && desktop.isBuiltIn() && desktop.isListed() && desktop.isIncluded());
    assertNull(desktop.getSkipReason());
    assertEquals("run", desktop.getRunTask());
    assertEquals("debug", desktop.getDebugTask());
    assertEquals(List.of("packageAll"), desktop.getPackageTasks());

    FlixelRegisteredModule android = module(model, "android");
    assertTrue(android.isPlatform() && android.isBuiltIn());
    assertFalse(android.isListed() || android.isIncluded());
    assertNull(android.getSkipReason());
    assertEquals("installDebug", android.getRunTask());
    assertNull(android.getDebugTask());
    assertEquals(List.of("assembleRelease", "bundleRelease"), android.getPackageTasks());
  }

  @Test
  void registeredModulesKeepTheirSettings() {
    File folder = new File(root, "platforms/switch");
    FlixelProjectModel model = provider(custom(folder), LISTS, "", List.of("game", "desktop", "switch", "engine"),
        Map.of()).build();

    assertEquals(":game", model.getCore().getPath());
    assertEquals(new File(root, "game"), model.getCore().getDir());

    FlixelRegisteredModule console = module(model, "switch");
    assertEquals(folder, console.getDir());
    assertTrue(console.isPlatform() && console.isListed() && console.isIncluded());
    assertFalse(console.isBuiltIn());
    assertEquals("deploy", console.getRunTask());
    assertEquals("deployDebug", console.getDebugTask());
    assertEquals(List.of("bundleRom"), console.getPackageTasks());

    FlixelRegisteredModule engine = module(model, "engine");
    assertEquals(new File(root, "engine"), engine.getDir());
    assertFalse(engine.isPlatform() || engine.isBuiltIn());
    assertTrue(engine.isListed() && engine.isIncluded());
    assertNull(engine.getRunTask());
    assertNull(engine.getDebugTask());
    assertEquals(List.of(), engine.getPackageTasks());
  }

  @Test
  void aSkippedModuleSaysWhy() {
    FlixelProjectModel model = provider(custom(new File(root, "switch")), LISTS, "",
        List.of("game", "desktop", "engine"), Map.of("switch", "The Switch SDK was not found.")).build();

    FlixelRegisteredModule console = module(model, "switch");
    assertTrue(console.isListed());
    assertFalse(console.isIncluded());
    assertEquals("The Switch SDK was not found.", console.getSkipReason());
    assertNull(module(model, "desktop").getSkipReason());
  }

  @Test
  void theListsOfTheSelectedProfileCount() {
    FlixelProjectModel model = provider(custom(new File(root, "switch")), LISTS, "demo", List.of("game", "html5"),
        Map.of()).build();

    assertEquals("demo", model.getProfile());
    assertEquals(List.of("dev", "demo"), model.getProfiles());
    assertTrue(module(model, "html5").isListed());
    assertFalse(module(model, "desktop").isListed() || module(model, "engine").isListed());
  }

  @Test
  void theModelCanBeSentToAnotherProcess() throws IOException, ClassNotFoundException {
    FlixelProjectModel model = provider(custom(new File(root, "switch")), LISTS, "demo", List.of("game"), Map.of())
        .build();

    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
      out.writeObject(model);
    }
    try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
      assertEquals(model, in.readObject());
    }
  }

  private static GameSettings custom(File folder) {
    GameSettings game = ModuleRegistryTest.game(null);
    game.getCore().set(":game");
    game.getPlatforms().register("switch", platform -> {
      platform.getDir().set(folder);
      platform.getRunTask().set("deploy");
      platform.getDebugTask().set("deployDebug");
      platform.getPackageTask().set("bundleRom");
    });
    game.getModules().register("engine");
    return game;
  }

  private static FlixelRegisteredModule module(FlixelProjectModel model, String id) {
    return model.getModules().stream().filter(module -> module.getId().equals(id)).findFirst()
        .orElseThrow(() -> new AssertionError("No module " + id));
  }

  /** Creates a provider for a game whose file starts with the lists, as if the includer had this result. */
  private ToolingModelProvider provider(GameSettings game, String lists, String profile, List<String> included,
      Map<String, String> skipped) {
    ModuleRegistry registry = ModuleRegistry.of(game, root);
    String text = lists + PluginFunctionalTest.TOML.replace("platforms = [\"desktop\"]\n", "");
    List<String> profiles = List.of();
    if (!profile.isEmpty()) {
      text += "\n[profile.dev]\napp.title = \"Dev\"\n\n[profile.demo]\nplatforms = [\"html5\"]\nmodules = []\n";
      profiles = List.of("dev", "demo");
    }
    ModuleIncluder.Result result = new ModuleIncluder.Result(included, skipped, List.of(), List.of());
    return new ToolingModelProvider(new ProjectDoctor.Facts(root, text, ProjectToml.parse(text, profile, registry),
        null, result, registry), profiles);
  }
}
