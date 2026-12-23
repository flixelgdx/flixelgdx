/**
 * Colors for tinting and backgrounds, along with the types that pick and blend them.
 *
 * <p>Think of a painter's studio. A {@code FlixelColor} is one mixed paint on the palette. Color bounds are two
 * paints with permission to use any mix between them, and a color range is paint that slowly changes from one shade
 * to another while something is alive.
 *
 * <h2>Key types</h2>
 * <ul>
 *   <li>{@link org.flixelgdx.color.FlixelColor FlixelColor}: a mutable RGBA color with float components and shared
 *       presets such as WHITE, RED, and CYAN. Pass one anywhere a tint or background color is expected.</li>
 *   <li>{@link org.flixelgdx.color.FlixelColorBounds FlixelColorBounds}: two colors that a random color is picked
 *       between.</li>
 *   <li>{@link org.flixelgdx.color.FlixelColorRange FlixelColorRange}: a start color and an end color that
 *       something blends between over its lifetime.</li>
 *   <li>{@link org.flixelgdx.color.FlixelColorRangeBounds FlixelColorRangeBounds}: bounds for the start color,
 *       bounds for the end color, and an optional easing curve. Particle emitters use it.</li>
 * </ul>
 *
 * <p>The number versions of these bounds and ranges live in {@link org.flixelgdx.math}.
 */
package org.flixelgdx.color;
