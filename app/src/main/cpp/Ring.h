#pragma once

#include <array>
#include <atomic>
#include <cstddef>

// Lock-free queue for one producer and one consumer.
template <typename T, size_t Capacity> class Ring
{
    static_assert((Capacity & (Capacity - 1)) == 0, "Capacity must be a power of two");

  public:
    bool push(const T &item)
    {
        const auto w = written.load(std::memory_order_relaxed);

        if (w - read.load(std::memory_order_acquire) == Capacity)
        {
            return false;
        }

        items[w & (Capacity - 1)] = item;
        written.store(w + 1, std::memory_order_release);
        return true;
    }

    bool pop(T &item)
    {
        const auto r = read.load(std::memory_order_relaxed);

        if (r == written.load(std::memory_order_acquire))
        {
            return false;
        }

        item = items[r & (Capacity - 1)];
        read.store(r + 1, std::memory_order_release);
        return true;
    }

  private:
    std::array<T, Capacity> items{};
    alignas(64) std::atomic<size_t> written{0};
    alignas(64) std::atomic<size_t> read{0};
};
