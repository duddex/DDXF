S=$1; N=$2; SP=$3; ADB=${ADB:-adb}
v=$($ADB -s $S shell "setprop log.tag.DDXF DEBUG; logcat -c; sleep 3; logcat -d -s DDXF; setprop log.tag.DDXF ''" | grep -cE 'Voices [1-9]')
echo "$N busy samples: $v"; [ "$v" -gt 0 ] && exit
$ADB -s $S uninstall com.duddex.ddxf; $ADB -s $S install "$SP/DDXF-1.0.apk" 2>&1 | tail -1
$ADB -s $S shell "am start -n com.duddex.ddxf/.MainActivity >/dev/null; sleep 4; dumpsys package com.duddex.ddxf | grep versionName; dumpsys window | grep -oE 'isKeyguardShowing=[a-z]*'; logcat -d | grep 'FATAL EXCEPTION' | grep -vc adbd"
$ADB -s $S exec-out screencap -p > "$SP/$N-10.png"
