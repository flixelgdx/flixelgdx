/**
 * Miscellaneous utilities used throughout the FlixelGDX framework and game code.
 *
 * <p>This package groups small, broadly applicable helpers that do not belong to a more specific
 * sub-system. Higher-level entry points are exposed through {@link org.flixelgdx.Flixel Flixel}
 * and friends; the types here are the building blocks those APIs use internally.
 *
 * <p>Colors have their own package, {@link org.flixelgdx.color}.
 *
 * <h2>Key types</h2>
 * <ul>
 *   <li>{@link org.flixelgdx.util.FlixelString FlixelString} - a mutable, resizable character
 *       buffer that builds strings without heap allocation. Use it for score displays, HUD
 *       labels, or any string built every frame.</li>
 *   <li>{@link org.flixelgdx.util.FlixelStringUtil FlixelStringUtil} - static helpers for working with strings
 *       efficiently, such as comparing the contents of any two character sequences.</li>
 *   <li>{@link org.flixelgdx.util.FlixelBar FlixelBar} - a sprite that draws a bar for health, progress,
 *       loading, or any other value within a range.</li>
 * </ul>
 *
 * @see org.flixelgdx.util.FlixelString
 * @see org.flixelgdx.signal.FlixelSignal
 * @see org.flixelgdx.timer.FlixelTimer
 * @see org.flixelgdx.save.FlixelSave
 */
package org.flixelgdx.util;
