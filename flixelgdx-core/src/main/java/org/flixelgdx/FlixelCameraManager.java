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
package org.flixelgdx;

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelList;
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.math.FlixelRandom;
import org.flixelgdx.signal.FlixelSignalData.StateSwitchSignalData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Objects;

/**
 * The list of active {@link FlixelCamera cameras}, and the manager that keeps them in step with the game.
 *
 * <p>Think of it as the camera crew: it holds every camera, ordered back-to-front, sets up the
 * default camera when the game starts, moves every camera each frame (follow, shake, flash, fade),
 * refits them when the window changes size, and puts a fresh default camera in place on every
 * state switch. It is registered in {@link Flixel#managers} at {@link FlixelManager#ORDER_CAMERAS}
 * and reached through {@link Flixel#cameras}.
 *
 * <p>The first camera, {@code Flixel.cameras.first()}, is the main camera that the framework
 * follows and draws to by default. Add more cameras for split-screen, picture-in-picture, or a
 * separate UI layer. Cameras are drawn in list order, so a camera added later draws on top.
 *
 * <p>It also owns the overlay camera, which draws the global overlay on top of every game camera.
 * The overlay camera is never part of the list and its scroll is always zero, so anything drawn
 * with it lands at the same design-resolution coordinates no matter what the game cameras do.
 *
 * <p>Example:
 * <pre>{@code
 * // The main camera.
 * FlixelCamera main = Flixel.cameras.first();
 * main.follow(player);
 *
 * // A second camera for a UI layer, drawn on top of the main camera.
 * FlixelCamera ui = Flixel.cameras.add(new FlixelCamera(Flixel.getDesignWidth(), Flixel.getDesignHeight()));
 *
 * // Go back to a single default camera, for example after a split-screen section.
 * Flixel.cameras.reset();
 * }</pre>
 */
public class FlixelCameraManager implements FlixelManager, FlixelList<FlixelCamera> {

  /** The active cameras, ordered back-to-front. */
  private final FlixelArray<FlixelCamera> list = new FlixelArray<>(FlixelCamera[]::new);

  /** The camera that draws the global overlay. Created in {@link #create()}. */
  @Nullable
  private FlixelCamera overlayCamera;

  /** The scroll of every camera when the game was paused, restored when it resumes. */
  private float @Nullable [][] pauseScroll;

  /** The zoom of every camera when the game was paused, restored when it resumes. */
  private float @Nullable [] pauseZoom;

  /** Creates the default camera and the overlay camera, both sized to the design resolution. */
  @Override
  public void create() {
    list.clear();
    list.add(new FlixelCamera(Flixel.config.getWidth(), Flixel.config.getHeight()));
    overlayCamera = new FlixelCamera(Flixel.config.getWidth(), Flixel.config.getHeight());
  }

  /**
   * Replaces every camera with a single default camera that fits the current window.
   *
   * <p>{@link #onStateSwitch(StateSwitchSignalData)} calls this on every state switch, so each
   * state starts with one fresh camera. The old cameras are only removed, not destroyed.
   */
  public void reset() {
    FlixelCamera camera = new FlixelCamera(Flixel.config.getWidth(), Flixel.config.getHeight());
    camera.update(Flixel.graphics.getBackBufferWidth(), Flixel.graphics.getBackBufferHeight(),
        camera.centerCameraOnResize);
    list.clear();
    list.add(camera);
    // The pause snapshot refers to cameras that no longer exist, so drop it.
    pauseScroll = null;
    pauseZoom = null;
    if (Flixel.window.isTransparencyActive()) {
      Flixel.window.applyTransparencyBackdropOnly();
    }
  }

  /**
   * Adds a camera to the end of the list, so it draws on top of every camera already there.
   *
   * <p>The camera is returned, so it can be created, added, and stored in one line.
   *
   * @param camera The camera to add.
   * @param <T> The type of the camera.
   * @return The same camera.
   * @throws NullPointerException If {@code camera} is {@code null}.
   */
  @NotNull
  public <T extends FlixelCamera> T add(@NotNull T camera) {
    list.add(Objects.requireNonNull(camera, "camera"));
    return camera;
  }

