import subprocess,sys,time,re
adb,s,sp,name,kx,ky,dx,dy=sys.argv[1:]
def sh(c): return subprocess.run([adb,"-s",s,"shell",c],capture_output=True,text=True,encoding="utf8",errors="replace").stdout
def send(b): sh(f"am broadcast -a t.midi.SEND --es b {b} >/dev/null")
def last(w=.8):
    time.sleep(w); l=sh("logcat -d -s OB-Xf").splitlines()
    c=[x for x in l if "CPU" in x]; p=[x.split("Preset ")[1] for x in l if "Preset " in x]
    m=re.search(r"CPU (\d+)%.*?dropouts (\d+).*?MIDI: (.*)",c[-1]) if c else None
    return (f"cpu {m[1]}% drop {m[2]} | {m[3]}" if m else "?")+f" | preset {p[-1] if p else None}"
sh("setprop log.tag.OB-Xf DEBUG; logcat -c")
sh(f"input tap {kx} {ky}; sleep 1; input tap {dx} {dy}; sleep 1"); print("enabled:",last())
send("C0,0"); print("program 1:",last(1.5))
send("90,30,64,34,64,37,64"); print("chord on:",last())
send("B0,40,7F,80,30,0,34,0,37,0"); print("released, pedal down:",last(3))
send("B0,40,0"); print("pedal up +4s:",last(4))
send("E0,0,60"); print("bend:",last()); send("E0,0,40"); send("B0,1,40"); print("wheel:",last()); send("B0,1,0")
send("C0,2"); print("program 3, no bank:",last(1.5))
send("B0,20,7,C0,4"); print("bank 7 program 5:",last(1.5))
send("B0,20,0,B0,0,2,C0,2C"); print("bank MSB 2 program 45:",last(1.5))
send("C0,7F"); print("program 128 (none):",last(1.5))
send("B0,0,63,C0,0"); print("bank 99 (none):",last(1.5))
send("B0,0,7,C0,10"); print("GM organ:",last(1.5))
send("90,30,64,34,64,37,64"); print("held 3s:",last(3))
f=open(f"{sp}/{name}-midi.png","wb"); f.write(subprocess.run([adb,"-s",s,"exec-out","screencap","-p"],capture_output=True).stdout); f.close()
print("uninstall MidiTest:",subprocess.run([adb,"-s",s,"uninstall","t.midi"],capture_output=True,text=True).stdout.strip()); print("vanished while held +4s:",last(4))
sh("logcat -c; input keyevent KEYCODE_HOME; am force-stop dev.duddex.obxf; am start -W -n dev.duddex.obxf/.MainActivity"); print("after restart:",last(2))
print("crashes:",[x for x in sh("logcat -d").splitlines() if "FATAL EXCEPTION" in x or "Fatal signal" in x]); sh("setprop log.tag.OB-Xf ''; rm -f /data/local/tmp/ui.xml")
print("left installed:",sh("pm list packages | grep -E 't.midi$'").strip() or "no MidiTest")
