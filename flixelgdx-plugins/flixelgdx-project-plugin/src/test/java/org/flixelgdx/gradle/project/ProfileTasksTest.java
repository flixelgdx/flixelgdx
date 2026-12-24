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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileTasksTest {

  private static final List<String> PROFILES = List.of("playtest", "demo", "steam-demo");
  private static final ModuleRegistry REGISTRY = new ModuleRegistry("core", List.of(
      new ModuleDefinition("desktop", true, new File("desktop"), null, List.of()),
      new ModuleDefinition("html5", true, new File("html5"), null, List.of()),
      new ModuleDefinition("android", true, new File("android"), null, List.of()),
      new ModuleDefinition("engine", false, new File("engine"), null, List.of())));

  @Test
  void onlyPlainUnusedNamesGetATask() {
    List<String> names = ProfileTasks.taskProfiles(
        List.of("playtest", "steam-demo", "v2_beta", "build", "Clean", "with space", "a.b", "doctor"), false);

    assertEquals(List.of("playtest", "steam-demo", "v2_beta"), names);
  }

  @Test
  void theRequestedTaskPicksTheProfile() {
    assertEquals("playtest", ProfileTasks.requested(List.of(":desktop:playtest"), PROFILES));
    assertEquals("demo", ProfileTasks.requested(List.of("demo"), PROFILES));
    assertEquals("steam-demo", ProfileTasks.requested(List.of(":android:steam-demo"), PROFILES));
    assertEquals("demo", ProfileTasks.requested(List.of("clean", ":html5:demo", ":desktop:demo"), PROFILES));
  }

  @Test
  void packagingTasksPickTheirProfile() {
    assertEquals("demo", ProfileTasks.requested(List.of(":desktop:demoPackage"), PROFILES));
    assertEquals("steam-demo", ProfileTasks.requested(List.of(":android:steam-demoBundle"), PROFILES));
    assertEquals("demo", ProfileTasks.requested(List.of(":desktop:demo", ":html5:demoPackage"), PROFILES));
  }

  @Test
  void aProfileNamedLikeAPackagingTaskWins() {
    List<String> names = List.of("demo", "demoPackage");

    assertEquals("demoPackage", ProfileTasks.profileOf("demoPackage", names));
    assertEquals("demo", ProfileTasks.profileOf("demoBundle", names));
    assertNull(ProfileTasks.profileOf("demoZip", names));
  }

  @Test
  void otherTasksPickNoProfile() {
    assertNull(ProfileTasks.requested(List.of(":desktop:run", "build", "--tests", "demo2"), PROFILES));
    assertNull(ProfileTasks.requested(List.of("runDemo", "demoRun", "packageDemo", "packageAll"), PROFILES));
    assertNull(ProfileTasks.requested(List.of(), PROFILES));
    assertNull(ProfileTasks.requested(List.of("build"), List.of("build")));
  }

  @Test
  void twoProfilesInOneRunFail() {
    String message = assertThrows(GradleException.class,
        () -> ProfileTasks.requested(List.of(":desktop:playtest", ":desktop:demo"), PROFILES)).getMessage();

    assertTrue(message.contains("'playtest'") && message.contains("'demo'"), message);
  }

  @Test
  void aTaskOfALeftOutPlatformSaysSo() {
    String message = assertThrows(GradleException.class, () -> ProfileTasks.checkModules(
        List.of(":android:demo"), "demo", List.of("desktop", "html5"), List.of(), REGISTRY)).getMessage();

    assertTrue(message.contains(":android:demo") && message.contains("'demo'"), message);

    String bundle = assertThrows(GradleException.class, () -> ProfileTasks.checkModules(
        List.of(":android:demoBundle"), "demo", List.of("desktop"), List.of(), REGISTRY)).getMessage();
    assertTrue(bundle.contains(":android:demoBundle"), bundle);

    ProfileTasks.checkModules(List.of(":desktop:demo", ":desktop:demoPackage", ":android:installDebug"), "demo",
        List.of("desktop"), List.of(), REGISTRY);
  }

  @Test
  void aTaskOfALeftOutModuleNamesTheModulesList() {
    String none = assertThrows(GradleException.class, () -> ProfileTasks.checkModules(
        List.of(":engine:demo"), "demo", List.of("desktop"), List.of(), REGISTRY)).getMessage();
    assertTrue(none.contains("(it lists no modules). Add \"engine\" to its modules"), none);

    String others = assertThrows(GradleException.class, () -> ProfileTasks.checkModules(
        List.of(":engine:demo"), "demo", List.of("desktop"), List.of("tools"), REGISTRY)).getMessage();
    assertTrue(others.contains("(its modules are tools)"), others);

    ProfileTasks.checkModules(List.of(":engine:demo", ":other:demo"), "demo", List.of(), List.of("engine"), REGISTRY);
  }
}
