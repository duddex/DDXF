# OB-Xf for Android

The [OB-Xf](https://github.com/surge-synthesizer/OB-Xf) engine in a native Android app:
Kotlin UI, C++ through the NDK, audio through [Oboe](https://github.com/google/oboe).
The screen is a test bench (patches, keyboard, CPU load, latency), not the final UI.

## Getting the source

OB-Xf is a submodule in `external/OB-Xf`, unmodified. It has submodules of its own, and the
app needs only these five of them (so not JUCE):

    git submodule update --init
    cd external/OB-Xf
    git submodule update --init --depth 1 libs/simde libs/fmt libs/MTS-ESP libs/sst/sst-basic-blocks libs/sst/sst-cpputils

## Building

Needs Android SDK 37, NDK 28.2.13676358, CMake 3.22.1 and JDK 17.

    gradlew installRelease

Release builds are signed with the debug key. `obxf.dir` in `gradle.properties` can point the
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

`adb shell setprop log.tag.OB-Xf DEBUG` logs the status line twice a second.

## Not done yet

Parameter editing, saving patches, MPE, MIDI learn, MTS-ESP tuning. Tempo is fixed at 120 BPM.

## Licence

GPL-3.0-or-later, like OB-Xf, whose engine this is built on. Also included: Oboe (Apache 2.0),
simde and fmt (MIT), the MTS-ESP client (ODDSound's permissive licence). The factory patches
are marked CC0 by their authors.
