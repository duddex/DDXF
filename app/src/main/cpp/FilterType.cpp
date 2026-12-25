#include "FilterType.h"

#include <array>
#include <cmath>

#include "Constants.h"

std::string FilterType::text() const
{
    if (fourPole && xpander)
    {
        // in the order of Filter::poleMixFactors; two slopes are the low and the high side
        static constexpr std::array<const char *, NUM_XPANDER_MODES> names{
            "Low-pass 24 dB",     "Low-pass 18 dB",         "Low-pass 12 dB",
            "Low-pass 6 dB",      "High-pass 18 dB",        "High-pass 12 dB",
            "High-pass 6 dB",     "Band-pass 12 dB",        "Band-pass 6 dB",
            "Notch",              "Phaser",                 "Band-pass 12/6 dB",
            "Band-pass 18/6 dB",  "Notch + low-pass 6 dB",  "Phaser + low-pass 6 dB"};
        return names[static_cast<size_t>(std::lround(xpanderMode * (NUM_XPANDER_MODES - 1)))];
    }

    constexpr float close = 0.05f;

    if (fourPole)
    {
        // the knob fades from four poles to one
        const float poles = 4.f - 3.f * mode;
        const auto nearest = std::lround(poles);

        if (std::abs(poles - static_cast<float>(nearest)) <= 3.f * close)
        {
            return "Low-pass " + std::to_string(nearest * 6) + " dB";
        }

        const auto fewer = static_cast<int>(poles);
        return "Low-pass " + std::to_string((fewer + 1) * 6) + "-" + std::to_string(fewer * 6) +
               " dB";
    }

    // the knob fades from low-pass through the middle to high-pass
    if (mode <= close)
    {
        return "Low-pass 12 dB";
    }

    if (mode >= 1.f - close)
    {
        return "High-pass 12 dB";
    }

    if (std::abs(mode - 0.5f) <= close)
    {
        return bandPass ? "Band-pass 6 dB" : "Notch";
    }

    const std::string middle = bandPass ? "band-pass" : "notch";
    return mode < 0.5f ? "Low-pass + " + middle : "High-pass + " + middle;
}
