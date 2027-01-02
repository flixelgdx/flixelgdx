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
package org.flixelgdx.audio;

import org.flixelgdx.asset.FlixelAssetParams;

/// Options for loading a sound file through the asset manager.
///
/// ```java
/// // A long track that is rarely played: skip decoding it ahead of time.
/// Flixel.assets.queue(Flixel.files.internal("music/credits.ogg"), FlixelSoundParams.LAZY);
/// ```
///
/// @param prewarm Whether to decode the sound ahead of time, so its first play starts with no decode lag. Decoding ahead
///          costs memory for the decoded audio. Only platforms that decode in the background (currently the web) do
///          anything with it; elsewhere sounds decode quickly when played.
public record FlixelSoundParams(boolean prewarm) implements FlixelAssetParams {

  /// Decodes the sound ahead of time. This is what loading a sound without options does.
  public static final FlixelSoundParams PREWARMED = new FlixelSoundParams(true);

  /// Leaves decoding until the sound is first played.
  public static final FlixelSoundParams LAZY = new FlixelSoundParams(false);
}
