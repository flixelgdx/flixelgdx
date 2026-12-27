# Audio: Sounds, Music, Groups, and Effects

This guide starts with the basics (playing a sound effect, playing music, changing the volume) and builds up to the
whole audio system: the group tree behind every options menu, effect chains on sounds and groups, shared effect buses,
reading the audio for visualizers, and reaching each platform's audio engine directly.

You can stop reading at any section. The first half is all most games need.

## Table of contents

**The basics**

1. [How audio is organized](#how-audio-is-organized)
2. [Playing a sound effect](#playing-a-sound-effect)
3. [Playing music](#playing-music)
4. [Controlling a sound](#controlling-a-sound)
5. [Fading in and out](#fading-in-and-out)
6. [Knowing when a sound ends](#knowing-when-a-sound-ends)
7. [Sounds and state switches](#sounds-and-state-switches)
8. [Reusing sounds you play often](#reusing-sounds-you-play-often)
9. [Master volume, pausing, and muting](#master-volume-pausing-and-muting)

**Groups**

10. [The group tree](#the-group-tree)
11. [Volume sliders for an options menu](#volume-sliders-for-an-options-menu)
12. [Making your own groups](#making-your-own-groups)
13. [Pausing, stopping, and moving groups](#pausing-stopping-and-moving-groups)
14. [Destroying groups and resetting the session](#destroying-groups-and-resetting-the-session)

**Nodes and effects**

15. [Nodes and effect chains](#nodes-and-effect-chains)
16. [Filters and equalizers](#filters-and-equalizers)
17. [Echoes](#echoes)
18. [Reverb](#reverb)
19. [Compressor](#compressor)
20. [Reading the audio: visualizers and beat pulses](#reading-the-audio-visualizers-and-beat-pulses)
21. [Changing effects while audio plays](#changing-effects-while-audio-plays)
22. [Sends: sharing one effect between groups](#sends-sharing-one-effect-between-groups)

**Putting it together**

23. [Recipes](#recipes)
24. [Preloading audio](#preloading-audio)
25. [File formats and platforms](#file-formats-and-platforms)
26. [Performance](#performance)
27. [Reaching the platform's audio engine](#reaching-the-platforms-audio-engine)
28. [Check your understanding](#check-your-understanding)

## How audio is organized

Think of a mixing desk at a concert. Each instrument has its own channel with a volume slider: that is a
`FlixelSound`. Channels plug into buses, such as "drums" or "vocals," each with its own slider: that is a
`FlixelSoundGroup`. Buses can plug into other buses, and at the top sits the master bus, whose fader controls
everything at once. Between a channel and its bus you can plug in effect pedals, such as an echo or a filter.

When the game starts, the tree looks like this:

```
master
├── music     (playMusic(...) plays here)
└── sfx       (play(...) and create(...) play here unless you pick a group)
```

| Piece                | Role                                                                                         |
|----------------------|----------------------------------------------------------------------------------------------|
| `Flixel.sound`       | The `FlixelSoundManager`: plays sounds, owns the music slot and the group tree.              |
| `FlixelSound`        | One playing (or ready-to-play) sound with its own volume, pitch, pan, and loop setting.      |
| `FlixelSoundGroup`   | A bus: a branch of the tree you can set the volume of, pause, stop, and move together.       |
| `FlixelAudioEffect`  | An effect pedal, such as `FlixelLowPassEffect` or `FlixelReverbEffect`.                      |
| `FlixelAudioNode`    | Anything that takes effects. Both sounds and groups are nodes.                               |
| `FlixelSoundSource`  | The decoded audio data, loaded once and shared by every sound that plays it.                 |

Audio flows from each sound, through its own effects, into its group; through the group's volume and effects, into the
group above; and so on up to the master group and the speakers.

## Playing a sound effect

```java
// A one-shot sound effect from the assets folder.
Flixel.sound.play(Flixel.files.internal("sounds/jump.ogg"));

// At 50% volume.
Flixel.sound.play(Flixel.files.internal("sounds/coin.ogg"), 0.5f);

// Looping, until you stop it.
FlixelSound engine = Flixel.sound.play(Flixel.files.internal("sounds/engine.ogg"), 0.8f, true);

// Into a group other than sfx (see "Making your own groups").
Flixel.sound.play(Flixel.files.internal("voice/hello.ogg"), 1f, false, voices);
```

The first time a file is played, it is loaded and decoded; after that, the decoded data is cached and shared. To
avoid the small hitch of that first load in the middle of gameplay, preload sounds (see
[Preloading audio](#preloading-audio)).

## Playing music

Music gets its own slot, and it plays in the music group. Only one music track plays at a time, and starting a new one
stops the old one:

```java
Flixel.sound.playMusic(Flixel.files.internal("music/theme.ogg"));            // Loops, full volume.
Flixel.sound.playMusic(Flixel.files.internal("music/boss.ogg"), 0.8f);       // Loops, 80% volume.
Flixel.sound.playMusic(Flixel.files.internal("music/jingle.ogg"), 1f, false); // Plays once.

FlixelSound music = Flixel.sound.getMusic(); // The current track, or null when none is playing.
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
line.onComplete.add(_ -> showNextDialogLine());
```

The signal carries no data (its type is `Void`), so the parameter is always `null`, which is why it is unnamed here.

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

Groups are not cleared on a state switch. Groups you create stay in the tree until you destroy them, so create them once
(for example in your game class) rather than in every state's `create()`.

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
is `true` (the default). Pausing the game from the debugger (F3) pauses audio too.

## The group tree

Every sound plays through a group, and every group except the master has a parent. Three groups always exist:

| Group                                | Getter                             | Holds                                              |
|--------------------------------------|------------------------------------|----------------------------------------------------|
| Master                               | `Flixel.sound.getMasterGroup()`    | Everything. Its volume is the master volume.       |
| Music                                | `Flixel.sound.getMusicGroup()`     | The track `playMusic(...)` plays.                  |
| SFX                                  | `Flixel.sound.getSfxGroup()`       | Sounds played or created without a group.          |

Volumes multiply down the tree. A sound at 50% in the sfx group at 50%, with the master at 50%, plays at 12.5%. Pausing
works the same way: a paused group silences everything below it.

## Volume sliders for an options menu

The built-in groups are exactly what "Music" and "Effects" sliders need:

```java
Flixel.sound.getMusicGroup().setVolume(musicSlider);
Flixel.sound.getSfxGroup().setVolume(effectsSlider);
Flixel.sound.setMasterVolume(masterSlider);
```

## Making your own groups

`createGroup()` adds a group under the master group. Pass a parent to put it somewhere else:

```java
// Once, at startup (for example on your game class).
public static FlixelSoundGroup voices;
public static FlixelSoundGroup footsteps;
public static FlixelSoundGroup ambience;

voices = Flixel.sound.createGroup(Flixel.sound.getSfxGroup());    // master > sfx > voices
footsteps = Flixel.sound.createGroup(Flixel.sound.getSfxGroup()); // master > sfx > footsteps
ambience = Flixel.sound.createGroup();                            // master > ambience

// Play into a group with the four-argument play(...), or with create(file, group).
Flixel.sound.play(Flixel.files.internal("voice/grunt.ogg"), 1f, false, voices);

// A voice-volume slider:
voices.setVolume(voiceSlider);
```

Putting voices and footsteps under sfx means the "Effects" slider still reaches them, and each also gets a slider of its
own. A group directly under the master, like ambience above, is independent of the sfx slider.

## Pausing, stopping, and moving groups

```java
voices.pause();    // Silences voices and every group below it. Sounds keep their place.
voices.resume();   // Brings them back. A group below that you paused yourself stays paused.
voices.stop();     // Stops every sound in voices and below, rewinding them.

footsteps.setParent(voices);   // Move a group, with everything below it, at runtime.
sound.setGroup(footsteps);     // Move a single sound.
```

`setParent(...)` refuses to make a loop (a group under itself, or under one of its own children) and throws an
`IllegalArgumentException` instead. To walk the tree, a group lists its children with `getChildCount()` and
`getChild(i)`, its sounds with `getSoundCount()` and `getSound(i)`, and its parent with `getParent()`.
`isPausedInTree()` tells you whether the group or any group above it is paused.

## Destroying groups and resetting the session

Destroying a group destroys every group and sound below it, like unplugging a bus takes everything plugged into it
along. Its effects are detached so you can reuse them, and every send into it is removed.

```java
ambience.destroy();
```

`Flixel.sound.resetSession()` destroys every sound and rebuilds the music and sfx groups, and with them every group you
made under them. Groups you made directly under the master survive, and the master keeps its volume. Use it instead of
tearing the whole audio engine down and up again.

The manager does not rebuild the music and sfx groups on its own. If you move one of them under your own group and then
destroy that group, the built-in group is destroyed too, and sounds played without a group fail until you call
`resetSession()`. Destroy the groups you moved them under only after moving them back.

## Nodes and effect chains

Effects change how audio sounds: muffled behind a wall, thin over a radio, echoing in a cave. They work like guitar
pedals plugged in a row. Sounds and groups are both `FlixelAudioNode`s, so both take effects, and audio runs through
them in the order you add them before it reaches the group above.

```java
FlixelLowPassEffect muffle = new FlixelLowPassEffect(800f);  // Cutoff in hertz.
Flixel.sound.getMusicGroup().addEffect(muffle);              // The whole music bus.

FlixelSound radio = Flixel.sound.play(Flixel.files.internal("voice/report.ogg"));
radio.addEffect(new FlixelBandPassEffect(1500f, 2f));        // Just this one sound.

Flixel.sound.getMusicGroup().removeEffect(muffle);           // Back to normal.
```

### Where to put an effect

An effect on a group changes that group **and everything below it**, because every group below flows through it on the
way up. Nothing outside that branch is touched. So put the effect at the highest group that still covers only what you
want to change:

```
master          <- here: everything, music included (a muffle while the player is underwater)
├── music       <- here: only the music
└── sfx         <- here: every sound effect, including voices and footsteps
    ├── voices  <- here: only voices (a radio filter on every voice line)
    └── footsteps
```

The master group is the right place only when everything should change. If the music should stay clear while the
sound effects are muffled, put the effect on sfx instead.

Put an effect on a single sound when only that sound should change: one radio voice, one footstep in a puddle. Each
sound runs its own copy of its effects, so do not put effects on hundreds of short sounds; put the sounds in a group
and put the effect on the group.

An effect placed this way changes the audio itself: everything in the branch comes out muffled, or filtered, or
echoing. When you instead want to add one shared effect on top of several groups, with each group choosing how much of
it it gets, use a send (see [Sends](#sends-sharing-one-effect-between-groups)).

### The effects

| Effect                   | What it does                                                           | Settings                                |
|--------------------------|------------------------------------------------------------------------|-----------------------------------------|
| `FlixelLowPassEffect`    | Keeps the lows, fades the highs. Muffled, underwater, next room.       | cutoff, resonance                       |
| `FlixelHighPassEffect`   | Keeps the highs, fades the lows. Thin, phone call, small speaker.      | cutoff, resonance                       |
| `FlixelBandPassEffect`   | Keeps a band around a frequency. Walkie-talkie, old telephone.         | frequency, Q                            |
| `FlixelEqEffect`         | One equalizer band: `NOTCH`, `PEAKING`, `LOW_SHELF`, or `HIGH_SHELF`.  | type, frequency, gain (dB), Q           |
| `FlixelDelayEffect`      | Echoes that repeat and fade. Canyons, caves, big halls.                | delay (s), feedback                     |
| `FlixelReverbEffect`     | The ring of a room: small rooms to huge stone halls.                   | room size, damping, width               |
| `FlixelCompressorEffect` | Turns loud moments down so the level stays even.                       | threshold, ratio, knee, attack, release |
| `FlixelAudioAnalyzer`    | Changes nothing; reads the audio for visualizers and beat effects.     | size, smoothing                         |

Every effect also has two shared settings:

```java
muffle.setEnabled(false); // Bypass it, keeping its place in the chain. Cheaper than removing and re-adding it.
muffle.setMix(0.5f);      // Half processed, half untouched. 0 is fully dry, 1 is fully wet.
```

Rules for chains:

- An effect belongs to one node at a time. Remove it before adding it somewhere else; adding it twice throws an
  `IllegalStateException`. `getOwner()` tells you where it is.
- `addEffect(effect, index)` places an effect at a position in the chain (0 runs first). `getEffectCount()` and
  `getEffect(i)` list the chain, and `clearEffects()` empties it.
- Destroying a sound or group detaches its effects, so they can be reused.
- Values are clamped to a safe range: frequencies to 10 Hz through 22,000 Hz, Q to 0.0001 through 1000, gains to plus
  or minus 40 dB, and the mix to 0 through 1.

## Filters and equalizers

The low-pass and high-pass filters take a cutoff in hertz and an optional resonance (0.7071 by default, a smooth
curve; higher values add a peak at the cutoff). The band-pass takes a center frequency and a Q, where a higher Q keeps a
narrower band.

Chain a few `FlixelEqEffect`s for a full equalizer:

```java
FlixelSoundGroup music = Flixel.sound.getMusicGroup();
music.addEffect(new FlixelEqEffect(FlixelEqEffect.Type.LOW_SHELF, 200f, 6f));    // More bass.
music.addEffect(new FlixelEqEffect(FlixelEqEffect.Type.PEAKING, 1000f, -4f, 2f)); // A dip in the middle.
music.addEffect(new FlixelEqEffect(FlixelEqEffect.Type.HIGH_SHELF, 4000f, -3f)); // Softer treble.
```

The filters use the same formulas on every platform (those of the Web Audio API), so a filter sounds the same on
desktop, Android, and the web. Large boosts are loud on every platform: a +40 dB shelf on full-scale music clips.

## Echoes

`FlixelDelayEffect` repeats the audio after a delay. The feedback is how much of each echo comes back again: 0 gives one
echo, and values close to 1 (up to 0.95) fade very slowly.

```java
FlixelDelayEffect cave = new FlixelDelayEffect(0.33f, 0.5f); // Echoes a third of a second apart.
Flixel.sound.getSfxGroup().addEffect(cave);
```

A delay starts with a mix of 0.5, so the sound and its echoes are equally loud. The longest delay is fixed when the
effect is created, because the memory for it is reserved up front: 2 seconds by default, or pass a third argument,
such as `new FlixelDelayEffect(0.5f, 0.4f, 8f)`, to allow changing the delay up to 8 seconds later. Disabling a delay
silences its echoes but keeps them running, so turning it back on does not replay old echoes.

## Reverb

`FlixelReverbEffect` makes audio sound like it is in a space. The room size (0 to 1) is how long it rings, the damping
(0 to 1) is how fast the bright part fades (curtains damp a lot, bare stone very little), and the width (0 to 1) is how
far it spreads between the speakers. It starts with a mix of 0.35.

```java
FlixelReverbEffect hall = new FlixelReverbEffect(0.85f, 0.1f); // A big stone hall: room size, damping.
hall.setWidth(1f);
```

A reverb costs more than the other effects, so when several groups share a space, put one reverb on its own group and
send to it (see [Sends](#sends-sharing-one-effect-between-groups)).

On desktop and Android every setting changes live. On the web, damping, width, and mix change live too, but a new room
size needs a new impulse response, which the browser takes a while to prepare. While the room size keeps changing (a
tween or a dragged slider), the web reverb catches up about twice a second and lands on the final size once the changes
stop.

## Compressor

`FlixelCompressorEffect` keeps the level even, like a sound engineer pulling the fader down whenever things get too
loud. Audio above the threshold (in dB, -100 to 0) is turned down by the ratio (4 means 4 dB over comes out as 1 dB
over). The knee softens the start, and the attack and release are how quickly it reacts and lets go. Like the Web Audio
API's compressor, it then raises everything by a fixed amount, so compressed audio is not just quieter.

```java
// Keep explosions from drowning out everything else.
Flixel.sound.getSfxGroup().addEffect(new FlixelCompressorEffect(-18f, 4f)); // Threshold, ratio.
```

The no-argument constructor uses the Web Audio API's defaults (threshold -24 dB, ratio 12, knee 30 dB, attack 3 ms,
release 250 ms). `setKnee(...)`, `setAttack(...)`, and `setRelease(...)` change the rest.

## Reading the audio: visualizers and beat pulses

`FlixelAudioAnalyzer` is an effect that only listens. It never changes the audio; it lets your game look at the sound
while it plays, so visuals can react to it: equalizer bars that dance to the music, an oscilloscope line, a speaker that
thumps on every kick drum, or a character's mouth that opens when they talk.

Think of it as a microphone clipped onto one bus of the mixing desk. Whatever flows through that group, the microphone
hears; everything else, it does not.

### What it gives you

| Method               | Fills or returns                                        | Values          | Good for                                     |
|----------------------|---------------------------------------------------------|-----------------|----------------------------------------------|
| `getFrequencies(out)` | How loud each frequency band is, lowest band first     | 0 to 1 per band | Equalizer bars, detecting bass or a kick drum |
| `getWaveform(out)`    | The latest samples, oldest first, mixed to mono        | -1 to 1         | Oscilloscope lines, measuring loudness       |
| `getPeak()`           | The loudest of the latest samples                      | 0 to 1          | A quick beat pulse or a volume meter         |

### Setting one up

```java
// The size decides how many recent samples each read looks at (see below). 1024 is a good start for visuals.
FlixelAudioAnalyzer analyzer = new FlixelAudioAnalyzer(1024);
analyzer.setSmoothing(0.7f); // How calm the frequency bars are: 0 is raw and jumpy, up to 0.99 is very slow.

// Clip the microphone onto the bus you want to hear.
Flixel.sound.getMusicGroup().addEffect(analyzer);
```

Where you put it decides what it hears: on the music group for a music visualizer, on a voices group for lip sync, on
the master group for everything the player hears. To listen somewhere else later, move it like any effect:

```java
analyzer.getOwner().removeEffect(analyzer);
Flixel.sound.getMasterGroup().addEffect(analyzer);
```

Create the analyzer and its arrays once (for example in `create()`), then read it every frame in `update(...)`. Reading
fills arrays you already own, so it does not allocate.

### Example: equalizer bars

The analyzer has `getBinCount()` bands (half its size, so 512 for a size of 1024), spread evenly from 0 Hz up to half
the sample rate. Evenly spread bands crowd all the interesting low notes into the first few, so a visualizer usually
groups them: a few bands per bar for the lows, many per bar for the highs. This draws 32 bars that grow upward:

```java
private static final int BAR_COUNT = 32;
private static final int BAR_HEIGHT = 200;

private FlixelAudioAnalyzer analyzer;
private float[] bands;
private final FlixelSprite[] bars = new FlixelSprite[BAR_COUNT];

@Override
public void create() {
  super.create();
  analyzer = new FlixelAudioAnalyzer(1024);
  Flixel.sound.getMusicGroup().addEffect(analyzer);
  bands = new float[analyzer.getBinCount()];

  for (int i = 0; i < BAR_COUNT; i++) {
    FlixelSprite bar = new FlixelSprite().makeGraphic(10, BAR_HEIGHT, FlixelColor.CYAN);
    bar.setOrigin(0f, BAR_HEIGHT); // Scale from the bottom edge, so bars grow upward.
    bar.setPosition(20f + i * 12f, 100f);
    add(bar);
    bars[i] = bar;
  }
}

@Override
public void update(float elapsed) {
  super.update(elapsed);
  int count = analyzer.getFrequencies(bands);
  for (int i = 0; i < BAR_COUNT; i++) {
    // Each bar covers a range of bands that grows toward the highs (a rough log scale).
    int from = (int) (count * Math.pow(i / (float) BAR_COUNT, 2.5));
    int to = Math.max(from + 1, (int) (count * Math.pow((i + 1) / (float) BAR_COUNT, 2.5)));
    float level = 0f;
    for (int b = from; b < to && b < count; b++) {
      level = Math.max(level, bands[b]);
    }
    bars[i].setScale(1f, level);
  }
}
```

The levels are already scaled from 0 to 1 (from -100 dB to -30 dB, the same way on every platform) and already
smoothed, so they can go straight into a scale, an alpha, or a color.

### Example: an oscilloscope line

`getWaveform(out)` fills `out.length` of the newest samples. A few hundred samples is only a few milliseconds of sound,
so read a longer stretch and draw every few samples. This places 128 dots along a line:

```java
private final float[] wave = new float[1024];      // About 21 ms of sound at 48,000 Hz.
private final FlixelSprite[] dots = new FlixelSprite[128];

// In create(): one small sprite per dot.
for (int i = 0; i < dots.length; i++) {
  dots[i] = new FlixelSprite().makeGraphic(2, 2, FlixelColor.YELLOW);
  add(dots[i]);
}

// In update(...):
analyzer.getWaveform(wave);
int step = wave.length / dots.length;
for (int i = 0; i < dots.length; i++) {
  float sample = wave[i * step];                   // -1 to 1.
  dots[i].setPosition(20f + i * 3f, 360f - sample * 60f);
}
```

The waveform is mixed to mono, so a stereo track draws one line.

### Example: a speaker that thumps on the kick drum

A kick drum lives in the lowest bands. Average them, and treat a sudden jump above the recent level as a hit:

```java
private float bass;        // The smoothed bass level.
private float thump;       // How far the speaker is pushed out, fading back to 0.

// In update(...):
int count = analyzer.getFrequencies(bands);
int lowBands = Math.max(1, count / 64);           // Roughly the bottom 375 Hz at a size of 1024.
float now = 0f;
for (int b = 0; b < lowBands; b++) {
  now += bands[b];
}
now /= lowBands;

if (now > bass + 0.15f) {                          // A sharp rise: a hit.
  thump = 1f;
}
bass += (now - bass) * 0.2f;                       // Follow the bass level slowly.
thump = Math.max(0f, thump - elapsed * 6f);        // Spring back over about a sixth of a second.
speaker.setScale(1f + thump * 0.15f);
```

Tune the `0.15f` threshold to your music: lower catches softer hits, higher only the strongest. For the simplest pulse,
`speaker.setScale(1f + analyzer.getPeak() * 0.2f)` already looks good on most tracks.

### Example: a talking character's mouth

For lip sync, put an analyzer on the group the character's voice plays in, and open the mouth with how loud the voice is
right now. The loudness of a stretch of samples is its root mean square (RMS), which follows what the ear hears better
than the peak does:

```java
private final FlixelAudioAnalyzer voiceMeter = new FlixelAudioAnalyzer(512);
private final float[] voiceWave = new float[512];

// In create():
voices.addEffect(voiceMeter);

// In update(...):
voiceMeter.getWaveform(voiceWave);
float sum = 0f;
for (float sample : voiceWave) {
  sum += sample * sample;
}
float loudness = (float) Math.sqrt(sum / voiceWave.length); // 0 for silence; speech is often 0.05 to 0.3.
float open = Math.min(1f, loudness * 5f);
mouth.setScale(1f, 0.2f + open * 0.8f);
```

Give each talking character their own group and analyzer if several can speak at once.

### Choosing a size

The size is a power of two from 32 to 32768, 2048 by default. It is how many recent samples each read looks at:

| Size   | Bands | Each band (at 48,000 Hz) | Reacts                | Good for                         |
|--------|-------|--------------------------|-----------------------|----------------------------------|
| 256    | 128   | about 190 Hz             | Very quickly          | Peaks, loudness, lip sync        |
| 1024   | 512   | about 47 Hz              | Quickly               | Most visualizers                 |
| 2048   | 1024  | about 23 Hz              | In about 40 ms        | Detailed spectrums (the default) |
| 8192   | 4096  | about 6 Hz               | Noticeably later      | Telling close notes apart        |

Each band is about `sampleRate / size` hertz wide, and band `i` covers roughly `i * sampleRate / size` hertz. Most
devices run at 44,100 or 48,000 Hz.

### Things to know

- **Pass an array as long as `getBinCount()` to `getFrequencies(out)`.** A shorter array gets only the lowest bands, not
  a squeezed-down version of all of them. Group the bands yourself, as in the bar example.
- **Read once per frame** and reuse the result for everything that frame; every read copies data from the audio engine.
- **Silence reads as zeros**, and so does the web before the player's first click or key press, since browsers keep
  audio off until then.
- **The mix and enabled settings do nothing** on an analyzer, because it never changes the audio.
- **Read in `update(...)`, not in `draw(...)`**, so visuals and game logic see the same values.

## Changing effects while audio plays

Every setting can change at any time, even every frame, and setters do not allocate. That makes effects easy to
animate:

```java
FlixelLowPassEffect underwater = new FlixelLowPassEffect(20000f);
Flixel.sound.getSfxGroup().addEffect(underwater);

// Each frame, muffle more the deeper the player dives:
underwater.setCutoff(FlixelMath.lerp(20000f, 600f, depth));
```

The only setting that does not follow instantly everywhere is the web reverb's room size (see [Reverb](#reverb)).

## Sends: sharing one effect between groups

### What a send does

A send makes a **copy** of a group's audio and feeds that copy into another group as well. The group's own audio still
goes to its parent exactly as before; the other group just receives an extra copy, at a volume you choose from 0 to 1.

```java
voices.addSend(reverbBus, 0.4f); // Voices play as usual, and 40% of them also go through reverbBus.
```

Think of a building with one big echoing stairwell. Every room does not need its own stairwell: anyone who wants the
echo walks over to the shared one, and their voice is still heard in their own room as well. The stairwell is a group
holding a reverb (a "bus"), and each send is a group walking a copy of its sound over to it.

### Why it is useful

- **It is cheaper.** A reverb is the most expensive effect. Five groups that should sound like they are in the same cave
  would otherwise need five reverbs. With sends, one reverb runs on its own group and all five send to it.
- **Everything sounds like the same place.** Five separate reverbs drift apart in their settings, and the voices end up
  sounding like they are in a different room from the footsteps. One shared reverb means one shared room.
- **Each group picks its own amount.** The amount is how strongly that group's echo comes through. Pickaxe hits can
  ring out while voices only get a hint of the room:

  ```java
  blocks.addSend(caveBus, 0.7f);    // Lots of echo.
  enemies.addSend(caveBus, 0.8f);   // Distant and eerie.
  voices.addSend(caveBus, 0.2f);    // Still clear, with a little room around them.
  // The music sends nothing, so it stays clean.
  ```

- **The place changes in one spot.** Walking from a small cave into a huge cavern is one `setRoomSize(...)` on the
  bus's reverb, and every group's echo grows with it. Walking outside is turning the sends down to 0.
- **The original sound stays untouched.** The dry audio still reaches the speakers directly, so it stays clear; the send
  only adds the echo on top.

### Setting up a bus

A bus is an ordinary group that holds the shared effect. Set the effect's mix to 1, so the bus outputs only the effect
(the echo), because the dry sound already reaches the speakers through each group's normal path:

```java
FlixelSoundGroup caveBus = Flixel.sound.createGroup();
FlixelReverbEffect cave = new FlixelReverbEffect(0.8f);
cave.setMix(1f);
caveBus.addEffect(cave);

voices.addSend(caveBus, 0.4f);
footsteps.addSend(caveBus, 0.2f);
```

Every group that sends to the same bus gets the **same** effect, with the same settings; only the amount differs. If two
groups need genuinely different effects (voices in a small room, gunshots in a huge hall), make two buses with two
reverbs, or put separate effects directly on each group.

A few details:

- A group's audio includes everything below it, so a send from sfx also sends voices and footsteps when they sit under
  sfx.
- The copy is taken **after** the group's own volume and effects. A group at half volume sends a quieter copy, and a
  group with a radio filter sends a radio-filtered copy, so the echo always matches what you hear.
- Sends are made from groups. To give a single sound a send, play it into a group that has one.

### Effect on the group, or a send?

| You want to                                                       | Use                                    | Example                                     |
|-------------------------------------------------------------------|----------------------------------------|---------------------------------------------|
| **Change** how a whole branch sounds, the same way throughout     | An effect on the group at the top of it | A muffle on master while underwater; a radio filter on voices |
| **Add** one shared effect on top of several groups, each at its own amount | A send from each group to one bus      | One cave reverb, with gunshots at 0.8 and voices at 0.2 |

A send cannot muffle anything: the clear original still plays next to the muffled copy. To muffle, filter, or otherwise
change the sound itself, the effect has to sit on the group, in the sound's path.

### Changing the amount while the game runs

Calling `addSend(...)` again for a target the group already sends to only changes the amount. Nothing is rebuilt, so it
is cheap enough to call every frame. The amount is clamped to 0 through 1.

```java
voices.addSend(caveBus, 0.2f); // First call: creates the send.
voices.addSend(caveBus, 0.6f); // Later calls: only change the amount.
```

To follow the game, set it every frame. For example, more echo the deeper the player is underground:

```java
@Override
public void update(float elapsed) {
  super.update(elapsed);
  float depth = Math.max(0f, Math.min(1f, (64f - player.y) / 64f)); // 0 at the surface, 1 deep down.
  blocks.addSend(caveBus, FlixelMath.lerp(0f, 0.8f, depth));
}
```

To change it smoothly over time, move a value toward a target a little each frame:

```java
private float caveAmount;
private float caveTarget; // Set to 0.8 when the player walks into a cave, and 0 when they walk out.

@Override
public void update(float elapsed) {
  super.update(elapsed);
  float step = elapsed * 2f; // A full change takes half a second.
  caveAmount += Math.max(-step, Math.min(step, caveTarget - caveAmount));
  blocks.addSend(caveBus, caveAmount);
}
```

`addSend(bus, 0f)` keeps the send in place at zero, which suits an echo that comes back often, like walking in and out
of caves. `removeSend(bus)` takes the send away and rebuilds the routing, which suits an echo that is gone for good,
like leaving the level.

`getSendCount()`, `getSendTarget(i)`, and `getSendAmount(...)` list a group's sends. Sends that would make a loop (a
group sending to itself, or to a group that feeds into it) are refused with an `IllegalArgumentException`, the same way
`setParent(...)` refuses one, and destroying a group removes every send into it.

## Recipes

**Muffle the music while the pause menu is open.** Keep one filter on the music group and switch it on and off:

```java
private static final FlixelLowPassEffect PAUSE_MUFFLE = new FlixelLowPassEffect(600f);

// Once, at startup:
PAUSE_MUFFLE.setEnabled(false);
Flixel.sound.getMusicGroup().addEffect(PAUSE_MUFFLE);

// When the pause substate opens and closes:
PAUSE_MUFFLE.setEnabled(true);
PAUSE_MUFFLE.setEnabled(false);
```

**Duck the music under dialog.** Fade it down while a line plays, and back up when the line ends:

```java
FlixelSound music = Flixel.sound.getMusic();
music.fadeOut(0.3f, 0.25f);
FlixelSound line = Flixel.sound.play(Flixel.files.internal("voice/line01.ogg"), 1f, false, voices);
line.onComplete.add(_ -> music.fadeIn(0.5f, 0.25f, 1f));
```

**A radio voice.** A band-pass for the thin sound, plus a little compression to flatten it:

```java
FlixelSoundGroup radio = Flixel.sound.createGroup(voices);
radio.addEffect(new FlixelBandPassEffect(1800f, 1.5f));
radio.addEffect(new FlixelCompressorEffect(-30f, 8f));
```

**A cave level.** One reverb bus for the level, with sends from the groups that are "in" the cave. Turn the sends to 0
(or remove them) when the player walks outside:

```java
voices.addSend(caveBus, 0.5f);
footsteps.addSend(caveBus, 0.7f);
```

**A beat pulse.** An analyzer on the music group, and a sprite scaled by its peak:

```java
float pulse = beatAnalyzer.getPeak();
speaker.setScale(1f + pulse * 0.2f);
```

## Preloading audio

Decoding a long music file can take a moment. On a loading screen, ask the asset manager to load audio ahead of time;
later `play(...)` calls find it already decoded:

```java
Flixel.assets.queue("music/theme.ogg");
Flixel.assets.queue("sounds/explosion.ogg");
// ... call Flixel.assets.update() each frame until it returns true ...
```

See [Files and Assets](files-and-assets.md) for loading screens.

## File formats and platforms

| Format  | Supported                                                  |
|---------|------------------------------------------------------------|
| `.ogg`  | Yes. A good default for both music and effects.            |
| `.mp3`  | Yes.                                                       |
| `.wav`  | Yes. Uncompressed, so best for very short effects.         |
| `.flac` | Yes. Lossless and large; usually more than a game needs.   |

| Platform | Audio engine                                   | Notes                                                                                     |
|----------|------------------------------------------------|-------------------------------------------------------------------------------------------|
| Desktop  | miniaudio, through Java's foreign function API | Native access must be enabled (`--enable-native-access=ALL-UNNAMED`), as for the renderer. |
| Android  | miniaudio, through JNI                         | With `Flixel.autoPause = false`, audio keeps playing when the app goes to the background. |
| Web      | Web Audio API                                  | Browsers do not allow sound until the player interacts with the page. The framework starts audio on the first click, tap, or key press by itself. A title screen with "click to start" hides this nicely. |

Every feature in this guide works on all three. Desktop and Android share the same native code, so they sound the same;
the web builds the same effects from Web Audio nodes, using the same filter formulas.

Keep file names lowercase and use forward slashes: the web and Android are case-sensitive.

## Performance

- **Setters are free to call often.** Volume, pitch, pan, and every effect setting can change every frame without
  allocating. On desktop and Android a new value reaches the audio thread at its next block, without locks.
- **Effects cost per node, not per sound.** An effect on a group runs once for the whole group. Prefer group effects
  and send buses over the same effect on many sounds.
- **Reverb is the most expensive effect.** Share one through a send bus. On the web, avoid changing the room size
  continuously; the other settings are cheap.
- **Reading an analyzer copies data.** Read it once per frame into arrays you allocated once, not several times.
- **Disable instead of removing.** `setEnabled(false)` keeps an effect in place and costs almost nothing; removing and
  re-adding rebuilds the routing.
- **Clean up one-shots.** Use `setAutoDestroy(true)` or `create(...)` and replay, as in
  [Reusing sounds you play often](#reusing-sounds-you-play-often).

## Reaching the platform's audio engine

Most games never need this. When a game does need something the framework does not offer, such as its own native DSP,
the platform backends expose what they are built on:

| Platform         | What you can reach                                                                                                       |
|------------------|--------------------------------------------------------------------------------------------------------------------------|
| Desktop, Android | `FlixelMiniAudioFactory`: `getEngine()` (the `ma_engine` pointer) and `getBinding()` (every native call).                |
|                  | `FlixelMiniAudioSound.getHandle()`, `FlixelMiniAudioGroup.getHandle()`, and `FlixelMiniAudioEffectPeer.getHandle()`: miniaudio node pointers. |
| Web              | `FlixelWebAudioFactory`: `getContext()` (the `AudioContext`) and `getOutputGain()` (the last node before the speakers).   |
|                  | `FlixelWebAudioGroup.getGainNode()`, and `FlixelWebAudioSound.getGainNode()` and `getPanNode()`.                          |
|                  | `FlixelWebAudioEffectPeer`: `getInput()`, `getOutput()`, and `getProcessor()` for an effect's nodes.                     |

Reach an effect's backend side through `effect.getPeer()`, and check its type first, since it differs per platform. Do
this in platform code (your desktop, Android, or web launcher module), since core code cannot see the backend classes:

```java
if (Flixel.sound.getFactory() instanceof FlixelMiniAudioFactory miniaudio) {
  long engine = miniaudio.getEngine();
  // Call your own native code with the engine, through the foreign function API on desktop.
}
```

The miniaudio handles are plain pointers to miniaudio nodes, so native code can attach its own nodes between them. On
desktop the library is called through Java's foreign function API (`FlixelMiniAudioFfm`), and on Android through JNI
(`FlixelMiniAudioJni`). Both implement `FlixelMiniAudioBinding`, so a launcher can pass its own binding to
`FlixelMiniAudioFactory.create(...)`.

Write custom audio processing in native code, not in Java. Audio runs on its own thread with a deadline every few
milliseconds, and a garbage collection pause there is an audible click.

## Check your understanding

1. Your level's music stops when the pause substate opens. Is a state switch to blame?
2. Your menu music cuts out when moving from the title screen to the options screen. What is the fix?
3. A machine gun fires ten shots per second for minutes at a time. How should its sound be played?
4. You pause the voices group during a cutscene, then the window loses and regains focus. Do the voices come back?
5. Five groups should sound like they are in the same cathedral. How many reverbs do you need?
6. You add one low-pass filter to both the music group and a sound. What happens?
7. Everything, music included, should sound muffled while the player is underwater. Effect or send, and on which group?

(Answers: no, opening a substate is not a switch; check whether the parent paused it, or whether `onFocusLost` and
auto-pause did; call `setPersist(true)` on the music; create the sound once and call `play()` on it for each shot, or
mark each one-shot with `setAutoDestroy(true)`; no, focus only pauses and resumes the master group, and the voices
group stays paused until you resume it; one, on its own group, with a send from each of the five; the second
`addEffect(...)` throws, because an effect belongs to one node at a time, so make a second filter; an effect, on the
master group, because a send would only add a muffled copy next to the clear original.)

**Next:** [Tweens and Timers](tweens-and-timers.md)
