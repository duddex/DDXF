#pragma once

#include <cstddef>
#include <functional>
#include <memory>
#include <utility>
#include <vector>

// the generated copy, ahead of anything that would find OB-Xf's own
#include "SynthParam.h"

#include "SynthEngine.h"

using Handler = std::function<void(SynthEngine &, float)>;

// A decoded patch, ready for the audio thread to apply without allocating.
struct Patch
{
    std::vector<std::pair<const Handler *, float>> values;
    VoiceMatrix matrix;

    void applyTo(SynthEngine &engine) const;
};

// nullptr data gives the default patch; a file that isn't an OB-Xf .fxp gives nullptr
std::unique_ptr<Patch> decodePatch(const void *data, size_t size);
