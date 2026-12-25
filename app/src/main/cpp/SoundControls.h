#pragma once

#include <array>
#include <string>

#include "PatchFile.h"

// The sliders and the mod wheel, on top of a patch. Lives on the audio thread.
class SoundControls
{
  public:
    void patchLoaded(SynthEngine &engine, const Patch &patch);
    void setSlider(SynthEngine &engine, int slider, float value);
    void setWheel(SynthEngine &engine, float value);
    // the wheel opens the filter from the cutoff slider's position, or else adds vibrato
    void setWheelToFilter(SynthEngine &engine, bool on);

  private:
    void applyCutoff(SynthEngine &engine) const;

    float cutoff{0.f};
    float wheel{0.f};
    bool wheelToFilter{false};
};

// Where the sliders end: 20 kHz for the cutoff, 10 s for the attacks, 20 s for the decays and
// releases. The engine goes on to 33 kHz and 60 s, which a few presets use; they keep their
// values until the slider is moved.
inline constexpr std::array<float, Patch::SliderCount> sliderMax{
    0.9257f, 1.f, 1.f,             // cutoff, resonance, envelope amount
    0.7374f, 0.8388f, 1.f, 0.8388f, // filter envelope
    0.7374f, 0.8388f, 1.f, 0.8388f  // amplifier envelope
};

// a slider's value the way the desktop version shows it, such as "1.2 s"
std::string sliderText(int slider, float value);
