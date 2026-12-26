ADB=${ADB:-adb}; S=$1; N=$2; SP=$3; X=$4; Y=$5
sh "$SP/probe/ui.sh" $S $N "$SP"; export MSYS_NO_PATHCONV=1
R="am force-stop com.duddex.ddxf; am start -W -n com.duddex.ddxf/.MainActivity >/dev/null; sleep 2"
$ADB -s $S shell "input tap $X $Y; sleep 1; $R"; $ADB -s $S exec-out screencap -p > "$SP/$N-hq1.png"
$ADB -s $S shell "input tap $X $Y; sleep 1; $R"; $ADB -s $S exec-out screencap -p > "$SP/$N-hq2.png"
