D=$HOME/ddxf-fdroid; W=${W:?set W to the scratch folder}
export JAVA_HOME=$D/jdk PATH=$D/jdk/bin:$D/sdk/build-tools/37.0.0:$PATH ANDROID_HOME=$D/sdk; . $D/venv/bin/activate; cd $W
rm -f signed.apk
python3 - <<'P'
from fdroidserver import apksigcopier
apksigcopier.do_copy('win.apk','fdroid.apk','signed.apk'); print('signature copied')
P
apksigner verify --print-certs signed.apk | grep -E 'DN|SHA-256'; sha256sum win.apk signed.apk
echo "== scanner"; grep -niE "scanner|problem|suss|usual suspect" $D/data/build.log | cut -c1-200 | head
