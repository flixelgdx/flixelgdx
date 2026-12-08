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
package org.flixelgdx.backend.miniaudio;

import org.flixelgdx.audio.FlixelAudioEffect;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A {@link FlixelSoundGroup} backed by one miniaudio sound group.
 *
 * <p>A miniaudio sound group is a node in miniaudio's mixing graph, so nesting maps straight onto
 * it: each group's output is routed through its effects into its parent's input, and the master
 * group's into the output device. Pausing stops the group's node, and miniaudio then stops pulling audio from everything
 * routed into it, so the whole subtree falls silent and keeps its place.
 *
 * <p>A group with sends ends its chain in a splitter node: output 0 goes to the parent, and each
 * other output goes to one send target at that send's amount. The splitter is only rebuilt when the
 * number of sends changes, so changing a send's amount never allocates.
 */
public class FlixelMiniAudioGroup extends FlixelSoundGroup {

  /** Native miniaudio engine handle. */
  private final long engine;

  /** Native miniaudio group handle, or {@code 0} once destroyed. */
  private long handle;

  /** Native splitter feeding the parent and the sends, or {@code 0} while there are no sends. */
  private long splitter;

  private int splitterOutputs;

  @NotNull
  private final FlixelMiniAudioBinding binding;

  /**
   * Creates a native group under {@code parent}.
   *
   * @param binding How to call the native library.
   * @param engine The engine handle.
   * @param parent The group to play through, or {@code null} for the output device.
   */
  FlixelMiniAudioGroup(@NotNull FlixelMiniAudioBinding binding, long engine, @Nullable FlixelSoundGroup parent) {
    super(parent);
    this.binding = binding;
    this.engine = engine;
    this.handle = binding.groupInit(engine, handleOf(parent));
  }

  @Override
  public float getVolume() {
    return handle != 0L ? binding.groupGetVolume(handle) : 1f;
  }

  @Override
  public void setVolume(float volume) {
    if (handle != 0L) {
      binding.groupSetVolume(handle, volume);
    }
  }

  @Override
  protected void onPause() {
    if (handle != 0L) {
      binding.groupStop(handle);
    }
  }

  @Override
  protected void onResume() {
    if (handle != 0L) {
      binding.groupStart(handle);
    }
  }

  @Override
  protected void onParentChanged(@Nullable FlixelSoundGroup oldParent) {
    reroute();
  }

  @Override
  protected void onSendsChanged() {
    reroute();
  }

  @Override
  protected void onSendAmountChanged(int index) {
    if (splitter != 0L) {
      binding.nodeSetOutputVolume(splitter, index + 1, getSendAmount(index));
    }
  }

  @Nullable
  @Override
  protected FlixelAudioEffect.Peer createEffectPeer(@NotNull FlixelAudioEffect effect) {
    return handle != 0L ? FlixelMiniAudioEffects.createPeer(binding, engine, effect) : null;
  }

  @Override
  protected void onEffectsChanged() {
    reroute();
  }

  @Override
  protected void disposeGroup() {
    if (splitter != 0L) {
      binding.splitterUninit(splitter);
      splitter = 0L;
      splitterOutputs = 0;
    }
    if (handle != 0L) {
      binding.groupUninit(handle);
      handle = 0L;
    }
  }

  /**
   * Routes this group through its effects into its parent, and into its send targets when it has
   * any.
   */
  private void reroute() {
    if (handle == 0L) {
      return;
    }
    long last = FlixelMiniAudioEffects.routeChain(binding, engine, handle, this);
    long parentHandle = handleOf(getParent());
    int sends = getSendCount();
    long oldSplitter = 0L;
    if (sends > 0 && splitterOutputs != sends + 1) {
      oldSplitter = splitter;
      splitter = binding.splitterInit(engine, sends + 1);
      splitterOutputs = splitter != 0L ? sends + 1 : 0;
    } else if (sends == 0) {
      oldSplitter = splitter;
      splitter = 0L;
      splitterOutputs = 0;
    }
    if (splitter == 0L) {
      binding.nodeAttach(engine, last, parentHandle);
    } else {
      // Wire the splitter's outputs before switching the chain over to it, so nothing is cut off.
      binding.nodeAttachBus(engine, splitter, 0, parentHandle);
      for (int i = 0; i < sends; i++) {
        long target = handleOf(getSendTarget(i));
        if (target != 0L) {
          binding.nodeAttachBus(engine, splitter, i + 1, target);
        }
        binding.nodeSetOutputVolume(splitter, i + 1, target != 0L ? getSendAmount(i) : 0f);
      }
      binding.nodeAttach(engine, last, splitter);
    }
    if (oldSplitter != 0L) {
      binding.splitterUninit(oldSplitter);
    }
  }

  /**
   * Returns the native handle of a group, or {@code 0} for the output device.
   *
   * @param group A miniaudio group, or {@code null}.
   * @return The group's handle, or {@code 0} if it is {@code null} or not a miniaudio group.
   */
  static long handleOf(@Nullable FlixelSoundGroup group) {
    return group instanceof FlixelMiniAudioGroup g ? g.handle : 0L;
  }

  /**
   * Returns the native group handle, for platform code that calls the binding directly.
   *
   * @return The {@code ma_sound_group} pointer, or {@code 0} once destroyed.
   */
  public long getHandle() {
    return handle;
  }
}
