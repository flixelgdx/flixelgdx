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
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The platforms and modules a game can list in its {@code project.toml}, looked up by their ID.
 *
 * <p>Think of it as the menu the {@code platforms} and {@code modules} lists order from: the file only names an entry,
 * and the registry says what that name stands for. It is a checked copy of the {@link GameSettings} block, made once
 * the settings file has run, and holds only plain data.
 */
final class ModuleRegistry {

  private final Map<String, ModuleDefinition> modules = new LinkedHashMap<>();
  private final String core;

  /**
   * Creates a registry.
   *
   * @param core The path of the core module, with or without its leading colon.
   * @param definitions The platforms and modules, in the order error messages list them.
   * @throws GradleException if the core module is nested, an ID is not a plain name, or two entries (or an entry and
   *     the core module) share an ID.
   */
  ModuleRegistry(String core, List<ModuleDefinition> definitions) {
    this.core = coreName(core);
    for (ModuleDefinition definition : definitions) {
      String id = definition.id();
      if (!ProjectValidator.isPlainName(id)) {
        throw invalid(definition.kind() + " \"" + id + "\"", "an ID can only use letters, digits, '_' and '-', "
            + "because it is also the name of the module. Use dir to put the module in another folder.");
      }
      if (id.equals(this.core)) {
        throw invalid("core", "\"" + id + "\" is also registered under " + definition.group() + ". The core module is "
            + "always included, so give one of them another name.");
      }
      if (modules.putIfAbsent(id, definition) != null) {
        throw invalid("module \"" + id + "\"", "it is registered under both platforms and modules. Keep the one that "
            + "fits: a platform is a device the game runs on, and a module is anything else.");
      }
    }
  }

  /**
   * Copies what the settings file registered.
   *
   * @param game The {@code game} block.
   * @param root The folder of the settings file, which holds every module that sets no folder of its own.
   * @return The registry.
   * @throws GradleException if the block has a mistake, see the constructor.
   */
  static ModuleRegistry of(GameSettings game, File root) {
    List<ModuleDefinition> definitions = new ArrayList<>();
    // The container sorts by name, but messages list the built-in platforms in their own order, before any others.
    for (String id : BuiltInPlatforms.IDS) {
      GameModule platform = game.getPlatforms().findByName(id);
      if (platform != null) {
        definitions.add(define(platform, true, root));
      }
    }
    for (GameModule platform : game.getPlatforms()) {
      if (!BuiltInPlatforms.IDS.contains(platform.getName())) {
        definitions.add(define(platform, true, root));
      }
    }
    for (GameModule module : game.getModules()) {
      definitions.add(define(module, false, root));
    }
    return new ModuleRegistry(game.getCore().getOrElse(ProjectPlugin.CORE), definitions);
  }

  private static ModuleDefinition define(GameModule module, boolean platform, File root) {
    File dir = module.getDir().isPresent() ? module.getDir().get().getAsFile() : new File(root, module.getName());
    return new ModuleDefinition(module.getName(), platform, dir, module.getDebugTask().getOrNull(),
        module.profileTasks());
  }

  private static String coreName(String path) {
    String name = path.startsWith(":") ? path.substring(1) : path;
    if (name.contains(":")) {
      throw invalid("core \"" + path + "\"", "a nested module cannot be the core module. Use one that sits directly in "
          + "the settings file's folder, such as \":game\".");
    }
    if (!ProjectValidator.isPlainName(name)) {
      throw invalid("core \"" + path + "\"", "it must be the path of a module, such as \":game\", and can only use "
          + "letters, digits, '_' and '-'.");
    }
    return name;
  }

  private static GradleException invalid(String what, String problem) {
    return new GradleException("Invalid " + what + " in the game block of the settings file: " + problem);
  }

  /**
   * Finds a platform or module.
   *
   * @param id The ID, such as {@code desktop}.
   * @return The definition, or {@code null} when nothing is registered under that ID.
   */
  @Nullable
  ModuleDefinition find(String id) {
    return modules.get(id);
  }

  /**
   * Checks that every entry of the {@code platforms} list is a registered platform.
   *
   * @param field The key the list was read from, named in the error message.
   * @param ids The listed IDs.
   * @throws GradleException if one of the IDs is not a platform.
   */
  void checkPlatforms(String field, List<String> ids) {
    for (String id : ids) {
      ModuleDefinition found = modules.get(id);
      if (found == null) {
        throw unlisted(field, id, (id.equals("ios") ? "supported yet" : "a platform") + ". Use " + choices(true));
      }
      if (!found.platform()) {
        throw unlisted(field, id, "a platform, it is registered as a module. List it under "
            + sibling(field, "platforms", "modules") + " instead");
      }
    }
  }

  /**
   * Checks that every entry of the {@code modules} list is a registered module.
   *
   * @param field The key the list was read from, named in the error message.
   * @param ids The listed IDs.
   * @throws GradleException if one of the IDs is not a module.
   */
  void checkModules(String field, List<String> ids) {
    for (String id : ids) {
      ModuleDefinition found = modules.get(id);
      if (id.equals(core)) {
        throw unlisted(field, id, "needed there, because the core module is always included. Remove it from the list");
      }
      if (found == null) {
        String choices = choices(false);
        throw unlisted(field, id, "a registered module. " + (choices.isEmpty()
            ? "The settings file registers none yet. Add one with game { modules { register(\"" + id + "\") } }"
            : "Use " + choices));
      }
      if (found.platform()) {
        throw unlisted(field, id, "a module, it is registered as a platform. List it under "
            + sibling(field, "modules", "platforms") + " instead");
      }
    }
  }

  private static GradleException unlisted(String field, String id, String problem) {
    return new GradleException("Invalid " + field + " in project.toml: \"" + id + "\" is not " + problem + ".");
  }

  /** Names the other list next to the one a mistake was found in, such as profile.dev.modules. */
  private static String sibling(String field, String key, String other) {
    return field.substring(0, field.length() - key.length()) + other;
  }

  /** Lists the known IDs the way a sentence does, such as {@code "desktop", "html5" or "android"}. */
  private String choices(boolean platforms) {
    List<String> ids = new ArrayList<>();
    for (ModuleDefinition definition : modules.values()) {
      if (definition.platform() == platforms) {
        ids.add("\"" + definition.id() + "\"");
      }
    }
    if (ids.size() < 2) {
      return String.join("", ids);
    }
    int last = ids.size() - 1;
    return String.join(", ", ids.subList(0, last)) + " or " + ids.get(last);
  }

  /**
   * Lists everything that is registered, whether the game uses it or not.
   *
   * @return The platforms first, then the modules.
   */
  List<ModuleDefinition> definitions() {
    return List.copyOf(modules.values());
  }

  /** The name of the core module, without a leading colon. */
  String core() {
    return core;
  }
}
