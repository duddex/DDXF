import subprocess,sys,time,re
adb,s,sp,name=sys.argv[1:]
def sh(c): return subprocess.run([adb,"-s",s,"shell",c],capture_output=True,text=True,encoding="utf8",errors="replace").stdout
def inst(p):
    r=subprocess.run([adb,"-s",s,"install","-r",p],capture_output=True,text=True); t=(r.stdout+r.stderr).strip()
    print("install",t.splitlines()[-1],flush=True)
    if "Success" not in t: print(t); sys.exit()
def ui():
    sh("uiautomator dump /data/local/tmp/ui.xml"); x=sh("cat /data/local/tmp/ui.xml"); return re.findall(r'text="([^"]*)"[^>]*?checked="(\w+)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
def tap(t):
    for e in ui():
        if e[0].lower()==t.lower():
            sh(f"input tap {(int(e[2])+int(e[4]))//2} {(int(e[3])+int(e[5]))//2}"); return e
    print("  NOT FOUND",t); return None
def send(b): sh(f"am broadcast -a t.midi.SEND --es b {b} >/dev/null")
def last(): 
    time.sleep(.8); l=[x for x in sh("logcat -d -s OB-Xf").splitlines() if "CPU" in x]; 
    m=re.search(r"CPU (\d+)% .*dropouts (\d+).*?(MIDI:.*)",l[-1]) if l else None; return m.groups() if m else l[-1:]
def presets(): return [e[0] for e in ui() if e[0]][:2]
inst("app/build/outputs/apk/release/app-release.apk"); inst(sp+"/miditest/app/build/outputs/apk/debug/app-debug.apk")
for i in range(25):
    if "isKeyguardShowing=false" in sh("dumpsys window | grep isKeyguardShowing"): break
    time.sleep(2)
else: print("STILL LOCKED"); sys.exit()
sh("setprop log.tag.OB-Xf DEBUG; am force-stop dev.duddex.obxf; logcat -c; am start -W -n dev.duddex.obxf/.MainActivity; sleep 2")
print("start:",last(),presets())
tap("MIDI"); time.sleep(1); print("dialog:",[(e[0],e[1]) for e in ui() if e[0]]); tap("TestKeys"); time.sleep(1); tap("Done"); time.sleep(1)
print("enabled:",last())
send("90,30,64,34,64,37,64"); print("chord on:",last())
send("B0,40,7F,80,30,0,34,0,37,0"); print("released, pedal down:",last())
send("B0,40,0"); time.sleep(3); print("pedal up +3s:",last())
send("E0,0,60"); print("bend:",last()); send("E0,0,40")
send("C0,2"); time.sleep(1); print("program 3, no bank:",presets(),last())
send("B0,20,7,C0,4"); time.sleep(1); print("bank 7 program 5:",presets(),last())
send("B0,0,63,C0,0"); time.sleep(1); print("bank 99 (none):",presets())
send("B0,0,0,B0,20,0,C0,0"); time.sleep(1); print("bank 0 program 1:",presets())
send("90,30,64,34,64,37,64"); print("held:",last())
subprocess.run([adb,"-s",s,"uninstall","t.midi"],capture_output=True); time.sleep(4); print("device vanished while held:",last())
f=open(f"{sp}/{name}-midi.png","wb"); f.write(subprocess.run([adb,"-s",s,"exec-out","screencap","-p"],capture_output=True).stdout); f.close()
sh("am force-stop dev.duddex.obxf; logcat -c; am start -W -n dev.duddex.obxf/.MainActivity; sleep 2"); print("after restart:",presets())
print("crashes:",[x for x in sh("logcat -d").splitlines() if "FATAL EXCEPTION" in x or "Fatal signal" in x])
sh("setprop log.tag.OB-Xf ''; rm /data/local/tmp/ui.xml")
