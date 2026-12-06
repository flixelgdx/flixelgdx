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
package org.flixelgdx.gradle.shader;

import org.flixelgdx.gradle.shader.worker.Contract;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShaderPluginFunctionalTest {

  private static final String TINT = """
      struct Params {
        tint: vec4f,
        amount: f32,
      }
      @group(1) @binding(0) var<uniform> params: Params;

      @fragment
      fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
        let c = textureSample(flixelTexture, flixelSampler, in.uv) * in.color;
        return vec4f(mix(c.rgb, params.tint.rgb, params.amount), c.a);
      }
      """;

  private static final String LIT_PREAMBLE = """
      struct LitGlobals {
        viewProj: mat4x4f,
      }
      @group(0) @binding(0) var<uniform> lit: LitGlobals;
      @group(0) @binding(1) var litTexture: texture_2d<f32>;
      @group(0) @binding(2) var litSampler: sampler;

      struct LitVertexInput {
        @location(0) position: vec3f,
        @location(1) normal: vec3f,
        @location(2) uv: vec2f,
        @location(3) id: u32,
      }

      struct LitVertexOutput {
        @builtin(position) position: vec4f,
        @location(0) normal: vec3f,
        @location(1) uv: vec2f,
      }

      @vertex
      fn lit_vs(in: LitVertexInput) -> LitVertexOutput {
        var out: LitVertexOutput;
        out.position = lit.viewProj * vec4f(in.position, 1.0);
        out.normal = in.normal;
        out.uv = in.uv;
        return out;
      }
      """;

  private static final String LIT_PROPERTIES = """
      entry.fragment=fs_main
      entry.vertex=vs_main
      entry.defaultVertex=lit_vs
      framework.group=0
      framework.binding.0=uniform 64 vertex fragment
      framework.binding.1=texture_2d fragment
      framework.binding.2=sampler fragment
      shader.group=1
      shader.binding=0
      vertex.attributes=position:float32x3,normal:float32x3,uv:float32x2,id:uint32
      """;

  private static final String LIT_SHADER = """
      @vertex
      fn vs_main(in: LitVertexInput) -> LitVertexOutput {
        var out: LitVertexOutput;
        out.position = lit.viewProj * vec4f(in.position * 2.0, 1.0);
        out.normal = in.normal;
        out.uv = in.uv + vec2f(f32(in.id));
        return out;
      }

      @fragment
      fn fs_main(in: LitVertexOutput) -> @location(0) vec4f {
        let light = max(dot(normalize(in.normal), vec3f(0.0, 0.0, 1.0)), 0.0);
        return textureSample(litTexture, litSampler, in.uv) * light;
      }
      """;

  @TempDir
  Path dir;

  @BeforeAll
  static void checkHost() {
    Assumptions.assumeTrue(isSupportedHost(), "jwebgpu has no Dawn library for this machine");
  }

  private static boolean isSupportedHost() {
    try {
      HostTarget.of(System.getProperty("os.name"), System.getProperty("os.arch"));
      return true;
    } catch (IllegalStateException e) {
      return false;
    }
  }

  @Test
  void validShaderPassesAndLandsInResources() throws IOException {
    write("src/main/shaders/tint.wgsl", TINT);
    write("src/main/shaders/fx/plain.wgsl", """
        @fragment
        fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
          return textureSample(flixelTexture, flixelSampler, in.uv) * in.color;
        }
        """);
    setUp();

    BuildResult result = runner("processResources").build();

    assertEquals(TaskOutcome.SUCCESS, result.task(":processShaders").getOutcome());
    Path out = dir.resolve("build/generated/flixelgdx/shaders/shaders");
    assertEquals(TINT, Files.readString(out.resolve("tint.wgsl")));
    assertTrue(Files.isRegularFile(out.resolve("fx/plain.wgsl")));
    assertTrue(Files.isRegularFile(dir.resolve("build/resources/main/shaders/tint.wgsl")));
    assertTrue(Files.isRegularFile(dir.resolve("build/resources/main/shaders/fx/plain.wgsl")));
  }

  @Test
  void syntaxErrorFailsWithTheLineOfTheUsersFile() throws IOException {
    write("src/main/shaders/broken.wgsl", """
        // A comment first, so the error is not on line 1.
        @fragment
        fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
          let x = 1.0
          return vec4f(x);
        }
        """);
    setUp();

    BuildResult result = runner("processShaders").buildAndFail();

    String output = result.getOutput();
    Path file = dir.resolve("src/main/shaders/broken.wgsl").toRealPath();
    assertTrue(output.contains(file + ":4:") || output.contains(file + ":5:"), output);
    assertTrue(output.contains("error:"), output);
    assertFalse(Files.exists(dir.resolve("build/generated/flixelgdx/shaders/shaders/broken.wgsl")), output);
  }

  @Test
  void wrongBindingFailsTheTrialPipeline() throws IOException {
    write("src/main/shaders/badbinding.wgsl", """
        @group(1) @binding(0) var extra: texture_2d<f32>;

        @fragment
        fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
          return textureSample(extra, flixelSampler, in.uv);
        }
        """);
    setUp();

    BuildResult result = runner("processShaders").buildAndFail();

    assertTrue(result.getOutput().contains("badbinding.wgsl"), result.getOutput());
    assertTrue(result.getOutput().contains("Found 1 shader error"), result.getOutput());
    assertTrue(result.getOutput().contains("doesn't match"), result.getOutput());
  }

  @Test
  void missingFragmentEntryFails() throws IOException {
    write("src/main/shaders/nofs.wgsl", """
        @fragment
        fn not_the_entry(in: FlixelVertexOutput) -> @location(0) vec4f {
          return in.color;
        }
        """);
    setUp();

    BuildResult result = runner("processShaders").buildAndFail();

    assertTrue(result.getOutput().contains("nofs.wgsl"), result.getOutput());
    assertTrue(result.getOutput().contains("fs_main"), result.getOutput());
  }

  @Test
  void customVertexEntryIsUsed() throws IOException {
    write("src/main/shaders/wobble.wgsl", """
        @vertex
        fn vs_main(in: FlixelVertexInput) -> FlixelVertexOutput {
          var out: FlixelVertexOutput;
          out.position = flixel.proj * vec4f(in.position + vec2f(1.0, 0.0), 0.0, 1.0);
          out.uv = in.uv;
          out.color = in.color;
          return out;
        }

        @fragment
        fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
          return in.color;
        }
        """);
    setUp();

    BuildResult result = runner("processShaders").build();

    assertEquals(TaskOutcome.SUCCESS, result.task(":processShaders").getOutcome());
  }

  @Test
  void secondRunIsUpToDateAndAChangeRunsAgain() throws IOException {
    write("src/main/shaders/tint.wgsl", TINT);
    setUp();

    assertEquals(TaskOutcome.SUCCESS, runner("processShaders").build().task(":processShaders").getOutcome());
    assertEquals(TaskOutcome.UP_TO_DATE, runner("processShaders").build().task(":processShaders").getOutcome());

    write("src/main/shaders/tint.wgsl", TINT.replace("amount", "strength"));
    assertEquals(TaskOutcome.SUCCESS, runner("processShaders").build().task(":processShaders").getOutcome());

    Files.delete(dir.resolve("src/main/shaders/tint.wgsl"));
    write("src/main/shaders/other.wgsl", TINT);
    assertEquals(TaskOutcome.SUCCESS, runner("processShaders").build().task(":processShaders").getOutcome());
    assertFalse(Files.exists(dir.resolve("build/generated/flixelgdx/shaders/shaders/tint.wgsl")));
    assertTrue(Files.exists(dir.resolve("build/generated/flixelgdx/shaders/shaders/other.wgsl")));
  }

  @Test
  void noShadersSkipsTheTask() throws IOException {
    setUp();

    BuildResult result = runner("processShaders").build();

    assertEquals(TaskOutcome.NO_SOURCE, result.task(":processShaders").getOutcome());
  }

  @Test
  void validationCanBeSwitchedOff() throws IOException {
    write("src/main/shaders/broken.wgsl", "this is not wgsl");
    setUp("shaders { validate = false }");

    BuildResult result = runner("processShaders").build();

    assertEquals(TaskOutcome.SUCCESS, result.task(":processShaders").getOutcome());
    assertTrue(Files.isRegularFile(dir.resolve("build/generated/flixelgdx/shaders/shaders/broken.wgsl")));
  }

  @Test
  void sourceDirectoryCanBeChanged() throws IOException {
    write("assets/fx/tint.wgsl", TINT);
    setUp("shaders { sourceDir = layout.projectDirectory.dir('assets/fx') }");

    runner("processShaders").build();

    assertTrue(Files.isRegularFile(dir.resolve("build/generated/flixelgdx/shaders/shaders/tint.wgsl")));
  }

  @Test
  void aPreambleFromALibraryJarChecksTheShadersInItsFolder() throws IOException {
    jar("libs/lit.jar", "lit", LIT_PREAMBLE, LIT_PROPERTIES);
    write("src/main/shaders/lit/ball.wgsl", LIT_SHADER);
    write("src/main/shaders/tint.wgsl", TINT);
    write("src/main/shaders/fx/tint.wgsl", TINT);
    setUp("dependencies { implementation files('libs/lit.jar') }");

    BuildResult result = runner("processShaders").build();

    assertEquals(TaskOutcome.SUCCESS, result.task(":processShaders").getOutcome());
    Path out = dir.resolve("build/generated/flixelgdx/shaders/shaders");
    assertEquals(LIT_SHADER, Files.readString(out.resolve("lit/ball.wgsl")));
    assertTrue(Files.isRegularFile(out.resolve("tint.wgsl")));
    assertTrue(Files.isRegularFile(out.resolve("fx/tint.wgsl")));
  }

  @Test
  void aShaderForTheDefaultPreambleFailsInAnotherPreamblesFolder() throws IOException {
    write("src/main/resources/META-INF/shaders/preambles/lit.wgsl", LIT_PREAMBLE);
    write("src/main/resources/META-INF/shaders/preambles/lit.properties", LIT_PROPERTIES);
    write("src/main/shaders/lit/tint.wgsl", TINT);
    setUp();

    BuildResult result = runner("processShaders").buildAndFail();

    String output = result.getOutput();
    Path file = dir.resolve("src/main/shaders/lit/tint.wgsl").toRealPath();
    assertTrue(output.contains(file + ":8:"), output);
    assertTrue(output.contains("FlixelVertexOutput"), output);
  }

  @Test
  void theVertexLayoutComesFromThePreamble() throws IOException {
    write("src/main/resources/META-INF/shaders/preambles/lit.wgsl", LIT_PREAMBLE);
    write("src/main/resources/META-INF/shaders/preambles/lit.properties", LIT_PROPERTIES);
    write("src/main/shaders/lit/ball.wgsl", LIT_SHADER);
    write("src/main/shaders/lit/flat.wgsl", """
        struct FlatInput {
          @location(0) position: vec2f,
          @location(1) uv: vec2f,
          @location(2) color: vec4u,
        }

        @vertex
        fn vs_main(in: FlatInput) -> LitVertexOutput {
          var out: LitVertexOutput;
          out.position = vec4f(in.position, 0.0, 1.0);
          out.normal = vec3f(f32(in.color.x));
          out.uv = in.uv;
          return out;
        }

        @fragment
        fn fs_main(in: LitVertexOutput) -> @location(0) vec4f {
          return vec4f(in.normal, 1.0);
        }
        """);
    setUp();

    BuildResult result = runner("processShaders").buildAndFail();

    assertTrue(result.getOutput().contains("flat.wgsl"), result.getOutput());
    assertTrue(result.getOutput().contains("Found 1 shader error"), result.getOutput());
  }

  @Test
  void aFlixelPreambleOnTheClassPathReplacesTheBundledOne() throws IOException {
    String preamble = Contract.readBuiltIn("wgsl") + "\nfn flixel_extra() -> f32 {\n  return 0.5;\n}\n";
    jar("libs/flixel.jar", "flixel", preamble, Contract.readBuiltIn("properties"));
    write("src/main/shaders/extra.wgsl", """
        @fragment
        fn fs_main(in: FlixelVertexOutput) -> @location(0) vec4f {
          return in.color * flixel_extra();
        }
        """);
    setUp();

    assertTrue(runner("processShaders").buildAndFail().getOutput().contains("flixel_extra"));

    setUp("dependencies { implementation files('libs/flixel.jar') }");

    assertEquals(TaskOutcome.SUCCESS, runner("processShaders").build().task(":processShaders").getOutcome());
  }

  @Test
  void aPreambleWithBadPropertiesFailsTheBuild() throws IOException {
    write("src/main/resources/META-INF/shaders/preambles/lit.wgsl", LIT_PREAMBLE);
    write("src/main/resources/META-INF/shaders/preambles/lit.properties",
        LIT_PROPERTIES.replace("shader.group=1", "shader.group=0"));
    write("src/main/shaders/tint.wgsl", TINT);
    setUp();

    BuildResult result = runner("processShaders").buildAndFail();

    assertTrue(result.getOutput().contains("The lit preamble uses bind group 0"), result.getOutput());
    assertTrue(result.getOutput().contains("lit.wgsl"), result.getOutput());
  }

  private void jar(String relative, String name, String preamble, String properties) throws IOException {
    Path file = dir.resolve(relative);
    Files.createDirectories(file.getParent());
    try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
      zip.putNextEntry(new ZipEntry("META-INF/shaders/preambles/" + name + ".wgsl"));
      zip.write(preamble.getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
      zip.putNextEntry(new ZipEntry("META-INF/shaders/preambles/" + name + ".properties"));
      zip.write(properties.getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
    }
  }

  private void setUp() throws IOException {
    setUp("");
  }

  private void setUp(String extra) throws IOException {
    write("settings.gradle", "rootProject.name = 'game'\n");
    write("build.gradle", """
        plugins {
          id 'java'
          id 'org.flixelgdx.shaders'
        }
        repositories { mavenCentral() }
        """ + extra + "\n");
    StringBuilder props = new StringBuilder("org.gradle.java.installations.auto-download=false\n");
    String jdks = System.getProperty("flixel.test.jdkPaths");
    if (jdks != null) {
      props.append("org.gradle.java.installations.paths=").append(jdks.replace("\\", "/")).append('\n');
    }
    write("gradle.properties", props.toString());
  }

  private GradleRunner runner(String... tasks) {
    GradleRunner runner = GradleRunner.create()
        .withProjectDir(dir.toFile())
        .withPluginClasspath()
        .withArguments(tasks);
    String home = System.getProperty("flixel.test.gradleUserHome");
    if (home != null) {
      runner.withTestKitDir(Path.of(home).toFile());
    }
    return runner;
  }

  private void write(String relative, String text) throws IOException {
    Path file = dir.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text, StandardCharsets.UTF_8);
  }
}
