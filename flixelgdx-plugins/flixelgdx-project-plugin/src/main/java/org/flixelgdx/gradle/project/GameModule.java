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

import org.flixelgdx.gradle.project.model.FlixelRegisteredModule;
import org.gradle.api.Named;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import javax.inject.Inject;

/**
 * A platform or another module that is registered in the {@link GameSettings game block} of the settings file.
 *
 * <p>Its name is the ID {@code project.toml} lists it by, and also the name of its Gradle module, so {@code switch}
 * becomes {@code :switch}. An ID can use letters, digits, {@code _} and {@code -}.
 *
 * <p>Everything is optional. A registration without a body, such as {@code register("switch")}, is a module in the
 * folder {@code switch} next to the settings file that is always included when it is listed:
 *
 * <pre>{@code
 * register("switch") {
 *   dir = file("platforms/switch")
 *   requires("The Switch SDK was not found. Set SWITCH_SDK.") {
 *     providers.environmentVariable("SWITCH_SDK").isPresent
 *   }
 *   runTask = "deploy"
 *   debugTask = "deployDebug"
 *   packageTask = "bundleRom"
 * }
 * }</pre>
 *
 * <p>Registering a platform only teaches the build about its module. The module still needs its own launcher and a
 * FlixelGDX backend for the device.
 */
public abstract class GameModule implements Named {

  private final String name;
  private final List<ModuleRequirement> requirements = new ArrayList<>();
  private final List<ModuleTask> extraTasks = new ArrayList<>();

  /**
   * Creates a module, which Gradle does when an ID is registered.
   *
   * @param name The module's ID.
   */
  @Inject
  public GameModule(String name) {
    this.name = name;
  }

  /**
   * Adds something this computer needs before the module can be included, such as an SDK.
   *
   * <p>Think of it as the height sign at a roller coaster: whoever does not meet it skips the ride with an
   * explanation, and everyone else in the group can go on. When the condition is {@code false}, the module is left out
   * with a warning instead of failing the build, so a teammate without the SDK can still work on the rest of the game.
   *
   * <p>A module can have several requirements, and all of them have to be met. A condition is only asked when
   * {@code project.toml} lists the module. Read environment variables, properties and files through Gradle's
   * {@code providers}, so the configuration cache notices when they change.
   *
   * @param message What is missing and how to fix it, in full sentences. The warning and {@code doctor} show it.
   * @param condition Tells whether the requirement is met.
   */
  public void requires(String message, BooleanSupplier condition) {
    requirements.add(ModuleRequirement.of(name, message, condition));
  }

  /** Adds a requirement that brings its own wording for the warning and the report. */
  void require(ModuleRequirement requirement) {
    requirements.add(requirement);
  }

  /** Adds a profile task besides the ones for {@link #getRunTask()} and {@link #getPackageTask()}. */
  void addTask(ModuleTask task) {
    extraTasks.add(task);
  }

  /**
   * Lists the tasks the module gets per profile.
   *
   * @return The task that starts the game first, then the ones that package it. Empty when none is set.
   */
  List<ModuleTask> profileTasks() {
    List<ModuleTask> tasks = new ArrayList<>();
    if (getRunTask().isPresent()) {
      tasks.add(new ModuleTask(getRunTask().get(), "", false));
    }
    if (getPackageTask().isPresent()) {
      tasks.add(new ModuleTask(getPackageTask().get(), "Package", true));
    }
    tasks.addAll(extraTasks);
    return tasks;
  }

  /**
   * The module's folder, which is the one named after the ID next to the settings file by default.
   *
   * @return The folder property.
   */
  public abstract DirectoryProperty getDir();

  /**
   * The module's own task that starts it, such as {@code run}.
   *
   * <p>Each profile gets a task that runs it with that profile, such as {@code :switch:demo}. Without a value there is
   * no such task.
   *
   * @return The task name property.
   */
  public abstract Property<String> getRunTask();

  /**
   * The module's own task that starts it in debug mode, such as {@code debug}.
   *
   * <p>It is a label for tools, like a sign that says which door to use. An IDE plugin can read it from the
   * {@link FlixelRegisteredModule} and open the debugger before that task runs. Naming a task here neither creates it
   * nor adds profile tasks, because a profile picks its mode with {@code app.mode}.
   *
   * @return The task name property, which is {@code debug} for {@code desktop} and {@code html5} and otherwise empty.
   */
  public abstract Property<String> getDebugTask();

  /**
   * The module's own task that packages it, such as {@code packageAll}.
   *
   * <p>Each profile gets a task that runs it with that profile, such as {@code :switch:demoPackage}. Without a value
   * there is no such task.
   *
   * @return The task name property.
   */
  public abstract Property<String> getPackageTask();

  @Override
  public String getName() {
    return name;
  }

  List<ModuleRequirement> requirements() {
    return requirements;
  }
}
