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
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectTomlTest {

  private static final String APP = """
      [app]
      title = "My Game"
      package = "com.example.mygame"
      company = "My Studio"
      version = "0.1.0"
      """;

  private static final ModuleRegistry REGISTRY = new ModuleRegistry("core", List.of(
      new ModuleDefinition("desktop", true, new File("desktop"), null, List.of()),
      new ModuleDefinition("engine", false, new File("engine"), null, List.of())));

  @Test
  void defaultsMatchTheConfigBuilder() {
    ProjectModel model = ProjectToml.parse(APP);

    assertEquals(640, model.width());
    assertEquals(360, model.height());
    assertEquals(60, model.framerate());
    assertTrue(model.vsync());
    assertFalse(model.fullscreen());
    assertFalse(model.hasRender());
    assertEquals("java", model.language());
    assertEquals(1, model.build());
    assertEquals(List.of("desktop"), model.platforms());
    assertEquals(List.of(), model.modules());
    assertTrue(model.renderResolution());
    assertEquals(1f, model.renderScale());
    assertTrue(model.renderSmooth());
    assertFalse(model.transparent());
  }

  @Test
  void everyValueIsRead() {
    ProjectModel model = ProjectToml.parse("""
        platforms = ["desktop", "html5", "android", "html5"]

        [app]
        title = "My Game"
        package = "com.example.mygame"
        company = "My Studio"
        version = "1.2.3"
        language = "kotlin"

        [window]
        width = 1280
        height = 720
        framerate = 144
        vsync = false
        fullscreen = true

        [render]
        resolution = [320, 180]
        scale = 0.5
        smooth = false
        transparent = true
        """);

    assertEquals("kotlin", model.language());
    assertEquals(1280, model.width());
    assertEquals(720, model.height());
    assertEquals(144, model.framerate());
    assertFalse(model.vsync());
    assertTrue(model.fullscreen());
    assertTrue(model.hasRender());
    assertEquals(320, model.renderWidth());
    assertEquals(180, model.renderHeight());
    assertEquals(0.5f, model.renderScale());
    assertFalse(model.renderSmooth());
    assertTrue(model.transparent());
    assertEquals(List.of("desktop", "html5", "android"), model.platforms());
  }

  @Test
  void buildNumberIsRead() {
    assertEquals(14, ProjectToml.parse(APP + "build = 14\n").build());
    assertEquals(ProjectToml.MAX_BUILD, ProjectToml.parse(APP + "build = 2_100_000_000\n").build());
  }

  @Test
  void buildNumberMustBePositiveAndFitAndroid() {
    String zero = assertThrows(GradleException.class, () -> ProjectToml.parse(APP + "build = 0\n")).getMessage();
    assertTrue(zero.contains("app.build"), zero);
    String big = assertThrows(GradleException.class,
        () -> ProjectToml.parse(APP + "build = 2100000001\n")).getMessage();
    assertTrue(big.contains("2100000000"), big);
    assertThrows(GradleException.class, () -> ProjectToml.parse(APP + "build = \"14\"\n"));
  }

  @Test
  void integerScaleIsAccepted() {
    assertEquals(2f, ProjectToml.parse(APP + "[render]\nscale = 2\n").renderScale());
  }

  @Test
  void resolutionCanBeTurnedOff() {
    assertFalse(ProjectToml.parse(APP + "[render]\nresolution = false\n").renderResolution());
  }

  @Test
  void zeroResolutionIsKept() {
    ProjectModel model = ProjectToml.parse(APP + "[render]\nresolution = [0, 0]\n");
    assertEquals(0, model.renderWidth());
    assertEquals(0, model.renderHeight());
  }

  @Test
  void unknownTablesAndKeysAreIgnored() {
    ProjectModel model = ProjectToml.parse(APP + """
        extra = 5
        [window]
        width = 800
        icon = "x.png"
        [installed]
        plugins = ["a", "b"]
        [installed.deep]
        anything = 1
        """);

    assertEquals(800, model.width());
  }

  @Test
  void cliBookkeepingTablesAreIgnored() {
    ProjectModel model = ProjectToml.parse(APP + """
        [[installed]]
        repo = "flixelgdx/flixelgdx-ui"
        package = "flixelgdx-ui"
        kind = "library"
        tag = "v0.7.2"
        libraries = [{ alias = "flixelgdx-ui", bundles = ["core"] }]
        plugins = [{ module = "core", id = "org.flixelgdx.assets", alias = "flixelgdx-assets-plugin" }]
        repositories = []

        [[installed]]
        repo = ""
        package = "my-lib"
        kind = "library"
        tag = ""
        libraries = [{ alias = "my-lib", bundles = ["core"] }]
        plugins = []
        repositories = []
        """);

    assertEquals("My Game", model.title());
    assertEquals(640, model.width());
  }

  @Test
  void requiredValuesAreNamed() {
    for (String key : List.of("title", "company", "version", "package")) {
      String text = APP.lines().filter(line -> !line.startsWith(key)).reduce("", (a, b) -> a + b + "\n");
      String message = assertThrows(GradleException.class, () -> ProjectToml.parse(text)).getMessage();
      assertTrue(message.contains("app." + key), message);
    }
  }

  @Test
  void invalidValuesAreRejectedWithTheFieldName() {
    assertFails(APP.replace("My Game", "Bad:Name"), "app.title");
    assertFails(APP.replace("My Studio", "CON"), "app.company");
    assertFails(APP.replace("0.1.0", "x"), "app.version");
    assertFails(APP.replace("com.example.mygame", "Com.Example"), "app.package");
    assertFails(APP + "[window]\nwidth = 0\n", "window.width");
    assertFails(APP + "[window]\nheight = -2\n", "window.height");
    assertFails(APP + "[window]\nframerate = 0\n", "window.framerate");
    assertFails(APP + "[window]\nvsync = \"yes\"\n", "window.vsync");
    assertFails(APP + "[render]\nscale = 0\n", "render.scale");
    assertFails(APP + "[render]\nresolution = [-1, 4]\n", "render.resolution");
    assertFails(APP + "[render]\nresolution = [1]\n", "render.resolution");
  }

  @Test
  void platformsMustBeAListOfStrings() {
    assertFails("platforms = \"desktop\"\n" + APP, "platforms");
    assertFails("platforms = [\"desktop\", 2]\n" + APP, "entry 2 is not a string");
  }

  @Test
  void modulesAreReadApartFromThePlatforms() {
    ProjectModel model = ProjectToml.parse("modules = [\"engine\", \"tools\", \"engine\"]\n" + APP);

    assertEquals(List.of("engine", "tools"), model.modules());
    assertEquals(List.of("desktop"), model.platforms());
  }

  @Test
  void modulesMustBeAListOfStrings() {
    assertFails("modules = \"engine\"\n" + APP, "Invalid modules in project.toml: it must be a list");
    assertFails("modules = [1]\n" + APP, "Invalid modules in project.toml: entry 1 is not a string");
  }

  @Test
  void aProfileReplacesTheModules() {
    String text = "modules = [\"engine\"]\n" + APP + "[profile.demo]\nmodules = []\n[profile.dev]\n"
        + "window.fullscreen = false\n[profile.bad]\nmodules = 1\n";

    assertEquals(List.of(), ProjectToml.parse(text, "demo").modules());
    assertEquals(List.of("engine"), ProjectToml.parse(text, "dev").modules());
    String bad = assertThrows(GradleException.class, () -> ProjectToml.parse(text, "bad")).getMessage();
    assertTrue(bad.contains("Invalid profile.bad.modules"), bad);
  }

  @Test
  void olderModelConstructorsLeaveTheModulesEmpty() {
    ProjectModel shortest = new ProjectModel(640, 360, 60, 0, 0, 1f, "My Game", "My Studio", "0.1.0",
        "com.example.mygame", "java", List.of("desktop"), true, false, false, true, true, false);
    ProjectModel older = new ProjectModel(640, 360, 60, 1, 0, 0, 1f, "My Game", "My Studio", "0.1.0",
        "com.example.mygame", "java", List.of("desktop"), List.of(), "", "", true, false, false, true, true, false);

    assertEquals(ProjectToml.parse(APP), shortest);
    assertEquals(ProjectToml.parse(APP), older);
  }

  @Test
  void platformNamesAreOnlyCheckedAgainstARegistry() {
    String text = "platforms = [\"switch\"]\n" + APP;

    assertEquals(List.of("switch"), ProjectToml.parse(text).platforms());

    String message = assertThrows(GradleException.class,
        () -> ProjectToml.parse(text, null, REGISTRY)).getMessage();
    assertTrue(message.contains("Invalid platforms") && message.contains("\"switch\" is not a platform"), message);
  }

  @Test
  void anUnknownPlatformInAProfileNamesTheProfileLine() {
    String text = APP + "[profile.dev]\nplatforms = [\"ios\"]\n";

    String message = assertThrows(GradleException.class,
        () -> ProjectToml.parse(text, "dev", REGISTRY)).getMessage();
    assertTrue(message.contains("Invalid profile.dev.platforms") && message.contains("not supported yet"), message);
  }

  @Test
  void modulesAreCheckedAgainstARegistry() {
    String text = "modules = [\"engine\"]\n" + APP + "[profile.dev]\nmodules = [\"desktop\"]\n";

    assertEquals(List.of("engine"), ProjectToml.parse(text, null, REGISTRY).modules());
    String message = assertThrows(GradleException.class, () -> ProjectToml.parse(text, "dev", REGISTRY)).getMessage();
    assertTrue(message.contains("Invalid profile.dev.modules") && message.contains("under profile.dev.platforms"),
        message);
  }

  @Test
  void theKeyToEditIsTheProfilesOwnWhenItHasOne() {
    String text = "platforms = [\"desktop\"]\n" + APP + "[profile.demo]\nplatforms = [\"html5\"]\n";

    assertEquals("profile.demo.platforms", ProjectToml.keyOf(text, "demo", "platforms"));
    assertEquals("modules", ProjectToml.keyOf(text, "demo", "modules"));
    assertEquals("platforms", ProjectToml.keyOf(text, "", "platforms"));
  }

  @Test
  void brokenTomlIsReported() {
    assertFails("[app\ntitle = 1", "not valid TOML");
  }

  private static void assertFails(String text, String expected) {
    String message = assertThrows(GradleException.class, () -> ProjectToml.parse(text)).getMessage();
    assertTrue(message.contains(expected), message);
  }
}
