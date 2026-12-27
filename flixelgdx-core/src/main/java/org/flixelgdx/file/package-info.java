/// File and resource access for FlixelGDX.
///
/// This package is the platform-neutral seam FlixelGDX uses to open files. Game code never touches a file library
/// directly; it asks for a root through [Flixel.files][org.flixelgdx.Flixel#files], gets back a
/// [FlixelFile][org.flixelgdx.file.FlixelFile] handle, and reads from it. The active backend wires in the real
/// implementation before
/// [Flixel.start(...)][org.flixelgdx.Flixel#start(org.flixelgdx.FlixelGame,org.flixelgdx.boot.FlixelGameRunner)] runs,
/// so the same game code works across every platform FlixelGDX supports.
///
/// ## Key types
///
/// - [FlixelFiles][org.flixelgdx.file.FlixelFiles]: the file system entry point, accessed through
///   [Flixel.files][org.flixelgdx.Flixel#files]. Call one of its factory methods to get a handle rooted at the right
///   location for your use case.
/// - [FlixelFile][org.flixelgdx.file.FlixelFile] - a lightweight pointer to a single file or directory. It does nothing
///   until you query or read it; handles are cheap to create.
/// - [FlixelNoopFiles][org.flixelgdx.file.FlixelNoopFiles] and [FlixelNoopFile][org.flixelgdx.file.FlixelNoopFile]: safe
///   no-op defaults installed before a backend is ready. All reads return empty content and `exists()` returns `false`,
///   so headless tests and early startup code never crash.
/// - [FlixelMemoryFile][org.flixelgdx.file.FlixelMemoryFile]: a read-only file that lives in memory, such as one
///   unpacked by [FlixelFiles.zip(...)][org.flixelgdx.file.FlixelFiles#zip].
///
/// ## File roots
///
/// [FlixelFiles][org.flixelgdx.file.FlixelFiles] exposes five roots and one preference-aware root. Pick the one that
/// matches where the data lives:
///
/// - [internal][org.flixelgdx.file.FlixelFiles#internal(String)]: assets bundled with the game (the `assets/` folder).
///   This is the right root for images, sounds, fonts, and data files that ship with the build.
/// - [classpath][org.flixelgdx.file.FlixelFiles#classpath(String)]: resources embedded on the Java classpath. Used as a
///   fallback on desktop when assets are packaged inside a JAR.
/// - [external][org.flixelgdx.file.FlixelFiles#external(String)]: files under the user's home directory, for files that
///   must survive game reinstalls. Game save data has its own storage seam instead; see
///   [FlixelSaveHandler][org.flixelgdx.save.FlixelSaveHandler].
/// - [local][org.flixelgdx.file.FlixelFiles#local(String)]: files relative to the working directory where the
///   application was started. Handy for developer tooling and debug output.
/// - [absolute][org.flixelgdx.file.FlixelFiles#absolute(String)] - a file named by its full OS path. Use sparingly;
///   prefer the other roots when the location is predictable.
///
/// ## Reading a file
///
/// ```java
/// // Reading a bundled level file:
/// FlixelFile level = Flixel.files.internal("levels/world1.json");
/// if (level.exists()) {
///   String json = level.readString();
///   // parse json...
/// }
/// ```
///
/// ## Listing a directory
///
/// ```java
/// // Discovering every PNG in a bundled atlas folder:
/// FlixelFile[] frames = Flixel.files.internal("sprites/hero").list("png");
/// for (int i = 0; i < frames.length; i++) {
///   sheet.addFrame(frames[i].readBytes());
/// }
/// ```
///
/// ## Opening a zip archive
///
/// ```java
/// // Unpacking a mod into memory, on any platform:
/// Flixel.files.zip(Flixel.files.internal("mods/my_mod.zip"), (contents, error) -> {
///   if (error != null) {
///     Flixel.error("Could not open the mod: {}", error.getMessage());
///     return;
///   }
///   for (FlixelFile file : contents) {
///     Flixel.info("Found {}", file.getPath());
///   }
/// });
/// ```
///
/// ## Web platform note
///
/// On the HTML5 backend, [readBytes()][org.flixelgdx.file.FlixelFile#readBytes()] returns the raw encoded bytes from the
/// server (PNG, JPEG, OGG, and so on), not decoded pixel or PCM data. Code that needs decoded image data must go through
/// [FlixelAssetManager][org.flixelgdx.asset.FlixelAssetManager] so the browser's async decode path runs correctly.
/// Preload all images with `Flixel.assets.queue()` and poll `Flixel.assets.update()` in a loading state before reading
/// them.
///
/// @see org.flixelgdx.file.FlixelFiles
/// @see org.flixelgdx.file.FlixelFile
/// @see org.flixelgdx.Flixel#files
package org.flixelgdx.file;
