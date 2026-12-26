#include "PatchFile.h"
#include "Filter.h"
#include <cmath>
#include <complex>
#include <cstdio>
#include <filesystem>
#include <fstream>
#include <iterator>
#include <map>
#include <vector>
int main(int,char**v){ const double fs=192000,fc=1000; const int N=65536;
 auto show=[&](FilterType t){ Filter f; f.setSampleRate(fs); f.setResonance(0); f.par.bpBlend2Pole=t.bandPass; f.par.xpander4Pole=t.xpander; f.par.xpanderMode=(int)lround(t.xpanderMode*14); f.setMultimode(t.mode);
  std::vector<float> h(N); for(int i=0;i<N;++i){float x=i?0:1e-3f; h[i]=t.fourPole?f.apply4Pole(x,fc):f.apply2Pole(x,fc);}
  auto g=[&](double q){std::complex<double> s; for(int i=0;i<N;++i)s+=(double)h[i]*std::polar(1.,-2*M_PI*q*i/fs); return 20*log10(std::abs(s)*1e3+1e-9);};
  printf("%-26s slope below %6.1f  above %6.1f dB/oct | level at fc/32 %6.1f  fc %6.1f  32fc %6.1f\n",t.text().c_str(),g(fc/16)-g(fc/32),g(fc*32)-g(fc*16),g(fc/32),g(fc),g(fc*32)); };
 for(bool bp:{false,true}) for(float m:{0.f,.25f,.5f,.75f,1.f}) show({false,bp,false,m,0});
 for(float m:{0.f,.17f,1/3.f,.5f,2/3.f,.83f,1.f}) show({true,false,false,m,0});
 for(int x=0;x<15;++x) show({true,false,true,0,x/14.f});
 std::map<std::string,int> n; for(auto&e:std::filesystem::recursive_directory_iterator(v[1])) if(e.path().extension()==".fxp"){ std::ifstream s(e.path(),std::ios::binary); std::string d((std::istreambuf_iterator<char>(s)),{}); auto p=decodePatch(d.data(),d.size()); ++n[p->filterType.text()];}
 for(auto&[k,c]:n) printf("%4d %s\n",c,k.c_str()); }
