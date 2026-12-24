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
package org.flixelgdx.gradle.html5;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/**
 * Configuration extension exposed as the {@code html5} DSL block in a web module's
 * {@code build.gradle.kts}.
 *
 * <p>All properties have sensible defaults and are optional. The only required configuration is
 * {@code teavm.all.mainClass} in the {@code org.teavm} plugin block (see
 * {@link Html5Plugin} for usage).
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * import org.flixelgdx.gradle.html5.Html5Mode
 *
 * html5 {
 *   // Title of the game (default: "My FlixelGDX Game").
 *   title = "My Game Title"
 *
 *   // Override the canvas element ID (default: "flixelgdx-canvas").
 *   canvasId = "my-game-canvas"
 *
 *   // Runtime mode baked into the page as a default (default: none). The ?flixel.mode= URL
 *   // parameter overrides this at load time.
 *   mode = Html5Mode.DEBUG
 *
 *   // Port for the `run` dev server task (default: 8080).
 *   devServerPort = 8080
 *
 *   // Specify the directory where game assets are stored (default: rootProject/assets/).
 *   assetsDir = file("../assets")
 *
 *   // Ant-style glob patterns, relative to assetsDir, for assets to leave out of the web build.
 *   // "debug/**" skips a whole folder and a plain path skips one file (default: none).
 *   excludes = listOf("debug/**", "music/old_track.ogg")
 *
 *   // Specify the directory where user-provided web resources are stored (default: src/main/webapp/).
 *   webappDir = file("src/main/webapp")
 *
 *   // Set to false to disable index.html auto-generation entirely (default: true).
 *   generateDefaultIndexHtml = true
 *
 *   // Set to false to leave {{...}} tags in index.html unresolved (default: true).
 *   injectHtmlTags = true
 *
 *   // Provide a custom index.html instead of the generated default.
 *   indexHtml = file("src/main/webapp/index.html")
 *
 *   // Provide a favicon that is copied to the output and linked in the generated index.html.
 *   favicon = file("src/main/webapp/favicon.ico")
 * }
 * }</pre>
 */
public interface Html5Extension {

  /** Gradle extension name used to register this extension under. */
  String NAME = "html5";

  /** Default title for the game's browser tab. */
  String DEFAULT_TITLE = "My FlixelGDX Game";

  /** Default HTML canvas element ID expected by the web launcher. */
  String DEFAULT_CANVAS_ID = "flixelgdx-canvas";

  /**
   * The title that is set on the browser tab the game is running in.
   *
   * <p>Defaults to the title in {@code project.toml} when the {@code org.flixelgdx.project} settings plugin is
   * used.
   *
   * @return The title of the tab.
   */
  Property<String> getTitle();

  /**
   * ID of the HTML {@code <canvas>} element that the game renders into.
   *
   * <p>Must match the canvas id the web launcher looks for. Defaults to {@value #DEFAULT_CANVAS_ID}.
   *
   * @return The canvas element ID property.
   */
  Property<String> getCanvasId();

  /**
   * Runtime mode baked into the generated page as a default.
   *
   * <p>The web backend resolves its runtime mode at load time, preferring the {@code ?flixel.mode=}
   * URL parameter and falling back to this baked-in default. Leaving it unset means the game starts
   * in release mode unless the URL parameter selects another mode. This lets a dedicated debug build
   * default to debug while a shipped build defaults to release, without a code change.
   *
   * @return The default runtime mode property.
   */
  Property<Html5Mode> getMode();

  /**
   * Directory that contains user-provided web resources such as a custom {@code index.html},
   * favicon, or additional scripts.
   *
   * <p>All files found here are copied verbatim into the TeaVM web output directory. If this
   * directory contains an {@code index.html}, the plugin skips automatic index generation. Defaults
   * to {@code src/main/webapp} relative to the web module.
   *
   * @return The webapp source directory property.
   */
  DirectoryProperty getWebappDir();

