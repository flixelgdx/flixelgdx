/**
 * The device and operating system around the game: its window, displays, dialogs, and hardware.
 *
 * <p>Think of the game as a guest in a house. This package is about the house: how many rooms it has, whether the
 * power is on, and how to ring the doorbell. The guest itself is described by {@link org.flixelgdx.runtime}.
 *
 * <p>Each platform installs its own version of these services. Where a platform cannot support one, a safe default
 * that does nothing (a {@code FlixelNoop} class) stays in place, so the same game code runs everywhere.
 *
 * <h2>Key types</h2>
 * <ul>
 *   <li>{@link org.flixelgdx.host.FlixelWindow FlixelWindow}: the window, browser tab, or mobile activity. Reach it
 *       through {@link org.flixelgdx.Flixel#window Flixel.window}.</li>
 *   <li>{@link org.flixelgdx.host.FlixelHostIntegration FlixelHostIntegration}: notifications, the clipboard, file
 *       pickers, displays, battery, and language settings. Reach it through
 *       {@link org.flixelgdx.Flixel#host Flixel.host}.</li>
 *   <li>{@link org.flixelgdx.host.FlixelAlerter FlixelAlerter}: message dialogs. Reach it through
 *       {@link org.flixelgdx.Flixel#alert Flixel.alert}.</li>
 *   <li>{@link org.flixelgdx.host.FlixelHaptics FlixelHaptics}: vibration. Reach it through
 *       {@link org.flixelgdx.Flixel#haptics Flixel.haptics}.</li>
 *   <li>{@link org.flixelgdx.host.FlixelMonitor FlixelMonitor}: one display attached to the device.</li>
 *   <li>{@link org.flixelgdx.host.FlixelPlatform FlixelPlatform},
 *       {@link org.flixelgdx.host.FlixelCpuArchitecture FlixelCpuArchitecture},
 *       {@link org.flixelgdx.host.FlixelBatteryState FlixelBatteryState}, and
 *       {@link org.flixelgdx.host.FlixelThermalState FlixelThermalState}: facts about the device.</li>
 * </ul>
 *
 * @see org.flixelgdx.Flixel#host
 * @see org.flixelgdx.Flixel#window
 */
package org.flixelgdx.host;
