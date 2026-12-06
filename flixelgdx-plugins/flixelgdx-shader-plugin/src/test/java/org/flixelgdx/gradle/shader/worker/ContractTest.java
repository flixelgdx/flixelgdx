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
package org.flixelgdx.gradle.shader.worker;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContractTest {

  private static final String CUSTOM = """
      entry.fragment=fs_main
      entry.vertex=vs_main
      entry.defaultVertex=base_vs
      framework.group=0
      framework.binding.2=sampler fragment
      framework.binding.0=uniform 64
      framework.binding.1=texture_2d fragment
      shader.group=1
      shader.binding=0
      vertex.attributes=position:float32x3, normal:float32x3, uv:float32x2
      """;

  @Test
  void theBuiltInPreambleParses() {
    Contract c = Contract.parse(Contract.BUILT_IN, Contract.readBuiltIn("wgsl"), Contract.readBuiltIn("properties"));

    assertEquals("flixel", c.name);
    assertTrue(c.preamble.contains("struct FlixelVertexInput"));
    assertEquals("fs_main", c.fragmentEntry);
    assertEquals("vs_main", c.vertexEntry);
    assertEquals("flixel_vs", c.defaultVertexEntry);
    assertEquals(0, c.frameworkGroup);
    assertEquals(1, c.shaderGroup);
    assertEquals(0, c.shaderBinding);
    assertEquals(20, c.vertexStride);
    assertArrayEquals(new String[] { "float32x2", "float32x2", "unorm8x4" }, c.attributeFormats);
    assertArrayEquals(new int[] { 0, 8, 16 }, c.attributeOffsets);
    assertEquals(new Contract.Binding(0, "uniform", 80, Contract.VERTEX | Contract.FRAGMENT), c.frameworkBindings[0]);
    assertEquals(new Contract.Binding(1, "texture_2d", 0, Contract.FRAGMENT), c.frameworkBindings[1]);
    assertEquals(new Contract.Binding(2, "sampler", 0, Contract.FRAGMENT), c.frameworkBindings[2]);
    assertEquals(SourceText.countNewlines(c.preamble) + 1, c.preambleLines);
  }

  @Test
  void aSecondPreambleCanDescribeAnotherVertexLayout() {
    Contract c = Contract.parse("custom", "// one\n// two\n", CUSTOM);

    assertEquals("base_vs", c.defaultVertexEntry);
    assertArrayEquals(new String[] { "float32x3", "float32x3", "float32x2" }, c.attributeFormats);
    assertArrayEquals(new int[] { 0, 12, 24 }, c.attributeOffsets);
    assertEquals(32, c.vertexStride);
    assertEquals(0, c.frameworkBindings[0].binding());
    assertEquals(64, c.frameworkBindings[0].minSize());
    assertEquals(Contract.VERTEX | Contract.FRAGMENT, c.frameworkBindings[0].stages());
    assertEquals(2, c.frameworkBindings[2].binding());
    assertEquals(3, c.preambleLines);
    assertEquals("// one\n// two\n\nfn x() {}", c.assemble("fn x() {}"));
  }

  @Test
  void anEmptyVertexLayoutIsAllowed() {
    Contract c = Contract.parse("none", "", CUSTOM.replace("vertex.attributes=position:float32x3, normal:float32x3,"
        + " uv:float32x2", "vertex.attributes="));

    assertEquals(0, c.attributeFormats.length);
    assertEquals(0, c.vertexStride);
  }

  @Test
  void badPropertiesAreRejectedWithTheirName() {
    assertProblem("custom", CUSTOM.replace("entry.fragment=fs_main", ""), "entry.fragment");
    assertProblem("custom", CUSTOM.replace("shader.group=1", "shader.group=0"), "both");
    assertProblem("custom", CUSTOM.replace("shader.group=1", "shader.group=4"), "above 3");
    assertProblem("custom", CUSTOM.replace("shader.binding=0", "shader.binding=-1"), "shader.binding");
    assertProblem("custom", CUSTOM.replace("shader.binding=0", "shader.binding=one"), "shader.binding");
    assertProblem("custom", CUSTOM.replace("texture_2d fragment", "texture_9d"), "texture_9d");
    assertProblem("custom", CUSTOM.replace("uniform 64", "uniform big"), "framework.binding.0");
    assertProblem("custom", CUSTOM.replace("uv:float32x2", "uv:float64x2"), "float64x2");
    assertProblem("custom", CUSTOM.replace("uv:float32x2", "float32x2"), "without a name");
    assertProblem("custom", CUSTOM + "vertex.stride=30\n", "stride");
    assertProblem("custom", CUSTOM + "vertex.stride=16\n", "stride");
    assertProblem("custom", CUSTOM.replace("position:float32x3", "position:unorm8x2"), "not aligned");
  }

  @Test
  void anExplicitStrideCanAddPadding() {
    assertEquals(48, Contract.parse("custom", "", CUSTOM + "vertex.stride=48\n").vertexStride);
  }

  @Test
  void vertexFormatSizesFollowWebGpu() {
    assertEquals(4, Contract.formatSize("float32"));
    assertEquals(12, Contract.formatSize("float32x3"));
    assertEquals(4, Contract.formatSize("unorm8x4"));
    assertEquals(8, Contract.formatSize("float16x4"));
    assertEquals(1, Contract.formatSize("uint8"));
    assertEquals(0, Contract.formatSize("float8x4"));
    assertEquals(0, Contract.formatSize("unorm8x3"));
    assertEquals(0, Contract.formatSize("vec3f"));
  }

  @Test
  void theFolderPicksThePreamble() {
    Set<String> names = Set.of("flixel", "custom");

    assertEquals("custom", Contract.select("custom/lit.wgsl", names));
    assertEquals("custom", Contract.select("custom/deep/lit.wgsl", names));
    assertEquals("flixel", Contract.select("fx/wave.wgsl", names));
    assertEquals("flixel", Contract.select("wave.wgsl", names));
    assertEquals("flixel", Contract.select("custom.wgsl", names));
    assertEquals("flixel", Contract.select("fx/custom/wave.wgsl", names));
    assertEquals("flixel", Contract.select("custom/lit.wgsl", List.of("flixel")));
  }

  @Test
  void aMissingBuiltInFileIsReported() {
    assertThrows(IllegalStateException.class, () -> Contract.readBuiltIn("missing"));
  }

  private static void assertProblem(String name, String properties, String expected) {
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> Contract.parse(name, "", properties));
    assertTrue(e.getMessage().contains(name), e.getMessage());
    assertTrue(e.getMessage().contains(expected), e.getMessage());
  }
}
