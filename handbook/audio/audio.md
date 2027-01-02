# Audio: Sounds, Music, and Groups

This guide starts with the basics (playing a sound effect, playing music, changing the volume) and builds up to the
group tree behind every options menu. You can stop reading at any section: the first half is all most games need.

To change how audio sounds, or to make visuals react to it, continue with [Audio Effects](audio-effects.md).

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
10. [The group tree](#the-group-tree)
11. [Volume sliders for an options menu](#volume-sliders-for-an-options-menu)
12. [Making your own groups](#making-your-own-groups)
13. [Pausing, stopping, and moving groups](#pausing-stopping-and-moving-groups)
14. [Destroying groups and resetting the session](#destroying-groups-and-resetting-the-session)
15. [Changing how audio sounds](#changing-how-audio-sounds)
16. [Preloading audio](#preloading-audio)
17. [File formats and platforms](#file-formats-and-platforms)
18. [Performance](#performance)
19. [Check your understanding](#check-your-understanding)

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

To duck the music under dialog, fade it down while a line plays, and back up when the line ends:

```java
FlixelSound music = Flixel.sound.getMusic();
music.fadeOut(0.3f, 0.25f);
FlixelSound line = Flixel.sound.play(Flixel.files.internal("voice/line01.ogg"));
line.onComplete.add(_ -> music.fadeIn(0.5f, 0.25f, 1f));
```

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
[`Flixel.save`](../data/saving.md).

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

## Changing how audio sounds

Volume and pitch are only the start. Sounds and groups both accept **effects**, which work like guitar pedals: plug one
in, and everything that flows through it changes. Muffling the music behind a pause menu takes two lines:

```java
FlixelLowPassEffect muffle = new FlixelLowPassEffect(600f); // Keeps the lows, fades the highs.
Flixel.sound.getMusicGroup().addEffect(muffle);
```

Filters, echoes, reverb, compression, shared effect buses, and visualizers that react to the music are all covered in
[Audio Effects](audio-effects.md).

## Preloading audio

Decoding a long music file can take a moment. On a loading screen, ask the asset manager to load audio ahead of time;
later `play(...)` calls find it already decoded:

```java
Flixel.assets.queue(Flixel.files.internal("music/theme.ogg"));
Flixel.assets.queue(Flixel.files.internal("sounds/explosion.ogg"));
// ... call Flixel.assets.update() each frame until it returns true ...
```

See [Assets](../data/assets.md#building-a-loading-screen) for loading screens.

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

- **Setters are free to call often.** Volume, pitch, and pan can change every frame without allocating. On desktop and
  Android a new value reaches the audio thread at its next block, without locks.
- **Clean up one-shots.** Use `setAutoDestroy(true)` or `create(...)` and replay, as in
  [Reusing sounds you play often](#reusing-sounds-you-play-often).

Effects have costs of their own; see [Audio Effects](audio-effects.md#performance).

## Check your understanding

1. Your level's music stops when the pause substate opens. Is a state switch to blame?
2. Your menu music cuts out when moving from the title screen to the options screen. What is the fix?
3. A machine gun fires ten shots per second for minutes at a time. How should its sound be played?
4. You pause the voices group during a cutscene, then the window loses and regains focus. Do the voices come back?

(Answers: no, opening a substate is not a switch; check whether the parent paused it, or whether `onFocusLost` and
auto-pause did; call `setPersist(true)` on the music; create the sound once and call `play()` on it for each shot, or
mark each one-shot with `setAutoDestroy(true)`; no, focus only pauses and resumes the master group, and the voices group
stays paused until you resume it.)

**Next:** [Audio Effects](audio-effects.md)
