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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FlixelRuntimeKindTest {

  @Test
  void ofReturnsTheBuiltInConstantForItsId() {
    assertSame(FlixelRuntimeKind.JVM, FlixelRuntimeKind.of("JVM"));
    assertSame(FlixelRuntimeKind.ART, FlixelRuntimeKind.of("ART"));
    assertSame(FlixelRuntimeKind.TEAVM_JS, FlixelRuntimeKind.of("TeaVM-JS"));
    assertSame(FlixelRuntimeKind.TEAVM_WASM, FlixelRuntimeKind.of("TeaVM-Wasm"));
    assertSame(FlixelRuntimeKind.NATIVE_IMAGE, FlixelRuntimeKind.of("NativeImage"));
    assertSame(FlixelRuntimeKind.UNKNOWN, FlixelRuntimeKind.of("Unknown"));
  }

  @Test
  void aMintedKindIsInterned() {
    FlixelRuntimeKind custom = FlixelRuntimeKind.of("MyCompiler");
    assertSame(custom, FlixelRuntimeKind.of("MyCompiler"));
    assertEquals("MyCompiler", custom.getId());
    assertEquals("MyCompiler", custom.toString());
  }

  @Test
  void idsAreCaseSensitive() {
    assertNotSame(FlixelRuntimeKind.JVM, FlixelRuntimeKind.of("jvm"));
  }

  @Test
  void equalityFollowsTheId() {
    FlixelRuntimeKind jvm = FlixelRuntimeKind.JVM;
    assertEquals(jvm, jvm);
    assertEquals("JVM".hashCode(), jvm.hashCode());
    assertNotEquals(jvm, FlixelRuntimeKind.ART);
    assertNotEquals(jvm, "JVM");
    assertNotEquals(jvm, null);
  }

  @Test
  void aNullIdThrows() {
    assertThrows(NullPointerException.class, () -> FlixelRuntimeKind.of(null));
  }

  @Test
  void theNoopRuntimeReportsUnknownKindAndNoJavaDetails() {
    assertSame(FlixelRuntimeKind.UNKNOWN, FlixelNoopRuntimeDevice.INSTANCE.getKind());
    assertNull(FlixelNoopRuntimeDevice.INSTANCE.getJavaVersion());
    assertNull(FlixelNoopRuntimeDevice.INSTANCE.getJavaVendor());
  }

  @Test
  void assertionStatusMatchesTheRunningJvm() {
    boolean enabled = false;
    assert enabled = true;
    assertEquals(enabled, FlixelNoopRuntimeDevice.INSTANCE.areAssertionsEnabled());
  }
}
