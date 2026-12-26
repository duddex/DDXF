cd "$(dirname "$0")/.."
for p in 0 1 2 3 4 5; do p-x86_64/controls '/mnt/c/Source/OB-Xf-Android/external/OB-Xf/assets/installer/Surge Synth Team/OB-Xf/Patches' $p 6 > ctl.$p 2>&1 & done
wait; grep -h '^n ' ctl.?; grep -h '^moved' ctl.?; grep -h '^slider' ctl.0
