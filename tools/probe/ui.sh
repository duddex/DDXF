ADB=${ADB:-adb}; S=$1; N=$2; SP=$3; export MSYS_NO_PATHCONV=1
$ADB -s $S install -r C:/Source/OB-Xf-Android/app/build/outputs/apk/release/app-release.apk | tail -1
$ADB -s $S shell "logcat -c; am start -W -n com.duddex.ddxf/.MainActivity >/dev/null; sleep 2; dumpsys window | grep -o 'isKeyguardShowing=[a-z]*'; logcat -d | grep -E 'DDXF *: Playing|FATAL EXCEPTION|UnsatisfiedLink|Fatal signal'"
$ADB -s $S exec-out screencap -p > "$SP/$N-s1.png"
