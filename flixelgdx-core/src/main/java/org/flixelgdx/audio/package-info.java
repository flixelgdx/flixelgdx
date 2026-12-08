/**
 * Audio playback, sound grouping, and effects for FlixelGDX.
 *
 * <p>Game code almost always goes through {@link org.flixelgdx.Flixel#sound Flixel.sound}, the
 * central {@link org.flixelgdx.audio.FlixelSoundManager FlixelSoundManager} that controls
 * global volume, pausing, and muting. The game installs a
 * {@link org.flixelgdx.audio.FlixelDefaultSoundManager FlixelDefaultSoundManager} when it starts;
 * before that, {@link org.flixelgdx.audio.FlixelNoopSoundManager FlixelNoopSoundManager} plays nothing
 * but still hands out silent sounds. Individual sounds are represented by
 * {@link org.flixelgdx.audio.FlixelSound FlixelSound} objects that carry their own volume, pan,
 * pitch, looping, and completion signals. The raw audio data they play from is managed by
 * {@link org.flixelgdx.audio.FlixelSoundSource FlixelSoundSource}, which is loaded once and
 * shared across many playback instances.
 *
 * <h2>Playing a sound</h2>
 * <p>Pass a file handle to {@link org.flixelgdx.Flixel#sound Flixel.sound} to play it right away:
 *
 * <pre>{@code
 * FlixelSound s = Flixel.sound.play(Flixel.files.internal("sounds/explosion.ogg"), 0.8f);
 *
 * // React when the sound finishes. The signal carries no data, so the parameter is unnamed.
 * s.onComplete.add(_ -> Flixel.info("boom finished"));
 * }</pre>
 *
 * <h2>Looping music</h2>
 * <pre>{@code
 * FlixelSound music = Flixel.sound.playMusic(Flixel.files.internal("music/theme.ogg"), 0.6f, true); // true = loop
 * music.fadeIn(2f); // Fade in over 2 seconds.
 * }</pre>
 *
 * <h2>Sound groups</h2>
 * <p>Every sound plays through a {@link org.flixelgdx.audio.FlixelSoundGroup FlixelSoundGroup}, and
 * groups form a tree like the buses of a mixing desk. The manager builds a master group with a music
 * group and an SFX group under it; {@code createGroup(...)} adds your own, under the master group
 * unless you name a parent. Volume and pause flow down the tree, and a group can also send a copy of
 * its audio to another group:
 *
 * <pre>{@code
 * FlixelSoundGroup voices = Flixel.sound.createGroup(Flixel.sound.getSfxGroup());
 * Flixel.sound.play(Flixel.files.internal("voice/hello.ogg"), 1f, false, voices);
 * voices.setVolume(0.6f);
 * }</pre>
 *
 * <h2>Effects</h2>
 * <p>Sounds and groups are both {@link org.flixelgdx.audio.FlixelAudioNode FlixelAudioNode}s, so
 * they can carry a chain of {@link org.flixelgdx.audio.FlixelAudioEffect FlixelAudioEffect}s:
 * filters and equalizer bands, an echo, a reverb, a compressor, and an analyzer that reads the audio
 * for visualizers. Every setting can change while audio plays:
 *
 * <pre>{@code
 * FlixelLowPassEffect muffle = new FlixelLowPassEffect(800f);
 * Flixel.sound.getMusicGroup().addEffect(muffle);
 * muffle.setCutoff(2000f);
 * }</pre>
 *
 * @see org.flixelgdx.audio.FlixelSoundManager
 * @see org.flixelgdx.audio.FlixelSound
 * @see org.flixelgdx.audio.FlixelSoundSource
 */
package org.flixelgdx.audio;