  /**
   * Directory whose contents are copied to {@code <outputDir>/assets/} before each build.
   *
   * <p>Defaults to the {@code assets/} directory at the root of the Gradle project (i.e. the
   * sibling of the core, desktop, and web modules).
   *
   * @return The assets source directory property.
   */
  DirectoryProperty getAssetsDir();

  /**
   * Ant-style glob patterns, relative to {@link #getAssetsDir()}, for assets that should be left out
   * of the web build.
   *
   * <p>A plain path (for example, {@code "music/old_track.ogg"}) excludes just that one file.
   * A path ending in {@code /**} (for example, {@code "debug/**"}) excludes an entire folder and
   * everything under it. A pattern such as <code>**&#47;*.psd</code> excludes every file with that
   * extension. Excluded files are not copied into the web output and do not appear in the asset
   * manifest, so the game never preloads them. Only the game's own assets are affected; framework
   * resources and shaders are always bundled. Defaults to an empty list.
   *
   * @return The excludes property.
   */
  ListProperty<String> getExcludes();

  /**
   * Whether the plugin should generate a default {@code index.html} when none is found in
   * {@link #getWebappDir()}.
   *
   * <p>The generated page includes a {@code <canvas>} with the ID from {@link #getCanvasId()} and a
   * loader that prefers the WebAssembly build when the browser supports it and falls back to the
   * JavaScript build otherwise. Set to {@code false} to suppress generation entirely (you must then
   * provide your own {@code index.html}). Defaults to {@code true}.
   *
   * @return The {@code generate-index-html} property.
   */
  Property<Boolean> getGenerateDefaultIndexHtml();

  /**
   * Whether {@code {{...}}} tags in the output {@code index.html} are replaced with real values.
   *
   * <p>Injection runs as the last step of the build, so it applies to the built-in template and to a
   * custom page from {@link #getIndexHtml()} or {@link #getWebappDir()} alike. The supported tags are
   * {@code {{TITLE}}}, {@code {{CANVAS_ID}}}, {@code {{FAVICON}}}, {@code {{NATIVE_SCRIPTS}}},
   * {@code {{MODE_DEFAULT}}}, {@code {{WASM_ENABLED}}}, {@code {{JS_BUNDLE}}}, {@code {{WASM_BUNDLE}}},
   * and {@code {{WASM_RUNTIME}}}. Set to {@code false} to opt out; the page, including the default
   * template, is then left exactly as written. Defaults to {@code true}.
   *
   * @return The tag injection toggle property.
   */
  Property<Boolean> getInjectHtmlTags();

  /**
   * TCP port that the {@code run} task's embedded HTTP dev server listens on.
   *
   * <p>Defaults to {@code 8080}. Change this if port 8080 is already in use on your machine:
   *
   * <pre>{@code
   * html5 {
   *   devServerPort = 9000
   * }
   * }</pre>
   *
   * @return The dev server port property.
   */
  Property<Integer> getDevServerPort();

  /**
   * Optional path to a custom {@code index.html} file.
   *
   * <p>When set, this file is copied verbatim into the TeaVM web output directory as
   * {@code index.html}, bypassing both the default template generator and any {@code index.html}
   * found in {@link #getWebappDir()}. Any {@code {{...}}} tags in the file are resolved afterwards
   * unless {@link #getInjectHtmlTags()} is {@code false}, in which case the developer is responsible
   * for the full HTML content, including loading the bundle.
   *
   * @return The custom index.html file property.
   */
  RegularFileProperty getIndexHtml();

  /**
   * Optional path to a favicon file (any format supported by browsers, e.g. {@code .ico}, {@code .png}).
   *
   * <p>When set, the file is copied into the TeaVM web output directory and a {@code <link rel="icon">}
   * tag referencing it replaces the {@code {{FAVICON}}} tag in {@code index.html}. Has no effect
   * when the page lacks that tag or {@link #getInjectHtmlTags()} is {@code false}.
   *
   * @return The custom favicon file property.
   */
  RegularFileProperty getFavicon();
}
