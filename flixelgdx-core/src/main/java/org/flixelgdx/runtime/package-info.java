/**
 * The running program itself: its memory, build mode, launch options, and main thread.
 *
 * <p>If {@link org.flixelgdx.host} describes the house the game lives in, this package describes the guest: how it
 * arrived, how much space it takes up, and what to do if it falls over.
 *
 * <h2>Key types</h2>
 * <ul>
 *   <li>{@link org.flixelgdx.runtime.FlixelRuntimeDevice FlixelRuntimeDevice}: memory use, uptime, crash handling,
 *       and running tasks on the main thread. Reach it through
 *       {@link org.flixelgdx.Flixel#runtime Flixel.runtime}.</li>
 *   <li>{@link org.flixelgdx.runtime.FlixelRuntimeMode FlixelRuntimeMode}: whether this is a test, debug, or release
 *       build.</li>
 *   <li>{@link org.flixelgdx.runtime.FlixelRuntimeKind FlixelRuntimeKind} and
 *       {@link org.flixelgdx.runtime.FlixelRuntimeEnvironment FlixelRuntimeEnvironment}: what is executing the code
 *       and how it was loaded.</li>
 *   <li>{@link org.flixelgdx.runtime.FlixelLaunchArgs FlixelLaunchArgs}: the options the game was launched
 *       with.</li>
 *   <li>{@link org.flixelgdx.runtime.FlixelProfiler FlixelProfiler}: marks time ranges for an external profiler.
 *       Reach it through {@link org.flixelgdx.Flixel#profiler Flixel.profiler}.</li>
 * </ul>
 *
 * <p>{@link org.flixelgdx.runtime.FlixelMainThreadQueue FlixelMainThreadQueue},
 * {@link org.flixelgdx.runtime.FlixelHeapWatcher FlixelHeapWatcher},
 * {@link org.flixelgdx.runtime.FlixelGcTracker FlixelGcTracker}, and
 * {@link org.flixelgdx.runtime.FlixelSingleInstance FlixelSingleInstance} are shared building blocks for platforms
 * that implement {@code FlixelRuntimeDevice}.
 *
 * @see org.flixelgdx.Flixel#runtime
 */
package org.flixelgdx.runtime;
