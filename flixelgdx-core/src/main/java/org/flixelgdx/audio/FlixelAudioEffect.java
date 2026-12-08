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

import org.jetbrains.annotations.Nullable;

/**
 * An audio effect that can be added to a {@link FlixelSound} or {@link FlixelSoundGroup}, such as a
 * filter or an echo.
 *
 * <p>An effect object only holds its settings. When it is added to a node, the audio backend builds
 * the real effect (a {@link Peer}) and keeps it in step: every setter pushes the new value to it
 * right away, so effects can be changed, tweened, or switched off while audio plays, and setters
 * never allocate.
 *
 * <pre>{@code
 * FlixelLowPassEffect underwater = new FlixelLowPassEffect(20000f);
 * Flixel.sound.getSfxGroup().addEffect(underwater);
 *
 * // Each frame, muffle more the deeper the player dives:
 * underwater.setCutoff(FlixelMath.lerp(20000f, 600f, depth));
 *
 * underwater.setEnabled(false); // Bypass it without taking it out.
 * underwater.setMix(0.5f);      // Half filtered, half untouched.
 * }</pre>
 *
 * <p>An effect the backend does not support is accepted and simply lets audio through unchanged.
 */
public abstract class FlixelAudioEffect {

  /** The lowest frequency an effect accepts, in hertz. */
  public static final float MIN_FREQUENCY = 10f;

  /** The highest frequency an effect accepts, in hertz. Backends also keep it below half their sample rate. */
  public static final float MAX_FREQUENCY = 22000f;

  /** The lowest quality factor (Q) an effect accepts. */
  public static final float MIN_Q = 0.0001f;

  /** The highest quality factor (Q) an effect accepts. */
  public static final float MAX_Q = 1000f;

  /** The largest boost or cut an effect accepts, in decibels. */
  public static final float MAX_GAIN_DB = 40f;

  private float mix = 1f;

  @Nullable
  private FlixelAudioNode owner;

  @Nullable
  private Peer peer;

  private boolean enabled = true;

  /** Creates an enabled effect with a mix of 1. */
  protected FlixelAudioEffect() {}

  /**
   * Tells the backend that a setting changed. Subclasses call this at the end of every setter.
   */
  protected final void changed() {
    if (peer != null) {
      peer.update();
    }
  }

  /**
   * Clamps a frequency to the range every backend accepts.
   *
   * @param hertz The frequency.
   * @return {@code hertz}, clamped to {@link #MIN_FREQUENCY} and {@link #MAX_FREQUENCY}.
   */
  protected static float clampFrequency(float hertz) {
    return Math.max(MIN_FREQUENCY, Math.min(MAX_FREQUENCY, hertz));
  }

  /**
   * Clamps a quality factor to the range every backend accepts.
   *
   * @param q The quality factor.
   * @return {@code q}, clamped to {@link #MIN_Q} and {@link #MAX_Q}.
   */
  protected static float clampQ(float q) {
    return Math.max(MIN_Q, Math.min(MAX_Q, q));
  }

  /**
   * Clamps a gain to the range every backend accepts.
   *
   * @param decibels The gain.
   * @return {@code decibels}, clamped to plus or minus {@link #MAX_GAIN_DB}.
   */
  protected static float clampGain(float decibels) {
    return Math.max(-MAX_GAIN_DB, Math.min(MAX_GAIN_DB, decibels));
  }

  /**
   * Connects this effect to the node it was added to. Called by the node's effect chain.
   *
   * @param owner The node.
   * @param peer The backend's effect, or {@code null} if the backend does not support it.
   */
  void attach(FlixelAudioNode owner, @Nullable Peer peer) {
    this.owner = owner;
    this.peer = peer;
    changed();
  }

  /** Frees the backend's effect and forgets the node. Called by the node's effect chain. */
  void detach() {
    if (peer != null) {
      peer.dispose();
      peer = null;
    }
    owner = null;
  }

  /**
   * Sets how much of the effect is heard, blending the untouched audio with the processed audio.
   *
   * @param mix From 0 (only the untouched audio) to 1 (only the effect). Clamped to that range.
   * @return {@code this} for chaining.
   */
  public FlixelAudioEffect setMix(float mix) {
    this.mix = Math.max(0f, Math.min(1f, mix));
    changed();
    return this;
  }

  /**
   * Turns the effect on or off. A disabled effect stays in its chain and lets audio through
   * untouched, which is cheaper than removing and re-adding it.
   *
   * @param enabled {@code false} to bypass the effect.
   * @return {@code this} for chaining.
   */
  public FlixelAudioEffect setEnabled(boolean enabled) {
    this.enabled = enabled;
    changed();
    return this;
  }

  /**
   * Returns how much of the effect is heard.
   *
   * @return The mix, from 0 (only the untouched audio) to 1 (only the effect).
   */
  public float getMix() {
    return mix;
  }

  /**
   * Returns the node this effect is attached to.
   *
   * @return The sound or group, or {@code null} while detached.
   */
  @Nullable
  public FlixelAudioNode getOwner() {
    return owner;
  }

  /**
   * Returns the backend's effect, for platform code that wants to reach the native node.
   *
   * @return The peer, or {@code null} while detached or when the backend does not support this effect.
   */
  @Nullable
  public Peer getPeer() {
    return peer;
  }

  public boolean isEnabled() {
    return enabled;
  }

  /**
   * The audio backend's side of an effect: the real node that processes audio.
   *
   * <p>Backends create one when an effect is added to a node and dispose it when it is removed.
   */
  public interface Peer {

    /** Pushes every setting of the effect to the backend. Called after each setter. */
    void update();

    /** Frees the backend's resources. Called once, when the effect is removed. */
    void dispose();
  }
}
