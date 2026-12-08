/**
 * The asset list behind the debugger's Assets panel, and the viewers that show each kind of loaded asset.
 *
 * <p>{@link org.flixelgdx.debug.assets.FlixelDebugAssets FlixelDebugAssets}, reached as {@code Flixel.debug.assets},
 * lists every asset the asset manager has loaded. Each asset is shown by the first
 * {@link org.flixelgdx.debug.assets.FlixelDebugAssetViewer FlixelDebugAssetViewer} that accepts it, newest first,
 * and by {@link org.flixelgdx.debug.assets.FlixelDebugFallbackViewer FlixelDebugFallbackViewer} when none does.
 *
 * <p>The built-in viewers cover what the asset manager loads by default:
 *
 * <ul>
 *   <li>{@link org.flixelgdx.debug.assets.FlixelDebugTextureViewer FlixelDebugTextureViewer}: pictures, with their
 *       size, format, GPU memory, sprite count, and a preview.</li>
 *   <li>{@link org.flixelgdx.debug.assets.FlixelDebugSoundViewer FlixelDebugSoundViewer}: sounds, with buttons that
 *       play them on the device the game runs on.</li>
 *   <li>{@link org.flixelgdx.debug.assets.FlixelDebugTextViewer FlixelDebugTextViewer}: text files, such as
 *       {@code .json} and {@code .xml}, with their contents.</li>
 * </ul>
 *
 * <p>Think of a museum catalog and its experts: the list says what is in the building, and each viewer is the expert
 * who knows how to present one kind of item. To show a kind of asset your game loads with its own loader, implement
 * a viewer and register it:
 *
 * <pre>{@code
 * Flixel.debug.assets.register(new LevelViewer());
 * }</pre>
 */
package org.flixelgdx.debug.assets;
