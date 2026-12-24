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

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.logging.Logger;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.Copy;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.Sync;
import org.gradle.api.tasks.TaskContainer;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.bundling.Zip;
import org.teavm.gradle.api.TeaVMExtension;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Gradle plugin that turns a TeaVM build of a FlixelGDX game into a browser-ready web app.
 *
 * <p>Apply it alongside {@code org.teavm} in the web module. TeaVM itself compiles the game to a
 * JavaScript bundle, a WebAssembly bundle, or both; this plugin fills in the rest of the web app
 * around those bundles: it copies the game's assets, copies any custom web resources, and generates
 * an {@code index.html} that boots the game. It also adds a {@code run} task with a small embedded
 * dev server so a game can be launched in a browser with one command.
 *
 * <h2>JavaScript and WebAssembly</h2>
 *
 * <p>The generated page prefers the WebAssembly build for speed and falls back to the JavaScript
 * build when the browser lacks WebAssembly GC support, so a single deployment runs everywhere.
 * Configure whichever targets you want in the {@code teavm} block; the plugin detects which are
 * added to the web app and writes the loader accordingly.
 *
 * <h2>Minimal usage</h2>
 *
 * <pre>{@code
 * plugins {
 *   id("org.teavm") version "0.13.0"
 *   id("org.flixelgdx.html5") version "<flixelgdx-version>"
 * }
 *
 * teavm {
 *   all { mainClass = "com.mygame.web.WebLauncher" }
 *   js { addedToWebApp = true; obfuscated = true }
 *   wasmGC { addedToWebApp = true; obfuscated = true }
 * }
 * }</pre>
 *
 * @see Html5Extension
 */
public class Html5Plugin implements Plugin<Project> {

  private static final String BUILD_GROUP = "build";
  private static final String APPLICATION_GROUP = "application";
  private static final String RESOURCE_ROOT = "/org/flixelgdx/gradle/html5/";
  private static final String DEFAULT_INDEX_TEMPLATE = RESOURCE_ROOT + "default-index.html";
  private static final String FONT_RESOURCE = RESOURCE_ROOT + "vcr.ttf";
  private static final String LOGO_RESOURCE = RESOURCE_ROOT + "flixel-logo.png";
  private static final String LOADING_DIR = "flixelgdx-loading";
  private static final String DEFAULT_JS_BUNDLE = "classes.js";
  private static final String DEFAULT_WASM_BUNDLE = "classes.wasm";

  // TeaVM writes each target's bundle into its own subdirectory of the shared output directory, so
  // the generated page must reference the bundles through these prefixes rather than at the root.
  private static final String JS_DIR = "js/";
  private static final String WASM_DIR = "wasm-gc/";

  // Every task that writes into the web root. The tasks that read the finished web root (run, debug,
  // and package) depend on all of them, so they never see a partial app. Some of these only reach
  // the task graph as finalizers of the TeaVM build tasks, and a finalizer is not a dependency, so
  // listing them here is what makes the readers wait for them.
  private static final String[] WEB_ROOT_TASKS = {
      "generateJavaScript",
      "generateWasmGC",
      "copyWasmGCRuntime",
      "copyAssets",
      "copyShaders",
      "copyFrameworkResources",
      "generateAssetManifest",
      "extractNativeScripts",
      "generateIndexHtml",
      "copyWebApp",
      "injectHtmlTags"
  };

  // The tasks that read the finished web root.
  private static final String[] WEB_ROOT_READERS = { "run", "debug", "package" };

  @Override
  public void apply(Project project) {
    Html5Extension ext = project.getExtensions().create(Html5Extension.NAME, Html5Extension.class);

    ext.getCanvasId().convention(Html5Extension.DEFAULT_CANVAS_ID);
    // The project plugin publishes the title from project.toml as a plain project property, so this plugin does not
    // depend on it. It is read right away (not lazily) so the convention never holds on to the project.
    Object projectTitle = project.findProperty("flixel.project.title");
    ext.getTitle().convention(projectTitle instanceof String title ? title : Html5Extension.DEFAULT_TITLE);
    ext.getWebappDir().convention(project.getLayout().getProjectDirectory().dir("src/main/webapp"));
    ext.getAssetsDir().convention(project.getRootProject().getLayout().getProjectDirectory().dir("assets"));
    ext.getExcludes().convention(List.of());
    ext.getGenerateDefaultIndexHtml().convention(true);
    ext.getInjectHtmlTags().convention(true);
    ext.getDevServerPort().convention(8080);

    // Resolved to the TeaVM output directory in afterEvaluate; the fallback is only used when
    // org.teavm is missing entirely.
    DirectoryProperty webRoot = project.getObjects().directoryProperty();
    webRoot.convention(project.getLayout().getBuildDirectory().dir("generated/teavm"));

    // Resolved in afterEvaluate and read by the index generator at execution time.
    AtomicReference<WebBundle> bundle = new AtomicReference<>(WebBundle.DEFAULTS);

    registerCopyTasks(project, ext, webRoot);
    registerWasmExtractionTask(project, webRoot);
    registerShaderTask(project, webRoot);
    registerFrameworkResourcesTask(project, webRoot);
    registerManifestTask(project, webRoot);
    registerIndexTask(project, ext, webRoot);
    registerInjectTask(project, ext, webRoot, bundle);
    registerRunTask(project, ext, webRoot);
    registerPackageTask(project, webRoot);

    project.afterEvaluate(p -> wireTeaVm(p, webRoot, bundle));
  }

