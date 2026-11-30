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
package org.flixelgdx.tween;

import org.flixelgdx.FlixelManagers;
import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelIdentityMap;
import org.flixelgdx.collections.FlixelPool;
import org.flixelgdx.signal.FlixelSignalData.StateSwitchSignalData;
import org.flixelgdx.tween.settings.FlixelTweenSettings;
import org.flixelgdx.tween.settings.FlixelTweenType;
import org.flixelgdx.tween.type.FlixelGoalTween;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Manager class for handling a list of active {@link FlixelTween}s.
 *
 * <p>Normally used via {@link FlixelTween#getGlobalManager()} or the static helpers on {@link FlixelTween} (e.g.
 * {@link FlixelTween#updateTweens}, {@link FlixelTween#registerTweenType}) rather than instantiating separately.
 * Adding a tween via {@link #addTween(FlixelTween)} automatically starts it.
 *
 * <p>Uses a registry: each tween type is registered with a pool factory. Registered types can be
 * obtained via {@link #obtainTween(Class, Supplier)}. Call
 * {@link #clearPools()} when clearing state (e.g. on state switch) to release pooled instances.
 *
 * <p>Active tweens use an unordered {@link FlixelArray}: removals swap with the last element (no
 * snapshot copy-on-write), so the per-frame update path stays allocation-free even when tweens
 * finish and unregister.
 */
public class FlixelTweenManager implements FlixelManagers.Manager {

  /** Active tweens; unordered so {@link #removeTween} is O(1) without snapshot copies. */
  protected final FlixelArray<FlixelTween> activeTweens = new FlixelArray<>(FlixelTween[]::new, false, 16);

  /** Registry: tween class to its pool registration. */
  private final FlixelIdentityMap<Class<? extends FlixelTween>, TweenTypeRegistration> registry =
      new FlixelIdentityMap<>();

  /**
   * Registers a tween type with a pool factory for creating new tween instances when the pool is empty.
   * Register all tween types (including custom ones) before using {@link #obtainTween(Class, Supplier)} with
   * that tween class.
   *
   * @param tweenClass The tween class (e.g. {@link FlixelGoalTween}{@code .class}).
   * @param poolFactory A supplier that creates a new tween instance when the pool is empty.
   * @param <T> The tween type.
   * @return The same manager, for chaining.
   * @throws IllegalArgumentException if the tween type is already registered.
   */
  public <T extends FlixelTween> FlixelTweenManager registerTweenType(
      Class<T> tweenClass,
      Supplier<T> poolFactory) {
    FlixelPool<FlixelTween> pool = new FlixelPool<>() {
      @Override
      protected @NotNull FlixelTween newObject() {
        return poolFactory.get();
      }
    };
    if (registry.containsKey(tweenClass)) {
      throw new IllegalArgumentException("Tween type " + tweenClass.getName() + " is already registered.");
    }
    registry.put(tweenClass, new TweenTypeRegistration(pool));
    return this;
  }

  /**
   * Adds the tween to this manager and starts it immediately.
   *
   * @param tween The tween to add and start.
   * @return The same tween, for chaining.
   */
  public FlixelTween addTween(FlixelTween tween) {
    if (tween == null) {
      return null;
    }

    activeTweens.add(tween);
    tween.manager = this;
    return tween.start();
  }

  /**
   * Updates all active tweens that are stored and updated in {@code this} manager.
   *
   * <p>The finish pass runs in reverse order so {@link FlixelTween#finish()} can remove tweens
   * (swap-with-last removal) without skipping entries.
   *
   * @param elapsed The amount of time that has passed since the last frame.
   */
  public void update(float elapsed) {
    FlixelTween[] items = activeTweens.getItems();
    int n = activeTweens.getSize();
    for (int i = 0; i < n; i++) {
      FlixelTween tween = items[i];
      if (tween == null || !tween.isActive()) {
        continue;
      }
      tween.update(elapsed);
    }

    for (int i = activeTweens.getSize() - 1; i >= 0; i--) {
      FlixelTween tween = activeTweens.getItems()[i];
      if (tween != null && tween.isFinished()) {
        if (tween.manager != this) {
          continue;
        }
        tween.finish();
      }
    }
  }

  /**
   * Obtains a tween of the given type from the registry's pool. The returned instance is reset;
   * the caller must set {@link FlixelTween#setTweenSettings} and any type-specific state (for
   * example {@link FlixelGoalTween#setObject(Object)})
   * before {@link #addTween(FlixelTween)}. The {@code factory} is only used when the type is not
   * registered; registered types ignore the supplier and use the pool's {@code newObject()} method.
   *
   * @param <T> The tween subtype to obtain.
   * @param type The tween class (e.g. {@link FlixelGoalTween}.class).
   * @param factory Fallback factory when the type is not registered or the pool is empty.
   * @return A reset tween of type {@code T}, either from the pool or from {@code factory}.
   */
  @SuppressWarnings("unchecked")
  public <T extends FlixelTween> T obtainTween(Class<T> type, Supplier<T> factory) {
    return (T) getPool(type).obtain();
  }

  /**
   * Remove an {@link FlixelTween} from {@code this} manager.
   * When {@code destroy} is true, the tween is reset and returned to its type's pool if registered.
   *
   * @param tween The tween to remove.
   * @param destroy If true, reset the tween and free it to the pool (if its type is registered).
   * @return The removed tween.
   */
  public FlixelTween removeTween(FlixelTween tween, boolean destroy) {
    if (tween == null) {
      return null;
    }

    tween.setActive(false);
    activeTweens.removeValue(tween, true);

    if (destroy) {
      getPool(tween.getClass()).free(tween);
    }

    return tween;
  }

  /**
   * Returns the pool for the given tween type.
   *
   * @param tweenClass The tween class whose pool to retrieve.
   * @return The pool for the given type.
   */
  public FlixelPool<FlixelTween> getPool(Class<? extends FlixelTween> tweenClass) {
    return getRegistration(tweenClass).pool();
  }

  /** Clears all object pools for every registered tween type. */
  public void clearPools() {
    for (FlixelIdentityMap.Entry<Class<? extends FlixelTween>, TweenTypeRegistration> e : registry.entries()) {
      e.value.pool().clear();
    }
  }

  public FlixelArray<FlixelTween> getActiveTweens() {
    return activeTweens;
  }

  /**
   * Cancels all active tweens matching {@code object} and optional field paths (OR semantics).
   * When {@code fieldPaths} is empty, matches any tween {@link FlixelTween#isTweenOf(Object, String)} on {@code object} with a null/empty field.
   *
   * @param object Non-null root instance (same as passed to {@link FlixelTween#isTweenOf(Object, String)}).
   * @param fieldPaths Optional goal keys or dotted paths; empty means match all fields on {@code object}.
   */
  public void cancelTweensOf(Object object, String... fieldPaths) {
    if (object == null) {
      throw new IllegalArgumentException("Object to cancel tweens of cannot be null");
    }
    for (int i = activeTweens.getSize() - 1; i >= 0; i--) {
      FlixelTween tween = activeTweens.getItems()[i];
      if (tween == null || !tween.isActive()) {
        continue;
      }
      if (matchesTweenOf(tween, object, fieldPaths)) {
        tween.cancel();
      }
    }
  }

  /**
   * Completes matching tweens in one step (large delta). Non-{@link FlixelTweenType#isLooping() looping} tweens only.
   * {@link FlixelTweenSettings#getOnComplete()} runs when
   * {@link FlixelTween#finish()} is invoked after the tween reports finished.
   *
   * @param object The object to complete tweens of.
   * @param fieldPaths The field paths to complete tweens of.
   * @throws NullPointerException If the object is null.
   * @throws IllegalArgumentException If the object is null.
   */
  public void completeTweensOf(@NotNull Object object, String... fieldPaths) {
    if (object == null) {
      throw new IllegalArgumentException("Object to complete tweens of cannot be null");
    }
    // Iterate in reverse to avoid issues with ONESHOT tweens calling removeTween() from finish(), which shrinks the list.
    // Forward iteration would skip the tween that shifted into the index we just advanced past (same pattern as cancelTweensOf()).
    for (int i = activeTweens.getSize() - 1; i >= 0; i--) {
      FlixelTween tween = activeTweens.getItems()[i];
      if (tween == null || !tween.isActive()) {
        continue;
      }
      if (!matchesTweenOf(tween, object, fieldPaths)) {
        continue;
      }
      FlixelTweenSettings settings = tween.getTweenSettings();
      if (settings != null && settings.getType().isLooping()) {
        continue;
      }
      tween.update(Float.MAX_VALUE);
      if (tween.isFinished()) {
        tween.finish();
      }
    }
  }

  /**
   * Completes all active non-looping tweens.
   */
  public void completeAll() {
    for (int i = activeTweens.getSize() - 1; i >= 0; i--) {
      FlixelTween tween = activeTweens.getItems()[i];
      if (tween == null || !tween.isActive()) {
        continue;
      }
      FlixelTweenSettings settings = tween.getTweenSettings();
      if (settings != null && settings.getType().isLooping()) {
        continue;
      }
      tween.update(Float.MAX_VALUE);
      if (tween.isFinished()) {
        tween.finish();
      }
    }
  }

  /**
   * Completes all active tweens assignable to {@code type} (non-looping only).
   *
   * @param type The type of tween to complete.
   * @throws NullPointerException If the type is null.
   * @throws IllegalArgumentException If the type is null.
   */
  public void completeTweensOfType(Class<? extends FlixelTween> type) {
    if (type == null) {
      throw new IllegalArgumentException("Type to complete tweens of cannot be null");
    }
    for (int i = activeTweens.getSize() - 1; i >= 0; i--) {
      FlixelTween tween = activeTweens.getItems()[i];
      if (tween == null || !tween.isActive() || !type.isInstance(tween)) {
        continue;
      }
      FlixelTweenSettings settings = tween.getTweenSettings();
      if (settings != null && settings.getType().isLooping()) {
        continue;
      }
      tween.update(Float.MAX_VALUE);
      if (tween.isFinished()) {
        tween.finish();
      }
    }
  }

  /**
   * Returns whether any active tween matches {@code object} and optional {@code fieldPaths} (OR).
   *
   * @param object The object to check for tweens of.
   * @param fieldPaths The field paths to check for tweens of.
   * @return {@code true} if the manager contains tweens of the given object and field paths.
   * @throws NullPointerException If the object is null.
   * @throws IllegalArgumentException If the object is null.
   */
  public boolean containsTweensOf(Object object, String... fieldPaths) {
    if (object == null) {
      throw new IllegalArgumentException("Object to check for tweens of cannot be null");
    }
    for (int i = 0; i < activeTweens.getSize(); i++) {
      FlixelTween tween = activeTweens.getItems()[i];
      if (tween != null && tween.isActive() && matchesTweenOf(tween, object, fieldPaths)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Invokes {@code action} for each active tween. Iteration is from the end of the backing array
   * downward so {@code action} may cancel or remove tweens without skipping entries.
   *
   * @param action The action to invoke for each active tween.
   * @throws NullPointerException If the action is null.
   */
  public void forEach(Consumer<FlixelTween> action) {
    if (action == null) {
      throw new IllegalArgumentException("Action cannot be null");
    }
    for (int i = activeTweens.getSize() - 1; i >= 0; i--) {
      FlixelTween tween = activeTweens.getItems()[i];
      if (tween != null) {
        action.accept(tween);
      }
    }
  }

  /**
   * Clears the registry of all registered tween types and their respective pools.
   *
   * <p>It is advised to <strong>only call this if you know what you are doing</strong>, as
   * this will include the default registered tween types. If you call this, you will need to
   * register the tween types again.
   */
  public void resetRegistry() {
    for (int i = activeTweens.getSize() - 1; i >= 0; i--) {
      FlixelTween t = activeTweens.getItems()[i];
      if (t != null) {
        t.cancel();
      }
    }
    clearPools();
    activeTweens.clear();
    registry.clear();
  }

  /** Cancels every active tween of this manager. */
  public void cancelAll() {
    for (int i = activeTweens.getSize() - 1; i >= 0; i--) {
      FlixelTween t = activeTweens.get(i);
      if (t != null) {
        t.cancel();
      }
    }
  }

  /**
   * Cancels every tween and clears the pools when a state switch asks for it, after the old state
   * was destroyed.
   *
   * @param data Says through {@link StateSwitchSignalData#clearTweens()} whether to clear the tweens.
   */
  @Override
  public void onStateSwitch(@NotNull StateSwitchSignalData data) {
    if (data.clearTweens()) {
      cancelAll();
      clearPools();
    }
  }

  /**
   * Cancels every tween, clears the pools, and clears the registry of tween types when the game
   * closes. See {@link #resetRegistry()}.
   */
  @Override
  public void destroy() {
    cancelAll();
    clearPools();
    resetRegistry();
  }

  private static boolean matchesTweenOf(FlixelTween tween, Object object, String[] fieldPaths) {
    if (fieldPaths == null || fieldPaths.length == 0) {
      return tween.isTweenOf(object, null);
    }
    for (String path : fieldPaths) {
      if (path == null) {
        if (tween.isTweenOf(object, null)) {
          return true;
        }
      } else if (tween.isTweenOf(object, path)) {
        return true;
      }
    }
    return false;
  }

  private TweenTypeRegistration getRegistration(Class<? extends FlixelTween> tweenClass) {
    TweenTypeRegistration reg = registry.get(tweenClass);
    if (reg == null) {
      throw new IllegalArgumentException("Tween type \"" + tweenClass.getName() + "\" is not registered. "
          + "Register it with FlixelTween.registerTweenType(...) or FlixelTweenManager.registerTweenType(...).");
    }
    return reg;
  }

  @Override
  public int getOrder() {
    return ORDER_TWEENS;
  }

  @NotNull
  @Override
  public String getName() {
    return "flixel.tweens";
  }

  /**
   * Registry entry for a tween type: the object pool used for tween reuse.
   *
   * @param pool The object pool for recycling tween instances.
   */
  public record TweenTypeRegistration(FlixelPool<FlixelTween> pool) {
  }
}
