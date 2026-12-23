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
 *   <li>{@link org.flixelgdx.util.FlixelBlendMode FlixelBlendMode}: enum of sprite blend modes
 *       (ADD, MULTIPLY, SCREEN, and so on). Note that switching blend mode mid-batch flushes
 *       the GPU, so group sprites by blend mode where possible.</li>
 *   <li>{@link org.flixelgdx.util.FlixelAlign FlixelAlign}: horizontal and vertical alignment
 *       constants used by text, bars, and layout helpers.</li>
 *   <li>{@link org.flixelgdx.util.FlixelDirectionFlags FlixelDirectionFlags}: bitfield constants
 *       for directional state (UP, DOWN, LEFT, RIGHT) used in collision response.</li>
 *   <li>{@link org.flixelgdx.util.FlixelAxes FlixelAxes}: axis flags (X, Y, XY) used by
 *       tweens, shake, and physics helpers.</li>
 *   <li>{@link org.flixelgdx.graphics.FlixelShader FlixelShader}: base class for custom WGSL
 *       shaders applied to sprites or render targets.</li>
 * </ul>
 *
 * @see org.flixelgdx.util.FlixelString
 * @see org.flixelgdx.signal.FlixelSignal
 * @see org.flixelgdx.timer.FlixelTimer
 * @see org.flixelgdx.save.FlixelSave
 */
package org.flixelgdx.util;
