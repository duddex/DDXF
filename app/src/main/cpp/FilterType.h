#pragma once

#include <string>

// The settings that decide what kind of filter a patch uses, normalized as in the patch.
struct FilterType
{
    bool fourPole{false};
    bool bandPass{false}; // two poles: the middle of the mode knob is a band-pass, not a notch
    bool xpander{false};  // four poles: one of the Xpander modes instead of the mode knob
    float mode{0.f};
    float xpanderMode{0.f};

    // such as "Low-pass 24 dB"; the slopes are per octave
    std::string text() const;
};
