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
import org.flixelgdx.manager.FlixelManager;
import org.flixelgdx.math.FlixelRandom;
import org.flixelgdx.signal.FlixelSignalData.StateSwitchSignalData;
import org.flixelgdx.testing.RecordingGraphics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlixelCameraManagerTest {

  private FlixelCamera.Manager manager;

  @BeforeEach
  void setUp() {
    Flixel.config = new FlixelConfig.Builder("Cameras").size(320, 180).build();
    Flixel.graphics = new RecordingGraphics();
    manager = new FlixelCamera.Manager();
  }

  @Test
  void creatingSetsUpOneDefaultCameraAndTheOverlayCamera() {
    manager.create();
    assertEquals(1, manager.getSize());
    assertEquals(320, manager.first().width);
    assertNotNull(manager.getOverlayCamera());
    assertEquals(-1, manager.indexOf(manager.getOverlayCamera(), true));
  }

  @Test
  void resetReplacesEveryCameraWithOneFreshCamera() {
    manager.create();
    FlixelCamera old = manager.first();
    manager.add(new FlixelCamera(10, 10));
    manager.reset();
    assertEquals(1, manager.getSize());
    assertNotSame(old, manager.first());
  }

  @Test
  void aStateSwitchResetsTheCameras() {
    manager.create();
    manager.add(new FlixelCamera(10, 10));
    manager.onStateSwitch(new StateSwitchSignalData(null));
    assertEquals(1, manager.getSize());
  }

  @Test
  void resumingPutsTheCamerasBackWhereTheyWereWhenPaused() {
    manager.create();
    FlixelCamera camera = manager.first();
    camera.scrollX = 40f;
    camera.scrollY = 25f;
    camera.setZoom(2f);
    manager.onPaused(true);
    camera.scrollX = 0f;
    camera.scrollY = 0f;
    camera.setZoom(1f);
    manager.onPaused(false);
    assertEquals(40f, camera.scrollX);
    assertEquals(25f, camera.scrollY);
    assertEquals(2f, camera.getZoom());
  }

  @Test
  void resumingAfterAResetDoesNotTouchTheNewCameras() {
    manager.create();
    manager.onPaused(true);
    manager.reset();
    FlixelCamera fresh = manager.first();
    fresh.scrollX = 12f;
    manager.onPaused(false);
    assertEquals(12f, fresh.scrollX);
  }

  @Test
  void updatingAndResizingReachEveryCamera() {
    manager.create();
    manager.postUpdate(0.016f);
    manager.resize(640, 360);
    assertEquals(1, manager.getSize());
  }

  @Test
  void destroyDestroysEveryCamera() {
    manager.create();
    manager.destroy();
    assertEquals(0, manager.getSize());
    assertNull(manager.getOverlayCamera());
  }

  @Test
  void theCamerasUpdateRightAfterTheRenderer() {
    assertEquals(FlixelManager.ORDER_CAMERAS, manager.getOrder());
    assertEquals("flixel.cameras", manager.getName());
  }

  @Test
  void addReturnsTheCameraAndPutsItOnTop() {
    FlixelCamera main = manager.add(new FlixelCamera(10, 10));
    FlixelCamera ui = manager.add(new FlixelCamera(10, 10));
    assertEquals(2, manager.getSize());
    assertSame(main, manager.first());
    assertSame(ui, manager.last());
    assertSame(ui, manager.get(1));
  }

  @Test
  void addRejectsANullCamera() {
    assertThrows(NullPointerException.class, () -> manager.add(null));
  }

  @Test
  void addAllKeepsTheOrderOfTheOtherList() {
    FlixelArray<FlixelCamera> other = new FlixelArray<>(FlixelCamera[]::new);
    FlixelCamera a = new FlixelCamera(10, 10);
    FlixelCamera b = new FlixelCamera(10, 10);
    other.add(a);
    other.add(b);
    manager.addAll(other);
    assertEquals(0, manager.indexOf(a, true));
    assertEquals(1, manager.indexOf(b, true));
  }

  @Test
  void insertPlacesTheCameraAtTheIndex() {
    FlixelCamera a = manager.add(new FlixelCamera(10, 10));
    FlixelCamera b = manager.add(new FlixelCamera(10, 10));
    FlixelCamera middle = manager.insert(1, new FlixelCamera(10, 10));
    assertSame(a, manager.get(0));
    assertSame(middle, manager.get(1));
    assertSame(b, manager.get(2));
  }

  @Test
  void insertRejectsBadArguments() {
    assertThrows(NullPointerException.class, () -> manager.insert(0, null));
    assertThrows(IndexOutOfBoundsException.class, () -> manager.insert(-1, new FlixelCamera(10, 10)));
    assertThrows(IndexOutOfBoundsException.class, () -> manager.insert(1, new FlixelCamera(10, 10)));
  }

  @Test
  void removeTakesTheCameraOutWithoutDestroyingIt() {
    TrackedCamera camera = manager.add(new TrackedCamera());
    assertTrue(manager.remove(camera));
    assertFalse(manager.contains(camera, true));
    assertFalse(camera.destroyed);
  }

  @Test
  void removeCanDestroyTheCamera() {
    TrackedCamera camera = manager.add(new TrackedCamera());
    assertTrue(manager.remove(camera, true));
    assertTrue(camera.destroyed);
  }

  @Test
  void removeIgnoresCamerasThatAreNotInTheList() {
    TrackedCamera camera = new TrackedCamera();
    assertFalse(manager.remove(camera, true));
    assertFalse(manager.remove(null));
    assertFalse(camera.destroyed);
  }

  @Test
  void clearEmptiesTheListWithoutDestroyingTheCameras() {
    TrackedCamera camera = manager.add(new TrackedCamera());
    manager.clear();
    assertTrue(manager.isEmpty());
    assertFalse(camera.destroyed);
  }

  @Test
  void firstAndLastThrowWhenThereAreNoCameras() {
    assertThrows(IndexOutOfBoundsException.class, manager::first);
    assertThrows(IndexOutOfBoundsException.class, manager::last);
  }

  @Test
  void theListCanBeReadLikeAnArray() {
    FlixelCamera a = manager.add(new FlixelCamera(10, 10));
    FlixelCamera b = manager.add(new FlixelCamera(10, 10));
    assertSame(a, manager.getItems()[0]);
    assertSame(b, manager.getItems()[1]);
    assertTrue(manager.isOrdered());
    assertTrue(manager.contains(b, true));
    assertNull(new FlixelCamera.Manager().getRandom(new FlixelRandom(1L)));
    FlixelCamera random = manager.getRandom(new FlixelRandom(1L));
    assertTrue(random == a || random == b);
    int count = 0;
    for (FlixelCamera camera : manager) {
      assertSame(manager.get(count), camera);
      count++;
    }
    assertEquals(2, count);
  }

  private static final class TrackedCamera extends FlixelCamera {

    private boolean destroyed;

    TrackedCamera() {
      super(10, 10);
    }

    @Override
    public void destroy() {
      super.destroy();
      destroyed = true;
    }
  }
}
