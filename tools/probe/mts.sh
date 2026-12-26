cd "$(dirname "$0")/.."; P='/mnt/c/Source/OB-Xf-Android/external/OB-Xf/assets/installer/Surge Synth Team/OB-Xf/Patches'
for b in render-v10 render-nomts; do for p in 0 1 2; do p-x86_64/$b "$P" $p 3 > r.$b.$p 2>&1 & done; done; wait
for b in render-v10 render-nomts; do cat r.$b.? | sort > r.$b; wc -l < r.$b; grep -c BAD r.$b; done; cmp r.render-v10 r.render-nomts && echo IDENTICAL || diff r.render-v10 r.render-nomts | head
