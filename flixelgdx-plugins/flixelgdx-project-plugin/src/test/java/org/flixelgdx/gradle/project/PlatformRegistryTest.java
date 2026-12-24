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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlatformRegistryTest {

  private static final PlatformRegistry BUILT_IN = PlatformRegistry.builtIn(null);

  @Test
  void builtInPlatformsAreKnown() {
    for (String id : List.of("desktop", "html5", "android")) {
      assertEquals(id, BUILT_IN.find(id).id());
    }
    assertNull(BUILT_IN.find("switch"));
    assertNull(BUILT_IN.find("core"));

    BUILT_IN.check("platforms", List.of("android", "desktop", "html5"));
    BUILT_IN.check("platforms", List.of());
  }

  @Test
  void anUnknownPlatformNamesTheFieldAndTheChoices() {
    assertEquals("Invalid platforms in project.toml: \"switch\" is not a platform. "
        + "Use \"desktop\", \"html5\" or \"android\".", failure("platforms", List.of("desktop", "switch")));
    assertEquals("Invalid profile.dev.platforms in project.toml: \"Desktop\" is not a platform. "
        + "Use \"desktop\", \"html5\" or \"android\".", failure("profile.dev.platforms", List.of("Desktop")));
  }

  @Test
  void iosIsNotSupportedYet() {
    assertEquals("Invalid platforms in project.toml: \"ios\" is not supported yet. "
        + "Use \"desktop\", \"html5\" or \"android\".", failure("platforms", List.of("ios")));
  }

  @Test
  void onlyAndroidHasARequirement() {
    assertEquals(List.of(), BUILT_IN.find("desktop").requirements());
    assertEquals(List.of(), BUILT_IN.find("html5").requirements());
    assertEquals(1, BUILT_IN.find("android").requirements().size());
  }

  @Test
  void theAndroidRequirementIsMetWithAnSdk() {
    PlatformRequirement sdk = PlatformRegistry.builtIn("/opt/sdk").find("android").requirements().get(0);

    assertTrue(sdk.check().getAsBoolean());
    assertEquals("Android SDK at /opt/sdk", sdk.passed());
  }

  @Test
  void theAndroidRequirementExplainsAMissingSdk() {
    PlatformRequirement sdk = BUILT_IN.find("android").requirements().get(0);

    assertFalse(sdk.check().getAsBoolean());
    assertEquals("no Android SDK was found", sdk.reason());
    assertTrue(sdk.help().contains("sdk.dir") && sdk.help().contains("ANDROID_HOME"), sdk.help());
    assertTrue(sdk.failed().startsWith("Android SDK: not found, so the android module was skipped."), sdk.failed());
  }

  @Test
  void eachPlatformHasItsTasks() {
    assertEquals(List.of(new PlatformTask("run", "", false), new PlatformTask("packageAll", "Package", true)),
        BUILT_IN.find("desktop").tasks());
    assertEquals(List.of(new PlatformTask("run", "", false), new PlatformTask("package", "Package", true)),
        BUILT_IN.find("html5").tasks());
    assertEquals(List.of(new PlatformTask("installDebug", "", false),
        new PlatformTask("assembleRelease", "Package", true), new PlatformTask("bundleRelease", "Bundle", true)),
        BUILT_IN.find("android").tasks());
  }

  private static String failure(String field, List<String> ids) {
    return assertThrows(GradleException.class, () -> BUILT_IN.check(field, ids)).getMessage();
  }
}
