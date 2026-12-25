// Not JUCE. OB-Xf's engine headers include JUCE for a few small helpers; this is an
// independent implementation of just those, under the names the engine calls them by.
#pragma once

#include <algorithm>
#include <array>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <functional>
#include <iostream>
#include <limits>
#include <map>
#include <memory>
#include <random>
#include <sstream>
#include <string>
#include <unordered_map>
#include <unordered_set>
#include <utility>
#include <vector>

#define JUCE_LITTLE_ENDIAN 1
static_assert(__BYTE_ORDER__ == __ORDER_LITTLE_ENDIAN__);

namespace juce
{
template <typename T> struct MathConstants
{
    static constexpr T pi = static_cast<T>(3.141592653589793238L);
    static constexpr T twoPi = static_cast<T>(2 * 3.141592653589793238L);
    static constexpr T halfPi = static_cast<T>(3.141592653589793238L / 2);
};

template <typename T> constexpr T jmax(T a, T b) { return a < b ? b : a; }
template <typename T> constexpr T jlimit(T low, T high, T value)
{
    return value < low ? low : (high < value ? high : value);
}

// halves go to the even neighbour
template <typename T> int roundToInt(T value) { return static_cast<int>(std::lrint(value)); }

struct ByteOrder
{
    static constexpr uint32_t swap(uint32_t v) { return __builtin_bswap32(v); }
    static constexpr uint32_t swapIfLittleEndian(uint32_t v) { return swap(v); }

    static uint32_t littleEndianInt(const void *bytes)
    {
        uint32_t v;
        std::memcpy(&v, bytes, sizeof(v));
        return v;
    }
    static uint32_t bigEndianInt(const void *bytes) { return swap(littleEndianInt(bytes)); }
};

struct String : std::string
{
    using std::string::string;
    String() = default;
    String(const std::string &s) : std::string(s) {}
    const std::string &toStdString() const { return *this; }
};

// The 48-bit linear congruential generator of drand48 and java.util.Random
class Random
{
  public:
    Random() : Random(static_cast<int64_t>(std::random_device{}()) << 16 ^ std::random_device{}())
    {
    }
    explicit Random(int64_t seed) : state(seed) {}

    static Random &getSystemRandom()
    {
        static Random shared;
        return shared;
    }

    void setSeed(int64_t seed) { state = seed; }

    // 0 <= result < 1
    float nextFloat()
    {
        state = static_cast<int64_t>((static_cast<uint64_t>(state) * 0x5DEECE66Dull + 11) &
                                     0xFFFFFFFFFFFFull);
        const auto bits = static_cast<uint32_t>(state >> 16);
        return std::min(static_cast<float>(bits) * 0x1p-32f, 0x1.fffffep-1f);
    }

  private:
    int64_t state;
};

// A tag with its attributes and child tags. Text between tags isn't kept.
class XmlElement
{
  public:
    explicit XmlElement(std::string tag) : name(std::move(tag)) {}

    const std::string &getTagName() const { return name; }

    bool hasAttribute(const std::string &key) const { return attributes.count(key) > 0; }

    String getStringAttribute(const std::string &key, const std::string &fallback = {}) const
    {
        const auto it = attributes.find(key);
        return it != attributes.end() ? it->second : fallback;
    }
    double getDoubleAttribute(const std::string &key, double fallback = 0.0) const
    {
        const auto it = attributes.find(key);
        return it != attributes.end() ? std::strtod(it->second.c_str(), nullptr) : fallback;
    }
    int getIntAttribute(const std::string &key, int fallback = 0) const
    {
        const auto it = attributes.find(key);
        return it != attributes.end()
                   ? static_cast<int>(std::strtol(it->second.c_str(), nullptr, 10))
                   : fallback;
    }

    void setAttribute(const std::string &key, const std::string &value) { attributes[key] = value; }
    void setAttribute(const std::string &key, int value) { attributes[key] = std::to_string(value); }
    void setAttribute(const std::string &key, double value)
    {
        std::ostringstream text;
        text.precision(17);
        text << value;
        attributes[key] = text.str();
    }

    // takes ownership
    void addChildElement(XmlElement *child)
    {
        owned.emplace_back(child);
        children.push_back(child);
    }

    const std::vector<XmlElement *> &getChildIterator() const { return children; }

    XmlElement *getChildByName(const std::string &tag) const
    {
        for (auto *child : children)
        {
            if (child->name == tag)
            {
                return child;
            }
        }
        return nullptr;
    }

  private:
    std::string name;
    std::map<std::string, std::string> attributes;
    std::vector<std::unique_ptr<XmlElement>> owned;
    std::vector<XmlElement *> children;
};
} // namespace juce

template <> struct std::hash<juce::String>
{
    size_t operator()(const juce::String &s) const noexcept { return std::hash<std::string>{}(s); }
};
