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

/// Where an asset is in its loading lifecycle, as reported by [FlixelAssetManager#getState(FlixelFile)].
///
/// An asset moves forward through these states like a parcel through a delivery route: it is ordered, packed, and
/// finally delivered or returned to sender.
///
/// - [#NONE]: the manager knows nothing about the path. It was never queued, requested, or registered, or it was
///   unloaded.
/// - [#IDLE]: a handle exists, but no load is running and its content is not loaded. This is the state of a handle from
///   [FlixelAssetManager#get(FlixelFile)] before the asset is queued.
/// - [#QUEUED]: the asset is queued, and stage one of its load has not started yet.
/// - [#LOADING]: stage one of the load is running, or it finished and has not been collected by
///   [FlixelAssetManager#update()] yet.
/// - [#WAITING]: stage one is done, and the asset is waiting for its dependencies to load before it can finish.
/// - [#LOADED]: the content is loaded and ready to use without blocking.
/// - [#FAILED]: the load failed, and [FlixelAssetManager#getError(FlixelFile)] says why. The asset stays failed until
///   it is queued again with [FlixelAssetManager#queue(FlixelFile)], which retries it.
public enum FlixelAssetState {
  NONE,
  IDLE,
  QUEUED,
  LOADING,
  WAITING,
  LOADED,
  FAILED
}
