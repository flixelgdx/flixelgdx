/**
 * Persistent, JSON-backed save data for storing game progress between sessions.
 *
 * <p>Saving in FlixelGDX works like a simple key-value notebook. You open a named notebook
 * (called "binding"), write whatever you want into it, and close it (called "flushing") to
 * persist the data. The next time the game starts, you open the same notebook and
 * your data is there waiting. The only class you need for this is
 * {@link org.flixelgdx.save.FlixelSave FlixelSave}, which the framework makes available
 * globally as {@link org.flixelgdx.Flixel#save Flixel.save}.
 *
 * <h2>Core workflow</h2>
 * <p>Every save session follows the same three steps: bind, read/write, then flush.
 *
 * <ol>
 *   <li><b>Bind</b>: call {@link org.flixelgdx.save.FlixelSave#bind(String, String) FlixelSave.bind(...)}
 *     to open a named save file. Binding also loads any previously saved data automatically, so you can
 *     start reading immediately after binding.</li>
 *   <li><b>Read and write</b>: access entries through the public
 *     {@link org.flixelgdx.save.FlixelSave#data FlixelSave.data} map, or use the typed convenience
 *     methods ({@link org.flixelgdx.save.FlixelSave#getInt(String, int) getInt(...)},
 *     {@link org.flixelgdx.save.FlixelSave#getFloat(String, float) getFloat(...)},
 *     {@link org.flixelgdx.save.FlixelSave#getBool(String, boolean) getBool(...)},
 *     {@link org.flixelgdx.save.FlixelSave#getString(String, String) getString(...)})
 *     when reading values back.</li>
 *   <li><b>Flush</b>: call {@link org.flixelgdx.save.FlixelSave#flush() FlixelSave.flush()} to
 *     write the current state of {@code data} to storage. Nothing is saved until you flush.</li>
 * </ol>
 *
 * <pre>{@code
 * // In your FlixelState.create():
 * Flixel.save.bind("AwesomeGame", "slot1");
 *
 * int highScore = Flixel.save.getInt("highScore", 0);
 * if (score > highScore) {
 *   Flixel.save.data.put("highScore", score);
 *   Flixel.save.flush(); // Persist immediately.
 * }
 * }</pre>
 *
 * <h2>Save slots</h2>
 * <p>The second argument to {@code bind(...)} is an optional slot discriminator. Slots let you
 * maintain several independent save files under the same game name (for example, one per player
 * profile or difficulty mode). Each {@code (name, slot)} pair maps to a separate save.
 *
 * <pre>{@code
 * // Three independent save files for three player profiles.
 * Flixel.save.bind("AwesomeGame", "profile1");
 * Flixel.save.bind("AwesomeGame", "profile2");
 * Flixel.save.bind("AwesomeGame", "profile3");
 * }</pre>
 *
 * <p>Pass {@code null} as the slot when you only need a single save file:
 *
 * <pre>{@code
 * Flixel.save.bind("AwesomeGame", null);
 * }</pre>
 *
 * <h2>Where saves are stored</h2>
 * <p>{@code FlixelSave} never touches storage itself. It turns {@code data} into JSON text and
 * hands it to a {@link org.flixelgdx.save.FlixelSaveHandler FlixelSaveHandler}, a small
 * interface with four methods: read, write, delete, and exists. Each platform installs its own
 * handler on {@link org.flixelgdx.save.FlixelSave#defaultHandler FlixelSave.defaultHandler} before the game starts:
 *
 * <ul>
 *   <li><b>Windows</b>: {@code %APPDATA%\Company\saves\}</li>
 *   <li><b>macOS</b>: {@code ~/Library/Application Support/Company/saves/}</li>
 *   <li><b>Linux</b>: {@code $XDG_DATA_HOME/Company/saves/}</li>
 *   <li><b>Android</b>: the app's private storage, under {@code Company/Title/saves/}</li>
 *   <li><b>Web</b>: the browser's {@code localStorage}, under keys starting with
 *     {@code flixel:Company:Title:}</li>
 * </ul>
 *
 * <p>On desktop, {@code bind("AwesomeGame", "slot1")} is stored as
 * {@code Company/saves/AwesomeGame.slot1.json}. Every game from the same company shares that folder, so
 * always bind with a name that is unique to your game.
 *
 * <p>The company name set in {@link org.flixelgdx.FlixelConfig FlixelConfig} is required so
 * the framework can find the correct location. When a save object uses the default handler, the
 * bind method will log an error and return {@code false} if the company name has not been set.
 *
 * <p>To keep one save somewhere else entirely (for example a cloud-sync service, a custom folder,
 * or an in-memory store in tests) give that save object its own handler, either when creating it
 * with {@link org.flixelgdx.save.FlixelSave#FlixelSave(org.flixelgdx.save.FlixelSaveHandler) new FlixelSave(handler)}
 * or later with {@link org.flixelgdx.save.FlixelSave#setHandler(org.flixelgdx.save.FlixelSaveHandler) setHandler(handler)}.
 * Only that object changes, and no company name check is performed for it. A {@code null} handler
 * is always rejected.
 *
 * <pre>{@code
 * FlixelSave cloud = new FlixelSave(new MyCloudSaveHandler());
 * cloud.bind("AwesomeGame", "slot1");
 * }</pre>
 *
 * <h2>Saving before the game is stopped</h2>
 * <p>Browsers and phones rarely shut a game down cleanly. A closed tab or an app swiped away from
 * the recent apps list is simply stopped, so {@link org.flixelgdx.Flixel.Signals#preGameClose}
 * may never run there. Flush whenever important data changes, or listen to
 * {@link org.flixelgdx.Flixel.Signals#gameSuspended}, which fires at the last moment each platform
 * reliably gives the game:
 *
 * <pre>{@code
 * Flixel.Signals.gameSuspended.add(data -> Flixel.save.flush());
 * }</pre>
 *
 * <h2>Checking whether data was loaded</h2>
 * <p>After binding, inspect
 * {@link org.flixelgdx.save.FlixelSave#getStatus() FlixelSave.getStatus()} to understand
 * what happened:
 *
 * <ul>
 *   <li>{@link org.flixelgdx.save.FlixelSaveStatus#EMPTY FlixelSaveStatus.EMPTY}: no file
 *     existed yet (for example on a first launch), or the file was empty.</li>
 *   <li>{@link org.flixelgdx.save.FlixelSaveStatus#OK FlixelSaveStatus.OK}: data was
 *     loaded or last flushed successfully.</li>
 *   <li>{@link org.flixelgdx.save.FlixelSaveStatus#ERROR FlixelSaveStatus.ERROR}: the file
 *     existed but could not be parsed, or the last flush failed.</li>
 * </ul>
 *
 * <pre>{@code
 * Flixel.save.bind("AwesomeGame", null);
 * if (Flixel.save.getStatus() == FlixelSaveStatus.EMPTY) {
 *   // First launch: write initial defaults.
 *   Flixel.save.data.put("highScore", 0);
 *   Flixel.save.data.put("musicVolume", 1.0f);
 *   Flixel.save.flush();
 * }
 * }</pre>
 *
 * <h2>Supported value types</h2>
 * <p>The {@code data} map accepts the following types as values:
 *
 * <ul>
 *   <li>{@code String}</li>
 *   <li>Any {@code Number} subclass ({@code int}, {@code float}, {@code double}, etc.)</li>
 *   <li>{@code Boolean}</li>
 *   <li>Nested {@link org.flixelgdx.collections.FlixelMap FlixelMap}{@code <String, Object>}
 *     objects for grouped data</li>
 *   <li>{@link org.flixelgdx.collections.FlixelArray FlixelArray}{@code <Object>} lists</li>
 * </ul>
 *
 * <p>Anything else is converted with {@code toString()} before writing, which means it will read
 * back as a {@code String}. Store structured data in nested maps instead.
 *
 * <h2>Merging data from another source</h2>
 * <p>Use {@link org.flixelgdx.save.FlixelSave#mergeData(org.flixelgdx.collections.FlixelMap, boolean, boolean) FlixelSave.mergeData(...)}
 * to copy entries from another map into the save without overwriting the whole thing. This is
 * useful when applying defaults: merge a defaults map with {@code overwrite = false} so existing
 * player progress is never replaced.
 *
 * <pre>{@code
 * FlixelMap<String, Object> defaults = new FlixelMap<>();
 * defaults.put("highScore", 0);
 * defaults.put("musicVolume", 1.0f);
 *
 * // Only adds keys that the player does not already have.
 * Flixel.save.mergeData(defaults, false, true);
 * }</pre>
 *
 * <h2>Erasing a save</h2>
 * <p>Call {@link org.flixelgdx.save.FlixelSave#erase() FlixelSave.erase()} to clear the
 * in-memory {@code data} map and delete the stored save. The save remains bound afterward,
 * so you can immediately start writing new data and flush again.
 *
 * <h2>Things to keep in mind</h2>
 * <ul>
 *   <li>Use {@code FlixelSave} from the main game thread only. There is no thread safety.</li>
 *   <li>This system is designed for small structured state: scores, settings, unlocks, and
 *     similar compact data. Do not store large binary blobs here; load those through
 *     {@link org.flixelgdx.Flixel#files Flixel.files} instead.</li>
 *   <li>Nothing is written to storage until you call {@link org.flixelgdx.save.FlixelSave#flush() flush()}.
 *     Forgetting to flush after writing is the most common save bug.</li>
 * </ul>
 *
 * @see org.flixelgdx.save.FlixelSave
 * @see org.flixelgdx.save.FlixelSaveStatus
 */
package org.flixelgdx.save;
