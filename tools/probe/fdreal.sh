D=$HOME/ddxf-fdroid; W=${W:?set W to the scratch folder}; cd $D/data
export JAVA_HOME=$D/jdk PATH=$D/jdk/bin:$D/sdk/build-tools/37.0.0:$PATH ANDROID_HOME=$D/sdk GRADLE_USER_HOME=$D/gradle; . $D/venv/bin/activate
rm -rf build unsigned tmp; cp /mnt/c/Source/OB-Xf-Android/docs/fdroid/com.duddex.ddxf.yml metadata/
fdroid lint com.duddex.ddxf >/dev/null 2>&1; echo "lint exit $?"
fdroid build -v -l com.duddex.ddxf > build.log 2>&1; echo "build exit $?"
grep -nE 'ERROR|CRITICAL|uccess|FAIL|erif|ompar' build.log | cut -c1-250 | tail; tail -4 build.log | cut -c1-200; ls -la unsigned
