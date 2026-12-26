#include "PatchFile.h"
#include <cstdio>
#include <cstdlib>
#include <filesystem>
#include <fstream>
#include <iterator>
#include <set>
int main(int c, char **v){
  int part=atoi(v[2]), parts=atoi(v[3]), i=0; std::set<std::string> fs{""};
  for(auto&e:std::filesystem::recursive_directory_iterator(v[1])) if(e.path().extension()==".fxp") fs.insert(e.path().string());
  for(auto&f:fs){ if(i++%parts!=part) continue;
    std::string d; if(!f.empty()){std::ifstream s(f,std::ios::binary); d.assign(std::istreambuf_iterator<char>(s),{});}
    auto p=decodePatch(f.empty()?nullptr:d.data(),d.size()); if(!p){printf("BAD %s\n",f.c_str());continue;}
    std::srand(1); auto e=std::make_unique<SynthEngine>(); auto*mb=e->getMotherboard();
    mb->globalLFO.seedRandom(11); mb->vibratoLFO.seedRandom(12); for(int k=0;k<MAX_VOICES;++k) mb->voices[k].seedRandom(100+2*k);
    e->setSampleRate(48000); p->applyTo(*e);
    uint64_t h=1469598103934665603ull; double pk=0; float l[96],r[96];
    for(int b=0;b<750;++b){ if(b==0)for(int n:{36,48,55,60})e->processNoteOn(n,.8f,0); if(b==200)e->processModWheel(.6f); if(b==300)e->processPitchWheel(.3f); if(b==500)for(int n:{36,48,55,60})e->processNoteOff(n,.4f,0);
      e->setPlayHead(120,b*0.004f,b==0); e->processBlock(l,r,96);
      for(float*q:{l,r})for(int k=0;k<96;++k){uint32_t u;memcpy(&u,q+k,4);h=(h^u)*1099511628211ull;pk=std::max(pk,(double)std::fabs(q[k]));}}
    int rows=0; for(auto&x:p->matrix.rows) rows+=x.isActive();
    printf("%s %zu %d %.4f %016llx\n",f.empty()?"default":f.substr(strlen(v[1])).c_str(),p->values.size(),rows,pk,(unsigned long long)h);
  }}
