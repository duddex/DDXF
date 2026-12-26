set -e
D=$HOME/ddxf-fdroid; mkdir -p $D/sdk/cmdline-tools; cd $D
for c in git curl unzip python3 tar podman; do command -v $c >/dev/null || echo "missing $c"; done
[ -d jdk ] || { curl -fsSL -o jdk.tgz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"; mkdir jdk; tar xzf jdk.tgz -C jdk --strip-components=1; rm jdk.tgz; }
export JAVA_HOME=$D/jdk PATH=$D/jdk/bin:$PATH ANDROID_HOME=$D/sdk
if [ ! -d sdk/cmdline-tools/latest ]; then
  Z=$(curl -fsSL https://dl.google.com/android/repository/repository2-3.xml | grep -oE 'commandlinetools-linux-[0-9]+_latest.zip' | sort -V | tail -1); echo $Z
  curl -fsSL -o clt.zip https://dl.google.com/android/repository/$Z
  python3 - <<'P'
import zipfile,os
z=zipfile.ZipFile('clt.zip')
for i in z.infolist():
    p=z.extract(i,'clt'); m=i.external_attr>>16
    if m and not i.is_dir(): os.chmod(p,m&0o777)
P
  mv clt/cmdline-tools sdk/cmdline-tools/latest; rm -rf clt clt.zip
fi
cp -r "${ANDROID_LICENSES:?set to the SDK licenses folder}" sdk/ 2>/dev/null || echo "no licences found"
P37=$(sdk/cmdline-tools/latest/bin/sdkmanager --list 2>/dev/null | grep -oE 'platforms;android-37[.0-9]*' | sort -u | head -1); echo "platform $P37"
sdk/cmdline-tools/latest/bin/sdkmanager "$P37" "build-tools;37.0.0" "ndk;28.2.13676358" "cmake;3.22.1" </dev/null 2>&1 | tr '\r' '\n' | grep -vE '^\[|^$' | tail -5
ls sdk sdk/ndk sdk/platforms sdk/build-tools; du -sh sdk jdk