  /** Registers the asset and web-resource copy tasks. */
  private void registerCopyTasks(Project project, Html5Extension ext, DirectoryProperty webRoot) {
    TaskProvider<Copy> copyAssets = project.getTasks().register("copyAssets", Copy.class, task -> {
      task.setGroup(BUILD_GROUP);
      task.setDescription("Copies game assets from the assets directory into the web output directory.");
      task.from(ext.getAssetsDir());
      task.into(webRoot.dir("assets"));
    });

    // The exclude patterns are resolved after the build script has run. Gradle tracks a Copy task's
    // patterns as inputs, so changing the excludes re-runs the copy instead of reusing stale output.
    project.afterEvaluate(p -> copyAssets.configure(task -> task.exclude(ext.getExcludes().get())));

    project.getTasks().register("copyWebApp", Copy.class, task -> {
      task.setGroup(BUILD_GROUP);
      task.setDescription(
          "Copies user-provided web resources (e.g. a custom index.html) into the web output directory.");
      task.onlyIf(t -> ext.getWebappDir().get().getAsFile().exists());
      task.from(ext.getWebappDir());
      task.into(webRoot);
    });
  }

  /**
   * Registers the web shader copy task. Shaders are WGSL files that live in the game's resources
   * ({@code shaders/<name>.wgsl}) and reach the runtime classpath whether or not the shader plugin is
   * applied; the shader plugin only adds its validated copies to the same place. A browser cannot read
   * classpath resources, so those files are copied into the web assets tree, where they preload like any
   * other asset and the web backend reads them from its warm cache when a shader is loaded by name.
   *
   * <p>The renderer's built-in shaders are not copied here: they are text blocks in the framework's
   * source, so they need no files at all.
   */
  private void registerShaderTask(Project project, DirectoryProperty webRoot) {
    project.getTasks().register("copyShaders", Copy.class, task -> {
      task.setGroup(BUILD_GROUP);
      task.setDescription("Copies the game's WGSL shaders into the web assets so they preload.");
      Configuration runtimeClasspath = project.getConfigurations().findByName("runtimeClasspath");
      if (runtimeClasspath != null) {
        // The shaders live on the runtime classpath, either as loose resource directories (the game's own
        // resources and project dependencies) or inside dependency jars, so both cases are expanded here.
        task.dependsOn(runtimeClasspath);
        task.from(project.provider(() -> runtimeClasspath.getFiles().stream()
            .map(file -> file.isDirectory() ? file : project.zipTree(file))
            .collect(Collectors.toList())));
      }
      // The module's own resources are not part of its resolved runtime classpath, so add them separately.
      project.getPlugins().withType(JavaPlugin.class, javaPlugin -> {
        SourceSet main =
            project.getExtensions().getByType(SourceSetContainer.class).getByName(SourceSet.MAIN_SOURCE_SET_NAME);
        task.dependsOn(project.getTasks().named(main.getProcessResourcesTaskName()));
        task.from(project.provider(() -> main.getOutput().getResourcesDir()));
      });
      task.include("shaders/**/*.wgsl");
      task.into(webRoot.dir("assets"));
    });
  }

