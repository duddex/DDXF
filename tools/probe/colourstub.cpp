#include <juce_graphics/juce_graphics.h>
juce::Colour::Colour(juce::uint32 c) noexcept { argb.setARGB(juce::uint8(c >> 24), juce::uint8(c >> 16), juce::uint8(c >> 8), juce::uint8(c)); }
