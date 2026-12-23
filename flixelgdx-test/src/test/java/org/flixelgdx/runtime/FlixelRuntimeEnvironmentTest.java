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
package org.flixelgdx.runtime;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelRuntimeEnvironmentTest {

  @Test
  void ofReturnsTheBuiltInConstantForItsId() {
    assertSame(FlixelRuntimeEnvironment.IDE, FlixelRuntimeEnvironment.of("IDE"));
    assertSame(FlixelRuntimeEnvironment.JAR, FlixelRuntimeEnvironment.of("JAR"));
    assertSame(FlixelRuntimeEnvironment.CLASSPATH, FlixelRuntimeEnvironment.of("Classpath"));
    assertSame(FlixelRuntimeEnvironment.BROWSER, FlixelRuntimeEnvironment.of("Browser"));
    assertSame(FlixelRuntimeEnvironment.UNKNOWN, FlixelRuntimeEnvironment.of("Unknown"));
    assertSame(FlixelRuntimeEnvironment.BUNDLED, FlixelRuntimeEnvironment.of("Bundled"));
    assertSame(FlixelRuntimeEnvironment.NATIVE_IMAGE, FlixelRuntimeEnvironment.of("NativeImage"));
    assertSame(FlixelRuntimeEnvironment.APK, FlixelRuntimeEnvironment.of("APK"));
  }

  @Test
  void aMintedEnvironmentIsInterned() {
    FlixelRuntimeEnvironment custom = FlixelRuntimeEnvironment.of("MyLauncher");
    assertSame(custom, FlixelRuntimeEnvironment.of("MyLauncher"));
    assertEquals("MyLauncher", custom.getId());
    assertEquals("MyLauncher", custom.toString());
  }

  @Test
  void idsAreCaseSensitive() {
    assertNotSame(FlixelRuntimeEnvironment.JAR, FlixelRuntimeEnvironment.of("jar"));
  }

  @Test
  void equalityFollowsTheId() {
    FlixelRuntimeEnvironment jar = FlixelRuntimeEnvironment.JAR;
    assertEquals(jar, jar);
    assertEquals(jar.hashCode(), "JAR".hashCode());
    assertNotEquals(jar, FlixelRuntimeEnvironment.IDE);
    assertNotEquals(jar, "JAR");
    assertNotEquals(jar, null);
  }

  @Test
  void aNullIdThrows() {
    assertThrows(NullPointerException.class, () -> FlixelRuntimeEnvironment.of(null));
  }

  @Test
  void theNoopRuntimeReportsUnknown() {
    assertSame(FlixelRuntimeEnvironment.UNKNOWN, FlixelNoopRuntimeDevice.INSTANCE.getEnvironment());
  }

  @Test
  void theNoopRuntimeIsNeitherInAJarNorAnIde() {
    assertFalse(FlixelNoopRuntimeDevice.INSTANCE.isRunningFromJar());
    assertFalse(FlixelNoopRuntimeDevice.INSTANCE.isRunningInIDE());
  }

  @Test
  void runningFromJarCoversJarAndBundled() {
    assertTrue(deviceFor(FlixelRuntimeEnvironment.JAR).isRunningFromJar());
    assertTrue(deviceFor(FlixelRuntimeEnvironment.BUNDLED).isRunningFromJar());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.IDE).isRunningFromJar());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.CLASSPATH).isRunningFromJar());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.NATIVE_IMAGE).isRunningFromJar());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.APK).isRunningFromJar());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.BROWSER).isRunningFromJar());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.UNKNOWN).isRunningFromJar());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.of("MyLauncher")).isRunningFromJar());
  }

  @Test
  void runningInIdeIsTrueOnlyForTheIdeEnvironment() {
    assertTrue(deviceFor(FlixelRuntimeEnvironment.IDE).isRunningInIDE());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.JAR).isRunningInIDE());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.BUNDLED).isRunningInIDE());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.CLASSPATH).isRunningInIDE());
    assertFalse(deviceFor(FlixelRuntimeEnvironment.UNKNOWN).isRunningInIDE());
  }

  private static FlixelRuntimeDevice deviceFor(FlixelRuntimeEnvironment env) {
    return new FlixelRuntimeDevice() {
      @Override
      public @NotNull FlixelRuntimeEnvironment getEnvironment() {
        return env;
      }
    };
  }
}
