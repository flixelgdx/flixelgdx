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

/**
 * A reverb: the wash of reflections that makes audio sound like it is in a room, a hall, or a cave.
 *
 * <p>Clap in an empty church and the sound keeps ringing after your hands stop. The room size is how
 * long that ringing lasts, the damping is how quickly its bright, high part fades (soft furniture and
 * curtains damp a lot, bare stone very little), and the width is how far it spreads between the left
 * and right speakers.
 *
 * <pre>{@code
 * // A big stone hall for the boss fight.
 * FlixelReverbEffect hall = new FlixelReverbEffect(0.85f, 0.1f);
 * Flixel.sound.getSfxGroup().addEffect(hall);
 * }</pre>
 *
 * <p>A reverb costs more than the other effects, so when several groups need the same space, give it
 * its own group and {@link FlixelSoundGroup#addSend(FlixelSoundGroup, float) send} to that group.
 *
 * <p>The effect starts with a {@link #getMix() mix} of 0.35. The desktop and Android backends run a
 * Freeverb-style reverb that follows every setting live. The web backend plays an impulse response
 * through a convolver instead, which sounds similar. There, damping and width also change live, but a
 * new room size needs a new impulse response, which the browser takes a while to prepare, so while
 * the room size keeps changing the web reverb catches up to it about twice a second. The native
 * reverb works on mono or stereo output only; with more channels it lets audio through unchanged.
 */
public class FlixelReverbEffect extends FlixelAudioEffect {

  /** The damping used when none is given. */
  public static final float DEFAULT_DAMPING = 0.25f;

  private float roomSize;
  private float damping;
  private float width = 1f;

  /**
   * Creates a reverb with the default damping.
   *
   * @param roomSize How long the reverb rings, from 0 (a small room) to 1 (a huge hall).
   */
  public FlixelReverbEffect(float roomSize) {
    this(roomSize, DEFAULT_DAMPING);
  }

  /**
   * Creates a reverb.
   *
   * @param roomSize How long the reverb rings, from 0 (a small room) to 1 (a huge hall).
   * @param damping How quickly the high frequencies fade from the tail, from 0 (bright) to 1 (dull).
   */
  public FlixelReverbEffect(float roomSize, float damping) {
    this.roomSize = clampUnit(roomSize);
    this.damping = clampUnit(damping);
    setMix(0.35f);
  }

  /**
   * Sets how long the reverb rings.
   *
   * @param roomSize From 0 (a small room) to 1 (a huge hall). Clamped to that range.
   * @return {@code this} for chaining.
   */
  public FlixelReverbEffect setRoomSize(float roomSize) {
    this.roomSize = clampUnit(roomSize);
    changed();
    return this;
  }

  /**
   * Sets how quickly the high frequencies fade from the tail.
   *
   * @param damping From 0 (bright) to 1 (dull). Clamped to that range.
   * @return {@code this} for chaining.
   */
  public FlixelReverbEffect setDamping(float damping) {
    this.damping = clampUnit(damping);
    changed();
    return this;
  }

  /**
   * Sets how far the reverb spreads between the left and right speakers.
   *
   * @param width From 0 (centered) to 1 (fully spread). Clamped to that range.
   * @return {@code this} for chaining.
   */
  public FlixelReverbEffect setWidth(float width) {
    this.width = clampUnit(width);
    changed();
    return this;
  }

  private static float clampUnit(float value) {
    return Math.max(0f, Math.min(1f, value));
  }

  public float getRoomSize() {
    return roomSize;
  }

  public float getDamping() {
    return damping;
  }

  public float getWidth() {
    return width;
  }
}
