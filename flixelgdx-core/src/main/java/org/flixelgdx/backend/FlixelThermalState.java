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
package org.flixelgdx.backend;

/**
 * Describes how hot the device is running, as reported by the operating system.
 *
 * <p>Phones and laptops slow themselves down when they get too hot, which makes a game stutter. When the
 * state rises to {@link #SERIOUS} or {@link #CRITICAL}, a game can help by lowering its frame rate, its
 * render scale, or its particle counts. Read it with
 * {@link FlixelHostIntegration#getThermalState() Flixel.host.getThermalState()}.
 *
 * <p>The states run from coolest to hottest, so you can compare them with {@code ordinal()}:
 *
 * <pre>{@code
 * if (Flixel.host.getThermalState().ordinal() >= FlixelThermalState.SERIOUS.ordinal()) {
 *   rainEmitter.kill(); // Skip an optional effect.
 * }
 * }</pre>
 *
 * @see FlixelHostIntegration#getThermalState()
 */
public enum FlixelThermalState {

  /** The platform cannot report a thermal state. */
  UNKNOWN,

  /** The device is at a normal temperature. */
  NOMINAL,

  /** The device is warm. Performance is not limited yet. */
  FAIR,

  /** The device is hot and may already be slowing itself down. */
  SERIOUS,

  /** The device is very hot and is slowing itself down heavily. Reduce work right away. */
  CRITICAL
}
