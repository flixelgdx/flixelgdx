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

/// Receives the files unpacked from a `.zip` archive that was opened with [FlixelFiles#zip].
///
/// Some environments (such as browsers) may only be able to unpack archives **asynchronously**, so the result arrives
/// through a callback instead of a return value. This keeps game code the same everywhere.
///
/// ```java
/// FlixelZipCallback read = (contents, error) -> {
///   // Handle the error if there was one.
///   if (error != null) {
///     Flixel.error("Failed to open a zip: {}", error.getMessage());
///     return;
///   }
///   for (FlixelFile file : contents) {
///     Flixel.info(file.getPath());
///   }
/// };
/// // Pass the callback to zip().
/// FlixelFile archive = Flixel.files.internal("archive.zip");
/// Flixel.files.zip(archive, read);
/// ```
///
/// @author stringdotjar
@FunctionalInterface
public interface FlixelZipCallback {

  /// Invoked exactly once after reading a `.zip` archive.
  ///
  /// @param contents The contents contained inside the archive; never `null` (empty when missing, empty, or failed).
  /// @param error Failure cause if reading or unpacking failed, or `null` on success.
  void onResult(FlixelFile @NotNull [] contents, @Nullable Throwable error);
}
