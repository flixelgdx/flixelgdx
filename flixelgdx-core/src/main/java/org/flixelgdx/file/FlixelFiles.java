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
package org.flixelgdx.file;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelGame;
import org.flixelgdx.backend.FlixelGameRunner;
import org.flixelgdx.save.FlixelSave;
import org.jetbrains.annotations.NotNull;

/// The platform's file system: how FlixelGDX opens files from the well-known roots a game uses,
/// without naming a file library.
///
/// Each method returns a [FlixelFile] handle that points at a location. The handle is cheap
/// and does not touch the disk until you read from it or ask whether it [FlixelFile#exists()].
///
/// The roots mirror the standard places a game keeps data:
///
///   - [#internal(String)]: assets bundled with the game (the `assets/` folder). This
///     is what most game code wants for images, sounds, fonts, and data files.
///   - [#classpath(String)]: resources packaged on the Java classpath. Used as a fallback on
///     desktop, where running from a JAR embeds assets as classpath resources.
///   - [#external(String)]: files under the user's home directory, for content that
///     outlives a single run. Save data has its own seam; see
///     [the default handler for the save system][FlixelSave#defaultHandler].
///   - [#local(String)]: files relative to where the application was started.
///   - [#absolute(String)] - a file named by its full path on the underlying file system.
///
/// Access it through [Flixel#files]. The active backend is
/// installed there before [`Flixel.start(...)`][Flixel#start(FlixelGame, FlixelGameRunner)]. Until then, and
/// on headless sessions, a safe default ([FlixelNoopFiles]) hands back empty handles so reads
/// never crash.
///
/// You can also open and read `.zip` archives via [#zip], which is the perfect tool for games that
/// which to include and support a modding system.
///
/// Example:
///
/// ```
/// // Read data from an internal asset.
/// FlixelFile save = Flixel.files.external("mygame/progress.sav");
/// if (save.exists()) {
///   String data = save.readString();
/// }
///
/// // Open and read a zip archive.
/// FlixelFile archive = Flixel.files.local("mods/my_mod.mod");
/// Flixel.files.zip(archive, (contents, error) -> {
///   // Read the contents of the contents inside of the archive.
/// });
/// ```
///
/// @see FlixelFile
public interface FlixelFiles {

  /**
   * Opens a handle to a bundled asset (the {@code assets/} folder).
   *
   * @param path Asset path, using forward slashes (e.g. {@code "images/player.png"}).
   * @return A handle to the asset; never {@code null}.
   */
  @NotNull
  default FlixelFile internal(@NotNull String path) {
    return FlixelNoopFile.INSTANCE;
  }

  /**
   * Opens a handle to a classpath resource.
   *
   * @param path Resource path on the classpath, using forward slashes.
   * @return A handle to the resource; never {@code null}.
   */
  @NotNull
  default FlixelFile classpath(@NotNull String path) {
    return FlixelNoopFile.INSTANCE;
  }

  /**
   * Opens a handle to a file under the user's home directory.
   *
   * @param path Path relative to the external root, using forward slashes.
   * @return A handle to the file; never {@code null}.
   */
  @NotNull
  default FlixelFile external(@NotNull String path) {
    return FlixelNoopFile.INSTANCE;
  }

  /**
   * Opens a handle to a file relative to where the application was started.
   *
   * @param path Path relative to the working directory, using forward slashes.
   * @return A handle to the file; never {@code null}.
   */
  @NotNull
  default FlixelFile local(@NotNull String path) {
    return FlixelNoopFile.INSTANCE;
  }

  /**
   * Opens a handle to a file named by its full path on the underlying file system.
   *
   * @param path Absolute file system path.
   * @return A handle to the file; never {@code null}.
   */
  @NotNull
  default FlixelFile absolute(@NotNull String path) {
    return FlixelNoopFile.INSTANCE;
  }

  /// Opens a `.zip` archive and returns an array of the files contained inside of it.
  ///
  /// ```java
  /// // Read and open a zip archive from a local mods/ folder.
  /// // Notice how the archive doesn't have to end with ".zip".
  /// FlixelFile archive = Flixel.files.local("mods/my_mod.mod");
  /// Flixel.files.zip(archive, (contents, error) -> {
  ///   // Handle the error if there was one.
  ///   if (error != null) {
  ///     Flixel.error("Failed to open a zip: {}", error.getMessage());
  ///   }
  ///   for (FlixelFile file : contents) {
  ///     Flixel.info(file.name);
  ///   }
  /// });
  /// ```
  ///
  /// @param path The location of where the `.zip` archive is located, handled by a [FlixelFile].
  default void zip(@NotNull FlixelFile path, @NotNull FlixelZipCallback callback) {
    callback.onResult(new FlixelFile[0], null);
  }
}
