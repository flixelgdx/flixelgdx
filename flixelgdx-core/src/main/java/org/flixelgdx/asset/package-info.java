/// Asset loading and lifecycle for FlixelGDX.
///
/// **[FlixelAssetManager][org.flixelgdx.asset.FlixelAssetManager]**: The centralized asset system. It is an abstract
/// class holding the whole loading pipeline, and each platform extends it to choose how work is scheduled (worker
/// threads on desktop and Android, browser decoding on web). It maintains a single handle cache as the source of truth
/// at runtime and loads everything through the [FlixelFiles][org.flixelgdx.file.FlixelFiles] seam. Game code reaches it
/// through [Flixel.assets][org.flixelgdx.Flixel#assets].
///
/// **[FlixelAsset][org.flixelgdx.asset.FlixelAsset]**: The unified handle for any asset, with reference counting.
/// [FlixelGraphic][org.flixelgdx.graphics.FlixelGraphic] implements `FlixelAsset<FlixelGraphic>` directly; other types
/// such as text use the generic [FlixelDefaultAsset][org.flixelgdx.asset.FlixelDefaultAsset].
///
/// **[FlixelAssetLoader][org.flixelgdx.asset.FlixelAssetLoader]**: The two-stage loader interface for registering custom
/// asset types. There is one loader per file extension; register it with
/// [FlixelAssetManager.registerLoader(...)][org.flixelgdx.asset.FlixelAssetManager#registerLoader(String, FlixelAssetLoader)].
/// Stage one may run on a worker thread on platforms that support multithreading.
///
/// **Basic workflow:**
///
/// ```java
/// // Loading state.
/// Flixel.assets.queue(Flixel.files.internal("images/player.png"));
/// while (!Flixel.assets.update()) { ... }
/// // Game state.
/// FlixelAsset<FlixelGraphic> asset = Flixel.assets.get(Flixel.files.internal("images/player.png"));
/// asset.retain();
/// sprite.loadGraphic(asset.get());
/// // destroy().
/// asset.release();
/// ```
///
/// @see org.flixelgdx.asset.FlixelAssetManager
/// @see org.flixelgdx.Flixel#assets
package org.flixelgdx.asset;
