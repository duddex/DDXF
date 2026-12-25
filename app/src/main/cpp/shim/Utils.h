// Stands in for OB-Xf's Utils.h, which is about desktop files and themes.
// The engine only wants getPitch and the headers below from it.
#ifndef OBXF_SRC_UTILS_H
#define OBXF_SRC_UTILS_H

#include <cmath>

#include "Constants.h"
#include "Program.h"
#include <engine/ParamScales.h>

inline static float getPitch(float index) { return 440.f * std::exp(mult * index); }

#endif
