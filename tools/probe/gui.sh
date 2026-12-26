ADB=${ADB:-adb}; SP=$1; S=$2; sh "$SP/probe/ui.sh" $S a52 "$SP"; export MSYS_NO_PATHCONV=1
shot(){ $ADB -s $S exec-out screencap -p > "$SP/g$1.png"; }
$ADB -s $S shell "input tap 1210 80; sleep 1; input tap 1300 420; sleep 1"; shot 1
$ADB -s $S shell "input keyevent KEYCODE_BACK; sleep 1; input tap 1815 80; sleep 1; input tap 1815 80; sleep 1; input tap 605 80; sleep 1; input tap 2259 80; sleep 1; input tap 1100 490; sleep 1; input swipe 1180 1000 1180 1000 1500 & sleep 2.2"; shot 2
$ADB -s $S shell "input swipe 1500 380 1500 200 300; sleep 1"; shot 3
$ADB -s $S shell "input tap 1500 380 & input tap 1500 380; sleep 1"; shot 4
$ADB -s $S shell "logcat -d | grep -E ' E AndroidRuntime' | tail -3; input tap 2259 80; sleep 1; input tap 1100 490"
