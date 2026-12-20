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

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A [FunctionalInterface] that's called whenever a `.zip` archive is needed to be opened via
/// [FlixelFiles#zip].
///
/// Since some environments (such as standard browsers) extract and read `.zip` archives
/// **asynchronously**, a callback is used instead to keep compatability.
///
/// ```java
/// FlixelZipCallback read = (contents, error) -> {
///   // Handle the error if there was one.
///   if (error != null) {
///     Flixel.error("Failed to open a zip: {}", error.getMessage());
///   }
///   for (FlixelFile file : contents) {
///     Flixel.info(file.name);
///   }
/// };
///
/// // Pass the callback to zip().
/// FlixelFile archive = Flixel.files.internal("archive.zip");
/// Flixel.files.zip(archive, read);
/// ```
///
/// @author stringdotjar
@FunctionalInterface
public interface FlixelZipCallback {

  /// Invoked once after reading a ZIP archive.
  ///
  /// @param contents The contents contained inside the archive; never `null` (empty when
  ///     missing, empty, or failed).
  /// @param error Failure cause if reading or unpacking failed, or `null` on success.
  void onResult(FlixelFile @NotNull [] contents, @Nullable Throwable error);
}