  /**
   * Registers the framework resource copy task. Certain framework JARs on the runtime classpath
   * contain resources that the core runtime reads at startup through the classpath file root. On
   * web, the classpath root maps to the published {@code assets/} folder, so those resources must be
   * present there before the game runs. This task copies any path matching
   * {@code org/flixelgdx/bitmap/**} (the packaged bitmap font atlas and descriptor) from every
   * source on the runtime classpath into the web assets tree, following the same pattern used by
   * {@code copyShaders} for the game's WGSL shaders.
   */
  private void registerFrameworkResourcesTask(Project project, DirectoryProperty webRoot) {
    project.getTasks().register("copyFrameworkResources", Copy.class, task -> {
      task.setGroup(BUILD_GROUP);
      task.setDescription(
          "Copies packaged framework classpath resources (e.g. the bitmap font) into the web assets.");
      Configuration runtimeClasspath = project.getConfigurations().findByName("runtimeClasspath");
      if (runtimeClasspath != null) {
        task.dependsOn(runtimeClasspath);
        task.from(project.provider(() -> runtimeClasspath.getFiles().stream()
            .map(file -> file.isDirectory() ? file : project.zipTree(file))
            .collect(Collectors.toList())));
      }
      task.include("org/flixelgdx/bitmap/**");
      task.into(webRoot.dir("assets"));
    });
  }

  /**
   * Registers the asset manifest generator. It walks the copied assets and writes an
   * {@code assets/assets.txt} listing every file, which the web backend reads at startup to preload
   * everything before the game runs.
   */
  private void registerManifestTask(Project project, DirectoryProperty webRoot) {
    project.getTasks().register("generateAssetManifest", task -> {
      task.setGroup(BUILD_GROUP);
      task.setDescription("Writes assets/assets.txt listing every bundled asset for the web preloader.");
      task.dependsOn(project.getTasks().named("copyAssets"), project.getTasks().named("copyShaders"),
          project.getTasks().named("copyFrameworkResources"));
      task.doLast(t -> writeAssetManifest(new File(webRoot.get().getAsFile(), "assets")));
    });
  }

