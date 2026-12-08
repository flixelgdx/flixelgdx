# Audio: Sound Effects, Music, and Volume

This guide covers playing sound effects and music, controlling a sound after it starts (volume, pitch, pan, fades,
seeking), reacting when a sound ends, keeping music playing across states, organizing sounds into groups for options
menus, preloading audio, and the differences between platforms.

## Table of contents

1. [How audio is organized](#how-audio-is-organized)
2. [Playing a sound effect](#playing-a-sound-effect)
3. [Playing music](#playing-music)
4. [Controlling a sound](#controlling-a-sound)
5. [Fading in and out](#fading-in-and-out)
6. [Knowing when a sound ends](#knowing-when-a-sound-ends)
7. [Sounds and state switches](#sounds-and-state-switches)
8. [Reusing sounds you play often](#reusing-sounds-you-play-often)
9. [Master volume, pausing, and muting](#master-volume-pausing-and-muting)
10. [Sound groups and options menus](#sound-groups-and-options-menus)
11. [Effects](#effects)
12. [Preloading audio](#preloading-audio)
13. [File formats and platforms](#file-formats-and-platforms)
14. [Reaching the platform's audio nodes](#reaching-the-platforms-audio-nodes)
15. [Check your understanding](#check-your-understanding)

## How audio is organized

Think of a mixing desk at a concert. Each instrument has its own channel with a volume slider (a `FlixelSound`).
Channels are plugged into buses, such as "drums" or "vocals," each with its own slider (a `FlixelSoundGroup`). Buses
can be plugged into other buses, and at the top sits the master bus, whose fader controls everything at once.

```
master
├── music     (playMusic(...) plays here)
└── sfx       (play(...) and create(...) play here unless you pick a group)
```

| Piece               | Role                                                                                      |
|---------------------|-------------------------------------------------------------------------------------------|
| `Flixel.sound`      | The `FlixelSoundManager`: plays sounds, owns the music slot and the group tree, pause and resume. |
| `FlixelSound`       | One playing (or ready-to-play) sound with its own volume, pitch, pan, and loop setting.   |
| `FlixelSoundGroup`  | A bus: a branch of the tree you can pause, resume, stop, and set the volume of together.  |
| `FlixelSoundSource` | The decoded audio data, loaded once and shared by every sound that plays it.              |

## Playing a sound effect

```java
// A one-shot sound effect from the assets folder.
Flixel.sound.play(Flixel.files.internal("sounds/jump.ogg"));

// At 50% volume.
Flixel.sound.play(Flixel.files.internal("sounds/coin.ogg"), 0.5f);

// Looping, until you stop it.
FlixelSound engine = Flixel.sound.play(Flixel.files.internal("sounds/engine.ogg"), 0.8f, true);
```

The first time a file is played, it is loaded and decoded; after that, the decoded data is cached and shared. To
avoid the small hitch of that first load in the middle of gameplay, preload sounds (see below).

## Playing music

Music gets its own slot, and it plays in the music group. Only one music track plays at a time, and starting a new
one stops the old one:

```java
Flixel.sound.playMusic(Flixel.files.internal("music/theme.ogg"));            // Loops, full volume.
Flixel.sound.playMusic(Flixel.files.internal("music/boss.ogg"), 0.8f);       // Loops, 80% volume.
Flixel.sound.playMusic(Flixel.files.internal("music/jingle.ogg"), 1f, false); // Plays once.

Flixel.sound.getMusic().fadeOut(1f); // getMusic() always returns the current track.
```

## Controlling a sound

`play(...)` returns the `FlixelSound`, which you can keep to control it later. Most setters return the sound, so they
chain:

```java
FlixelSound s = Flixel.sound.play(Flixel.files.internal("sounds/alarm.ogg"));

s.setVolume(0.5f);        // 0 to 1.
s.setPitch(1.2f);         // 1 is normal; higher is faster and higher-pitched.
s.setPan(-1f);            // -1 is fully left, 0 is centered, 1 is fully right.
s.setLooped(true);

s.pause();
s.resume();
s.stop();                 // Pause and rewind to the start.
s.play();                 // Start again from the beginning.
s.play(false);            // Continue from where it is instead of restarting.
s.play(true, 1500f);      // Restart from 1.5 seconds in.

float position = s.getTime();   // Milliseconds.
float length = s.getLength();   // Milliseconds.
s.setTime(30000f);              // Jump to 30 seconds.
s.setEndTime(45000f);           // Stop at 45 seconds (or null for the real end).
boolean playing = s.isPlaying();
```

A small random pitch makes repeated effects (footsteps, gunshots) sound less mechanical:

```java
s.setPitch(Flixel.random.nextFloat(0.9f, 1.1f));
```

## Fading in and out

```java
music.fadeIn(2f);              // From silent to full volume over 2 seconds.
music.fadeIn(2f, 0f, 0.6f);    // From 0 to 60%.
music.fadeOut(1f);             // To silent over 1 second.
music.fadeOut(1f, 0.2f);       // Down to 20%, for ducking under dialog.
```

Fades are tweens under the hood. A sound's fade tween is reachable through `getFadeTween()` if you need to cancel it.

## Knowing when a sound ends

Every sound has an `onComplete` signal that fires when it finishes (for a non-looping sound) or reaches its end time:

```java
FlixelSound line = Flixel.sound.play(Flixel.files.internal("voice/intro.ogg"));
line.onComplete.add(data -> showNextDialogLine());
```

The signal carries no data (its type is `Void`), so the parameter is always `null`.

## Sounds and state switches

When you switch states, every sound that is not marked **persistent** is stopped and released, **including the
music**. That is usually what you want: the level's sounds should not leak into the menu. For music that should keep
playing across screens (a menu theme shared by the title, options, and level select screens), mark it persistent:

```java
FlixelSound theme = Flixel.sound.playMusic(Flixel.files.internal("music/menu.ogg"));
theme.setPersist(true);
```

When you later want it gone, fade it out and `destroy()` it, or start new music with `playMusic(...)`, which replaces
it.

## Reusing sounds you play often

Each call to `Flixel.sound.play(...)` creates a new `FlixelSound` object, and by default that object is kept until the
next state switch, even after it finishes. For a sound you trigger a few times that is fine. For a sound you trigger
constantly (a machine gun, footsteps), pick one of these:

**Create once, replay many times.** `create(...)` builds a sound without playing it. `play()` restarts it from the
beginning each time:

```java
private FlixelSound shot;

@Override
public void create() {
  super.create();
  shot = Flixel.sound.create(Flixel.files.internal("sounds/shot.ogg"));
}

private void fire() {
  shot.play(); // Restarts the same sound. No new object.
}
```

This cuts off the previous shot if it is still playing, which is often exactly right for rapid fire. If you need
overlapping copies, keep a small array of sounds and cycle through it.

**Let one-shots clean themselves up.** If you do want a new sound each time, have it release itself when it ends:

```java
Flixel.sound.play(Flixel.files.internal("sounds/explosion.ogg")).setAutoDestroy(true);
```

## Master volume, pausing, and muting

```java
Flixel.sound.setMasterVolume(0.7f);       // Everything at 70%.
Flixel.sound.changeMasterVolume(-0.1f);   // A bit quieter.
float master = Flixel.sound.getMasterVolume();

Flixel.sound.pause();   // Pause every sound.
Flixel.sound.resume();  // Resume them.
```

The master volume is the volume of the master group, so `Flixel.sound.getMasterGroup().setVolume(0.7f)` does the same
thing. Pausing pauses the master group, and resuming brings back everything except groups you paused yourself.

A mute toggle is a master volume of `0` that remembers the old value. Store the player's choice with
[`Flixel.save`](saving.md).

When the window loses focus, audio pauses automatically and resumes when focus returns, as long as `Flixel.autoPause`
is `true` (the default). The debugger's pause (F3) also pauses audio.

## Sound groups and options menus

Groups let you control a whole branch of sounds at once, which is how "Music" and "Effects" sliders in an options
menu work. The manager already has the groups those sliders need:

```java
Flixel.sound.getMusicGroup().setVolume(musicSlider);
Flixel.sound.getSfxGroup().setVolume(effectsSlider);
```

Volumes multiply down the tree. A sound at 50% in the sfx group at 50%, with the master at 50%, plays at 12.5%.

### Making your own groups

`createGroup()` adds a group under the master group. Pass a parent to put it somewhere else:

```java
// Once, at startup (for example on your game class).
public static FlixelSoundGroup voices;
public static FlixelSoundGroup footsteps;

voices = Flixel.sound.createGroup(Flixel.sound.getSfxGroup());  // master > sfx > voices
footsteps = Flixel.sound.createGroup(Flixel.sound.getSfxGroup()); // master > sfx > footsteps

// Play into a group with the four-argument play(...) or create(...).
Flixel.sound.play(Flixel.files.internal("voice/grunt.ogg"), 1f, false, voices);

// A voice-volume slider:
voices.setVolume(voiceSlider);
```

### Pausing, stopping, and moving

```java
voices.pause();    // Silences voices and every group below it. Sounds keep their place.
voices.resume();   // Brings them back. A group below that you paused yourself stays paused.
voices.stop();     // Stops every sound in voices and below, rewinding them.

footsteps.setParent(voices);   // Move a group, with everything below it, at runtime.
sound.setGroup(footsteps);     // Move a single sound.
```

`setParent(...)` refuses to make a loop (a group under itself, or under one of its own children). A group's children
are listed by `getChildCount()` and `getChild(i)`, and its sounds by `getSoundCount()` and `getSound(i)`.

### Sends: sharing one effect between groups

A group can send a copy of its audio to another group as well, at a chosen amount. The audio still goes to its parent
as usual; the target gets an extra copy, taken after the group's volume and effects. The usual use is a shared effect
bus, so several groups go through one reverb instead of each needing its own:

```java
FlixelSoundGroup reverbBus = Flixel.sound.createGroup();
reverbBus.addEffect(new FlixelReverbEffect(0.8f));

voices.addSend(reverbBus, 0.4f);     // 40% of the voices also go through the bus.
footsteps.addSend(reverbBus, 0.2f);

voices.addSend(reverbBus, 0.6f);     // Calling it again only changes the amount, so it can be tweened.
voices.removeSend(reverbBus);
```

`getSendCount()`, `getSendTarget(i)`, and `getSendAmount(...)` list a group's sends. Sends that would make a loop are
refused, the same way `setParent(...)` refuses one, and destroying a group removes every send into it.

Destroying a group destroys every group and sound below it, like unplugging a bus takes everything plugged into it
along. `Flixel.sound.resetSession()` destroys and rebuilds the music and sfx groups (and so every group you made under
them), but keeps groups you made directly under the master.

## Effects

Effects change how audio sounds: muffled behind a wall, thin over a radio, with more bass. They work like guitar
pedals plugged in a row. Both sounds and groups take them, and audio runs through them in the order you add them
before it reaches the group above.

```java
FlixelLowPassEffect muffle = new FlixelLowPassEffect(800f);  // Cutoff in hertz.
Flixel.sound.getMusicGroup().addEffect(muffle);              // The whole music bus.

FlixelSound radio = Flixel.sound.play(Flixel.files.internal("voice/report.ogg"));
radio.addEffect(new FlixelBandPassEffect(1500f, 2f));         // Just this one sound.

Flixel.sound.getMusicGroup().removeEffect(muffle);           // Back to normal.
```

| Effect                 | What it does                                                         | Settings                       |
|------------------------|----------------------------------------------------------------------|--------------------------------|
| `FlixelLowPassEffect`  | Keeps the lows, fades the highs. Muffled, underwater, next room.     | cutoff, resonance              |
| `FlixelHighPassEffect` | Keeps the highs, fades the lows. Thin, phone call, small speaker.    | cutoff, resonance              |
| `FlixelBandPassEffect` | Keeps a band around a frequency. Walkie-talkie, old telephone.       | frequency, Q                   |
| `FlixelEqEffect`       | One equalizer band: `NOTCH`, `PEAKING`, `LOW_SHELF`, or `HIGH_SHELF`. | type, frequency, gain (dB), Q  |
| `FlixelDelayEffect`    | Echoes that repeat and fade. Canyons, caves, big halls.              | delay (s), feedback            |
| `FlixelReverbEffect`   | The ring of a room: small rooms to huge stone halls.                 | room size, damping, width      |
| `FlixelCompressorEffect` | Turns loud moments down so the level stays even.                 | threshold, ratio, knee, attack, release |
| `FlixelAudioAnalyzer`  | Changes nothing; reads the audio for visualizers and beat effects.   | size, smoothing                |

Chain a few `FlixelEqEffect`s for a full equalizer:

```java
FlixelSoundGroup music = Flixel.sound.getMusicGroup();
music.addEffect(new FlixelEqEffect(FlixelEqEffect.Type.LOW_SHELF, 200f, 6f));    // More bass.
music.addEffect(new FlixelEqEffect(FlixelEqEffect.Type.HIGH_SHELF, 4000f, -3f)); // Softer treble.
```

### Echoes

`FlixelDelayEffect` repeats the audio after a delay. The feedback is how much of each echo comes back again: 0 gives
one echo, and values close to 1 (up to 0.95) fade very slowly.

```java
FlixelDelayEffect cave = new FlixelDelayEffect(0.33f, 0.5f); // Echoes a third of a second apart.
Flixel.sound.getSfxGroup().addEffect(cave);
```

A delay starts with a mix of 0.5, so the sound and its echoes are equally loud. The longest delay is fixed when the
effect is created, because the memory for it is reserved up front: 2 seconds by default, or pass a third argument,
such as `new FlixelDelayEffect(0.5f, 0.4f, 8f)`, to allow changing the delay up to 8 seconds later. Disabling a delay
silences its echoes but keeps them running, so turning it back on does not replay old echoes.

### Reverb

`FlixelReverbEffect` makes audio sound like it is in a space. The room size (0 to 1) is how long it rings, the damping
(0 to 1) is how fast the bright part fades (curtains damp a lot, bare stone very little), and the width (0 to 1) is how
far it spreads between the speakers. It starts with a mix of 0.35.

```java
FlixelReverbEffect hall = new FlixelReverbEffect(0.85f, 0.1f); // A big stone hall.
```

A reverb costs more than the other effects, so when several groups share a space, put one reverb on its own group and
send to it (see [Sends](#sends-sharing-one-effect-between-groups)). On desktop and Android every setting changes live.
On the web, damping, width, and mix change live too. A new room size needs a new impulse response, which the browser
takes a while to prepare, so while the room size keeps changing (a tween or a dragged slider), the web reverb catches up
about twice a second and lands on the final size once the changes stop.

### Compressor

`FlixelCompressorEffect` keeps the level even, like a sound engineer pulling the fader down whenever things get too
loud. Audio above the threshold (in dB, -100 to 0) is turned down by the ratio (4 means 4 dB over comes out as 1 dB
over). The knee softens the start, and the attack and release are how quickly it reacts and lets go. Like the Web
Audio API's compressor, it then raises everything by a fixed amount, so compressed audio is not just quieter.

```java
// Keep explosions from drowning out everything else.
Flixel.sound.getSfxGroup().addEffect(new FlixelCompressorEffect(-18f, 4f));
```

The no-argument constructor uses the Web Audio API's defaults (threshold -24 dB, ratio 12, knee 30 dB, attack 3 ms,
release 250 ms).

### Reading the audio: visualizers and beat pulses

`FlixelAudioAnalyzer` is an effect that only listens. Put it on a group or sound, then read it every frame into arrays
you allocated once:

```java
FlixelAudioAnalyzer analyzer = new FlixelAudioAnalyzer(1024);
Flixel.sound.getMusicGroup().addEffect(analyzer);

float[] bars = new float[analyzer.getBinCount()]; // 512 bands. Allocate once, not every frame.

@Override
public void update(float elapsed) {
  super.update(elapsed);
  analyzer.getFrequencies(bars);    // bars[0] is the lowest band. Each value is 0 to 1.
  float pulse = analyzer.getPeak(); // 0 to 1: scale a sprite with it for a beat pulse.
}
```

- `getFrequencies(out)` fills frequency levels from 0 to 1 (mapped from -100 dB to -30 dB, the same on every
  platform), smoothed over time. `setSmoothing(...)` changes how calm the bars are: 0.8 by default, 0 for raw.
- `getWaveform(out)` fills the latest samples from -1 to 1, mixed to mono, for an oscilloscope line.
- `getPeak()` is the loudest recent sample.

The size (a power of two from 32 to 32768, 2048 by default) is how many recent samples each read looks at. Larger
sizes give more, narrower bands but react a little later. Each band is about `sampleRate / size` hertz wide, so 47 Hz
at 48,000 Hz with a size of 1024. An analyzer never changes the audio, so its mix and enabled settings do nothing.

### Changing effects while audio plays

Every setting can change at any time, even every frame, and setters do not allocate. That makes effects easy to
animate:

```java
FlixelLowPassEffect underwater = new FlixelLowPassEffect(20000f);
Flixel.sound.getSfxGroup().addEffect(underwater);

// Each frame, muffle more the deeper the player dives:
underwater.setCutoff(FlixelMath.lerp(20000f, 600f, depth));
```

Every effect also has two shared settings:

```java
underwater.setEnabled(false); // Bypass it, keeping its place in the chain. Cheaper than removing it.
underwater.setMix(0.5f);      // Half processed, half untouched. 0 is fully dry, 1 is fully wet.
```

### Rules

- An effect belongs to one sound or group at a time. Remove it before adding it somewhere else.
- `addEffect(effect, index)` places an effect at a position in the chain (0 runs first). `getEffectCount()` and
  `getEffect(i)` list the chain, and `clearEffects()` empties it.
- Destroying a sound or group detaches its effects, so they can be reused.
- Values are clamped to a safe range: frequencies to 10 Hz through 22,000 Hz, Q to 0.0001 through 1000, gains to plus
  or minus 40 dB, and the mix to 0 through 1.

The filters use the same formulas on every platform (those of the Web Audio API), so a filter sounds the same on
desktop, Android, and the web.

## Preloading audio

Decoding a long music file can take a moment. On a loading screen, ask the asset manager to load audio ahead of time;
later `play(...)` calls find it already decoded:

```java
Flixel.assets.load("music/theme.ogg");
Flixel.assets.load("sounds/explosion.ogg");
// ... call Flixel.assets.update() each frame until it returns true ...
```

See [Files and Assets](files-and-assets.md) for loading screens.

## File formats and platforms

| Format | Supported |
|--------|-----------|
| `.ogg` | Yes. A good default for both music and effects.            |
| `.mp3` | Yes.                                                       |
| `.wav` | Yes. Uncompressed, so best for very short effects.         |
| `.flac`| Yes. Lossless and large; usually more than a game needs.   |

| Platform | Audio engine     | Notes                                                                                       |
|----------|------------------|---------------------------------------------------------------------------------------------|
| Desktop  | miniaudio        |                                                                                             |
| Web      | Web Audio API    | Browsers do not allow sound until the player interacts with the page. The framework starts audio on the first click, tap, or key press by itself. A title screen with "click to start" hides this nicely. |
| Android  | miniaudio        | With `Flixel.autoPause = false`, audio keeps playing when the app goes to the background.   |

Keep file names lowercase and use forward slashes: the web and Android are case-sensitive.

## Reaching the platform's audio nodes

Most games never need this. When a game does need something the framework does not offer, such as its own native DSP,
the platform backends expose what they are built on:

| Platform         | What you can reach                                                                                                      |
|------------------|-------------------------------------------------------------------------------------------------------------------------|
| Desktop, Android | `FlixelMiniAudioFactory`: `getEngine()` (the `ma_engine` pointer) and `getBinding()` (every native call).                 |
|                  | `FlixelMiniAudioSound.getHandle()`, `FlixelMiniAudioGroup.getHandle()`, and `FlixelMiniAudioEffectPeer.getHandle()`: miniaudio node pointers. |
| Web              | `FlixelWebAudioFactory.getContext()`, `FlixelWebAudioGroup.getGainNode()`, and `FlixelWebAudioSound.getGainNode()`.      |
|                  | `FlixelWebAudioEffectPeer`: `getInput()`, `getOutput()`, and `getProcessor()` for an effect's nodes.                    |

Reach an effect's backend side through `effect.getPeer()`, and check its type first, since it differs per platform:

```java
if (Flixel.sound.getFactory() instanceof FlixelMiniAudioFactory miniaudio) {
  long engine = miniaudio.getEngine();
  // Call your own native code with the engine, through the foreign function API on desktop.
}
```

The miniaudio handles are plain pointers to miniaudio nodes, so native code can attach its own nodes between them. On
desktop the library is called through Java's foreign function API (`FlixelMiniAudioFfm`), and on Android through JNI
(`FlixelMiniAudioJni`).

Write custom audio processing in native code, not in Java. Audio runs on its own thread with a deadline every few
milliseconds, and a garbage collection pause there is an audible click.

## Check your understanding

1. Your level's music stops when the pause substate opens. Is a state switch to blame?
2. Your menu music cuts out when moving from the title screen to the options screen. What is the fix?
3. A machine gun fires ten shots per second for minutes at a time. How should its sound be played?
4. You pause the voices group during a cutscene, then the window loses and regains focus. Do the voices come back?

(Answers: no, opening a substate is not a switch; check whether the parent paused it, or whether `onFocusLost` and
auto-pause did; call `setPersist(true)` on the music; create the sound once and call `play()` on it for each shot, or
mark each one-shot with `setAutoDestroy(true)`; no, focus only pauses and resumes the master group, and the voices
group stays paused until you resume it.)

**Next:** [Tweens and Timers](tweens-and-timers.md)
