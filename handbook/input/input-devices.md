# Custom Input Devices: Drum Pads, Arcade Boards, and Unusual Gamepads

Keyboards, mice, touch screens, and gamepads are not the only things a player can hold. This guide shows how to teach
FlixelGDX about hardware it does not know, so the rest of your game can read it like any other device. For the built-in
devices, start with [Input](input.md).

## Table of contents

1. [What counts as a device](#what-counts-as-a-device)
2. [Writing a device](#writing-a-device)
3. [What every device gets for free](#what-every-device-gets-for-free)
4. [Hardware that reports from another thread](#hardware-that-reports-from-another-thread)
5. [Mapping an unusual gamepad](#mapping-an-unusual-gamepad)
6. [Custom bindings for input actions](#custom-bindings-for-input-actions)
7. [Check your understanding](#check-your-understanding)

## What counts as a device

A rhythm game might want a MIDI drum pad, an arcade cabinet has buttons wired to a serial board, and an exhibit might
read a pressure mat. FlixelGDX treats any of these as a device made of **numbered buttons** and **numbered axes**
(analog values such as knobs and sliders), and gives it the same `pressed`, `justPressed`, and `justReleased` questions
as the built-in devices.

If your hardware is a gamepad that simply has its buttons mixed up, you do not need a new device. Skip ahead to
[Mapping an unusual gamepad](#mapping-an-unusual-gamepad).

## Writing a device

Think of a device as a panel of numbered switches and dials. You only have to tell the framework which switch flipped;
it does the rest. Extend `FlixelInputDevice` and report the hardware's state from `poll()`, which runs once per frame
on the main thread:

```java
public class ArcadeBoard extends FlixelInputDevice {

  public static final int RED = 0;
  public static final int BLUE = 1;

  private final SerialPort port;

  public ArcadeBoard(SerialPort port) {
    super("arcade", 4); // A unique name and the number of buttons.
    this.port = port;
  }

  @Override
  protected void poll() {
    int bits = port.readByte();
    for (int i = 0; i < 4; i++) {
      setButton(i, (bits & (1 << i)) != 0);
    }
  }
}
```

Register it once and read it like any other device:

```java
ArcadeBoard board = Flixel.inputs.add(new ArcadeBoard(port));

if (board.justPressed(ArcadeBoard.RED)) {
  fire();
}
```

## What every device gets for free

`FlixelInputDevice` already does most of the work:

- **Frame edges, including taps.** A button pressed and released inside one frame still counts as just pressed and
  just released, so a quick hit on a drum pad is never lost.
- **Axes with a dead zone.** Pass an axis count to the constructor, report values with `setAxis(code, value)`, and
  read them with `getAxis(code)`. Values smaller than `setDeadZone(...)` read as zero.
- **Listeners.** A `FlixelInputListener` hears every change the moment it happens: `buttonDown`, `buttonUp`,
  `buttonRepeated`, `axisMoved`, and `textTyped`. Each call says which device sent it, so one listener can watch
  several devices. Add it to one device with `addListener(...)`, or to `Flixel.inputs` to hear every device at once.
- **A place in the device list.** `Flixel.inputs.get("arcade")` finds your device by name, and
  `Flixel.inputs.getDevice(i)` walks every device, starting with the keyboard, the mouse, and the gamepad slots. The
  remote debugger uses this list to show and press your device's buttons.
- **Input actions.** `FlixelDigitalBinding.button(board, ArcadeBoard.RED)` and `FlixelAnalogBinding.axisX(mixer, 0)`
  bind your device to the same actions as keys and sticks.
- **Blocking and injection.** `block(code)` hides a button from the game, and tools such as the debugger can press it
  for the player with `injectButton(code, down)`.

Every field of `FlixelInputDevice` is `protected` and every method can be overridden, so a device can change any of
this behavior, for example by naming its buttons through `getButtonName(code)`.

## Hardware that reports from another thread

Many MIDI, serial, and Bluetooth libraries report data from a thread of their own. Never call `setButton(...)` from
there, because it would race with game code reading the device. Instead, pass a queue capacity to the constructor and call `postButton(...)` or `postAxis(...)`. The changes wait in a
small, allocation-free mailbox and are applied on the main thread at the start of the next frame:

```java
public class MidiPad extends FlixelInputDevice {

  public MidiPad(MidiInput input) {
    super("midi", 128, 0, 256); // 128 notes, no axes, room for 256 changes per frame.
    input.setCallback((note, on) -> postButton(note, on)); // Called on the MIDI thread.
  }
}
```

## Mapping an unusual gamepad

A gamepad the framework already sees, but whose buttons it has wrong, only needs a **mapping**: a table that says which
hardware button is A, which is B, and so on. The framework knows common controllers out of the box (on desktop, SDL3's
database covers hundreds). For anything else, add a mapping resolver. It runs when a controller connects; return a
mapping for hardware you recognize, or `null` to let the next resolver try:

```java
Flixel.gamepads.addMappingResolver(gamepad -> {
  if (gamepad.getVendorId() == MY_VID && gamepad.getProductId() == MY_PID) {
    FlixelGamepadMapping m = new FlixelGamepadMapping();
    m.registerButton(FlixelGamepadButton.A, 0);
    m.registerButton(FlixelGamepadButton.B, 1);
    m.registerAxis(FlixelGamepadAxis.LEFT_X, 0);
    m.registerAxis(FlixelGamepadAxis.LEFT_Y, 1);
    return m;
  }
  return null;
});
```

Your resolvers are asked before the framework's own mappings, so you can also correct a controller it already knows.

## Custom bindings for input actions

[Input actions](input-actions.md) accept any device through `FlixelDigitalBinding.button(...)` and
`FlixelAnalogBinding.axisX(...)`, so most custom devices need nothing more. When an action should follow something that
is not a button or an axis at all, write the binding yourself. Both kinds are tiny interfaces:

- `FlixelDigitalBinding` has `evaluate()`, which returns whether the action is active.
- `FlixelAnalogBinding` has `accumulate(vector)`, which adds to the action's direction.

See [Every kind of binding](input-actions.md#every-kind-of-binding) for the built-in ones and an example.

## Check your understanding

1. Your MIDI library calls you on its own thread. Which method reports a button press safely?
2. A player's controller works, but A and B are swapped. Do you need a new `FlixelInputDevice`?
3. Your `poll()` reads a button that was pressed and released between two frames. Is the press lost?

(Answers: `postButton(...)`, after passing a queue capacity to the constructor; no, add a mapping resolver to
`Flixel.gamepads`; not if you report both changes with `setButton(...)`, because a button pressed and released inside
one frame still counts as just pressed and just released.)

**Next:** [Animation](../graphics/animation.md)