  /**
   * Writes {@code assets.txt} into the assets directory, one relative asset path per line. The file
   * is always written (empty when there are no assets) so the backend can rely on its presence.
   *
   * @param assetsDir The output assets directory to scan.
   */
  private void writeAssetManifest(File assetsDir) {
    assetsDir.mkdirs();
    Path root = assetsDir.toPath();
    List<String> paths = new ArrayList<>();
    try (Stream<Path> files = Files.walk(root)) {
      files.filter(Files::isRegularFile).forEach(file -> {
        String rel = root.relativize(file).toString().replace('\\', '/');
        if (!rel.equals("assets.txt")) {
          paths.add(rel);
        }
      });
    } catch (IOException e) {
      throw new RuntimeException("FlixelGDX: failed to scan assets for the manifest.", e);
    }
    Collections.sort(paths);
    try {
      Files.writeString(new File(assetsDir, "assets.txt").toPath(),
          paths.isEmpty() ? "" : String.join("\n", paths) + "\n", StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new RuntimeException("FlixelGDX: failed to write assets.txt.", e);
    }
  }

  /** Registers the {@code index.html} generator, which writes the page with its tags still unresolved. */
  private void registerIndexTask(Project project, Html5Extension ext, DirectoryProperty webRoot) {
    project.getTasks().register("generateIndexHtml", task -> {
      task.setGroup(BUILD_GROUP);
      task.setDescription("Writes index.html into the output directory, booting the WebAssembly or JavaScript bundle.");
      task.onlyIf(t -> {
        // A configured custom file must always be deployed, even when auto-generation is off.
        if (ext.getIndexHtml().isPresent() && ext.getIndexHtml().getAsFile().get().exists()) {
          return true;
        }
        if (!ext.getGenerateDefaultIndexHtml().get()) {
          return false;
        }
        // Skip when the webapp source directory already contains an index.html (copyWebApp handles it).
        return !new File(ext.getWebappDir().get().getAsFile(), "index.html").exists();
      });
      task.doLast(t -> writeIndexHtml(ext, webRoot.get().getAsFile()));
    });
  }

  /**
   * Registers the {@code injectHtmlTags} task, which always runs last. It resolves the
   * {@code {{...}}} tags in whatever {@code index.html} ended up in the output (the built-in
   * template, one from the webapp directory, or a custom file), so every source is treated alike.
   */
  private void registerInjectTask(Project project, Html5Extension ext, DirectoryProperty webRoot,
      AtomicReference<WebBundle> bundle) {
    project.getTasks().register("injectHtmlTags", task -> {
      task.setGroup(BUILD_GROUP);
      task.setDescription("Replaces {{...}} tags in the output index.html with their resolved values.");
      task.onlyIf(t -> ext.getInjectHtmlTags().get());
      task.doLast(t -> injectHtmlTags(project, ext, webRoot.get().getAsFile(), bundle.get()));
    });
  }

  /**
   * Writes {@code index.html}, either copying a developer-supplied file or writing the built-in
   * template as-is. Tag substitution happens afterwards in {@code injectHtmlTags}.
   */
  private void writeIndexHtml(Html5Extension ext, File outputDir) {
    outputDir.mkdirs();
    File target = new File(outputDir, "index.html");

    if (ext.getIndexHtml().isPresent()) {
      File custom = ext.getIndexHtml().getAsFile().get();
      if (custom.exists()) {
        try {
          Files.copy(custom.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
          throw new RuntimeException("FlixelGDX: failed to copy custom index.html.", e);
        }
        return;
      }
    }

    copyLoadingAssets(outputDir);
    copyResource(DEFAULT_INDEX_TEMPLATE, target);
  }

  /**
   * Replaces every known {@code {{...}}} tag found in the output {@code index.html}. Unknown tags are
   * left untouched, and the favicon is only copied when the page actually uses its tag.
   */
  private void injectHtmlTags(Project project, Html5Extension ext, File outputDir, WebBundle bundle) {
    File file = new File(outputDir, "index.html");
    if (!file.exists()) {
      return;
    }

    try {
      String html = Files.readString(file.toPath(), StandardCharsets.UTF_8);
      if (!html.contains("{{")) {
        return;
      }
      if (html.contains("{{FAVICON}}")) {
        html = html.replace("{{FAVICON}}", copyFavicon(project, ext, outputDir));
      }
      if (html.contains("{{NATIVE_SCRIPTS}}")) {
        html = html.replace("{{NATIVE_SCRIPTS}}", buildNativeScriptTags(outputDir));
      }
      html = html
          .replace("{{TITLE}}", ext.getTitle().get())
          .replace("{{CANVAS_ID}}", ext.getCanvasId().get())
          .replace("{{MODE_DEFAULT}}", resolveModeDefault(ext))
          .replace("{{WASM_ENABLED}}", Boolean.toString(bundle.wasmEnabled()))
          .replace("{{JS_BUNDLE}}", bundle.jsBundle())
          .replace("{{WASM_BUNDLE}}", bundle.wasmBundle())
          .replace("{{WASM_RUNTIME}}", bundle.wasmRuntime());
      Files.writeString(file.toPath(), html, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new RuntimeException("FlixelGDX: failed to inject tags into index.html.", e);
    }
  }

  /**
   * Scans the {@code native/} output directory for JavaScript files extracted by
   * {@code extractNativeScripts} and returns the corresponding {@code <script>} tags ready to
   * embed in the {@code <head>} of the generated page. Each tag references the file at
   * {@code native/<filename>}.
   *
   * <p>Tags are ordered alphabetically by file name so the output is deterministic across builds.
   * When no native scripts are present the method returns an empty string so the template
   * placeholder is replaced cleanly with no whitespace.
   *
   * @param outputDir The web root that contains (or will contain) the {@code native/} directory.
   * @return Zero or more {@code <script>} tags separated by newlines, with no trailing newline.
   */
  private static String buildNativeScriptTags(File outputDir) {
    File nativeDir = new File(outputDir, "native");
    if (!nativeDir.exists()) {
      return "";
    }
    File[] jsFiles = nativeDir.listFiles((dir, name) -> name.endsWith(".js"));
    if (jsFiles == null || jsFiles.length == 0) {
      return "";
    }
    Arrays.sort(jsFiles, Comparator.comparing(File::getName));
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < jsFiles.length; i++) {
      if (i > 0) {
        sb.append('\n');
      }
      sb.append("  <script src=\"native/").append(jsFiles[i].getName()).append("\"></script>");
    }
    return sb.toString();
  }

  /**
   * Copies the loading screen's font and logo into a {@code flixelgdx-loading} directory beside the
   * generated {@code index.html}, so the overlay shown while the game downloads can display the
   * FlixelGDX logo and render its progress text in the bundled VCR font before any game code runs.
   *
   * @param outputDir The web root the {@code index.html} is written into.
   */
  private void copyLoadingAssets(File outputDir) {
    File dir = new File(outputDir, LOADING_DIR);
    dir.mkdirs();
    copyResource(FONT_RESOURCE, new File(dir, "vcr.ttf"));
    copyResource(LOGO_RESOURCE, new File(dir, "flixel-logo.png"));
  }

  /** Copies a plugin classpath resource to a target file, replacing any existing one. */
  private void copyResource(String resource, File target) {
    try (InputStream in = Html5Plugin.class.getResourceAsStream(resource)) {
      if (in == null) {
        throw new IOException("bundled plugin resource not found: " + resource);
      }
      Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      throw new RuntimeException("FlixelGDX: failed to copy loading resource " + resource + ".", e);
    }
  }

  /** Copies a configured favicon into the output and returns the {@code <link>} tag, or an empty string. */
  private String copyFavicon(Project project, Html5Extension ext, File outputDir) {
    if (!ext.getFavicon().isPresent()) {
      return "";
    }
    File favicon = ext.getFavicon().getAsFile().get();
    if (!favicon.exists()) {
      return "";
    }
    try {
      Files.copy(favicon.toPath(), new File(outputDir, favicon.getName()).toPath(),
          StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      project.getLogger().warn("[FlixelGDX] Could not copy favicon: {}", e.getMessage());
    }
    return "  <link rel=\"icon\" href=\"" + favicon.getName() + "\">";
  }

  /** Resolves the baked-in runtime mode default as a JavaScript literal ({@code 'debug'} or {@code null}). */
  private static String resolveModeDefault(Html5Extension ext) {
    if (!ext.getMode().isPresent()) {
      return "null";
    }
    return switch (ext.getMode().get()) {
      case DEBUG -> "'debug'";
      case TEST -> "'test'";
      case RELEASE -> "'release'";
    };
  }

  /**
   * Registers the {@code package} task, which zips the entire web output into a distributable
   * archive under {@code <rootProject>/dist/}. Running {@code ./gradlew :web:package} after a build
   * produces {@code dist/<projectName>-web.zip}, ready to upload to a web host.
   */
  private void registerPackageTask(Project project, DirectoryProperty webRoot) {
    project.getTasks().register("package", Zip.class, task -> {
      task.setGroup(APPLICATION_GROUP);
      task.setDescription("Packages the web output into a zip archive in the dist/ directory at the project root.");
      task.from(webRoot);
      task.getArchiveBaseName().convention(project.getRootProject().getName());
      task.getArchiveClassifier().convention("html5");
      task.getArchiveVersion().convention(project.provider(() -> {
        Object version = project.getVersion();
        String v = version != null ? version.toString() : "";
        return v.equals("unspecified") ? "" : v;
      }));
      task.getDestinationDirectory().convention(
          project.getRootProject().getLayout().getProjectDirectory().dir("dist"));
    });
  }

  /** Registers the {@code run} and {@code debug} tasks. */
  private void registerRunTask(Project project, Html5Extension ext, DirectoryProperty webRoot) {
    project.getTasks().register("run", task -> {
      task.setGroup(APPLICATION_GROUP);
      task.setDescription("Builds the web app and starts a local HTTP dev server. Press Ctrl+C to stop.");
      task.doLast(t -> serve(project, webRoot.get().getAsFile(), ext.getDevServerPort().get(), false));
    });
    project.getTasks().register("debug", task -> {
      task.setGroup(APPLICATION_GROUP);
      task.setDescription(
          "Builds the web app and starts a local HTTP dev server in debug mode (?flixel.mode=debug). "
              + "Press Ctrl+C to stop.");
      task.doLast(t -> serve(project, webRoot.get().getAsFile(), ext.getDevServerPort().get(), true));
    });
  }

  /** Starts the embedded HTTP dev server and blocks until the build is interrupted. */
  private void serve(Project project, File webRoot, int port, boolean debug) {
    HttpServer server;
    try {
      server = HttpServer.create(new InetSocketAddress(port), 0);
    } catch (IOException e) {
      throw new RuntimeException("[FlixelGDX] Could not start dev server on port " + port + ": " + e.getMessage(), e);
    }

    Map<String, String> mimeTypes = Map.ofEntries(
        Map.entry("html", "text/html; charset=utf-8"),
        Map.entry("js", "application/javascript"),
        Map.entry("map", "application/json"),
        Map.entry("json", "application/json"),
        Map.entry("css", "text/css"),
        Map.entry("png", "image/png"),
        Map.entry("jpg", "image/jpeg"),
        Map.entry("jpeg", "image/jpeg"),
        Map.entry("gif", "image/gif"),
        Map.entry("txt", "text/plain"),
        Map.entry("ttf", "font/ttf"),
        Map.entry("wasm", "application/wasm"),
        Map.entry("mp4", "video/mp4"),
        Map.entry("m4v", "video/mp4"),
        Map.entry("webm", "video/webm"),
        Map.entry("mov", "video/quicktime"),
        Map.entry("ogv", "video/ogg"),
        Map.entry("mkv", "video/x-matroska"),
        Map.entry("mp3", "audio/mpeg"),
        Map.entry("ogg", "audio/ogg"),
        Map.entry("wav", "audio/wav"),
        Map.entry("m4a", "audio/mp4"));

    server.createContext("/", (HttpExchange exchange) -> {
      String urlPath = exchange.getRequestURI().getPath();
      if (urlPath.equals("/") || urlPath.isEmpty()) {
        urlPath = "/index.html";
      }
      boolean head = "HEAD".equalsIgnoreCase(exchange.getRequestMethod());
      File file = new File(webRoot, urlPath);
      if (!file.exists() || file.isDirectory()) {
        byte[] body = ("404 Not Found: " + urlPath).getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(404, head ? -1 : body.length);
        if (!head) {
          try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
          }
        }
        exchange.close();
        return;
      }
      String suffix = "";
      int dot = file.getName().lastIndexOf('.');
      if (dot >= 0) {
        suffix = file.getName().substring(dot + 1).toLowerCase();
      }
      long total = file.length();
      Headers headers = exchange.getResponseHeaders();
      headers.set("Content-Type", mimeTypes.getOrDefault(suffix, "application/octet-stream"));
      headers.set("Accept-Ranges", "bytes");

      long[] range = RangeParser.parse(exchange.getRequestHeaders().getFirst("Range"), total);
      if (range != null && range.length == 0) {
        headers.set("Content-Range", "bytes */" + total);
        exchange.sendResponseHeaders(416, -1);
        exchange.close();
        return;
      }
      long start = 0;
      long length = total;
      int status = 200;
      if (range != null) {
        start = range[0];
        length = range[1] - range[0] + 1;
        status = 206;
        headers.set("Content-Range", "bytes " + range[0] + "-" + range[1] + "/" + total);
      }
      if (head || length == 0) {
        headers.set("Content-Length", Long.toString(length));
        exchange.sendResponseHeaders(status, -1);
        exchange.close();
        return;
      }
      exchange.sendResponseHeaders(status, length);
      try (OutputStream out = exchange.getResponseBody();
          RandomAccessFile raf = new RandomAccessFile(file, "r")) {
        raf.seek(start);
        byte[] buf = new byte[64 * 1024];
        long remaining = length;
        while (remaining > 0) {
          int n = raf.read(buf, 0, (int) Math.min(buf.length, remaining));
          if (n < 0) {
            break;
          }
          out.write(buf, 0, n);
          remaining -= n;
        }
      } catch (IOException ignored) {
        // The browser commonly aborts range streams when it seeks; that is not an error.
      }
    });

    server.setExecutor(null);
    server.start();

    String url = "http://localhost:" + port + (debug ? "?flixel.mode=debug" : "");
    Logger logger = project.getLogger();
    logger.quiet("");
    logger.quiet("[FlixelGDX] Dev server running at " + url);
    logger.quiet("[FlixelGDX] Serving: " + webRoot.getAbsolutePath());
    logger.quiet("[FlixelGDX] Press Ctrl+C to stop.");
    logger.quiet("");

    openBrowser(logger, url);

    try {
      Thread.currentThread().join();
    } catch (InterruptedException e) {
      server.stop(0);
      Thread.currentThread().interrupt();
    }
  }

  /** Attempts to open the default browser at the dev server URL, printing the URL if that fails. */
  private static void openBrowser(Logger logger, String url) {
    String os = System.getProperty("os.name", "").toLowerCase();
    try {
      if (os.contains("linux")) {
        Runtime.getRuntime().exec(new String[] { "xdg-open", url });
      } else if (os.contains("mac")) {
        Runtime.getRuntime().exec(new String[] { "open", url });
      } else {
        Desktop desktop = Desktop.getDesktop();
        if (desktop.isSupported(Desktop.Action.BROWSE)) {
          desktop.browse(new URI(url));
        }
      }
    } catch (Exception ignored) {
      logger.quiet("Please navigate to " + url + " in your browser; it could not be opened automatically.");
    }
  }

  /**
   * Resolves the TeaVM output directory and bundle names, then wires the helper tasks as
   * dependencies of the TeaVM build tasks so a web build always produces a complete app.
   */
  private void wireTeaVm(Project project, DirectoryProperty webRoot, AtomicReference<WebBundle> bundle) {
    TeaVMExtension teavm = project.getExtensions().findByType(TeaVMExtension.class);
    if (teavm == null) {
      project.getLogger().warn(
          "[FlixelGDX] org.teavm extension not found. Apply org.teavm before this plugin so the web root and "
              + "build tasks can be resolved.");
      return;
    }

    boolean jsEnabled = teavm.getJs().getAddedToWebApp().getOrElse(false);
    boolean wasmEnabled = teavm.getWasmGC().getAddedToWebApp().getOrElse(false);

    // Always enable debug information so exception stack traces resolve to real Java class names,
    // method names, and line numbers at runtime instead of empty frames. Without this flag TeaVM
    // strips the per-method line-number tables: the JavaScript target inlines them into the bundle,
    // and the WebAssembly GC target emits them into the companion .teadbg file its deobfuscator
    // reads. The extra files are only fetched in debug mode, so release users never download them.
    // convention() is used so a developer can still override either flag explicitly.
    if (jsEnabled) {
      teavm.getJs().getDebugInformation().convention(true);
    }
    if (wasmEnabled) {
      teavm.getWasmGC().getDebugInformation().convention(true);
    }
    String jsBundle = teavm.getJs().getTargetFileName().getOrElse(DEFAULT_JS_BUNDLE);
    String wasmBundle = teavm.getWasmGC().getTargetFileName().getOrElse(DEFAULT_WASM_BUNDLE);

    // TeaVM's per-target output directory is the shared parent (build/generated/teavm) and it writes
    // each bundle into a target subdirectory beneath it (js/, wasm-gc/). The web root is therefore
    // that shared parent, and the bundle references carry the subdirectory prefix so the page loads
    // them from the right place.
    webRoot.set(jsEnabled ? teavm.getJs().getOutputDir() : teavm.getWasmGC().getOutputDir());
    bundle.set(new WebBundle(jsEnabled, wasmEnabled, JS_DIR + jsBundle, WASM_DIR + wasmBundle,
        WASM_DIR + deriveWasmRuntime(wasmBundle)));

    wireBuildTask(project, "generateJavaScript");
    wireBuildTask(project, "generateWasmGC");

    // TeaVM emits the WebAssembly bundle from generateWasmGC but copies its JavaScript loader runtime
    // (teavm.wasm-runtime.js, the classic TeaVM.wasmGC.load bootstrap the generated page uses) from a
    // separate copyWasmGCRuntime task. Without wiring it in, a WebAssembly-enabled build ships the
    // .wasm but not its loader, so the page falls back to JavaScript. Tie the two together so enabling
    // the WebAssembly target is all a developer has to do.
    if (wasmEnabled) {
      Task generateWasm = project.getTasks().findByName("generateWasmGC");
      Task copyRuntime = project.getTasks().findByName("copyWasmGCRuntime");
      if (generateWasm != null && copyRuntime != null) {
        generateWasm.finalizedBy(copyRuntime);
        // copyWebApp lands last (see wireBuildTask()), after the runtime copy as well.
        Task copyWebApp = project.getTasks().findByName("copyWebApp");
        if (copyWebApp != null) {
          copyWebApp.mustRunAfter(copyRuntime);
        }
        Task inject = project.getTasks().findByName("injectHtmlTags");
        if (inject != null) {
          inject.mustRunAfter(copyRuntime);
        }
      }
    }

    // Make run, debug, and package wait for every task that writes into the web root. Without
    // this, package fails Gradle's validation because it reads copyWebApp's output with no declared
    // dependency on it, and run or debug could start serving before index.html is written.
    for (String reader : WEB_ROOT_READERS) {
      for (String writer : WEB_ROOT_TASKS) {
        dependOn(project, reader, writer);
      }
    }
  }

  /**
   * Wires the copy tasks and index generation around a TeaVM build task, if that task exists (a
   * target the user did not enable will not have registered its task).
   */
  private void wireBuildTask(Project project, String taskName) {
    Task build = project.getTasks().findByName(taskName);
    if (build == null) {
      return;
    }
    TaskContainer tasks = project.getTasks();
    build.dependsOn(tasks.named("copyAssets"),
        tasks.named("copyShaders"),
        tasks.named("generateAssetManifest"),
        tasks.named("extractNativeScripts"));
    Task index = tasks.findByName("generateIndexHtml");
    Task copyWebApp = tasks.findByName("copyWebApp");
    Task inject = tasks.findByName("injectHtmlTags");
    // run, debug, and package also depend on these two directly (see wireTeaVm()). The explicit
    // mustRunAfter pins them after the build either way, instead of relying on the finalizer
    // relationship alone for that order.
    if (index != null) {
      build.finalizedBy(index);
      index.mustRunAfter(build);
    }
    // copyWebApp finalizes the build so user-supplied web resources (including a custom index.html)
    // always land last, overriding anything the earlier tasks generated.
    if (copyWebApp != null) {
      build.finalizedBy(copyWebApp);
      copyWebApp.mustRunAfter(build);
      if (index != null) {
        copyWebApp.mustRunAfter(index);
      }
    }
    // Tag injection is the very last step, so it also covers an index.html that copyWebApp just
    // dropped into the output.
    if (inject != null) {
      build.finalizedBy(inject);
      inject.mustRunAfter(build);
      if (index != null) {
        inject.mustRunAfter(index);
      }
      if (copyWebApp != null) {
        inject.mustRunAfter(copyWebApp);
      }
      inject.mustRunAfter(tasks.named("extractNativeScripts"));
    }
  }

  /**
   * Registers the {@code extractNativeScripts} task.
   *
   * <p>Any JAR on the runtime classpath that contains files under {@code META-INF/wasm/} is
   * treated as a source of native web scripts. The framework's own JAR ships the Emscripten
   * JavaScript glue ({@code stb_truetype_wasm.js}) and the compiled WebAssembly binary
   * ({@code stb_truetype_wasm.wasm}) there; game code or third-party libraries can contribute
   * additional scripts by following the same convention, and they will be picked up and injected
   * into the generated page automatically.
   *
   * <p>All matched files are flattened into the {@code native/} directory of the web output, so
   * the generated page can load them with a simple {@code native/<filename>} path. Emscripten's
   * {@code locateFile} function derives the {@code .wasm} companion path from
   * {@code document.currentScript.src}, which resolves relative to {@code native/}, so the
   * binary is fetched automatically without any additional configuration.
   */
  private void registerWasmExtractionTask(Project project, DirectoryProperty webRoot) {
    project.getTasks().register("extractNativeScripts", Sync.class, task -> {
      task.setGroup(BUILD_GROUP);
      task.setDescription(
          "Extracts JavaScript and WebAssembly scripts from META-INF/wasm/ in any runtime classpath JAR "
              + "into the native/ web output directory.");

      Configuration runtimeClasspath = project.getConfigurations().findByName("runtimeClasspath");
      if (runtimeClasspath != null) {
        task.dependsOn(runtimeClasspath);
        task.from(project.provider(() -> runtimeClasspath.getFiles().stream()
            .filter(file -> !file.isDirectory())
            .map(project::zipTree)
            .collect(Collectors.toList())));
      }

      task.include("META-INF/wasm/**");
      task.into(webRoot.dir("native"));

      // Flatten the META-INF/wasm/ directory structure so every file sits directly in native/.
      task.eachFile(details -> details.setPath(details.getName()));
      task.setIncludeEmptyDirs(false);
    });
  }

  /** Adds a dependency from one task to another when both exist. */
  private void dependOn(Project project, String taskName, String dependencyName) {
    Task task = project.getTasks().findByName(taskName);
    Task dependency = project.getTasks().findByName(dependencyName);
    if (task != null && dependency != null) {
      task.dependsOn(dependency);
    }
  }

  /**
   * Derives the WebAssembly GC runtime loader file name from the bundle name. TeaVM emits the
   * runtime next to the bundle as {@code <name>.wasm-runtime.js}.
   *
   * @param wasmBundle The WebAssembly bundle file name (for example {@code classes.wasm}).
   * @return The runtime loader file name.
   */
  private static String deriveWasmRuntime(String wasmBundle) {
    String base = wasmBundle.endsWith(".wasm") ? wasmBundle.substring(0, wasmBundle.length() - ".wasm".length())
        : wasmBundle;
    return base + ".wasm-runtime.js";
  }

  /**
   * The resolved bundle layout the index generator needs: which targets are enabled and the file
   * names the loader should reference.
   *
   * @param jsEnabled Whether the JavaScript target is part of the web app.
   * @param wasmEnabled Whether the WebAssembly GC target is part of the web app.
   * @param jsBundle The JavaScript bundle file name.
   * @param wasmBundle The WebAssembly bundle file name.
   * @param wasmRuntime The WebAssembly runtime loader file name.
   */
  private record WebBundle(boolean jsEnabled, boolean wasmEnabled, String jsBundle, String wasmBundle,
      String wasmRuntime) {

    /** Conservative defaults used before the TeaVM extension has been resolved. */
    static final WebBundle DEFAULTS = new WebBundle(true, false, JS_DIR + DEFAULT_JS_BUNDLE,
        WASM_DIR + DEFAULT_WASM_BUNDLE, WASM_DIR + "classes.wasm-runtime.js");
  }
}
