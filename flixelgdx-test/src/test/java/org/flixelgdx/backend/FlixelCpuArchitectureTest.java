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
package org.flixelgdx.backend;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlixelCpuArchitectureTest {

  @Test
  void ofReturnsTheBuiltInConstantForItsId() {
    assertSame(FlixelCpuArchitecture.X86_64, FlixelCpuArchitecture.of("x86_64"));
    assertSame(FlixelCpuArchitecture.X86, FlixelCpuArchitecture.of("x86"));
    assertSame(FlixelCpuArchitecture.AARCH64, FlixelCpuArchitecture.of("aarch64"));
    assertSame(FlixelCpuArchitecture.ARM, FlixelCpuArchitecture.of("arm"));
    assertSame(FlixelCpuArchitecture.RISCV64, FlixelCpuArchitecture.of("riscv64"));
    assertSame(FlixelCpuArchitecture.UNKNOWN, FlixelCpuArchitecture.of("Unknown"));
  }

  @Test
  void aMintedArchitectureIsInterned() {
    FlixelCpuArchitecture custom = FlixelCpuArchitecture.of("loongarch64");
    assertSame(custom, FlixelCpuArchitecture.of("loongarch64"));
    assertEquals("loongarch64", custom.getId());
    assertEquals("loongarch64", custom.toString());
  }

  @Test
  void ofUsesTheIdExactly() {
    assertNotEquals(FlixelCpuArchitecture.X86_64, FlixelCpuArchitecture.of("amd64"));
  }

  @Test
  void parseKnowsDesktopSpellings() {
    assertSame(FlixelCpuArchitecture.X86_64, FlixelCpuArchitecture.parse("amd64"));
    assertSame(FlixelCpuArchitecture.X86_64, FlixelCpuArchitecture.parse("x86_64"));
    assertSame(FlixelCpuArchitecture.X86, FlixelCpuArchitecture.parse("i686"));
    assertSame(FlixelCpuArchitecture.AARCH64, FlixelCpuArchitecture.parse("aarch64"));
    assertSame(FlixelCpuArchitecture.ARM, FlixelCpuArchitecture.parse("armv7l"));
    assertSame(FlixelCpuArchitecture.RISCV64, FlixelCpuArchitecture.parse("riscv64"));
  }

  @Test
  void parseKnowsAndroidAbis() {
    assertSame(FlixelCpuArchitecture.AARCH64, FlixelCpuArchitecture.parse("arm64-v8a"));
    assertSame(FlixelCpuArchitecture.ARM, FlixelCpuArchitecture.parse("armeabi-v7a"));
    assertSame(FlixelCpuArchitecture.X86_64, FlixelCpuArchitecture.parse("x86_64"));
    assertSame(FlixelCpuArchitecture.X86, FlixelCpuArchitecture.parse("x86"));
  }

  @Test
  void parseIgnoresCaseAndWhitespace() {
    assertSame(FlixelCpuArchitecture.X86_64, FlixelCpuArchitecture.parse("  AMD64 "));
    assertSame(FlixelCpuArchitecture.AARCH64, FlixelCpuArchitecture.parse("ARM64"));
  }

  @Test
  void parseReturnsUnknownForNullOrBlank() {
    assertSame(FlixelCpuArchitecture.UNKNOWN, FlixelCpuArchitecture.parse(null));
    assertSame(FlixelCpuArchitecture.UNKNOWN, FlixelCpuArchitecture.parse(""));
    assertSame(FlixelCpuArchitecture.UNKNOWN, FlixelCpuArchitecture.parse("   "));
  }

  @Test
  void parseKeepsAnUnrecognizedName() {
    FlixelCpuArchitecture arch = FlixelCpuArchitecture.parse(" ppc64le ");
    assertEquals("ppc64le", arch.getId());
    assertSame(arch, FlixelCpuArchitecture.of("ppc64le"));
  }

  @Test
  void equalityFollowsTheId() {
    FlixelCpuArchitecture arm = FlixelCpuArchitecture.ARM;
    assertEquals(arm, arm);
    assertEquals("arm".hashCode(), arm.hashCode());
    assertNotEquals(arm, FlixelCpuArchitecture.AARCH64);
    assertNotEquals(arm, "arm");
    assertNotEquals(arm, null);
  }

  @Test
  void aNullIdThrows() {
    assertThrows(NullPointerException.class, () -> FlixelCpuArchitecture.of(null));
  }

  @Test
  void theNoopHostReportsUnknownCpu() {
    assertEquals(-1, FlixelNoopHostIntegration.INSTANCE.getCpuCores());
    assertSame(FlixelCpuArchitecture.UNKNOWN, FlixelNoopHostIntegration.INSTANCE.getCpuArchitecture());
  }
}
