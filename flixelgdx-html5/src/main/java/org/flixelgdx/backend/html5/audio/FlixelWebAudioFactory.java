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

import org.flixelgdx.audio.FlixelSound;
import org.flixelgdx.audio.FlixelSoundBuffer;
import org.flixelgdx.audio.FlixelSoundFactory;
import org.flixelgdx.audio.FlixelSoundGroup;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.teavm.jso.JSBody;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.AudioNode;
import org.teavm.jso.webaudio.GainNode;

/**
 * The web audio backend, built on the browser's Web Audio API.
 *
 * <p>This is the web counterpart of the desktop miniaudio factory. It owns a single
 * {@code AudioContext} (the browser's mixing graph) and an output {@code GainNode} wired to the
 * speakers, which groups and sounds without a parent connect into. Each {@link FlixelSound} it
 * creates decodes its bytes through the context and plays through its own chain of gain and pan
 * nodes into its group.
 *
 * <p>Browsers start an {@code AudioContext} in a suspended state and only allow it to produce sound
 * after the user has interacted with the page. To handle that transparently, the factory installs
 * one-time listeners that resume the context on the first click, key press, or touch, so games do
 * not have to think about the autoplay policy.
 */
public class FlixelWebAudioFactory implements FlixelSoundFactory {

  @NotNull
  private final AudioContext context;

  @NotNull
  private final GainNode outputGain;

  private FlixelWebAudioFactory(@NotNull AudioContext context, @NotNull GainNode outputGain) {
    this.context = context;
    this.outputGain = outputGain;
  }

  /**
   * Builds a factory with a fresh audio context and an output gain wired to the speakers.
   *
   * @return A ready-to-use web audio factory.
   */
  @NotNull
  public static FlixelWebAudioFactory create() {
    AudioContext context = createContext();
    GainNode outputGain = context.createGain();
    connect(outputGain, context.getDestination());
    installResumeOnGesture(context);
    return new FlixelWebAudioFactory(context, outputGain);
  }

  @Override
  @NotNull
  public FlixelSound createSound(@NotNull FlixelSoundBuffer buffer, @Nullable FlixelSoundGroup group) {
    if (group != null && group.isDestroyed()) {
      throw new IllegalArgumentException("Cannot create a sound in a destroyed group.");
    }
    return new FlixelWebAudioSound(context, outputGain, buffer, group);
  }

  @Override
  @NotNull
  public FlixelSoundGroup createGroup(@Nullable FlixelSoundGroup parent) {
    return new FlixelWebAudioGroup(context, outputGain, parent);
  }

  @Override
  public void destroyEngine() {
    closeContext(context);
  }

  @JSBody(params = { "source", "target" }, script = "source.connect(target);")
  static native void connect(AudioNode source, AudioNode target);

  @JSBody(params = { "source", "target", "output", "input" }, script = "source.connect(target, output, input);")
  static native void connect(AudioNode source, AudioNode target, int output, int input);

  @JSBody(params = "node", script = "try { node.disconnect(); } catch (e) {}")
  static native void disconnect(AudioNode node);

  @JSBody(params = "context", script = """
      try {
        var p = context.close();
        if (p && typeof p.catch === 'function') { p.catch(function() {}); }
      } catch (e) {}
      """)
  private static native void closeContext(AudioContext context);

  @JSBody(script = "return new (window.AudioContext || window.webkitAudioContext)();")
  private static native AudioContext createContext();

  @JSBody(params = "context", script = """
      var resume = function() {
        if (context.state === 'suspended') {
          try {
            var p = context.resume();
            if (p && typeof p.catch === 'function') { p.catch(function() {}); }
          } catch (e) {}
        }
        window.removeEventListener('pointerdown', resume);
        window.removeEventListener('keydown', resume);
        window.removeEventListener('touchstart', resume);
      };
      window.addEventListener('pointerdown', resume);
      window.addEventListener('keydown', resume);
      window.addEventListener('touchstart', resume);
      """)
  private static native void installResumeOnGesture(AudioContext context);

  public AudioContext getContext() {
    return context;
  }

  public GainNode getOutputGain() {
    return outputGain;
  }
}
