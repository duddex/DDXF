#undef OBXF_FACTORY_PATCH_DIR
#define OBXF_FACTORY_PATCH_DIR "/data/local/tmp/obxf-probe/Patches"
#include "C:/Source/OB-Xf/src/tests/engine.cpp"
#include <chrono>
#include <cstdio>
#include <fstream>
TEST_CASE("bench", "[.][probe-bench]")
{
    juce::ScopedNoDenormals nd;
    for (auto *p : {"", "Strings/Uneasy Strings", "Pads/Sun Ray", "Organs/Klassika"})
        for (int hq : {0, 1})
            for (int n : {8, 16, 32})
            {
                std::srand(1);
                auto e = std::make_unique<SynthEngine>();
                e->setSampleRate(48000.f);
                REQUIRE(applyPatch(*e, *p ? factoryPatchDir().getChildFile(juce::String(p) + ".fxp") : juce::File()));
                e->processUnison(0.f);
                e->processHQMode((float)hq);
                e->processPolyphony((n - 0.5f) / 32.f);
                for (int k = 0; k < n; ++k) e->processNoteOn(36 + k * 2, 0.8f, 1);
                float l[192], r[192];
                for (int i = 0; i < 50; ++i) e->processBlock(l, r, 192);
                double worst = 0, tot = 0, peak = 0;
                const int B = 375; // 1.5 s
                for (int i = 0; i < B; ++i)
                {
                    auto a = std::chrono::steady_clock::now();
                    e->processBlock(l, r, 192);
                    double d = std::chrono::duration<double>(std::chrono::steady_clock::now() - a).count();
                    tot += d; worst = std::max(worst, d);
                    for (float x : l) peak = std::max(peak, (double)std::abs(x));
                }
                int snd = 0;
                for (auto &v : e->getMotherboard()->voices) snd += v.isSounding();
                std::printf("%-24s hq=%d req=%2d sounding=%2d avg=%5.1f%% worst=%5.1f%% peak=%.2f\n", *p ? p : "default", hq, n, snd, 100 * tot / (B * 0.004), 100 * worst / 0.004, peak);
                std::fflush(stdout);
            }
}
TEST_CASE("xrender", "[.][probe-render]")
{
    const int part = atoi(std::getenv("PART")), parts = atoi(std::getenv("PARTS"));
    auto cs = goldenCases();
    for (size_t i = 0, j = 0; i < cs.size(); i += 1, ++j)
    {
        if ((int)j % parts != part) continue;
        auto o = renderCase(cs[i]);
        std::ofstream f(std::string(std::getenv("OUT")) + "/" + goldenFileName(cs[i].name), std::ios::binary);
        f.write((char *)o.data(), o.size() * 4);
    }
    std::printf("total golden cases %zu\n", cs.size());
}
