#pragma once

#include <memory>
#include <string_view>

#include <juce_core/juce_core.h>

// Reads the XML inside a patch: tags, attributes and the usual entities.
// Anything malformed gives nullptr.
std::unique_ptr<juce::XmlElement> readXmlText(std::string_view text);
