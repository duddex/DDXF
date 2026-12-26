ADB=${ADB:-adb}; S=$1; N=$2; SP=$3; export MSYS_NO_PATHCONV=1
sh "$SP/probe/ui.sh" $S $N "$SP"
