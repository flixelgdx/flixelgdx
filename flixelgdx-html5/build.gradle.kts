plugins {
  id("flixelgdx.java-library")
  alias(libs.plugins.teavm)
}

dependencies {
  api(project(":flixelgdx-core"))
  api(project(":flixelgdx-gpu"))
  api(libs.jwebgpu.teavm)

  implementation(libs.jetbrains.annotations)
  compileOnly(libs.teavm.core)

  testRuntimeOnly(libs.junit.platform.launcher)
  testImplementation(platform(libs.junit.bom))
  testImplementation(libs.junit.jupiter)
}

// These tests run on a JVM, not in a browser, so they can only cover the plain Java parts of this module.
tasks.named<Test>("test") {
  useJUnitPlatform()
}
