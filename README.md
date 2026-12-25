# DDXF

A polyphonic virtual analog synthesizer for Android phones and tablets, with the warm, brassy
sound of the Oberheim synths of the early 1980s and more than 600 presets.

The sound comes from [OB-Xf](https://github.com/surge-synthesizer/OB-Xf), a free, open-source
synthesizer plugin for Windows, macOS and Linux by the Surge Synth Team. OB-Xf continues
OB-Xd, Vadim Filatov's (2DaT) emulation of the Oberheim OB-X family. This project takes its
sound engine (oscillators, filters, envelopes, LFOs and up to 32 voices) and its factory
presets, both unmodified, and puts them into a native Android app: Kotlin UI, C++ through the
NDK, low-latency audio through [Oboe](https://github.com/google/oboe).

![DDXF on a phone: preset name, filter knobs and the keyboard](docs/screenshot.png)

On a tablet, all knobs are on one screen:

![DDXF on a tablet: filter, filter envelope and amp envelope knobs above the keyboard](docs/screenshot-tablet.png)

You can play the presets and shape the filter and both envelopes with knobs, but not edit the
rest or save your changes yet.

DDXF is an independent project, not made or endorsed by the Surge Synth Team or Oberheim.

## Installing

Download the APK from the [latest release](https://github.com/duddex/DDXF/releases/latest) and
open it on the device. Android asks once to allow installing apps from your browser or file
manager. Needs Android 8 or newer and a 64-bit ARM processor.

## MIDI

USB MIDI devices play as soon as they are connected. Devices offered by other apps have to be
switched on under **MIDI** first. **MIDI > Bluetooth** finds Bluetooth LE MIDI devices; once
connected, they connect again whenever the app is open and they are in range, until switched
off under **MIDI**.

The app listens on all channels to notes, pitch bend, mod wheel
(CC 1), sustain (CC 64), all sound off and all notes off (CC 120 and 123).

The mod wheel adds vibrato or, with **Mod wheel** set to **Filter**, opens the filter from where
the cutoff knob is.

With **CC 74** switched to **Cutoff**, CC 74 turns the cutoff knob. That is the slide on MPE
keyboards and a filter knob on many others.

Program change picks a preset from the category on screen, or from another one after a bank
select (CC 0 or CC 32):

1 Atmospheres, 2 Basses, 3 Bells, 4 Brass, 5 Drums, 6 FX, 7 General MIDI, 8 Guitars, 9 Keys, 10 Leads, 11 Mallets, 12 Organs, 13 Pads, 14 Percussion, 15 Plucks, 16 Soundscapes, 17 Strings, 18 Voices, 19 Winds. Bank 0 is the category on screen.

## Getting the source

OB-Xf is a submodule in `external/OB-Xf`, unmodified. It has submodules of its own, and the
app needs only these five of them (so not JUCE):

    git submodule update --init
    cd external/OB-Xf
    git submodule update --init --depth 1 libs/simde libs/fmt libs/MTS-ESP libs/sst/sst-basic-blocks libs/sst/sst-cpputils

## Building

Needs Android SDK 37, NDK 28.2.13676358, CMake 3.22.1 and JDK 17.

    gradlew installRelease

Release builds are signed with the key described in `~/.android/ddxf-release.properties`, or with
the debug key without that file. `obxf.dir` in `gradle.properties` can point the
build at another OB-Xf checkout.

## How it fits together

- `Synth` owns the engine and the Oboe stream. Other threads send it events through a
  lock-free queue, so only the audio thread touches the engine while it plays.
- `PatchFile` and `XmlReader` read `.fxp` patches.
- There is no JUCE here. The engine headers call a few small JUCE helpers; `shim/` has an
  independent implementation of those. OB-Xf itself is used unmodified, and CMake extracts
  the parts it needs from two headers that also hold desktop plugin code.
- The audio thread stays on the fastest cores. On a Galaxy A52 it otherwise ran on slow ones
  and dropped out in HQ mode.

`adb shell setprop log.tag.DDXF DEBUG` logs the status line twice a second.

## Not done yet

Editing the other parameters, saving patches, MPE, MIDI learn, MTS-ESP tuning. Tempo is fixed at 120 BPM.

## Licence

GPL-3.0-or-later, like OB-Xf, whose engine this is built on. Also included: Oboe (Apache 2.0),
simde and fmt (MIT), the MTS-ESP client (ODDSound's permissive licence). The factory patches
are marked CC0 by their authors.
