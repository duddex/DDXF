D=$HOME/ddxf-fdroid; cd $D; export JAVA_HOME=$D/jdk PATH=$D/jdk/bin:$PATH ANDROID_HOME=$D/sdk GRADLE_USER_HOME=$D/gradle
while pgrep -f sdkmanager >/dev/null; do sleep 2; done
[ -d sdk/platforms/android-37.0 ] || sdk/cmdline-tools/latest/bin/sdkmanager "platforms;android-37.0" </dev/null 2>&1 | tr '\r' '\n' | grep -vE '^\[|^$' | tail -3
for p in "build-tools;37.0.0:build-tools/37.0.0" "ndk;28.2.13676358:ndk/28.2.13676358" "cmake;3.22.1:cmake/3.22.1"; do [ -d "sdk/${p#*:}" ] || sdk/cmdline-tools/latest/bin/sdkmanager "${p%%:*}" </dev/null 2>&1 | tr '\r' '\n' | grep -vE '^\[|^$' | tail -3; done
ls sdk/platforms sdk/build-tools sdk/ndk sdk/cmake
rm -rf src; git -c safe.directory='*' clone -q file://${W:?set W to the scratch folder}/repro src && cd src || exit 1
git remote set-url origin https://github.com/duddex/DDXF.git
git submodule update --init -q; git -C external/OB-Xf submodule update --init -q --depth 1 libs/simde libs/fmt libs/sst/sst-basic-blocks libs/sst/sst-cpputils
git log --oneline -1 | cat
sh ./gradlew assembleRelease --no-daemon --console=plain 2>&1 | grep -E '^w:|^e:|rror|FAILED|BUILD|went wrong|>' | grep -v '^> Task' | head -20
ls -la app/build/outputs/apk/release/; cp app/build/outputs/apk/release/*.apk ${W:?set W to the scratch folder}/linux.apk
