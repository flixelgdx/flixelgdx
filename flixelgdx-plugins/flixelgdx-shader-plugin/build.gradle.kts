plugins {
  id("flixelgdx.gradle-plugin")
}

gradlePlugin {
  plugins {
    create("shaders") {
      id = "org.flixelgdx.shaders"
      implementationClass = "org.flixelgdx.gradle.shader.ShaderPlugin"
      displayName = "FlixelGDX Shader Plugin"
      description =
        "Validates a game's WGSL shaders with Dawn at build time and bundles them as resources for every FlixelGDX platform."
    }
  }
}

// The framework's preamble and its contract live in flixelgdx-core as plain resource files. The plugin bundles
// them as its built-in default, so it can check shaders even when no copy is found on a game's class path.
val preambleDir = rootProject.layout.projectDirectory.dir("flixelgdx-core/src/main/resources/META-INF/shaders/preambles")
val contractDir = layout.buildDirectory.dir("generated/resources/contract")

val jwebgpuVersion = libs.versions.jwebgpu.get()

val generateContract = tasks.register<Sync>("generateShaderContract") {
  group = "build"
  description = "Bundles the framework's WGSL preamble, its contract and the jwebgpu version into the plugin."
  inputs.property("jwebgpuVersion", jwebgpuVersion)
  from(preambleDir) {
    include("flixel.wgsl", "flixel.properties")
    into("org/flixelgdx/gradle/shader/preambles")
  }
  from(resources.text.fromString(
    "# Generated from gradle/libs.versions.toml by the plugin build. Do not edit.\nversion=$jwebgpuVersion\n"
  )) {
    rename { "jwebgpu.properties" }
    into("org/flixelgdx/gradle/shader")
  }
  into(contractDir)
}

sourceSets.main {
  resources.srcDir(generateContract)
}

dependencies {
  implementation(libs.jetbrains.annotations)

  compileOnly(libs.jwebgpu.api)
  compileOnly(libs.jwebgpu.ffm)

  testRuntimeOnly(libs.junit.platform.launcher)
  testImplementation(platform(libs.junit.bom))
  testImplementation(libs.junit.jupiter)
}

tasks.named<Test>("test") {
  useJUnitPlatform()
  systemProperty("flixel.test.gradleUserHome", gradle.gradleUserHomeDir.absolutePath)
  providers.gradleProperty("org.gradle.java.installations.paths").orNull?.let {
    systemProperty("flixel.test.jdkPaths", it)
  }
}
