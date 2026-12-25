#include "SoundControls.h"

#include <algorithm>

void SoundControls::patchLoaded(SynthEngine &engine, const Patch &patch)
{
    cutoff = patch.sliders[Patch::Cutoff];
    applyCutoff(engine);
}

void SoundControls::setSlider(SynthEngine &engine, int slider, float value)
{
    switch (slider)
    {
    case Patch::Cutoff:
        cutoff = value;
        applyCutoff(engine);
        break;
    case Patch::Resonance:
        engine.processFilterResonance(value);
        break;
    case Patch::EnvAmount:
        engine.processFilterEnvAmount(value);
        break;
    case Patch::FilterAttack:
        engine.processFilterEnvAttack(value);
        break;
    case Patch::FilterDecay:
        engine.processFilterEnvDecay(value);
        break;
    case Patch::FilterSustain:
        engine.processFilterEnvSustain(value);
        break;
    case Patch::FilterRelease:
        engine.processFilterEnvRelease(value);
        break;
    case Patch::AmpAttack:
        engine.processAmpEnvAttack(value);
        break;
    case Patch::AmpDecay:
        engine.processAmpEnvDecay(value);
        break;
    case Patch::AmpSustain:
        engine.processAmpEnvSustain(value);
        break;
    case Patch::AmpRelease:
        engine.processAmpEnvRelease(value);
        break;
    }
}

void SoundControls::setWheel(SynthEngine &engine, float value)
{
    wheel = value;

    if (wheelToFilter)
    {
        applyCutoff(engine);
    }
    else
    {
        engine.processModWheel(wheel);
    }
}

void SoundControls::setWheelToFilter(SynthEngine &engine, bool on)
{
    wheelToFilter = on;
    engine.processModWheel(on ? 0.f : wheel);
    applyCutoff(engine);
}

void SoundControls::applyCutoff(SynthEngine &engine) const
{
    const float open = std::max(cutoff, sliderMax[Patch::Cutoff]);
    engine.processFilterCutoff(wheelToFilter ? cutoff + wheel * (open - cutoff) : cutoff);
}

std::string sliderText(int slider, float value)
{
    for (const auto &p : ParameterList)
    {
        if (p.ID.toStdString() == Patch::sliderID(slider))
        {
            return p.meta.valueToString(p.meta.normalized01ToNatural(value)).value_or("");
        }
    }

    return "";
}
