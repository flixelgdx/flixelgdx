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

import org.gradle.api.GradleException;
import org.gradle.api.initialization.Settings;
import org.gradle.api.logging.Logger;
import org.gradle.api.logging.Logging;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Includes the core module and everything {@code project.toml} lists, as long as this computer can build it.
 *
 * <p>It only lives while the settings are set up. What it found out is handed on as a {@link Result}, which holds no
 * code from the settings file.
 */
final class ModuleIncluder {

  private static final Logger LOGGER = Logging.getLogger(ModuleIncluder.class);

  private final Settings settings;
  private final GameSettings game;
  private final ModuleRegistry registry;
  private final List<String> included = new ArrayList<>();
  private final Map<String, String> skipped = new LinkedHashMap<>();
  private final List<String> checks = new ArrayList<>();
  private final List<String> notes = new ArrayList<>();
  private final boolean lenient;

  /**
   * Creates an includer.
   *
   * @param settings The settings the modules are added to.
   * @param game The {@code game} block, which holds the conditions of each module.
   * @param registry The checked copy of the block.
   * @param lenient Whether a problem is only noted for the {@code doctor} report instead of failing the build.
   */
  ModuleIncluder(Settings settings, GameSettings game, ModuleRegistry registry, boolean lenient) {
    this.settings = settings;
    this.game = game;
    this.registry = registry;
    this.lenient = lenient;
  }

  /**
   * Includes the modules.
   *
   * @param model The values of {@code project.toml}, whose lists were already checked against the registry.
   * @param text The contents of the file, used to name the key that lists a module.
   * @return What was included and what was left out.
   * @throws GradleException if a folder is missing or a condition fails, unless problems are only noted.
   */
  Result include(ProjectModel model, String text) {
    String core = registry.core();
    add(core, new File(settings.getSettingsDir(), core),
        "Create the folder, or set core in the game block of the settings file to the module that holds the game's "
            + "code.");
    for (String id : model.platforms()) {
      includeListed(registry.find(id), ProjectToml.keyOf(text, model.profile(), "platforms"));
    }
    for (String id : model.modules()) {
      includeListed(registry.find(id), ProjectToml.keyOf(text, model.profile(), "modules"));
    }
    return new Result(List.copyOf(included), skipped, List.copyOf(checks), List.copyOf(notes));
  }

  private void includeListed(ModuleDefinition definition, String key) {
    String id = definition.id();
    if (!meetsRequirements(definition)) {
      return;
    }
    add(id, definition.dir(), "Create the folder, remove \"" + id + "\" from " + key + " in "
        + ProjectPlugin.FILE_NAME + ", or set dir for \"" + id + "\" under " + definition.group()
        + " in the game block of the settings file.");
  }

  private void add(String id, File dir, String help) {
    if (!dir.isDirectory()) {
      String message = "The module '" + id + "' is needed by " + ProjectPlugin.FILE_NAME + ", but its folder "
          + dir.getAbsolutePath() + " does not exist. " + help;
      if (!lenient) {
        throw new GradleException(message);
      }
      notes.add("[!!] " + message);
      skipped.put(id, message);
      return;
    }
    settings.include(id);
    settings.project(":" + id).setProjectDir(dir);
    included.add(id);
  }

  /** Checks what a listed module needs, and warns about everything that is missing. */
  private boolean meetsRequirements(ModuleDefinition definition) {
    String id = definition.id();
    List<String> missing = new ArrayList<>();
    // Conditions from the settings file have no text for when they are met, so they share one line in the report.
    boolean custom = false;
    for (ModuleRequirement requirement : requirements(definition)) {
      try {
        if (isMet(definition, requirement)) {
          if (requirement.passed() == null) {
            custom = true;
          } else {
            checks.add("[ok] " + requirement.passed());
          }
          continue;
        }
        LOGGER.warn("The '{}' {} is listed in {}, but {}, so the {} module is not included. {}", id, definition.kind(),
            ProjectPlugin.FILE_NAME, requirement.reason(), id, requirement.help());
        missing.add(requirement.failed());
      } catch (GradleException e) {
        if (!lenient) {
          throw e;
        }
        missing.add(e.getMessage());
      }
      checks.add("[!!] " + missing.get(missing.size() - 1));
    }
    if (missing.isEmpty()) {
      if (custom) {
        checks.add("[ok] Everything the " + id + " module requires was found");
      }
      return true;
    }
    skipped.put(id, String.join(" ", missing));
    return false;
  }

  private List<ModuleRequirement> requirements(ModuleDefinition definition) {
    return (definition.platform() ? game.getPlatforms() : game.getModules()).getByName(definition.id())
        .requirements();
  }

  private static boolean isMet(ModuleDefinition definition, ModuleRequirement requirement) {
    try {
      return requirement.check().getAsBoolean();
    } catch (Exception e) {
      // The condition is code from the settings file, and Kotlin and Groovy can throw any exception from it.
      throw new GradleException("Could not check what the '" + definition.id() + "' " + definition.kind()
          + " requires, because its condition in the settings file failed: " + e + ". The condition should only "
          + "return true or false.", e);
    }
  }

  /**
   * What happened to the listed modules.
   *
   * @param included The IDs that were included, starting with the core module.
   * @param skipped Why each ID that was left out was skipped.
   * @param checks Lines for the {@code doctor} report about what the modules require, such as the Android SDK.
   * @param notes Lines for the {@code doctor} report about folders that are missing.
   */
  record Result(List<String> included, Map<String, String> skipped, List<String> checks, List<String> notes) {
  }
}
