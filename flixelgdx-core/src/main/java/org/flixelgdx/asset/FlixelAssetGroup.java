/*
 * MIT License
 *
 * Copyright (c) 2026 stringdotjar
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.flixelgdx.asset;

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.file.FlixelFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/// A named set of assets that are queued, tracked, and unloaded together, such as everything one level needs.
///
/// Think of it as a shopping list: you write down everything the level needs, hand the whole list to the asset manager
/// with [FlixelAssetManager#queue(FlixelAssetGroup)], and then ask the list itself how far along the shopping is. Keep
/// the group in a field so you can check on it and free it later:
///
/// ```java
/// private final FlixelAssetGroup forest = new FlixelAssetGroup("forest")
///     .add(Flixel.files.internal("levels/forest.json"), Flixel.files.internal("music/forest.ogg"))
///     .add(Flixel.files.internal("tiles/forest.png"))
///     .add(Flixel.files.internal("sounds/birds.ogg"));
///
/// @Override
/// public void create() {
///   super.create();
///   Flixel.assets.queue(forest);
/// }
///
/// @Override
/// public void update(float elapsed) {
///   super.update(elapsed);
///   Flixel.assets.update(10);
///   bar.setValue(forest.getProgress());
///   if (forest.isDone()) {
///     Flixel.switchState(ForestState::new);
///   }
/// }
///
/// // Later, when leaving the forest for good:
/// Flixel.assets.unload(forest);
/// ```
///
/// While it is queued, the group holds a reference to each of its assets (see
/// [FlixelAsset#retain()]). [FlixelAssetManager#unload(FlixelAssetGroup)] releases them and unloads only the assets
/// nothing else still uses, so two groups can safely share a texture.
///
/// A group belongs to the first manager it is queued on. Files added after that are queued right away.
public final class FlixelAssetGroup {

  /// The member files, in the order they were added.
  @NotNull
  final FlixelArray<FlixelFile> files = new FlixelArray<>();

  /// The key of each member, parallel to [#files]. Kept so that checking progress every frame does not build strings.
  @NotNull
  final FlixelArray<String> keys = new FlixelArray<>();

  /// The dependencies each member was added with, parallel to [#files]; `null` for none.
  @NotNull
  final FlixelArray<FlixelFile[]> dependencies = new FlixelArray<>();

  /// The options each member was added with, parallel to [#files]; `null` for none.
  @NotNull
  final FlixelArray<FlixelAssetParams> params = new FlixelArray<>();

  /// The handle each member holds a reference to while queued, parallel to [#files]; `null` when not held.
  @NotNull
  final FlixelArray<FlixelAsset<?>> held = new FlixelArray<>();

  /// The manager the group was queued on, or `null` before it is queued.
  @Nullable
  FlixelAssetManager assets;

  @NotNull
  private final String name;

  /// Creates an empty, unnamed group.
  public FlixelAssetGroup() {
    this("group");
  }

  /// Creates an empty group with a name, which shows up in logs and diagnostics.
  ///
  /// @param name The group's name, such as `"forest"`.
  public FlixelAssetGroup(@NotNull String name) {
    this.name = Objects.requireNonNull(name, "name cannot be null.");
  }

  /// Adds an asset to the group.
  ///
  /// Adding a file that is already in the group does nothing. When the group is already queued, the asset is queued
  /// right away.
  ///
  /// @param file The asset's file.
  /// @return This group, for chaining.
  @NotNull
  public FlixelAssetGroup add(@NotNull FlixelFile file) {
    return addMember(file, null, null);
  }

  /// Adds an asset with options, as with [FlixelAssetManager#queue(FlixelFile, FlixelAssetParams)].
  ///
  /// Adding a file that is already in the group does nothing, even with other options.
  ///
  /// @param file The asset's file.
  /// @param options The options to load it with, or `null` for none.
  /// @return This group, for chaining.
  @NotNull
  public FlixelAssetGroup add(@NotNull FlixelFile file, @Nullable FlixelAssetParams options) {
    return addMember(file, null, options);
  }

  /// Adds an asset that needs other assets, as with [FlixelAssetManager#queue(FlixelFile, FlixelFile...)].
  ///
  /// The dependencies are loaded with the group but are not members themselves; they are freed with the asset that needs
  /// them.
  ///
  /// @param file The asset's file.
  /// @param dependencies The files of the assets it needs.
  /// @return This group, for chaining.
  @NotNull
  public FlixelAssetGroup add(@NotNull FlixelFile file, @Nullable FlixelFile... dependencies) {
    return addMember(file, dependencies != null && dependencies.length > 0 ? dependencies.clone() : null, null);
  }

  /// Returns whether `file` is a member of the group.
  ///
  /// @param file The asset's file.
  /// @return `true` if it was added.
  public boolean contains(@NotNull FlixelFile file) {
    return keys.contains(file.getKey(), false);
  }

  /// Returns the file of the member at `index`, in the order members were added.
  ///
  /// @param index The member's index, from `0` to [#getSize()] minus one.
  /// @return The file it was added with.
  /// @throws IndexOutOfBoundsException if `index` is out of range.
  @NotNull
  public FlixelFile getFile(int index) {
    return files.get(index);
  }

  /// Returns how far the group's members are, from `0` to `1`.
  ///
  /// Each member counts by its [weight][FlixelAssetManager#getWeight(FlixelFile)] (its file size by default), and counts as
  /// done once it is loaded or has failed. An empty group is always done.
  ///
  /// @return Progress fraction; `0` while the group has not been queued.
  public float getProgress() {
    if (files.isEmpty()) {
      return 1f;
    }
    FlixelAssetManager owner = assets;
    if (owner == null) {
      return 0f;
    }
    long total = 0L;
    long done = 0L;
    for (int i = 0; i < files.getSize(); i++) {
      String key = keys.get(i);
      long weight = Math.max(1L, owner.weightOf(key));
      total += weight;
      if (isSettled(owner.stateOf(key))) {
        done += weight;
      }
    }
    return (float) ((double) done / total);
  }

  /// Returns whether every member has either loaded or failed.
  ///
  /// Check [#getFailedCount()] afterward to tell a finished group apart from a broken one.
  ///
  /// @return `true` when nothing in the group is still loading; `false` while the group has not been queued.
  public boolean isDone() {
    FlixelAssetManager owner = assets;
    if (owner == null) {
      return files.isEmpty();
    }
    for (int i = 0; i < files.getSize(); i++) {
      if (!isSettled(owner.stateOf(keys.get(i)))) {
        return false;
      }
    }
    return true;
  }

  /// Returns whether every member is loaded and ready to use.
  ///
  /// @return `true` when all members are loaded.
  public boolean isLoaded() {
    FlixelAssetManager owner = assets;
    if (owner == null) {
      return files.isEmpty();
    }
    for (int i = 0; i < files.getSize(); i++) {
      if (owner.stateOf(keys.get(i)) != FlixelAssetState.LOADED) {
        return false;
      }
    }
    return true;
  }

  /// Returns how many members failed to load.
  ///
  /// @return The number of failed members.
  public int getFailedCount() {
    FlixelAssetManager owner = assets;
    if (owner == null) {
      return 0;
    }
    int count = 0;
    for (int i = 0; i < files.getSize(); i++) {
      if (owner.stateOf(keys.get(i)) == FlixelAssetState.FAILED) {
        count++;
      }
    }
    return count;
  }

  /// Fills `out` with the error of every failed member, clearing any previous contents first.
  ///
  /// @param out The array to fill; cleared before populating.
  public void getErrors(@NotNull FlixelArray<FlixelAssetError> out) {
    out.clear();
    FlixelAssetManager owner = assets;
    if (owner == null) {
      return;
    }
    for (int i = 0; i < files.getSize(); i++) {
      FlixelAssetError error = owner.errorOf(keys.get(i));
      if (error != null) {
        out.add(error);
      }
    }
  }

  /// Returns how many assets are in the group, not counting the dependencies they were added with.
  ///
  /// @return The number of members.
  public int getSize() {
    return files.getSize();
  }

  /// Returns whether the group has been queued on a manager.
  ///
  /// @return `true` once [FlixelAssetManager#queue(FlixelAssetGroup)] has been called with it.
  public boolean isQueued() {
    return assets != null;
  }

  /// Adds one member and queues it right away when the group is already queued.
  @NotNull
  private FlixelAssetGroup addMember(@NotNull FlixelFile file, @Nullable FlixelFile[] memberDependencies,
      @Nullable FlixelAssetParams memberParams) {
    String key = Objects.requireNonNull(file, "file cannot be null.").getKey();
    if (keys.contains(key, false)) {
      return this;
    }
    files.add(file);
    keys.add(key);
    dependencies.add(memberDependencies);
    params.add(memberParams);
    held.add(null);
    FlixelAssetManager owner = assets;
    if (owner != null) {
      owner.queueMember(this, files.getSize() - 1);
    }
    return this;
  }

  private static boolean isSettled(@NotNull FlixelAssetState state) {
    return state == FlixelAssetState.LOADED || state == FlixelAssetState.FAILED;
  }

  @NotNull
  public String getName() {
    return name;
  }
}
