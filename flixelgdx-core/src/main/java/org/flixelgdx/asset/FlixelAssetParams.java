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
package org.flixelgdx.asset;

/// Options that change how one asset is loaded, passed with [FlixelAssetManager#queue(FlixelFile, FlixelAssetParams)].
///
/// Each loader decides which options it understands, and reads them in its stages through
/// [FlixelLoadContext#getParams()]. The built-in sound loader, for example, understands `FlixelSoundParams`.
///
/// An asset is loaded once, with one set of options. Queuing the same path again with options that are not
/// [equal][Object#equals(Object)] throws while the asset is loaded or loading, so make your options a `record` (which
/// compares by value) and reuse constants where you can:
///
/// ```java
/// public record LevelParams(boolean includeSecrets) implements FlixelAssetParams {
///   public static final LevelParams FULL = new LevelParams(true);
/// }
/// Flixel.assets.queue(Flixel.files.internal("levels/forest.level"), LevelParams.FULL);
/// ```
public interface FlixelAssetParams {
}
