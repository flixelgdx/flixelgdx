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
import org.flixelgdx.boot.FlixelGameRunner;
import org.jetbrains.annotations.NotNull;

/**
 * The platform's file system: how FlixelGDX opens files from the well-known roots a game uses,
 * without naming a file library.
 *
 * <p>Each method returns a {@link FlixelFile} handle that points at a location. The handle is cheap
 * and does not touch the disk until you read from it or ask whether it {@link FlixelFile#exists()}.
 * The roots mirror the standard places a game keeps data:
 *
 * <ul>
 *   <li>{@link #internal(String)}: assets bundled with the game (the {@code assets/} folder). This
 *       is what most game code wants for images, sounds, fonts, and data files.</li>
 *   <li>{@link #classpath(String)}: resources packaged on the Java classpath. Used as a fallback on
 *       desktop, where running from a JAR embeds assets as classpath resources.</li>
 *   <li>{@link #external(String)}: files under the user's home directory, for content that
 *       outlives a single run. Save data has its own seam; see {@code FlixelSave.defaultHandler}.</li>
 *   <li>{@link #local(String)}: files relative to where the application was started.</li>
 *   <li>{@link #absolute(String)}: a file named by its full path on the underlying file system.</li>
 * </ul>
 *
 * <p>Access it through {@link Flixel#files}. The active backend is
 * installed there before {@link Flixel#start(FlixelGame, FlixelGameRunner) Flixel.start(...)}. Until then, and
 * on headless sessions, a safe default ({@link FlixelNoopFiles}) hands back empty handles so reads
 * never crash.
 *
 * <p>You can also open and read {@code .zip} archives via {@link #zip}, which is the perfect tool for
 * games that want to support mods.
 *
 * <p>Example:
 *
 * <pre>{@code
 * FlixelFile save = Flixel.files.external("mygame/progress.sav");
 * if (save.exists()) {
 *   String data = save.readString();
 * }
 *
 * // Open and read a zip archive.
 * FlixelFile archive = Flixel.files.local("mods/my_mod.zip");
 * Flixel.files.zip(archive, (contents, error) -> {
 *   for (FlixelFile file : contents) {
 *     Flixel.info("Found {}", file.getPath());
 *   }
 * });
 * }</pre>
 *
 * @see FlixelFile
 */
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

  /// Opens a handle in the given root, for code that only knows the root at runtime.
  ///
  /// @param root The root to look in.
  /// @param path The path inside that root.
  /// @return A handle to the file; never `null`. [FlixelFileRoot#OTHER] is not a place files can be opened from, so it
  ///         gives a handle that does not exist.
  @NotNull
  default FlixelFile open(@NotNull FlixelFileRoot root, @NotNull String path) {
    return switch (root) {
      case INTERNAL -> internal(path);
      case CLASSPATH -> classpath(path);
      case EXTERNAL -> external(path);
      case LOCAL -> local(path);
      case ABSOLUTE -> absolute(path);
      case OTHER -> FlixelNoopFile.INSTANCE;
    };
  }

  /// Opens a `.zip` archive and hands the files inside of it to a callback.
  ///
  /// Think of it as unpacking a suitcase onto a table: every file is unpacked into memory at once, so the handles you
  /// get back stay readable without the archive. Folders are not listed on their own; a file's folders are part of its
  /// [FlixelFile#getPath()], such as `images/hero.png`.
  ///
  /// The result follows the same rules on every platform:
  ///
  /// - An archive that is missing, is a directory, or has no bytes gives an empty array and no error.
  /// - A file that is not a zip archive, or one that is damaged, encrypted, or packed with a method other than stored or
  ///   deflate, gives an empty array and an error. You never get half an archive together with an error.
  /// - Files with unsafe names (absolute paths, names with a `:`, or names with a `..` folder) are skipped, so an
  ///   archive cannot point outside of itself.
  ///
  /// The files can be loaded as assets, and [FlixelFile#sibling(String)] finds other files of the same archive. Every
  /// file keeps the whole unpacked archive in memory for that, so drop them all once you no longer need the archive.
  ///
  /// The callback runs exactly once. Current backends run it before this method returns, but do not rely on that,
  /// because a backend is allowed to finish later. Unpacking is slow and allocates memory, so do it while loading and
  /// never every frame.
  ///
  /// This default does not read anything and always reports an empty archive. Backends override it.
  ///
  /// ```java
  /// // Read and open a zip archive from a local mods/ folder.
  /// // Notice how the archive doesn't have to end with ".zip".
  /// FlixelFile archive = Flixel.files.local("mods/my_mod.mod");
  /// Flixel.files.zip(archive, (contents, error) -> {
  ///   // Handle the error if there was one.
  ///   if (error != null) {
  ///     Flixel.error("Failed to open a zip: {}", error.getMessage());
  ///     return;
  ///   }
  ///   for (FlixelFile file : contents) {
  ///     Flixel.info(file.getPath());
  ///   }
  /// });
  /// ```
  ///
  /// @param path The archive to open, from any root. Its name does not have to end with `.zip`.
  /// @param callback Receives the unpacked files, or the error when the archive could not be read.
  default void zip(@NotNull FlixelFile path, @NotNull FlixelZipCallback callback) {
    callback.onResult(new FlixelFile[0], null);
  }
}