  /**
   * Adds every camera of another list to the end of this one, keeping their order.
   *
   * @param cameras The cameras to add.
   * @throws NullPointerException If {@code cameras} or one of its cameras is {@code null}.
   */
  public void addAll(@NotNull FlixelList<? extends FlixelCamera> cameras) {
    for (int i = 0, n = cameras.getSize(); i < n; i++) {
      add(cameras.get(i));
    }
  }

  /**
   * Inserts a camera at the given index, so it draws above the cameras before it and below the
   * ones after it.
   *
   * @param index The position to insert at, from 0 to {@link #getSize()}.
   * @param camera The camera to insert.
   * @param <T> The type of the camera.
   * @return The same camera.
   * @throws NullPointerException If {@code camera} is {@code null}.
   * @throws IndexOutOfBoundsException If {@code index} is negative or greater than {@link #getSize()}.
   */
  @NotNull
  public <T extends FlixelCamera> T insert(int index, @NotNull T camera) {
    Objects.requireNonNull(camera, "camera");
    if (index < 0) {
      throw new IndexOutOfBoundsException("index " + index + " < 0");
    }
    list.insert(index, camera);
    return camera;
  }

  /**
   * Removes a camera from the list without destroying it.
   *
   * @param camera The camera to remove.
   * @return {@code true} if the camera was in the list.
   */
  public boolean remove(@Nullable FlixelCamera camera) {
    return remove(camera, false);
  }

  /**
   * Removes a camera from the list, and destroys it if asked to.
   *
   * <p>A camera that is not in the list is never destroyed.
   *
   * @param camera The camera to remove.
   * @param destroy Whether to call {@link FlixelCamera#destroy()} on the removed camera.
   * @return {@code true} if the camera was in the list.
   */
  public boolean remove(@Nullable FlixelCamera camera, boolean destroy) {
    if (camera == null || !list.removeValue(camera, true)) {
      return false;
    }
    if (destroy) {
      camera.destroy();
    }
    return true;
  }

  /**
   * Removes every camera from the list without destroying them.
   *
   * <p>Most games should call {@link #reset()} instead, since the framework expects at least one
   * camera to draw to.
   */
  public void clear() {
    list.clear();
  }

  @Override
  public FlixelCamera get(int index) {
    return list.get(index);
  }

  /**
   * Returns the main camera, the first one in the list.
   *
   * @return The main camera.
   * @throws IndexOutOfBoundsException If there are no cameras.
   */
  @Override
  public FlixelCamera first() {
    return list.first();
  }

  /**
   * Returns the last camera in the list, the one drawn on top.
   *
   * @return The last camera.
   * @throws IndexOutOfBoundsException If there are no cameras.
   */
  @Override
  public FlixelCamera last() {
    return list.last();
  }

  @Override
  public FlixelCamera getRandom(@NotNull FlixelRandom rng) {
    return list.getRandom(rng);
  }

  @Override
  public int indexOf(@Nullable FlixelCamera value, boolean identity) {
    return list.indexOf(value, identity);
  }

  @Override
  public boolean contains(@Nullable FlixelCamera value, boolean identity) {
    return list.contains(value, identity);
  }

  @Override
  public boolean isEmpty() {
    return list.isEmpty();
  }

  /**
   * Returns a reusable iterator over the cameras.
   *
   * <p>Do not run two independent {@code for-each} loops over the cameras at the same time. In
   * hot paths prefer an indexed loop with {@link #get(int)} and {@link #getSize()}.
   *
   * @return A reusable iterator.
   */
  @NotNull
  @Override
  public Iterator<FlixelCamera> iterator() {
    return list.iterator();
  }

  /**
   * Moves every camera (follow, shake, flash, fade) right after the state updated.
   *
   * @param elapsed The scaled seconds since the last frame.
   */
  @Override
  public void postUpdate(float elapsed) {
    FlixelCamera[] items = list.getItems();
    for (int i = 0, n = list.getSize(); i < n; i++) {
      items[i].update(elapsed);
    }
    if (overlayCamera != null) {
      overlayCamera.update(elapsed);
    }
  }

