#pragma once

#include <array>
#include <cstddef>
#include <functional>
#include <memory>
#include <utility>
#include <vector>

// the generated copy, ahead of anything that would find OB-Xf's own
#include "SynthParam.h"

#include "FilterType.h"
#include "SynthEngine.h"

using Handler = std::function<void(SynthEngine &, float)>;

// A decoded patch, ready for the audio thread to apply without allocating.
struct Patch
{
    // the parameters that have a slider, in the order the app shows them
    enum Slider
    {
        Cutoff,
        Resonance,
        EnvAmount,
        FilterAttack,
        FilterDecay,
        FilterSustain,
        FilterRelease,
        AmpAttack,
        AmpDecay,
        AmpSustain,
        AmpRelease,
        SliderCount
    };
    static const std::string &sliderID(int slider);

    std::vector<std::pair<const Handler *, float>> values;
    std::array<float, SliderCount> sliders{};
    FilterType filterType;
    int unisonVoices{1}; // the engine keeps this to itself
    VoiceMatrix matrix;

    void applyTo(SynthEngine &engine) const;
};

// nullptr data gives the default patch; a file that isn't an OB-Xf .fxp gives nullptr
std::unique_ptr<Patch> decodePatch(const void *data, size_t size);
