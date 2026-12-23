/**
 * Starting a game: the startup callbacks and the main loop that each platform plugs in.
 *
 * <p>Think of this package as the ignition of a car. It gets everything running in the right order, and then the
 * rest of the framework takes over. Everything that configures or performs startup belongs here. Anything that
 * describes the program once it is running, including the options it was launched with, belongs in
 * {@link org.flixelgdx.runtime} instead.
 *
 * <h2>Key types</h2>
 * <ul>
 *   <li>{@link org.flixelgdx.boot.FlixelBootManager FlixelBootManager}: runs your callbacks before and after the
 *       game starts. Reach it through {@link org.flixelgdx.Flixel#boot Flixel.boot}.</li>
 *   <li>{@link org.flixelgdx.boot.FlixelGameRunner FlixelGameRunner}: the main loop of a platform. A launcher
 *       passes one to {@code Flixel.start(...)}, so most games never touch it directly.</li>
 * </ul>
 *
 * @see org.flixelgdx.Flixel#boot
 */
package org.flixelgdx.boot;
