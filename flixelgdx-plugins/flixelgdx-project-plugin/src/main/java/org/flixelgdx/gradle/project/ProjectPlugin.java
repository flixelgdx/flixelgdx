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
package org.flixelgdx.gradle.project;

import org.gradle.api.Action;
import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.Directory;
import org.gradle.api.initialization.Settings;
import org.gradle.api.logging.Logger;
import org.gradle.api.logging.Logging;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;
import org.jetbrains.annotations.Nullable;
import org.tomlj.Toml;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Settings plugin that makes a game's {@code project.toml} the single source of truth for what the game is called and
 * how it starts.
 *
 * <p>Without it, the same facts (the title, the version, the window size) get typed into several build files and the
 * game's code, and they drift apart. With it, they live in one file next to {@code settings.gradle.kts}, which can be
 * written by hand or by tools:
 *
 * <pre>{@code
 * platforms = ["desktop", "html5", "android"]
 *
 * [app]
 * title    = "My Game"
 * package  = "com.example.mygame"
 * company  = "My Studio"
 * version  = "0.1.0"
 * language = "java"
 *
 * [window]
 * width  = 640
 * height = 360
 * }</pre>
 *
 * <h2>Usage</h2>
 *
 * <pre>{@code
 * // settings.gradle.kts
 * plugins {
 *   id("org.flixelgdx.project") version "<flixel-version>"
 * }
 * }</pre>
 *
 * <p>The plugin then:
 *
 * <ul>
 *   <li>Includes {@code core} and every listed platform module. {@code android} is only included when an Android SDK
 *       is found, otherwise a warning explains how to install or point to one.</li>
 *   <li>Sets {@code group} to the package and {@code version} to the version on every project, and adds the
 *       {@link ProjectExtension} as {@code game}.</li>
 *   <li>Applies a profile's overrides when one is selected with {@value #PROFILE_PROPERTY}, see
 *       {@link ProjectToml}.</li>
 *   <li>Adds tasks per profile to each platform module, such as {@code :desktop:demo} to start the game and
 *       {@code :desktop:demoPackage} to package it with that profile, see {@link ProfileTasks}.</li>
 *   <li>Adds a {@code bumpBuild} task to the root project, see {@link BumpBuildTask}.</li>
 *   <li>Adds a {@code doctor} task to the root project, see {@link DoctorTask}. When it is the only task requested, a
 *       broken {@code project.toml} is shown in its report instead of failing the build first.</li>
 *   <li>Generates a {@code Project} class for the {@code core} module, see {@link GenerateProjectClassTask}. It is
 *       also written when an IDE reloads the Gradle project, so it resolves without a build first.</li>
 *   <li>Makes the defaults of the {@code org.flixelgdx.html5} (page title) and {@code org.flixelgdx.packagr}
 *       (application name and version) plugins follow the file, by publishing the values as the project properties
 *       {@value #TITLE_PROPERTY} and {@value #VERSION_PROPERTY}. Those plugins read plain properties, so they need no
 *       dependency on this one.</li>
 * </ul>
 *
 * @see ProjectToml
 */
public class ProjectPlugin implements Plugin<Settings> {

  /** The name of the file, which sits in the same folder as the settings file. */
  public static final String FILE_NAME = "project.toml";

  /** The name of the task that generates the {@code Project} class. */
  public static final String TASK_NAME = "generateProjectClass";

  /**
   * The Gradle property that selects a profile, such as {@code -Pflixel.profile=dev} or {@code flixel.profile=dev} in
   * {@code gradle.properties}.
   */
  public static final String PROFILE_PROPERTY = "flixel.profile";

  /** The project property that holds the title, read by other FlixelGDX plugins for their defaults. */
  public static final String TITLE_PROPERTY = "flixel.project.title";

  /** The project property that holds the version, read by other FlixelGDX plugins for their defaults. */
  public static final String VERSION_PROPERTY = "flixel.project.version";

  /** The name of the module every game has, which holds the game's shared code and its {@code Project} class. */
  static final String CORE = "core";

  private static final Logger LOGGER = Logging.getLogger(ProjectPlugin.class);

  @Override
  public void apply(Settings settings) {
    File dir = settings.getSettingsDir();
    File file = new File(dir, FILE_NAME);
    // When only the doctor runs, a broken file is reported by it instead of failing the build before it can start.
    boolean lenient = isDoctorOnly(settings);
    // Read through the providers, so a configuration cache entry is dropped when the file changes.
    String text = settings.getProviders().fileContents(settings.getLayout().getSettingsDirectory().file(FILE_NAME))
        .getAsText().getOrNull();
    // Also read through the providers, so switching profiles drops a configuration cache entry too.
    String property = settings.getProviders().gradleProperty(PROFILE_PROPERTY).getOrElse("").strip();
    PlatformRegistry registry = PlatformRegistry.builtIn(androidSdk(settings, dir));
    ProjectModel model = null;
    String problem = null;
    List<String> profiles = List.of();
    try {
      if (text == null) {
        throw new GradleException("Could not find " + FILE_NAME + ". It is expected next to the settings file, at "
            + file.getAbsolutePath() + ".");
      }
      profiles = ProjectToml.profileNames(Toml.parse(text));
      model = ProjectToml.parse(text, selectProfile(settings, profiles, property), registry);
    } catch (GradleException e) {
      if (!lenient) {
        throw e;
      }
      problem = e.getMessage();
    }

    List<String> modules = new ArrayList<>();
    List<String> checks = new ArrayList<>();
    List<String> notes = new ArrayList<>();
    if (model != null) {
      includeModules(settings, model, dir, registry, lenient, modules, checks, notes);
      if (!lenient) {
        ProfileTasks.checkModules(settings.getGradle().getStartParameter().getTaskNames(), model.profile(),
            model.platforms(), registry);
      }
    }

    ProjectExtension info = model == null ? null : new ProjectExtension(model);
    ProjectDoctor.Facts facts = new ProjectDoctor.Facts(dir, text, model, problem, List.copyOf(modules),
        List.copyOf(checks), List.copyOf(notes), registry);
    List<String> profileNames = profiles;
    settings.getGradle().beforeProject(project -> configure(project, info, file, facts, profileNames, registry));
  }

  /**
   * Picks the profile for this run: the one a profile task such as {@code demo} asks for, else the
   * {@value #PROFILE_PROPERTY} property.
   */
  private static String selectProfile(Settings settings, List<String> profiles, String property) {
    String requested = ProfileTasks.requested(settings.getGradle().getStartParameter().getTaskNames(), profiles);
    if (requested == null) {
      return property;
    }
    if (!property.isEmpty() && !property.equals(requested)) {
      throw new GradleException("The requested tasks need the '" + requested + "' profile, but -P" + PROFILE_PROPERTY
          + " selects '" + property + "'. One Gradle run can only use one profile, so drop one of them.");
    }
    return requested;
  }

  private static boolean isDoctorOnly(Settings settings) {
    List<String> tasks = settings.getGradle().getStartParameter().getTaskNames();
    if (tasks.isEmpty()) {
      return false;
    }
    for (String task : tasks) {
      if (!task.equals(DoctorTask.NAME) && !task.equals(":" + DoctorTask.NAME)) {
        return false;
      }
    }
    return true;
  }

  private static void includeModules(Settings settings, ProjectModel model, File dir,
      PlatformRegistry registry, boolean lenient, List<String> modules, List<String> checks, List<String> notes) {
    List<String> wanted = new ArrayList<>();
    wanted.add(CORE);
    wanted.addAll(model.platforms());
    for (String module : wanted) {
      PlatformDefinition platform = registry.find(module);
      if (platform != null && !meetsRequirements(platform, checks)) {
        continue;
      }
      if (!new File(dir, module).isDirectory()) {
        String message = "The module '" + module + "' is needed by " + FILE_NAME + ", but its folder "
            + new File(dir, module).getAbsolutePath() + " does not exist. Create the folder or remove it from "
            + "platforms.";
        if (!lenient) {
          throw new GradleException(message);
        }
        notes.add("[!!] " + message);
        continue;
      }
      settings.include(module);
      modules.add(module);
    }
  }

  /**
   * Checks what a listed platform needs, and warns about everything that is missing.
   *
   * @param platform The listed platform.
   * @param checks Gets one line for the {@code doctor} report per requirement.
   * @return Whether the platform's module can be included.
   */
  private static boolean meetsRequirements(PlatformDefinition platform, List<String> checks) {
    boolean met = true;
    for (PlatformRequirement requirement : platform.requirements()) {
      if (requirement.check().getAsBoolean()) {
        checks.add("[ok] " + requirement.passed());
        continue;
      }
      LOGGER.warn("The '{}' platform is listed in {}, but {}, so the {} module is not included. {}", platform.id(),
          FILE_NAME, requirement.reason(), platform.id(), requirement.help());
      checks.add("[!!] " + requirement.failed());
      met = false;
    }
    return met;
  }

  /** Finds the Android SDK folder, or returns {@code null} when there is none. */
  @Nullable
  private static String androidSdk(Settings settings, File dir) {
    String local = settings.getProviders()
        .fileContents(settings.getLayout().getSettingsDirectory().file("local.properties"))
        .getAsText().getOrNull();
    if (local != null) {
      Properties properties = new Properties();
      try {
        properties.load(new StringReader(local));
      } catch (IOException e) {
        throw new GradleException("Could not read local.properties in " + dir + ".", e);
      }
      String path = properties.getProperty("sdk.dir");
      if (isDirectory(path)) {
        return path.trim();
      }
    }
    for (String name : List.of("ANDROID_HOME", "ANDROID_SDK_ROOT")) {
      String path = settings.getProviders().environmentVariable(name).getOrNull();
      if (isDirectory(path)) {
        return path.trim();
      }
    }
    return null;
  }

  private static boolean isDirectory(String path) {
    return path != null && !path.isBlank() && new File(path.trim()).isDirectory();
  }

  private static void configure(Project project, @Nullable ProjectExtension info, File file,
      ProjectDoctor.Facts facts, List<String> profiles, PlatformRegistry registry) {
    if (project == project.getRootProject()) {
      // Registered after the build script ran, so a game that already has a task with this name keeps its own.
      // The report itself is built when the task runs, once every module (and its Java toolchain) is configured.
      project.afterEvaluate(p -> registerIfFree(p, DoctorTask.NAME, DoctorTask.class, task -> {
        task.setGroup("help");
        task.setDescription("Checks the project and this computer for common setup problems.");
        task.getReport().set(p.provider(() -> ProjectDoctor.report(facts, p)));
      }));
    }
    if (info == null) {
      // Only the doctor runs, and it reports why the file could not be read.
      return;
    }
    ProjectModel model = info.getModel();
    if (!profiles.isEmpty()) {
      // Once every module is configured, so the tasks of other plugins (such as Android's installDebug) exist.
      project.getGradle().projectsEvaluated(
          gradle -> ProfileTasks.register(project, profiles, model.profile(), model.mode(), registry));
    }
    project.setGroup(model.packageName());
    project.setVersion(model.version());
    project.getExtensions().add(ProjectExtension.class, ProjectExtension.NAME, info);
    project.getExtensions().getExtraProperties().set(TITLE_PROPERTY, model.title());
    project.getExtensions().getExtraProperties().set(VERSION_PROPERTY, model.version());

    if (project.getPath().equals(":" + CORE)) {
      project.getPlugins().withId("java", plugin -> registerCodegen(project, info, file));
    }
    if (project == project.getRootProject()) {
      // Registered after the build script ran, so a game that already has a task with this name keeps its own.
      project.afterEvaluate(p -> registerIfFree(p, BumpBuildTask.NAME, BumpBuildTask.class, task -> {
        task.setGroup("build");
        task.setDescription("Adds one to app.build in project.toml and raises app.version to match.");
        task.getProjectFile().set(file);
      }));
    }
  }

  private static <T extends Task> void registerIfFree(Project project, String name, Class<T> type, Action<T> setup) {
    if (project.getTasks().getNames().contains(name)) {
      LOGGER.info("The project already has a task named '{}', so the FlixelGDX one is not added.", name);
      return;
    }
    project.getTasks().register(name, type, setup);
  }

  private static void registerCodegen(Project project, ProjectExtension info, File file) {
    TaskProvider<GenerateProjectClassTask> generate =
        project.getTasks().register(TASK_NAME, GenerateProjectClassTask.class, task -> {
          task.setGroup("build");
          task.setDescription("Generates the Project class from project.toml.");
          task.getProjectFile().set(file);
          task.getProfile().set(info.getProfile());
          task.getOutputDir().convention(
              project.getLayout().getBuildDirectory().dir(GenerateProjectClassTask.OUTPUT_DIR));
        });

    // Registering the output as a source folder (instead of a plain path) makes everything that reads the sources run
    // the task first. The Kotlin plugin compiles the Java source folders too, and the explicit dependency below keeps
    // compileKotlin ordered after the task even if a version reads the folder without that link.
    SourceSetContainer sourceSets = project.getExtensions().getByType(SourceSetContainer.class);
    Provider<Directory> out = generate.flatMap(GenerateProjectClassTask::getOutputDir);
    sourceSets.getByName("main").getJava().srcDir(out);

    project.getTasks().matching(t -> t.getName().equals("compileKotlin")).configureEach(t -> t.dependsOn(generate));

    // The idea and eclipse plugins write IDE project files from the sources, so the class should exist by then.
    project.getTasks().matching(t -> t.getName().equals("ideaModule") || t.getName().equals("eclipseClasspath"))
        .configureEach(t -> t.dependsOn(generate));

    if (isIdeReload(project)) {
      project.afterEvaluate(p -> generateNow(p, file, generate));
    }
  }

  /**
   * Tells whether Gradle is only loading the project for an IDE, without running any task.
   *
   * <p>IntelliJ IDEA (and Android Studio) set {@code idea.sync.active} while they sync. Other IDEs, such as Eclipse
   * and VS Code, load the project through the Gradle tooling API without naming a task, which this also covers.
   */
  private static boolean isIdeReload(Project project) {
    return Boolean.parseBoolean(System.getProperty("idea.sync.active"))
        || project.getGradle().getStartParameter().getTaskNames().isEmpty();
  }

  /** Writes the project class right away, so it exists as soon as the IDE has reloaded the project. */
  private static void generateNow(Project project, File file, TaskProvider<GenerateProjectClassTask> task) {
    try {
      GenerateProjectClassTask generate = task.get();
      GenerateProjectClassTask.generate(file, generate.getOutputDir().get().getAsFile(), generate.getProfile().get());
    } catch (GradleException e) {
      // A reload should never fail because of the file. The same error fails the next build, where it belongs.
      project.getLogger().warn("Could not generate the project class: {}", e.getMessage());
    }
  }
}
