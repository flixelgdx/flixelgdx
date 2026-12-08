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
package org.flixelgdx.audio;

import org.flixelgdx.collections.FlixelArray;
import org.flixelgdx.collections.FlixelFloatArray;
import org.flixelgdx.functional.FlixelDestroyable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A bus that sounds play through, so a whole category of audio can be paused, stopped, and
 * turned up or down together.
 *
 * <p>Think of a mixing desk. Every sound is a channel, and every group is a bus that channels
 * are plugged into. Buses can be plugged into other buses, which makes a tree: the
 * {@link FlixelSoundManager#getMasterGroup() master} group sits at the top, and its volume reaches
 * every sound in the game. The manager also creates a {@link FlixelSoundManager#getMusicGroup()
 * music} group and an {@link FlixelSoundManager#getSfxGroup() sfx} group under the master, which
 * is all an options menu with "Music" and "Effects" sliders needs.
 *
 * <p>Volumes multiply down the tree: a sound at 50% in a group at 50% under a master at 50% plays at
 * 12.5%. Pausing a group silences everything below it, and resuming it brings back only what was
 * not paused on its own.
 *
 * <pre>{@code
 * // A "voices" bus under the sfx bus, and an "enemy voices" bus under that one.
 * FlixelSoundGroup voices = Flixel.sound.createGroup(Flixel.sound.getSfxGroup());
 * FlixelSoundGroup enemyVoices = Flixel.sound.createGroup(voices);
 *
 * Flixel.sound.play(Flixel.files.internal("voice/grunt.ogg"), 1f, false, enemyVoices);
 *
 * voices.setVolume(0.6f); // Also quiets enemyVoices.
 * voices.pause();         // Pauses everything underneath it.
 * }</pre>
 *
 * <p>A group is also a {@link FlixelAudioNode}, so it can carry effects that apply to everything
 * playing through it, such as a low-pass filter that muffles the whole music bus. And a group can
 * {@link #addSend(FlixelSoundGroup, float) send} a copy of its audio to other groups, which is how
 * several buses share one reverb.
 *
 * <p>Create groups with {@link FlixelSoundManager#createGroup(FlixelSoundGroup)
 * Flixel.sound.createGroup(...)}. Each audio backend extends this class: the tree and its rules live
 * here, so they behave the same on every platform, and the backend only connects its own audio
 * nodes.
 */
public abstract class FlixelSoundGroup implements FlixelDestroyable, FlixelAudioNode {

  @Nullable
  private FlixelSoundGroup parent;

  @NotNull
  private final FlixelEffectChain effects = new FlixelEffectChain(this);

  private final FlixelArray<FlixelSoundGroup> children = new FlixelArray<>(false, 4);
  private final FlixelArray<FlixelSound> sounds = new FlixelArray<>(false, 8);

  /** Groups this one sends to, in the order the sends were added. Matches {@link #sendAmounts}. */
  private final FlixelArray<FlixelSoundGroup> sendTargets = new FlixelArray<>(true, 2);
  private final FlixelFloatArray sendAmounts = new FlixelFloatArray(true, 2);

  /** Groups that send to this one, so their sends can be removed when this group is destroyed. */
  private final FlixelArray<FlixelSoundGroup> sendSources = new FlixelArray<>(false, 2);

  private boolean paused;
  private boolean destroyed;

  /**
   * Creates a group under {@code parent}. Backends call this from their constructor.
   *
   * @param parent The group this one plays through, or {@code null} to play straight to the
   *     output device.
   * @throws IllegalArgumentException If {@code parent} was destroyed.
   */
  protected FlixelSoundGroup(@Nullable FlixelSoundGroup parent) {
    if (parent != null) {
      if (parent.destroyed) {
        throw new IllegalArgumentException("Cannot create a group under a destroyed group.");
      }
      parent.children.add(this);
    }
    this.parent = parent;
  }

  /**
   * Pauses this group, which silences every sound and group below it.
   *
   * <p>The sounds keep their positions, so {@link #resume()} picks up where they were. Does nothing
   * once destroyed.
   */
  public void pause() {
    if (destroyed) {
      return;
    }
    paused = true;
    onPause();
  }

  /**
   * Undoes {@link #pause()}.
   *
   * <p>Sounds and groups below this one only become audible again if nothing between them and this
   * group is still paused on its own. Does nothing once destroyed.
   */
  public void resume() {
    if (destroyed) {
      return;
    }
    paused = false;
    onResume();
  }

  /**
   * Stops every sound in this group and in every group below it, rewinding them to the start.
   *
   * <p>Unlike {@link #pause()}, this acts on the sounds themselves, so the group stays ready to play
   * new sounds right away.
   */
  public void stop() {
    for (int i = 0; i < sounds.getSize(); i++) {
      sounds.get(i).stop();
    }
    for (int i = 0; i < children.getSize(); i++) {
      children.get(i).stop();
    }
  }

  /** {@inheritDoc} */
  @Override
  public void addEffect(@NotNull FlixelAudioEffect effect) {
    addEffect(effect, effects.size());
  }

  /** {@inheritDoc} */
  @Override
  public void addEffect(@NotNull FlixelAudioEffect effect, int index) {
    if (destroyed) {
      throw new IllegalStateException("Cannot add an effect to a destroyed group.");
    }
    effects.add(effect, index);
  }

  @Override
  public boolean removeEffect(@NotNull FlixelAudioEffect effect) {
    return effects.remove(effect);
  }

  @Override
  public void clearEffects() {
    effects.clear();
  }

  /**
   * Returns the volume multiplier applied to everything in this group.
   *
   * @return The group volume, where 1 is normal and 0 is silent.
   */
  public abstract float getVolume();

  /**
   * Sets the volume multiplier for everything in this group, including the groups below it.
   *
   * @param volume The volume to set (0 = silent, 1 = normal, values above 1 amplify).
   */
  public abstract void setVolume(float volume);

  /**
   * Moves {@code sound} into this group. The same as {@link FlixelSound#setGroup(FlixelSoundGroup)
   * sound.setGroup(this)}.
   *
   * @param sound The sound to move here.
   * @throws IllegalStateException If this group was destroyed.
   */
  public void add(@NotNull FlixelSound sound) {
    sound.setGroup(this);
  }

  /**
   * Takes {@code sound} out of this group, so it plays straight to the output device.
   *
   * <p>A sound outside every group ignores all group volumes, including the master volume, so this
   * is rarely what a game wants; moving the sound to another group with
   * {@link FlixelSound#setGroup(FlixelSoundGroup)} usually is. Does nothing if the sound is in
   * another group.
   *
   * @param sound The sound to take out.
   */
  public void remove(@NotNull FlixelSound sound) {
    if (sound.getGroup() == this) {
      sound.setGroup(null);
    }
  }

  /**
   * Tells whether {@code sound} plays directly through this group.
   *
   * @param sound The sound to look for.
   * @return {@code true} if the sound is a direct member of this group.
   */
  public boolean contains(@NotNull FlixelSound sound) {
    return sound.getGroup() == this;
  }

  /**
   * Tells whether {@code group} is below this one in the tree.
   *
   * @param group The group to look for.
   * @return {@code true} if {@code group} is a child of this group, a child of a child, and so on.
   */
  public boolean isAncestorOf(@NotNull FlixelSoundGroup group) {
    FlixelSoundGroup current = group.parent;
    while (current != null) {
      if (current == this) {
        return true;
      }
      current = current.parent;
    }
    return false;
  }

  /**
   * Tells whether this group is silenced by a pause, either its own or one of a group above it.
   *
   * @return {@code true} if this group or any group above it is paused.
   */
  public boolean isPausedInTree() {
    FlixelSoundGroup current = this;
    while (current != null) {
      if (current.paused) {
        return true;
      }
      current = current.parent;
    }
    return false;
  }

  /**
   * Moves this group, with everything below it, under another group.
   *
   * <pre>{@code
   * // Send the footsteps bus through the voices bus from now on.
   * footsteps.setParent(voices);
   * }</pre>
   *
   * @param parent The new parent, or {@code null} to play straight to the output device, skipping
   *     the master volume.
   * @throws IllegalStateException If this group was destroyed.
   * @throws IllegalArgumentException If {@code parent} was destroyed, is this group, is below this
   *     group, or receives this group's audio through a send, since that would make a loop.
   */
  public void setParent(@Nullable FlixelSoundGroup parent) {
    if (destroyed) {
      throw new IllegalStateException("Cannot move a destroyed group.");
    }
    if (parent == this.parent) {
      return;
    }
    if (parent != null) {
      if (parent.destroyed) {
        throw new IllegalArgumentException("Cannot move a group under a destroyed group.");
      }
      if (reaches(parent, this)) {
        throw new IllegalArgumentException(
            "Cannot move a group under itself, under a group below it, or under a group it receives sends from.");
      }
    }
    FlixelSoundGroup oldParent = this.parent;
    if (oldParent != null) {
      oldParent.children.removeValue(this, true);
    }
    if (parent != null) {
      parent.children.add(this);
    }
    this.parent = parent;
    onParentChanged(oldParent);
  }

  /**
   * Sends a copy of this group's audio to another group as well, at {@code amount} of its volume.
   *
   * <p>A mixing desk's sends work the same way. The audio still goes to this group's parent as
   * usual, and the target receives an extra copy, taken after this group's volume and effects. The
   * usual use is a shared effect bus, so several groups go through one reverb instead of one each:
   *
   * <pre>{@code
   * FlixelSoundGroup reverbBus = Flixel.sound.createGroup();
   * reverbBus.addEffect(new FlixelReverbEffect(0.8f));
   *
   * voices.addSend(reverbBus, 0.4f);    // 40% of the voices also go through the reverb.
   * footsteps.addSend(reverbBus, 0.2f);
   * }</pre>
   *
   * <p>Calling this again for the same target only changes the amount, so it is cheap enough to tween.
   *
   * @param target The group to send to.
   * @param amount How much to send, from 0 to 1. Clamped to that range.
   * @throws IllegalStateException If this group was destroyed.
   * @throws IllegalArgumentException If {@code target} was destroyed, is this group, or already
   *     feeds into this group through its parents or sends, since that would make a loop.
   */
  public void addSend(@NotNull FlixelSoundGroup target, float amount) {
    if (destroyed) {
      throw new IllegalStateException("Cannot add a send to a destroyed group.");
    }
    float clamped = Math.max(0f, Math.min(1f, amount));
    int index = sendTargets.indexOf(target, true);
    if (index >= 0) {
      sendAmounts.set(index, clamped);
      onSendAmountChanged(index);
      return;
    }
    if (target.destroyed) {
      throw new IllegalArgumentException("Cannot send to a destroyed group.");
    }
    if (reaches(target, this)) {
      throw new IllegalArgumentException("Cannot send to this group, or to a group that feeds into it.");
    }
    sendTargets.add(target);
    sendAmounts.add(clamped);
    target.sendSources.add(this);
    onSendsChanged();
  }

  /**
   * Stops sending to {@code target}.
   *
   * @param target The group to stop sending to.
   * @return {@code true} if this group was sending to it.
   */
  public boolean removeSend(@NotNull FlixelSoundGroup target) {
    int index = sendTargets.indexOf(target, true);
    if (index < 0) {
      return false;
    }
    sendTargets.removeIndex(index);
    sendAmounts.removeIndex(index);
    target.sendSources.removeValue(this, true);
    onSendsChanged();
    return true;
  }

  /**
   * Returns how much of this group's audio goes to {@code target}.
   *
   * @param target A group.
   * @return The send amount, or 0 if this group does not send to {@code target}.
   */
  public float getSendAmount(@NotNull FlixelSoundGroup target) {
    int index = sendTargets.indexOf(target, true);
    return index >= 0 ? sendAmounts.get(index) : 0f;
  }

  /**
   * Returns the amount of one send, in the order the sends were added.
   *
   * @param index The index, from 0 to {@link #getSendCount()} minus 1.
   * @return The amount, from 0 to 1.
   * @throws IndexOutOfBoundsException If {@code index} is out of range.
   */
  public float getSendAmount(int index) {
    return sendAmounts.get(index);
  }

  /**
   * Returns how many groups this one sends to.
   *
   * @return The number of sends.
   */
  public int getSendCount() {
    return sendTargets.getSize();
  }

  /**
   * Returns the target of one send, in the order the sends were added.
   *
   * @param index The index, from 0 to {@link #getSendCount()} minus 1.
   * @return The group the send goes to.
   * @throws IndexOutOfBoundsException If {@code index} is out of range.
   */
  @NotNull
  public FlixelSoundGroup getSendTarget(int index) {
    return sendTargets.get(index);
  }

  /**
   * Destroys this group, every group below it, and every sound that plays through any of them.
   *
   * <p>Unplugging a bus takes everything plugged into it along. Calling this more than once does
   * nothing.
   */
  @Override
  public void destroy() {
    if (destroyed) {
      return;
    }
    // Children and sounds take themselves out of these lists as they are destroyed, so both are
    // walked from the end.
    for (int i = children.getSize() - 1; i >= 0; i--) {
      children.get(i).destroy();
    }
    for (int i = sounds.getSize() - 1; i >= 0; i--) {
      sounds.get(i).destroy();
    }
    // Groups sending here stop, and this group's own sends end with it.
    for (int i = sendSources.getSize() - 1; i >= 0; i--) {
      sendSources.get(i).removeSend(this);
    }
    for (int i = 0; i < sendTargets.getSize(); i++) {
      sendTargets.get(i).sendSources.removeValue(this, true);
    }
    sendTargets.clear();
    sendAmounts.clear();
    if (parent != null) {
      parent.children.removeValue(this, true);
      parent = null;
    }
    destroyed = true;
    effects.detachAll();
    disposeGroup();
  }

  /** Lets the backend silence this group. Called by {@link #pause()}. */
  protected abstract void onPause();

  /** Lets the backend undo {@link #onPause()}. Called by {@link #resume()}. */
  protected abstract void onResume();

  /**
   * Lets the backend route this group's output to its new parent. Called by
   * {@link #setParent(FlixelSoundGroup)} after the tree has changed.
   *
   * @param oldParent The group this one played through before, or {@code null} for the output
   *     device.
   */
  protected abstract void onParentChanged(@Nullable FlixelSoundGroup oldParent);

  /** Lets the backend free its native resources. Called once, at the end of {@link #destroy()}. */
  protected abstract void disposeGroup();

  /**
   * Lets the backend route this group's sends again after one was added or removed. Read them with
   * {@link #getSendCount()}, {@link #getSendTarget(int)}, and {@link #getSendAmount(int)}. Does
   * nothing by default.
   */
  protected void onSendsChanged() {}

  /**
   * Lets the backend apply a new amount to an existing send, without rerouting. Does nothing by
   * default.
   *
   * @param index The send whose amount changed.
   */
  protected void onSendAmountChanged(int index) {}

  /**
   * Lets the backend build its side of an effect that was just added. Returns {@code null} by
   * default, which lets audio through unchanged.
   *
   * @param effect The effect being added.
   * @return The backend's effect, or {@code null} if this backend does not support it.
   */
  @Nullable
  protected FlixelAudioEffect.Peer createEffectPeer(@NotNull FlixelAudioEffect effect) {
    return null;
  }

  /**
   * Lets the backend route audio through the effect chain again after an effect was added or
   * removed. Read the chain with {@link #getEffectCount()} and {@link #getEffect(int)}. Does nothing
   * by default.
   */
  protected void onEffectsChanged() {}

  /**
   * Records that {@code sound} now plays through this group. Called by {@link FlixelSound}.
   *
   * @param sound The sound that joined.
   */
  void addSound(@NotNull FlixelSound sound) {
    sounds.add(sound);
  }

  /**
   * Records that {@code sound} no longer plays through this group. Called by {@link FlixelSound}.
   *
   * @param sound The sound that left.
   */
  void removeSound(@NotNull FlixelSound sound) {
    sounds.removeValue(sound, true);
  }

  /**
   * Tells whether audio leaving {@code from} can end up in {@code to}, following parents and sends.
   *
   * @param from Where the audio starts.
   * @param to Where it might arrive.
   * @return {@code true} if {@code from} is {@code to} or feeds into it.
   */
  private static boolean reaches(@NotNull FlixelSoundGroup from, @NotNull FlixelSoundGroup to) {
    if (from == to) {
      return true;
    }
    if (from.parent != null && reaches(from.parent, to)) {
      return true;
    }
    for (int i = 0; i < from.sendTargets.getSize(); i++) {
      if (reaches(from.sendTargets.get(i), to)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns how many groups sit directly below this one.
   *
   * @return The number of child groups.
   */
  public int getChildCount() {
    return children.getSize();
  }

  /**
   * Returns one of the groups directly below this one.
   *
   * @param index The index, from 0 to {@link #getChildCount()} minus 1.
   * @return The child group.
   * @throws IndexOutOfBoundsException If {@code index} is out of range.
   */
  @NotNull
  public FlixelSoundGroup getChild(int index) {
    return children.get(index);
  }

  /**
   * Returns how many sounds play directly through this group, not counting the groups below it.
   *
   * @return The number of member sounds.
   */
  public int getSoundCount() {
    return sounds.getSize();
  }

  /**
   * Returns one of the sounds that play directly through this group.
   *
   * @param index The index, from 0 to {@link #getSoundCount()} minus 1.
   * @return The sound.
   * @throws IndexOutOfBoundsException If {@code index} is out of range.
   */
  @NotNull
  public FlixelSound getSound(int index) {
    return sounds.get(index);
  }

  @Override
  public int getEffectCount() {
    return effects.size();
  }

  @NotNull
  @Override
  public FlixelAudioEffect getEffect(int index) {
    return effects.get(index);
  }

  /**
   * Returns the group this one plays through.
   *
   * @return The parent group, or {@code null} when this group plays straight to the output device
   *     (as the master group does).
   */
  @Nullable
  public FlixelSoundGroup getParent() {
    return parent;
  }

  /**
   * Tells whether this group was paused with {@link #pause()}, ignoring the groups above it.
   *
   * @return {@code true} while paused.
   */
  public boolean isPaused() {
    return paused;
  }

  public boolean isDestroyed() {
    return destroyed;
  }
}
