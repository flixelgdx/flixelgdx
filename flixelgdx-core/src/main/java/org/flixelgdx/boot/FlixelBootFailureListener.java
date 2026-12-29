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
package org.flixelgdx.boot;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Told when a game could not start. Register one with
 * {@link FlixelBootManager#onFailure(FlixelBootFailureListener)}.
 */
@FunctionalInterface
public interface FlixelBootFailureListener {

  /**
   * Called once when startup fails, whichever step it fails in.
   *
   * <p>The GPU and the managers may not exist, so do not draw or load anything here. Showing an alert, writing to the
   * log, and sending a report are safe.
   *
   * @param stage The step that failed.
   * @param reason What went wrong, in a technical sentence.
   * @param cause The exception that stopped startup, or {@code null} when the platform reported the problem without
   *     one (for example when no GPU was found).
   * @return {@code true} if the player was told about the problem, so the framework should not show its own message.
   */
  boolean onFailure(@NotNull FlixelBootStage stage, @NotNull String reason, @Nullable Throwable cause);
}
