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
import org.gradle.api.NamedDomainObjectContainer;
import org.gradle.api.provider.Property;

/**
 * The {@code game} block of a game's {@code settings.gradle.kts}, which says what modules exist.
 *
 * <p>Think of a restaurant. This block is the menu: every dish the kitchen knows how to make. The game's
 * {@code project.toml} is the order: the dishes this game (or this profile) wants. Registering something here only puts
 * it on the menu, so nothing is included until {@code project.toml} lists its ID:
 *
 * <pre>{@code
 * // settings.gradle.kts
 * game {
 *   core = ":game"                         // replaces the "core" module
 *   platforms {
 *     named("desktop") { dir = file("launchers/desktop") }
 *     register("switch") {
 *       dir = file("platforms/switch")
 *       requires("The Switch SDK was not found. Set SWITCH_SDK.") {
 *         providers.environmentVariable("SWITCH_SDK").isPresent
 *       }
 *       runTask = "deploy"                 // powers :switch:demo
 *       debugTask = "deployDebug"          // tells an IDE how to debug it
 *       packageTask = "bundleRom"          // powers :switch:demoPackage
 *     }
 *   }
 *   modules {
 *     register("engine") { runTask = "run" }
 *   }
 * }
 * }</pre>
 *
 * <pre>{@code
 * # project.toml
 * platforms = ["desktop", "switch"]
 * modules   = ["engine"]
 * }</pre>
 *
 * <p>The block is optional. Without it, a game has a {@code core} module and can list the platforms {@code desktop},
 * {@code html5} and {@code android}, which are always registered.
 *
 * <p>This is not the same object as the {@code game} extension of a build script. That one is a
 * {@link ProjectExtension}, which only reads the values of {@code project.toml}, while this one exists only in the
 * settings file and is where modules are set up. They share a name because both describe the game.
 *
 * <p>The block is read once the whole settings file has run, so other settings plugins can register modules too.
 *
 * @see GameModule
 */
public abstract class GameSettings {

  /** The name the extension is registered under in the settings file. */
  public static final String NAME = "game";

  /**
   * Configures the platforms the game can list under {@code platforms} in {@code project.toml}.
   *
   * @param action Gets the platforms, which already hold {@code desktop}, {@code html5} and {@code android}.
   */
  public void platforms(Action<? super NamedDomainObjectContainer<GameModule>> action) {
    action.execute(getPlatforms());
  }

  /**
   * Configures the modules the game can list under {@code modules} in {@code project.toml}.
   *
   * @param action Gets the modules, which are empty at first.
   */
  public void modules(Action<? super NamedDomainObjectContainer<GameModule>> action) {
    action.execute(getModules());
  }

  /**
   * The path of the module that holds the game's shared code, {@code :core} by default.
   *
   * <p>Another module replaces {@code core} completely: it is always included, it gets the generated {@code Project}
   * class, and {@code core} is not included at all. The leading colon can be left out. The module has to sit directly
   * in the settings file's folder, so a nested path such as {@code :shared:game} is rejected.
   *
   * @return The core module's path.
   */
  public abstract Property<String> getCore();

  /**
   * The platforms the game can be built for, each a module with a launcher.
   *
   * @return The platforms by ID.
   */
  public abstract NamedDomainObjectContainer<GameModule> getPlatforms();

  /**
   * Other modules that belong to the game but are not a platform, such as a level editor.
   *
   * @return The modules by ID.
   */
  public abstract NamedDomainObjectContainer<GameModule> getModules();
}
