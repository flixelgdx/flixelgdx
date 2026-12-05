plugins {
  id("io.github.stringdotjar.jlint")
}

java {
  toolchain {
    languageVersion = JavaLanguageVersion.of(25)
  }
}

// The Android module has no Java source sets of its own, so the root project declares one that points at its sources.
sourceSets.create("android") {
  java.srcDir(layout.projectDirectory.dir("flixelgdx-android/src/main/java"))
}

// Typed rules (banned APIs, deprecated APIs and Javadoc links) need the Android classpath, which only exists when the
// Android module is part of the build. The Android module collects it into one folder for this source set.
if (gradle.extra["includeAndroid"] as Boolean) {
  jlint {
    typed = true
  }

  val androidProject = project(":flixelgdx-android")
  dependencies {
    "androidCompileOnly"(
      fileTree(androidProject.layout.buildDirectory.dir("jlint-classpath")) {
        include("*.jar")
        builtBy(":flixelgdx-android:jlintClasspath")
      }
    )
  }
}
