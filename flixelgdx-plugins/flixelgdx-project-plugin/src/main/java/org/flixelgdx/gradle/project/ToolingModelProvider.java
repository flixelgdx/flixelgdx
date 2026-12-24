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

import org.flixelgdx.gradle.project.model.FlixelProjectModel;
import org.flixelgdx.gradle.project.model.FlixelRegisteredModule;
import org.gradle.api.Project;
import org.gradle.tooling.provider.model.ToolingModelBuilder;
import org.gradle.tooling.provider.model.ToolingModelBuilderRegistry;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;

/**
 * Answers tools that ask Gradle for the {@link FlixelProjectModel}.
 *
 * <p>It only keeps what the settings plugin found out anyway. The model itself is put together when a tool asks, so a
 * normal build never pays for it.
 */
final class ToolingModelProvider implements ToolingModelBuilder {

  private final ProjectDoctor.Facts facts;
  private final List<String> profiles;

  /**
   * Creates a provider.
   *
   * @param facts What the settings plugin found, with a model and a registry.
   * @param profiles The profile names of the file.
   */
  ToolingModelProvider(ProjectDoctor.Facts facts, List<String> profiles) {
    this.facts = facts;
    this.profiles = profiles;
  }

  /**
   * Makes the model available to tools.
   *
   * @param root The root project. One registration covers the whole build.
   * @param facts What the settings plugin found, with a model and a registry.
   * @param profiles The profile names of the file.
   */
  static void register(Project root, ProjectDoctor.Facts facts, List<String> profiles) {
    root.getObjects().newInstance(Services.class).getRegistry().register(new ToolingModelProvider(facts, profiles));
  }

  @Override
  public boolean canBuild(String modelName) {
    return modelName.equals(FlixelProjectModel.class.getName());
  }

  @Override
  public Object buildAll(String modelName, Project project) {
    return build();
  }

  /** Puts the model together. */
  FlixelProjectModel build() {
    ModuleRegistry registry = facts.registry();
    List<FlixelRegisteredModule> modules = new ArrayList<>();
    for (ModuleDefinition definition : registry.definitions()) {
      modules.add(describe(definition));
    }
    return new ToolingModels.Game(new ToolingModels.Core(registry.core(), new File(facts.dir(), registry.core())),
        List.copyOf(modules), facts.model().profile(), List.copyOf(profiles));
  }

  private FlixelRegisteredModule describe(ModuleDefinition definition) {
    String id = definition.id();
    String runTask = null;
    List<String> packageTasks = new ArrayList<>();
    for (ModuleTask task : definition.tasks()) {
      if (task.packaging()) {
        packageTasks.add(task.task());
      } else {
        runTask = task.task();
      }
    }
    List<String> listed = definition.platform() ? facts.model().platforms() : facts.model().modules();
    return new ToolingModels.Registered(id, definition.dir(), facts.modules().skipped().get(id), runTask,
        definition.debugTask(), List.copyOf(packageTasks), definition.platform(),
        definition.platform() && BuiltInPlatforms.IDS.contains(id), listed.contains(id),
        facts.modules().included().contains(id));
  }

  /**
   * Gets the registry from Gradle, which only hands it to objects that belong to a project and not to a settings
   * plugin.
   */
  interface Services {

    /** The registry of the build. */
    @Inject
    ToolingModelBuilderRegistry getRegistry();
  }
}
