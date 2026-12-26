#include "PatchFile.h"
#include <cmath>
#include <cstdio>
#include <fstream>
#include <iterator>
#include <memory>
int main(int c,char**v){ for(int a=1;a<c;++a){ std::ifstream s(v[a],std::ios::binary); std::string d((std::istreambuf_iterator<char>(s)),{}); auto p=decodePatch(d.data(),d.size());
 auto e=std::make_unique<SynthEngine>(); e->setSampleRate(48000); p->applyTo(*e);
 printf("%s\n  pans:",v[a]); for(int i=0;i<8;++i) printf(" %.2f",e->getMotherboard()->pannings[i]); puts("");
 for(int n=0;n<8;++n){ double L=0,R=0,D=0; float l[96],r[96]; e->processNoteOn(48+n,.8f,0);
  for(int b=0;b<250;++b){ e->processBlock(l,r,96); for(int k=0;k<96;++k){L+=l[k]*l[k];R+=r[k]*r[k];D+=(l[k]-r[k])*(l[k]-r[k]);} }
  e->processNoteOff(48+n,0,0); printf("  note %d: L %.1f dB  R %.1f dB  difference %.1f dB\n",n+1,10*log10(L+1e-12),10*log10(R+1e-12),10*log10(D+1e-12)); } } }
