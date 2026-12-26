import subprocess,sys
d=sys.argv[1]; out=subprocess.run(["C:/msys64/mingw64/bin/ninja.exe","-C",d,"-t","commands","CMakeFiles/OB-Xf.dir/libs/JUCE/modules/juce_graphics/juce_graphics.cpp.o"],capture_output=True,text=True).stdout
c=[l for l in out.splitlines() if "juce_graphics.cpp" in l][-1]
r=subprocess.run(c+" -D__ANDROID_UNAVAILABLE_SYMBOLS_ARE_WEAK__ -fsyntax-only",cwd=d,capture_output=True,text=True)
print("exit",r.returncode); print("\n".join(l[:250] for l in (r.stdout+r.stderr).splitlines() if "error" in l))
