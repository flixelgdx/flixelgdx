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
package org.flixelgdx.gradle.html5;

/**
 * The runtime mode baked into the generated web page by the {@link Html5Plugin}.
 *
 * <p>Setting this in the {@code html5} block bakes the chosen mode into {@code index.html} as
 * a default that the game picks up at load time. The {@code ?flixel.mode=} URL parameter overrides
 * it at runtime, so the same build can be launched in a different mode without a rebuild.
 *
 * <p>Example usage in a build file:
 *
 * <pre>{@code
 * import org.flixelgdx.gradle.html5.Html5Mode
 *
 * html5 {
 *   mode = Html5Mode.DEBUG
 * }
 * }</pre>
 *
 * <p>Leaving {@code mode} unset (the default) means the game starts in release mode unless the URL
 * parameter selects another mode.
 */
public enum Html5Mode {

  /** Enables the remote debugger, verbose logging, and developer tooling. */
  DEBUG,

  /** Runs the game in test mode, enabling automated test hooks. */
  TEST,

  /** Ships the game without debug output or test scaffolding. */
  RELEASE
}
