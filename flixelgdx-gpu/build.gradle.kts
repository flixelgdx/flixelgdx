plugins {
  id("flixelgdx.java-library")
}

dependencies {
  api(project(":flixelgdx-core"))
  api(libs.jwebgpu.api)

  implementation(libs.jetbrains.annotations)
}

// The WGSL preamble is a resource of flixelgdx-core, but no platform reads it from the classpath at run time (a
// browser has none). This task turns the file into a string constant, so the file stays the single source.
val preambleFile = rootProject.layout.projectDirectory.file(
  "flixelgdx-core/src/main/resources/META-INF/shaders/preambles/flixel.wgsl"
)
val preambleDir = layout.buildDirectory.dir("generated/sources/preamble/main/java")
val generatePreamble = tasks.register("generateWgslPreamble") {
  group = "build"
  description = "Turns the WGSL preamble resource into a Java string constant."
  val source = preambleFile.asFile
  val dir = preambleDir
  inputs.file(source)
  outputs.dir(dir)
  doLast {
    fun escapeJava(line: String): String {
      val sb = StringBuilder(line.length + 8)
      for (c in line) {
        when {
          c == '\\' -> sb.append("\\\\")
          c == '"' -> sb.append("\\\"")
          c == '\t' -> sb.append("\\t")
          c.code < 0x20 || c.code > 0x7E -> sb.append(String.format("\\u%04x", c.code))
          else -> sb.append(c)
        }
      }
      return sb.toString()
    }
    val lines = source.readText().replace("\r\n", "\n").split('\n')
    val out = StringBuilder()
    out.append("package org.flixelgdx.backend.gpu.wgsl;\n\n")
    out.append("/** The text of the WGSL preamble, generated at build time from {@code flixel.wgsl}. Do not edit. */\n")
    out.append("final class FlixelWgslPreamble {\n\n")
    out.append("  /** The contents of {@code META-INF/shaders/preambles/flixel.wgsl}. */\n")
    out.append("  static final String TEXT =")
    // A file ending with a line break splits into a trailing empty string, which is not a line of its own.
    val count = if (lines.last().isEmpty()) lines.size - 1 else lines.size
    if (count == 0) {
      out.append(" \"\";\n")
    }
    for (i in 0 until count) {
      val last = i == count - 1
      val text = escapeJava(lines[i]) + if (last && lines.size == count) "" else "\\n"
      out.append("\n      \"").append(text).append('"').append(if (last) ";" else " +")
    }
    out.append("\n\n  private FlixelWgslPreamble() {}\n}\n")
    val file = dir.get().file("org/flixelgdx/backend/gpu/wgsl/FlixelWgslPreamble.java").asFile
    file.parentFile.mkdirs()
    file.writeText(out.toString())
  }
}

sourceSets.named("main") {
  java.srcDir(generatePreamble.map { preambleDir })
}

spotless {
  java {
    targetExclude("build/generated/**")
  }
}
