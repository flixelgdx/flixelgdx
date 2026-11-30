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
