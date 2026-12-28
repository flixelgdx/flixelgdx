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
///     .add("levels/forest.json", "music/forest.ogg")
///     .add("tiles/forest.png")
///     .add("sounds/birds.ogg");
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
/// A group belongs to the first manager it is queued on. Paths added after that are queued right away.
public final class FlixelAssetGroup {

  /// The member paths, in the order they were added.
  @NotNull
  final FlixelArray<String> paths = new FlixelArray<>();

  /// The dependencies each member was added with, parallel to [#paths]; `null` for none.
  @NotNull
  final FlixelArray<String[]> dependencies = new FlixelArray<>();

  /// The options each member was added with, parallel to [#paths]; `null` for none.
  @NotNull
  final FlixelArray<FlixelAssetParams> params = new FlixelArray<>();

  /// The handle each member holds a reference to while queued, parallel to [#paths]; `null` when not held.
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
  /// Adding a path that is already in the group does nothing. When the group is already queued, the asset is queued
  /// right away.
  ///
  /// @param path Asset path.
  /// @return This group, for chaining.
  @NotNull
  public FlixelAssetGroup add(@NotNull String path) {
    return add(path, (String[]) null);
  }

  /// Adds an asset with options, as with [FlixelAssetManager#queue(String, FlixelAssetParams)].
  ///
  /// Adding a path that is already in the group does nothing, even with other options.
  ///
  /// @param path Asset path.
  /// @param options The options to load it with, or `null` for none.
  /// @return This group, for chaining.
  @NotNull
  public FlixelAssetGroup add(@NotNull String path, @Nullable FlixelAssetParams options) {
    return addMember(path, null, options);
  }

  /// Adds an asset that needs other assets, as with [FlixelAssetManager#queue(String, String...)].
  ///
  /// The dependencies are loaded with the group but are not members themselves; they are freed with the asset that needs
  /// them.
  ///
  /// @param path Asset path.
  /// @param dependencies Paths of the assets it needs.
  /// @return This group, for chaining.
  @NotNull
  public FlixelAssetGroup add(@NotNull String path, @Nullable String... dependencies) {
    return addMember(path, dependencies != null && dependencies.length > 0 ? dependencies.clone() : null, null);
  }

  /// Returns whether `path` is a member of the group.
  ///
  /// @param path Asset path.
  /// @return `true` if it was added.
  public boolean contains(@NotNull String path) {
    return paths.contains(FlixelAssetPaths.normalizeAssetPath(path), false);
  }

  /// Returns the path of the member at `index`, in the order members were added.
  ///
  /// @param index The member's index, from `0` to [#getSize()] minus one.
  /// @return The member's normalized path.
  /// @throws IndexOutOfBoundsException if `index` is out of range.
  @NotNull
  public String getPath(int index) {
    return paths.get(index);
  }

  /// Returns how far the group's members are, from `0` to `1`.
  ///
  /// Each member counts by its [weight][FlixelAssetManager#getWeight(String)] (its file size by default), and counts as
  /// done once it is loaded or has failed. An empty group is always done.
  ///
  /// @return Progress fraction; `0` while the group has not been queued.
  public float getProgress() {
    if (paths.isEmpty()) {
      return 1f;
    }
    FlixelAssetManager owner = assets;
    if (owner == null) {
      return 0f;
    }
    long total = 0L;
    long done = 0L;
    for (int i = 0; i < paths.getSize(); i++) {
      String path = paths.get(i);
      long weight = Math.max(1L, owner.getWeight(path));
      total += weight;
      if (isSettled(owner.getState(path))) {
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
      return paths.isEmpty();
    }
    for (int i = 0; i < paths.getSize(); i++) {
      if (!isSettled(owner.getState(paths.get(i)))) {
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
      return paths.isEmpty();
    }
    for (int i = 0; i < paths.getSize(); i++) {
      if (owner.getState(paths.get(i)) != FlixelAssetState.LOADED) {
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
    for (int i = 0; i < paths.getSize(); i++) {
      if (owner.getState(paths.get(i)) == FlixelAssetState.FAILED) {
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
    for (int i = 0; i < paths.getSize(); i++) {
      FlixelAssetError error = owner.getError(paths.get(i));
      if (error != null) {
        out.add(error);
      }
    }
  }

  /// Returns how many assets are in the group, not counting the dependencies they were added with.
  ///
  /// @return The number of members.
  public int getSize() {
    return paths.getSize();
  }

  /// Returns whether the group has been queued on a manager.
  ///
  /// @return `true` once [FlixelAssetManager#queue(FlixelAssetGroup)] has been called with it.
  public boolean isQueued() {
    return assets != null;
  }

  /// Adds one member and queues it right away when the group is already queued.
  @NotNull
  private FlixelAssetGroup addMember(@NotNull String path, @Nullable String[] memberDependencies,
      @Nullable FlixelAssetParams memberParams) {
    String key = FlixelAssetPaths.normalizeAssetPath(Objects.requireNonNull(path, "path cannot be null."));
    if (paths.contains(key, false)) {
      return this;
    }
    paths.add(key);
    dependencies.add(memberDependencies);
    params.add(memberParams);
    held.add(null);
    FlixelAssetManager owner = assets;
    if (owner != null) {
      owner.queueMember(this, paths.getSize() - 1);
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
