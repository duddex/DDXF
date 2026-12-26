S=$1; N=$2; SP=$3; ADB=${ADB:-adb}
v=$($ADB -s $S shell "setprop log.tag.DDXF DEBUG; logcat -c; sleep 3; logcat -d -s DDXF; setprop log.tag.DDXF ''" | grep -cE 'Voices [1-9]')
echo "$N busy samples: $v"; [ "$v" -gt 0 ] && exit
sh "$SP/probe/ui.sh" $S $N "$SP"
$ADB -s $S shell "logcat -d | grep 'FATAL EXCEPTION' | grep -vc adbd"
