#include "PatchFile.h"

#include <algorithm>
#include <cmath>
#include <cstddef>
#include <string>
#include <unordered_map>

#include "HandlerMap.inc"
#include "XmlReader.h"

namespace
{
// what desktop OB-Xf puts ahead of the XML
constexpr uint32_t xmlMagic{0x21324356};

std::unique_ptr<juce::XmlElement> readXml(const char *data, size_t size)
{
    constexpr auto headerSize = offsetof(fxProgramSet, chunk);

    if (size < headerSize + 8)
    {
        return nullptr;
    }

    fxProgramSet header;
    std::memcpy(&header, data, std::min(size, sizeof(header)));

    if (!compareMagic(header.chunkMagic, "CcnK") || !compareMagic(header.fxMagic, "FPCh"))
    {
        return nullptr;
    }

    const char *chunk = data + headerSize;
    const auto available = static_cast<int>(size - headerSize - 8);

    if (juce::ByteOrder::littleEndianInt(chunk) != xmlMagic)
    {
        return nullptr;
    }

    const auto length = static_cast<int>(juce::ByteOrder::littleEndianInt(chunk + 4));

    if (length <= 0)
    {
        return nullptr;
    }

    return readXmlText({chunk + 8, static_cast<size_t>(std::min(length, available))});
}
} // namespace

const std::string &Patch::sliderID(int slider)
{
    using namespace SynthParam::ID;
    static const std::string *const ids[]{
        &FilterCutoff,     &FilterResonance,  &FilterEnvAmount, &FilterEnvAttack,
        &FilterEnvDecay,   &FilterEnvSustain, &FilterEnvRelease, &AmpEnvAttack,
        &AmpEnvDecay,      &AmpEnvSustain,    &AmpEnvRelease};
    static_assert(std::size(ids) == SliderCount);
    return *ids[slider];
}

std::unique_ptr<Patch> decodePatch(const void *data, size_t size)
{
    std::unique_ptr<juce::XmlElement> xml;

    if (data != nullptr)
    {
        xml = readXml(static_cast<const char *>(data), size);

        if (!xml)
        {
            return nullptr;
        }
    }

    // dates as yyyy-mm-dd, so they order as text; a missing version is the oldest
    const bool oldUnison =
        xml && xml->getStringAttribute("ob-xf_version").toStdString() < "2025-12-13";

    auto patch = std::make_unique<Patch>();
    const auto &handlers = obxf::getHandlerMap();

    for (const auto &p : ParameterList)
    {
        const auto handler = handlers.find(p.ID.toStdString());

        if (handler == handlers.end())
        {
            continue;
        }

        float value = p.meta.naturalToNormalized01(p.meta.defaultVal);

        if (xml && xml->hasAttribute(p.ID))
        {
            value = static_cast<float>(xml->getDoubleAttribute(p.ID, value));

            if (!std::isfinite(value))
            {
                return nullptr;
            }

            value = std::clamp(value, 0.f, 1.f);
        }

        // same migration as StateManager::populateProgramFromXml
        if (oldUnison && handler->first == SynthParam::ID::UnisonVoices)
        {
            value = std::round(value * (MAX_PANNINGS - 1)) / static_cast<float>(MAX_VOICES - 1);
        }

        patch->values.emplace_back(&handler->second, value);

        if (handler->first == SynthParam::ID::UnisonVoices)
        {
            // as in SynthEngine::processUnisonVoices
            patch->unisonVoices = std::min(1 + static_cast<int>(value * MAX_VOICES), MAX_VOICES);
        }

        namespace ID = SynthParam::ID;

        if (handler->first == ID::Filter4PoleMode)
        {
            patch->filterType.fourPole = value >= 0.5f;
        }
        else if (handler->first == ID::Filter2PoleBPBlend)
        {
            patch->filterType.bandPass = value >= 0.5f;
        }
        else if (handler->first == ID::Filter4PoleXpander)
        {
            patch->filterType.xpander = value >= 0.5f;
        }
        else if (handler->first == ID::FilterMode)
        {
            patch->filterType.mode = value;
        }
        else if (handler->first == ID::FilterXpanderMode)
        {
            patch->filterType.xpanderMode = value;
        }

        for (int slider = 0; slider < Patch::SliderCount; ++slider)
        {
            if (handler->first == Patch::sliderID(slider))
            {
                patch->sliders[slider] = value;
            }
        }
    }

    patch->matrix.fromElement(xml ? xml->getChildByName("VoiceMatrix") : nullptr);

    return patch;
}

void Patch::applyTo(SynthEngine &engine) const
{
    for (const auto &[handler, value] : values)
    {
        (*handler)(engine, value);
    }

    auto *motherboard = engine.getMotherboard();
    motherboard->voiceMatrix = matrix;
    motherboard->recalculateAllMatrices();
}
