#pragma once

#include <atomic>
#include <cstdint>
#include <memory>
#include <mutex>
#include <optional>

#include <oboe/Oboe.h>
#include <sched.h>

#include "PatchFile.h"
#include "Ring.h"
#include "SoundControls.h"

// The OB-Xf engine playing into an Oboe stream. Every public method may be called from any
// thread but the audio one; the engine itself is only touched by the audio thread while
// the stream runs.
class Synth : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback
{
  public:
    struct Stats
    {
        float loadAverage;  // share of the callback's time budget
        float loadPeak;     // since the last call
        int xruns;
        int voices;       // sounding, including released ones that still fade out
        int voiceLimit;   // the patch's polyphony
        int voicesPerKey; // more than one in unison
        int sampleRate;
        int burst;
        int bufferSize;
        double latencyMs;   // negative if the device can't say
        bool aaudio, exclusive, lowLatency;
    };

    ~Synth() override;

    bool start();
    void stop();

    void midi(int status, int data1, int data2);
    // gives the patch's slider values, or nothing if it can't be loaded
    std::optional<std::array<float, Patch::SliderCount>> loadPatch(const void *data, size_t size);
    // of the last patch loaded; for the thread that loads them
    const std::string &filterType() const { return filterTypeText; }
    void setSlider(int slider, float value);
    void setWheelToFilter(bool on);
    void setHighQuality(bool on);
    void panic();
    Stats stats();

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream *, void *, int32_t) override;
    void onErrorAfterClose(oboe::AudioStream *, oboe::Result) override;

  private:
    struct Event
    {
        enum Type : uint8_t
        {
            Midi,
            LoadPatch,
            HighQuality,
            Slider,
            WheelToFilter,
            Panic
        } type;
        uint8_t status, data1, data2;
        Patch *patch;
        float value{0.f};
    };

    bool openStream();
    void closeStream();
    bool send(const Event &event);
    void freeRetired();
    void handle(const Event &event);
    void countVoices();
    void handleMidi(int status, int data1, int data2);

    SynthEngine engine;

    std::mutex streamLock;
    std::shared_ptr<oboe::AudioStream> stream;
    std::unique_ptr<oboe::LatencyTuner> tuner;
    bool wanted{false};
    float engineRate{0.f};

    // the lock is only between senders, the audio thread never takes it
    std::mutex sendLock;
    Ring<Event, 1024> events;
    Ring<Patch *, 1024> retired;

    // written before the stream starts, then left to the audio thread
    cpu_set_t fastCores{};
    bool threadReady{false};

    std::string filterTypeText;

    // audio thread only
    SoundControls controls;
    int unisonVoices{1};
    bool highQuality{false};
    double beats{0.0};
    bool firstBlock{true};

    std::atomic<float> loadAverage{0.f}, loadPeak{0.f};
    std::atomic<int> voices{0}, voiceLimit{0}, voicesPerKey{1};
};
