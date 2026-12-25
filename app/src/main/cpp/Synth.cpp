#include "Synth.h"

#include <algorithm>
#include <chrono>
#include <fstream>
#include <string>

#include <android/log.h>
#include <sched.h>
#include <unistd.h>

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "DDXF", __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "DDXF", __VA_ARGS__)

namespace
{
constexpr double beatsPerMinute{120.0};

// the engine peaks above full scale on dense chords
constexpr float headroom{0.5f};

// decaying filters and envelopes would otherwise crawl through denormals
void flushDenormals()
{
#if defined(__aarch64__)
    uint64_t fpcr;
    __asm__ volatile("mrs %0, fpcr" : "=r"(fpcr));
    __asm__ volatile("msr fpcr, %0" : : "r"(fpcr | (1ull << 24)));
#endif
}

// Every core that shares the highest clock, or none if they are all alike
cpu_set_t findFastCores()
{
    cpu_set_t fast;
    CPU_ZERO(&fast);
    long best{0};
    const int count = std::min<int>(sysconf(_SC_NPROCESSORS_CONF), CPU_SETSIZE);

    for (int core = 0; core < count; ++core)
    {
        long clock{0};
        std::ifstream("/sys/devices/system/cpu/cpu" + std::to_string(core) +
                      "/cpufreq/cpuinfo_max_freq") >>
            clock;

        if (clock > best)
        {
            best = clock;
            CPU_ZERO(&fast);
        }

        if (clock > 0 && clock == best)
        {
            CPU_SET(core, &fast);
        }
    }

    if (CPU_COUNT(&fast) == count)
    {
        CPU_ZERO(&fast);
    }

    return fast;
}
} // namespace

Synth::~Synth()
{
    stop();

    Event event;
    while (events.pop(event))
    {
        delete event.patch;
    }

    freeRetired();
}

bool Synth::start()
{
    std::lock_guard lock(streamLock);
    wanted = true;
    return stream != nullptr || openStream();
}

void Synth::stop()
{
    std::lock_guard lock(streamLock);
    wanted = false;
    closeStream();
}

void Synth::closeStream()
{
    if (stream)
    {
        stream->stop();
        stream->close();
        stream.reset();
        tuner.reset();
    }
}

bool Synth::openStream()
{
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setUsage(oboe::Usage::Media)
        ->setContentType(oboe::ContentType::Music)
        ->setFormat(oboe::AudioFormat::Float)
        ->setFormatConversionAllowed(true)
        ->setChannelCount(oboe::ChannelCount::Stereo)
        ->setChannelConversionAllowed(true)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    if (const auto result = builder.openStream(stream); result != oboe::Result::OK)
    {
        LOGE("Can't open the audio stream: %s", oboe::convertToText(result));
        stream.reset();
        return false;
    }

    if (const auto rate = static_cast<float>(stream->getSampleRate()); rate != engineRate)
    {
        engine.setSampleRate(rate);
        engineRate = rate;
    }

    stream->setPerformanceHintEnabled(true);
    fastCores = findFastCores();
    threadReady = false;
    tuner = std::make_unique<oboe::LatencyTuner>(*stream);

    if (const auto result = stream->requestStart(); result != oboe::Result::OK)
    {
        LOGE("Can't start the audio stream: %s", oboe::convertToText(result));
        closeStream();
        return false;
    }

    LOGI("Playing at %d Hz, burst %d, %s, %s, %s", stream->getSampleRate(),
         stream->getFramesPerBurst(), oboe::convertToText(stream->getAudioApi()),
         oboe::convertToText(stream->getSharingMode()),
         oboe::convertToText(stream->getPerformanceMode()));
    return true;
}

// headphones came or went: carry on with the new output
void Synth::onErrorAfterClose(oboe::AudioStream *closed, oboe::Result error)
{
    LOGI("Audio stream lost: %s", oboe::convertToText(error));
    std::lock_guard lock(streamLock);

    if (stream.get() != closed)
    {
        return;
    }

    stream.reset();
    tuner.reset();

    if (wanted)
    {
        openStream();
    }
}

void Synth::freeRetired()
{
    Patch *patch;
    while (retired.pop(patch))
    {
        delete patch;
    }
}

bool Synth::send(const Event &event)
{
    std::lock_guard lock(sendLock);
    freeRetired();
    return events.push(event);
}

void Synth::midi(int status, int data1, int data2)
{
    send({Event::Midi, static_cast<uint8_t>(status), static_cast<uint8_t>(data1 & 127),
          static_cast<uint8_t>(data2 & 127), nullptr});
}

std::optional<std::array<float, Patch::SliderCount>> Synth::loadPatch(const void *data, size_t size)
{
    auto patch = decodePatch(data, size);

    if (!patch)
    {
        return {};
    }

    const auto sliders = patch->sliders;
    auto type = patch->filterType.text();

    if (!send({Event::LoadPatch, 0, 0, 0, patch.get()}))
    {
        return {};
    }

    patch.release(); // the audio thread sends it back through retired
    filterTypeText = std::move(type);
    return sliders;
}

void Synth::setSlider(int slider, float value)
{
    if (slider >= 0 && slider < Patch::SliderCount)
    {
        send({Event::Slider, 0, static_cast<uint8_t>(slider), 0, nullptr,
              std::clamp(value, 0.f, 1.f)});
    }
}

void Synth::setWheelToFilter(bool on)
{
    send({Event::WheelToFilter, 0, static_cast<uint8_t>(on), 0, nullptr});
}

