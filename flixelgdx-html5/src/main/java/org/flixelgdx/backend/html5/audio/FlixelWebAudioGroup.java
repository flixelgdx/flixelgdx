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
package org.flixelgdx.backend.html5.audio;

import org.flixelgdx.audio.FlixelAudioEffect;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.flixelgdx.collections.FlixelArray;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.AudioNode;
import org.teavm.jso.webaudio.GainNode;

/**
 * A web audio group: a bus that sounds and other groups play through.
 *
 * <p>Each group owns a {@code GainNode}. Member sounds and child groups connect into it, and it
 * connects through the group's effects into its parent's gain node, or into the factory's output
 * when it has no parent, so the gain nodes form the same tree as the groups and volumes multiply down
 * it on their own.
 *
 * <p>Each send is one more gain node, connected from the end of the effect chain into the target
 * group. Changing a send's amount only changes that gain.
 *
 * <p>Web Audio has no transport control for a whole branch of the graph, so pausing walks the
 * subtree and suspends each playing sound, remembering which ones it suspended. Resuming walks it
 * again and restarts only those, skipping any group that is still paused on its own.
 */
public class FlixelWebAudioGroup extends FlixelSoundGroup {

  @NotNull
  private final AudioContext context;

  @NotNull
  private final GainNode gainNode;

  /** Where the group connects when it has no parent. */
  @NotNull
  private final AudioNode output;

  /** One gain node per send, in the same order as the sends. */
  private final FlixelArray<GainNode> sendGains = new FlixelArray<>(true, 2);

  /**
   * Creates a group and connects its gain node under {@code parent}.
   *
   * @param context The shared audio context.
   * @param output The node a group without a parent connects into.
   * @param parent The group to play through, or {@code null} for {@code output}.
   */
  FlixelWebAudioGroup(@NotNull AudioContext context, @NotNull AudioNode output, @Nullable FlixelSoundGroup parent) {
    super(parent);
    this.context = context;
    this.output = output;
    this.gainNode = context.createGain();
    FlixelWebAudioFactory.connect(gainNode, inputOf(parent, output));
  }

  @Override
  public float getVolume() {
    return (float) gainNode.getGain().getValue();
  }

  @Override
  public void setVolume(float volume) {
    gainNode.getGain().setValue(volume);
  }

  @Override
  protected void onPause() {
    suspendTree();
  }

  @Override
  protected void onResume() {
    if (!isPausedInTree()) {
      resumeTree();
    }
  }

  @Override
  protected void onParentChanged(@Nullable FlixelSoundGroup oldParent) {
    reroute();
    if (isPausedInTree()) {
      suspendTree();
    } else {
      resumeTree();
    }
  }

  @Nullable
  @Override
  protected FlixelAudioEffect.Peer createEffectPeer(@NotNull FlixelAudioEffect effect) {
    return FlixelWebAudioEffects.createPeer(context, effect);
  }

  @Override
  protected void onEffectsChanged() {
    reroute();
  }

  @Override
  protected void onSendsChanged() {
    reroute();
  }

  @Override
  protected void onSendAmountChanged(int index) {
    sendGains.get(index).getGain().setValue(getSendAmount(index));
  }

  @Override
  protected void disposeGroup() {
    FlixelWebAudioFactory.disconnect(gainNode);
    clearSendGains();
  }

  /**
   * Returns the node a sound or child group connects into to play through {@code group}.
   *
   * @param group A web audio group, or {@code null}.
   * @param output The node to use when {@code group} is {@code null} or not a web audio group.
   * @return The group's gain node, or {@code output}.
   */
  @NotNull
  static AudioNode inputOf(@Nullable FlixelSoundGroup group, @NotNull AudioNode output) {
    return group instanceof FlixelWebAudioGroup g ? g.gainNode : output;
  }

  /** Routes this group through its effects into its parent, and into its send targets. */
  private void reroute() {
    AudioNode last = FlixelWebAudioEffects.routeChain(gainNode, this);
    FlixelWebAudioFactory.connect(last, inputOf(getParent(), output));
    clearSendGains();
    for (int i = 0; i < getSendCount(); i++) {
      GainNode send = context.createGain();
      send.getGain().setValue(getSendAmount(i));
      FlixelWebAudioFactory.connect(last, send);
      FlixelWebAudioFactory.connect(send, inputOf(getSendTarget(i), output));
      sendGains.add(send);
    }
  }

  private void clearSendGains() {
    for (int i = 0; i < sendGains.getSize(); i++) {
      FlixelWebAudioFactory.disconnect(sendGains.get(i));
    }
    sendGains.clear();
  }

  /** Suspends every playing sound in this group and in every group below it. */
  void suspendTree() {
    for (int i = 0; i < getSoundCount(); i++) {
      if (getSound(i) instanceof FlixelWebAudioSound sound) {
        sound.suspendForGroup();
      }
    }
    for (int i = 0; i < getChildCount(); i++) {
      if (getChild(i) instanceof FlixelWebAudioGroup child) {
        child.suspendTree();
      }
    }
  }

  /** Restarts the sounds {@link #suspendTree()} suspended, skipping groups paused on their own. */
  void resumeTree() {
    if (isPaused()) {
      return;
    }
    for (int i = 0; i < getSoundCount(); i++) {
      if (getSound(i) instanceof FlixelWebAudioSound sound) {
        sound.resumeForGroup();
      }
    }
    for (int i = 0; i < getChildCount(); i++) {
      if (getChild(i) instanceof FlixelWebAudioGroup child) {
        child.resumeTree();
      }
    }
  }

  /**
   * Returns the group's gain node, which member sounds and child groups connect into.
   *
   * @return The group's volume node.
   */
  @NotNull
  public GainNode getGainNode() {
    return gainNode;
  }
}
