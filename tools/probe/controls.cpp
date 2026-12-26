#include "SoundControls.h"
#include <cstdio>
#include <filesystem>
#include <fstream>
#include <iterator>
#include <set>
struct R{uint64_t h=1469598103934665603ull;double rms=0,hi=0,early=0;};
template<class F> R render(const Patch&p,F f){ std::srand(1); auto e=std::make_unique<SynthEngine>(); auto*mb=e->getMotherboard();
 mb->globalLFO.seedRandom(11); mb->vibratoLFO.seedRandom(12); for(int k=0;k<MAX_VOICES;++k) mb->voices[k].seedRandom(100+2*k);
 e->setSampleRate(48000); p.applyTo(*e); SoundControls c; f(*e,c); float l[96],r[96],pl=0; R o; 
 for(int b=0;b<350;++b){ if(b==50)for(int n:{48,55,60})e->processNoteOn(n,.8f,0); if(b==200)for(int n:{48,55,60})e->processNoteOff(n,0,0); e->setPlayHead(120,b*0.004f,b==0); e->processBlock(l,r,96);
  for(int k=0;k<96;++k){uint32_t u;memcpy(&u,l+k,4);o.h=(o.h^u)*1099511628211ull; o.rms+=l[k]*l[k]; o.hi+=(l[k]-pl)*(l[k]-pl); if(b<100)o.early+=l[k]*l[k]; pl=l[k];}}
 return o;}
int main(int c,char**v){ int part=atoi(v[2]),parts=atoi(v[3]),i=0; std::set<std::string> fs; for(auto&e:std::filesystem::recursive_directory_iterator(v[1])) if(e.path().extension()==".fxp") fs.insert(e.path().string());
 int moved[Patch::SliderCount]{}; int n=0,same=0,back=0,own=0,bright=0,dull=0,open=0,slow=0; 
 for(auto&f:fs){ if(i++%parts!=part)continue; std::ifstream s(f,std::ios::binary); std::string d((std::istreambuf_iterator<char>(s)),{}); auto p=decodePatch(d.data(),d.size()); ++n;
  auto a=render(*p,[](auto&,auto&){});
  auto b=render(*p,[&](auto&e,auto&c){c.patchLoaded(e,*p);c.setWheelToFilter(e,true);c.setWheel(e,0);}); same+=a.h==b.h;
  auto t=render(*p,[&](auto&e,auto&c){c.patchLoaded(e,*p);c.setWheelToFilter(e,true);c.setWheel(e,1);c.setWheelToFilter(e,false);c.setWheel(e,0);}); back+=a.h==t.h;
  auto q=render(*p,[&](auto&e,auto&c){c.patchLoaded(e,*p);for(int k=0;k<Patch::SliderCount;++k)c.setSlider(e,k,p->sliders[k]);}); own+=a.h==q.h;
  auto w=render(*p,[&](auto&e,auto&c){c.setWheelToFilter(e,true);c.setWheel(e,1);c.patchLoaded(e,*p);});
  double ra=a.hi/(a.rms+1e-12),rw=w.hi/(w.rms+1e-12); if(p->sliders[0]>.95)++open; else if(rw>ra*1.05)++bright; else ++dull;
  auto z=render(*p,[&](auto&e,auto&c){c.patchLoaded(e,*p);c.setSlider(e,Patch::AmpAttack,.8f);}); slow+=z.early<a.early*.5+1e-9;
  for(int k=0;k<Patch::SliderCount;++k){auto m=render(*p,[&](auto&e,auto&c){c.patchLoaded(e,*p);c.setSlider(e,k,p->sliders[k]>.4f?.1f:.7f);}); moved[k]+=m.h!=a.h;} }
 printf("moved"); for(int x:moved)printf(" %d",x); puts("");
 printf("n %d same %d back %d own %d | brighter %d notbrighter %d alreadyopen %d | slowattack %d\n",n,same,back,own,bright,dull,open,slow);
 if(part==0) for(int k=0;k<Patch::SliderCount;++k) for(float x:{0.f,.5f*sliderMax[k],sliderMax[k]}) printf("slider %d %.1f = %s\n",k,x,sliderText(k,x).c_str()); }