void Synth::setHighQuality(bool on)
{
    send({Event::HighQuality, 0, static_cast<uint8_t>(on), 0, nullptr});
}

void Synth::panic() { send({Event::Panic, 0, 0, 0, nullptr}); }

void Synth::handle(const Event &event)
{
    switch (event.type)
    {
    case Event::Midi:
        handleMidi(event.status, event.data1, event.data2);
        break;
    case Event::LoadPatch:
        event.patch->applyTo(engine);
        controls.patchLoaded(engine, *event.patch);
        unisonVoices = event.patch->unisonVoices;
        engine.processHQMode(highQuality ? 1.f : 0.f);
        retired.push(event.patch);
        break;
    case Event::HighQuality:
        highQuality = event.data1 != 0;
        engine.processHQMode(highQuality ? 1.f : 0.f);
        break;
    case Event::Slider:
        controls.setSlider(engine, event.data1, event.value);
        break;
    case Event::WheelToFilter:
        controls.setWheelToFilter(engine, event.data1 != 0);
        break;
    case Event::Panic:
        engine.sustainOff();
        engine.allSoundOff();
        break;
    }
}

void Synth::handleMidi(int status, int data1, int data2)
{
    const auto channel = static_cast<int8_t>(status & 0x0F);

    switch (status & 0xF0)
    {
    case 0x90:
        if (data2 > 0)
        {
            engine.processNoteOn(data1, data2 / 127.f, channel);
            break;
        }
        [[fallthrough]];
    case 0x80:
        engine.processNoteOff(data1, data2 / 127.f, channel);
        break;
    case 0xB0:
        switch (data1)
        {
        case 1:
            controls.setWheel(engine, data2 / 127.f);
            break;
        case 64:
            data2 >= 64 ? engine.sustainOn() : engine.sustainOff();
            break;
        case 120:
            engine.sustainOff();
            engine.allSoundOff();
            break;
        case 123:
            engine.sustainOff();
            engine.allNotesOff();
            break;
        }
        break;
    case 0xE0:
        engine.processPitchWheel(((data1 | (data2 << 7)) - 8192) / 8192.f);
        break;
    }
}

void Synth::countVoices()
{
    auto &board = *engine.getMotherboard();
    const int limit = board.getTotalVoiceCount();
    voices.store(static_cast<int>(std::count_if(board.voices, board.voices + limit,
                                                [](auto &voice) { return voice.isSounding(); })),
                 std::memory_order_relaxed);
    voiceLimit.store(limit, std::memory_order_relaxed);
    voicesPerKey.store(board.unison ? std::min(unisonVoices, limit) : 1,
                       std::memory_order_relaxed);
}

oboe::DataCallbackResult Synth::onAudioReady(oboe::AudioStream *source, void *data, int32_t frames)
{
    const auto begin = std::chrono::steady_clock::now();
    const auto rate = static_cast<double>(source->getSampleRate());

    if (!threadReady)
    {
        threadReady = true;
        flushDenormals();

        // Android tends to leave this thread on a slow core until it is already late
        if (CPU_COUNT(&fastCores) > 0)
        {
            sched_setaffinity(0, sizeof(fastCores), &fastCores);
        }
    }

    Event event;
    while (events.pop(event))
    {
        handle(event);
    }

    engine.setPlayHead(beatsPerMinute, static_cast<float>(beats), firstBlock);
    firstBlock = false;
    beats += frames * beatsPerMinute / (60.0 * rate);

    auto *out = static_cast<float *>(data);
    constexpr int chunk{256};
    float left[chunk], right[chunk];

    for (int done = 0; done < frames;)
    {
        const int n = std::min(chunk, frames - done);
        engine.processBlock(left, right, n);

        for (int i = 0; i < n; ++i)
        {
            *out++ = std::clamp(left[i] * headroom, -1.f, 1.f);
            *out++ = std::clamp(right[i] * headroom, -1.f, 1.f);
        }

        done += n;
    }

    countVoices();
    tuner->tune();

    const std::chrono::duration<double> spent = std::chrono::steady_clock::now() - begin;
    const auto load = static_cast<float>(spent.count() * rate / frames);
    const auto average = loadAverage.load(std::memory_order_relaxed);
    loadAverage.store(average + 0.02f * (load - average), std::memory_order_relaxed);
    if (load > loadPeak.load(std::memory_order_relaxed))
    {
        loadPeak.store(load, std::memory_order_relaxed);
    }

    return oboe::DataCallbackResult::Continue;
}

Synth::Stats Synth::stats()
{
    std::lock_guard lock(streamLock);
    Stats s{};
    s.latencyMs = -1.0;
    s.loadAverage = loadAverage.load();
    s.loadPeak = loadPeak.exchange(0.f);
    s.voices = voices.load();
    s.voiceLimit = voiceLimit.load();
    s.voicesPerKey = voicesPerKey.load();

    if (stream)
    {
        s.sampleRate = stream->getSampleRate();
        s.burst = stream->getFramesPerBurst();
        s.bufferSize = stream->getBufferSizeInFrames();
        s.aaudio = stream->usesAAudio();
        s.exclusive = stream->getSharingMode() == oboe::SharingMode::Exclusive;
        s.lowLatency = stream->getPerformanceMode() == oboe::PerformanceMode::LowLatency;

        if (const auto xruns = stream->getXRunCount())
        {
            s.xruns = xruns.value();
        }
        if (const auto latency = stream->calculateLatencyMillis())
        {
            s.latencyMs = latency.value();
        }
    }

    return s;
}