  /**
   * Refits every camera and the overlay camera to the new surface size.
   *
   * @param width The new surface width in pixels.
   * @param height The new surface height in pixels.
   */
  @Override
  public void resize(int width, int height) {
    FlixelCamera[] items = list.getItems();
    for (int i = 0, n = list.getSize(); i < n; i++) {
      FlixelCamera camera = items[i];
      camera.update(width, height, camera.centerCameraOnResize);
    }
    if (overlayCamera != null) {
      overlayCamera.update(width, height, overlayCamera.centerCameraOnResize);
    }
  }

  /**
   * Remembers where every camera was when the game pauses, and puts them back when it resumes.
   *
   * <p>While the game is paused the debugger may move the cameras around, so this keeps the game's
   * view unchanged once it resumes. When the debugger's free camera is on, it owns the cameras and
   * restores them itself, so nothing is saved.
   *
   * @param paused {@code true} when the game was just paused, {@code false} when it was resumed.
   */
  @Override
  public void onPaused(boolean paused) {
    if (paused) {
      snapshot();
    } else {
      restore();
    }
  }

  /**
   * Puts a single fresh default camera in place through {@link #reset()}, after the old state was
   * destroyed and before the new one is created.
   *
   * @param data Holds the state that was just destroyed.
   */
  @Override
  public void onStateSwitch(@NotNull StateSwitchSignalData data) {
    reset();
  }

  /** Destroys every camera and the overlay camera when the game closes. */
  @Override
  public void destroy() {
    FlixelCamera[] items = list.getItems();
    for (int i = 0, n = list.getSize(); i < n; i++) {
      items[i].destroy();
    }
    list.clear();
    if (overlayCamera != null) {
      overlayCamera.destroy();
      overlayCamera = null;
    }
    pauseScroll = null;
    pauseZoom = null;
  }

  private void snapshot() {
    int n = list.getSize();
    if (n == 0 || isFreeCamActive()) {
      pauseScroll = null;
      pauseZoom = null;
      return;
    }
    pauseScroll = new float[n][2];
    pauseZoom = new float[n];
    for (int i = 0; i < n; i++) {
      FlixelCamera camera = list.get(i);
      pauseScroll[i][0] = camera.scrollX;
      pauseScroll[i][1] = camera.scrollY;
      pauseZoom[i] = camera.getZoom();
    }
  }

  private void restore() {
    if (pauseScroll == null || pauseZoom == null || isFreeCamActive()) {
      pauseScroll = null;
      pauseZoom = null;
      return;
    }
    int n = Math.min(pauseScroll.length, Math.min(pauseZoom.length, list.getSize()));
    for (int i = 0; i < n; i++) {
      list.get(i).restoreScrollAndZoom(pauseScroll[i][0], pauseScroll[i][1], pauseZoom[i]);
    }
    pauseScroll = null;
    pauseZoom = null;
  }

  private static boolean isFreeCamActive() {
    return Flixel.debug != null && Flixel.debug.controls.isFreeCamActive();
  }

  @Override
  public int getOrder() {
    return ORDER_CAMERAS;
  }

  @NotNull
  @Override
  public String getName() {
    return "flixel.cameras";
  }

  /**
   * Returns the backing array of the cameras. Only the first {@link #getSize()} entries are live.
   *
   * <p>The array may be replaced when cameras are added, so do not keep it across frames.
   *
   * @return The backing array.
   */
  @NotNull
  @Override
  public FlixelCamera[] getItems() {
    return list.getItems();
  }

  @Override
  public int getSize() {
    return list.getSize();
  }

  /**
   * Returns {@code true}, since the cameras always keep their draw order.
   *
   * @return {@code true}.
   */
  @Override
  public boolean isOrdered() {
    return true;
  }

  /**
   * Returns the camera that draws the global overlay. It is never part of the camera list.
   *
   * @return The overlay camera, or {@code null} before the game was created.
   */
  @Nullable
  public FlixelCamera getOverlayCamera() {
    return overlayCamera;
  }
}
