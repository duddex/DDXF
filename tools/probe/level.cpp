#include "SoundControls.h"
#include <cstdio>
#include <filesystem>
#include <fstream>
#include <iterator>
#include <set>

int main(int,char**v){ std::ifstream s(v[1],std::ios::binary); std::string d((std::istreambuf_iterator<char>(s)),{}); auto p=decodePatch(d.data(),d.size()); if(!p) return 1;
 printf("cut %s att %s rel %s\n",sliderText(0,p->sliders[0]).c_str(),sliderText(2,p->sliders[2]).c_str(),sliderText(3,p->sliders[3]).c_str());
 for(int n:{41,48,60,72}) for(float vel:{.3f,.8f}) { printf("note %d vel %.0f:",n,vel*127); for(float len:{.1f,.3f,1.f,3.f}){ auto e=std::make_unique<SynthEngine>(); e->setSampleRate(48000); p->applyTo(*e); SoundControls c; c.patchLoaded(*e,*p); c.setWheelToFilter(*e,true); e->processHQMode(1.f);
  float l[96],r[96],hp=0,px=0; double pk=0,pkh=0; int on=100,off=on+int(len*500); for(int b=0;b<off+1000;++b){ if(b==on)e->processNoteOn(n,vel,0); if(b==off)e->processNoteOff(n,0,0); e->setPlayHead(120,b*.004f,b==0); e->processBlock(l,r,96); if(b<on)continue; for(int k=0;k<96;++k){ hp=.974f*(hp+l[k]-px); px=l[k]; pk=std::max(pk,(double)fabsf(l[k])); pkh=std::max(pkh,(double)fabsf(hp)); } }
  printf("  %.1fs %.0f/%.0f dB",len,20*log10(pk*.5+1e-9),20*log10(pkh*.5+1e-9)); } puts(""); } }
