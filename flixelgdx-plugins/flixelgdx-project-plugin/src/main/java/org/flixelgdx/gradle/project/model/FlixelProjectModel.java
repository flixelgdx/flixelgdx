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
package org.flixelgdx.gradle.project.model;

import java.util.List;

/**
 * What a game's settings file and {@code project.toml} set up, for tools such as an IDE plugin.
 *
 * <p>A settings file can register its own platforms and decide with code whether this computer can build them, so a
 * tool cannot find out by reading the files. Think of asking the waiter what is on today instead of guessing from the
 * recipe book: the tool asks Gradle through its Tooling API, and Gradle answers with this model.
 *
 * <pre>{@code
 * GradleConnector connector = GradleConnector.newConnector().forProjectDirectory(gameFolder);
 * try (ProjectConnection connection = connector.connect()) {
 *   FlixelProjectModel model = connection.getModel(FlixelProjectModel.class);
 *   for (FlixelRegisteredModule module : model.getModules()) {
 *     System.out.println(module.getId() + (module.isIncluded() ? " can be built" : " is left out"));
 *   }
 * }
 * }</pre>
 *
 * <p>A build action, which is how IDEs load a project, asks for it with {@code BuildController.getModel(...)} instead.
 *
 * <p>Gradle finds the model by the full name of this interface, not by its class file. A tool can therefore carry its
 * own copy of the interfaces in this package, as long as the package and the names stay the same. It needs a copy when
 * it runs on an older Java than the plugin was compiled for. Such a tool also has to ask from a build action and return
 * its own types, because {@code ProjectConnection.getModel(...)} loads the plugin's classes in the tool itself.
 *
 * <p>The model describes the build as it was set up with the selected profile. It is read-only and only exists while a
 * tool asks for it, so an ordinary build does no extra work.
 *
 * <p>There is no version number to check. Later versions of the plugin may add methods here. Calling one that the
 * game's version of the plugin does not have yet throws Gradle's {@code UnsupportedMethodException}, and the other
 * methods keep working.
 */
public interface FlixelProjectModel {

  /**
   * Returns the module that holds the game's shared code, which is always included.
   *
   * @return The core module.
   */
  FlixelModule getCore();

  /**
   * Returns every registered platform and module, whether {@code project.toml} lists it or not.
   *
   * @return The platforms first, then the other modules, without the core module.
   */
  List<FlixelRegisteredModule> getModules();

  /**
   * Returns the profile this model was built with, such as the one {@code -Pflixel.profile} selects.
   *
   * @return The name of the profile, or an empty string when none is selected.
   */
  String getProfile();

  /**
   * Returns the profiles {@code project.toml} has.
   *
   * @return The names, in the order of the file.
   */
  List<String> getProfiles();
}
