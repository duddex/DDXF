S=$1; N=$2; SP=$3; ADB=${ADB:-adb}
v=$($ADB -s $S shell "setprop log.tag.DDXF DEBUG; logcat -c; sleep 3; logcat -d -s DDXF; setprop log.tag.DDXF ''" | grep -cE 'Voices [1-9]')
echo "$N busy samples: $v"; [ "$v" -gt 0 ] && exit
$ADB -s $S install -r "$SP/new101/DDXF-1.0.1.apk" 2>&1 | tail -1
$ADB -s $S shell "dumpsys package com.duddex.ddxf | grep versionName; logcat -c; am start -n com.duddex.ddxf/.MainActivity >/dev/null; sleep 4; dumpsys window | grep -oE 'isKeyguardShowing=[a-z]*'; logcat -d -s DDXF | tail -1; logcat -d | grep 'FATAL EXCEPTION' | grep -vc adbd"
$ADB -s $S exec-out screencap -p > "$SP/$N-new.png"
