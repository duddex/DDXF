#include <jni.h>

#include <cstdio>
#include <vector>

#include "Synth.h"

namespace
{
// one synth for the life of the process, whatever happens to the activity
Synth &synth()
{
    static auto *instance = new Synth;
    return *instance;
}
} // namespace

#define NATIVE(type, name) extern "C" JNIEXPORT type JNICALL Java_com_duddex_ddxf_NativeSynth_##name

NATIVE(jboolean, start)(JNIEnv *, jobject) { return synth().start(); }
NATIVE(void, stop)(JNIEnv *, jobject) { synth().stop(); }
NATIVE(void, panic)(JNIEnv *, jobject) { synth().panic(); }
NATIVE(void, setHighQuality)(JNIEnv *, jobject, jboolean on) { synth().setHighQuality(on); }

NATIVE(void, midi)(JNIEnv *, jobject, jint status, jint data1, jint data2)
{
    synth().midi(status, data1, data2);
}

NATIVE(void, setSlider)(JNIEnv *, jobject, jint slider, jfloat value)
{
    synth().setSlider(slider, value);
}

NATIVE(void, setWheelToFilter)(JNIEnv *, jobject, jboolean on) { synth().setWheelToFilter(on); }

NATIVE(jfloat, sliderMax)(JNIEnv *, jobject, jint slider) { return sliderMax.at(slider); }

NATIVE(jstring, sliderText)(JNIEnv *env, jobject, jint slider, jfloat value)
{
    return env->NewStringUTF(sliderText(slider, value).c_str());
}

NATIVE(jfloatArray, loadPatch)(JNIEnv *env, jobject, jbyteArray file)
{
    std::vector<jbyte> bytes(static_cast<size_t>(env->GetArrayLength(file)));
    env->GetByteArrayRegion(file, 0, static_cast<jsize>(bytes.size()), bytes.data());
    const auto sliders = synth().loadPatch(bytes.data(), bytes.size());

    if (!sliders)
    {
        return nullptr;
    }

    const auto result = env->NewFloatArray(static_cast<jsize>(sliders->size()));
    env->SetFloatArrayRegion(result, 0, static_cast<jsize>(sliders->size()), sliders->data());
    return result;
}

NATIVE(jstring, filterType)(JNIEnv *env, jobject)
{
    return env->NewStringUTF(synth().filterType().c_str());
}

NATIVE(jstring, status)(JNIEnv *env, jobject)
{
    const auto s = synth().stats();
    char latency[32] = "n/a";
    if (s.latencyMs >= 0.0)
    {
        std::snprintf(latency, sizeof(latency), "%.0f ms", s.latencyMs);
    }

    char perKey[32] = "";
    if (s.voicesPerKey > 1)
    {
        std::snprintf(perKey, sizeof(perKey), " (%d per key)", s.voicesPerKey);
    }

    char text[256];
    std::snprintf(text, sizeof(text),
                  "Voices %d of %d%s   CPU %.0f%% (peak %.0f%%)   output latency %s   dropouts %d\n"
                  "%d Hz, burst %d, buffer %d, %s, %s, %s",
                  s.voices, s.voiceLimit, perKey, s.loadAverage * 100.f, s.loadPeak * 100.f, latency, s.xruns, s.sampleRate,
                  s.burst, s.bufferSize, s.aaudio ? "AAudio" : "OpenSL ES",
                  s.exclusive ? "exclusive" : "shared", s.lowLatency ? "low latency" : "normal");
    return env->NewStringUTF(text);
}
