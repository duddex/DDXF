#pragma once

// OB-Xf's engine asks MTS-ESP, a desktop system for sharing tunings between plugins, whether
// there is a tuning to follow. There is no MTS-ESP on Android, so here the answer is always no.

struct MTSClient;

inline MTSClient *MTS_RegisterClient() { return nullptr; }
inline void MTS_DeregisterClient(MTSClient *) {}
inline bool MTS_HasMaster(MTSClient *) { return false; }
inline const char *MTS_GetScaleName(MTSClient *) { return ""; }
inline double MTS_RetuningInSemitones(MTSClient *, char, char) { return 0.0; }
