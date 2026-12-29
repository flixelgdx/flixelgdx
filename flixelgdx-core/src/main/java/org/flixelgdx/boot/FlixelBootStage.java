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
package org.flixelgdx.boot;

import org.flixelgdx.Flixel;
import org.flixelgdx.FlixelGame;

/**
 * The steps a game goes through on its way from launch to its first frame, in order.
 *
 * <p>{@link FlixelBootManager#getStage()} reports the current one, and a {@link FlixelBootFailureListener} is told
 * which one failed. Not every platform has every step: only the web has a {@link #PRELOAD} step, because a browser
 * cannot read files while the game runs.
 */
public enum FlixelBootStage {

  /** The launcher is installing the platform's services, and {@link Flixel#start} has not been called yet. */
  LAUNCH,

  /** The {@link FlixelBootManager#beforeStart(Runnable)} callbacks are running. */
  BEFORE_START,

  /** The core managers, such as input and sound, are being created. */
  SETUP,

  /** The {@link FlixelBootManager#afterStart(Runnable)} callbacks are running. */
  AFTER_START,

  /** The platform is opening its window, canvas, or surface. */
  WINDOW,

  /** The platform is opening the GPU. */
  GPU,

  /** The bundled assets are being downloaded. Only the web has this step. */
  PRELOAD,

  /** The managers in {@link Flixel#managers} are being created. */
  MANAGERS,

  /** The {@link FlixelBootManager#onReady(Runnable)} callbacks are running. */
  READY,

  /** The first state is being created. */
  FIRST_STATE,

  /**
   * The first frame is being updated and drawn, and the {@link FlixelBootManager#onFirstFrame(Runnable)} callbacks
   * run. Code after {@code super.create()} in an overridden {@link FlixelGame#create()} also belongs to this step.
   */
  FIRST_FRAME,

  /** Startup is over and the game is running. */
  RUNNING
}
