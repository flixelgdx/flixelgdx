import com.diffplug.gradle.spotless.JavaExtension
import java.io.File

private const val MARKDOWN_JAVADOC = "(?ms)(^[ \\t]*///.*?$)(?!\\n[ \\t]*///)"

/**
 * Applies the one and only set of FlixelGDX Spotless Java rules to the given Spotless
 * Java block.
 *
 * Every Spotless Java configuration in the build calls this function instead of declaring
 * its own formatter steps, so the rules cannot drift between modules.
 *
 * Markdown Javadoc (`///`) is kept exactly as written. The Eclipse formatter ignores its own
 * "do not format Javadoc" settings for these comments, and breaks blank lines inside code fences.
 *
 * @param rootDir The root project directory, used to locate the Eclipse formatter config.
 */
fun JavaExtension.flixelRules(rootDir: File) {
  toggleOffOnRegex(MARKDOWN_JAVADOC)
  eclipse("4.39").configFile(File(rootDir, "gradle/spotless/eclipse-formatter.prefs"))
  importOrder("com", "org", "io", "java", "javax", "jdk", "", "\\#")
  removeUnusedImports()
  endWithNewline()
  trimTrailingWhitespace()
}
