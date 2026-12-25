// Not JUCE, see juce_core.h next door
#pragma once

#include <juce_core/juce_core.h>

namespace juce::dsp::FastMathApproximations
{
// the [7/6] Pade approximant of sine, for -pi to pi
template <typename T> T sin(T x)
{
    const T x2 = x * x;
    const T num = -x * (T(-11511339840) + x2 * (T(1640635920) + x2 * (T(-52785432) + x2 * T(479249))));
    const T den = T(11511339840) + x2 * (T(277920720) + x2 * (T(3177720) + x2 * T(18361)));
    return num / den;
}
} // namespace juce::dsp::FastMathApproximations
