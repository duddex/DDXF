D=$HOME/ddxf-fdroid; W=${W:?set W to the scratch folder}; cd $D
export JAVA_HOME=$D/jdk PATH=$D/jdk/bin:$PATH ANDROID_HOME=$D/sdk GRADLE_USER_HOME=$D/gradle
[ -d venv ] || { python3 -m venv venv; venv/bin/pip -q install git+https://gitlab.com/fdroid/fdroidserver.git 2>&1 | tail -3; }
. venv/bin/activate; fdroid --version
rm -rf data; mkdir -p data/metadata data/config; cd data; cp $W/fdroid/metadata/com.duddex.ddxf.yml metadata/
curl -fsSL -o config/categories.yml https://gitlab.com/fdroid/fdroiddata/-/raw/master/config/categories.yml
printf 'sdk_path: %s\nndk_paths:\n  28.2.13676358: %s\ngradle: %s\n' $D/sdk $D/sdk/ndk/28.2.13676358 "$(ls -d $D/gradle/wrapper/dists/gradle-9.9.4-bin/*/gradle-9.9.4/bin/gradle)" > config.yml; chmod 600 config.yml
# the test copy stands in for GitHub, as 1.0.1 isn't published
export GIT_CONFIG_COUNT=2 GIT_CONFIG_KEY_0=url.file://$W/repro.insteadOf GIT_CONFIG_VALUE_0=https://github.com/duddex/DDXF.git GIT_CONFIG_KEY_1=safe.directory GIT_CONFIG_VALUE_1='*'
sed -i '/icon:/d' config/categories.yml; echo "== lint"; fdroid lint com.duddex.ddxf; echo "exit $?"; cp metadata/com.duddex.ddxf.yml /tmp/a.yml; fdroid rewritemeta com.duddex.ddxf; cp metadata/com.duddex.ddxf.yml $W/fdroid/rewritten.yml; diff /tmp/a.yml metadata/com.duddex.ddxf.yml && echo "format ok"
sed -i '/^Binaries/d;/^AllowedAPK/,+1d' metadata/com.duddex.ddxf.yml
echo "== build"; fdroid build -v -l com.duddex.ddxf > build.log 2>&1; echo "exit $?"; grep -nE 'ERROR|CRITICAL|WARN|canner|uccess|FAIL|igning' build.log | cut -c1-220 | tail -30
find . -name '*.apk' | grep -v '/build/com.duddex.ddxf/app/build/inter'

echo "== cleaned build file"; diff $W/repro/app/build.gradle.kts build/com.duddex.ddxf/app/build.gradle.kts
A=$(ls unsigned/*.apk tmp/*.apk 2>/dev/null | head -1); echo "apk $A"; [ -n "$A" ] && cp "$A" $W/fdroid.apk
tail -5 build.log | cut -c1-300
