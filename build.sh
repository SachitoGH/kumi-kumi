#!/usr/bin/env bash
# Builds kumikumi.apk without Gradle (aapt2, javac, d8, apksigner). ./build.sh <adb serial> also installs it.
# The signing key ~/android/kumikumi.keystore is not in git: an update must be signed with the same key.
set -euo pipefail
cd "$(dirname "$0")"
A=~/android; export JAVA_HOME=$A/jdk-17.0.21.1+2; export PATH=$JAVA_HOME/bin:$PATH
BT=$A/sdk/build-tools/36.0.0; JAR=$A/sdk/platforms/android-36/android.jar; KEY=$A/kumikumi.keystore
O=build/app; rm -rf $O; mkdir -p $O/gen $O/cls
$BT/aapt2 compile --dir res -o $O/res.zip
$BT/aapt2 link -o $O/app.apk -I $JAR --manifest AndroidManifest.xml --java $O/gen -A licenses $O/res.zip
javac -nowarn -Xlint:-options -encoding UTF-8 -source 17 -target 17 -classpath $JAR -d $O/cls $(find src $O/gen -name '*.java')
$BT/d8 --release --min-api 31 --lib $JAR --output $O $(find $O/cls -name '*.class')
(cd $O && zip -qj app.apk classes.dex)
$BT/zipalign -f 4 $O/app.apk $O/aligned.apk
[ -f $KEY ] || keytool -genkeypair -keystore $KEY -storepass kumikumi -keypass kumikumi -alias kumikumi -keyalg RSA -keysize 2048 -validity 36500 -dname CN=kumikumi >/dev/null
$BT/apksigner sign --ks $KEY --ks-pass pass:kumikumi --out kumikumi.apk $O/aligned.apk
echo "built kumikumi.apk ($(stat -c %s kumikumi.apk) bytes)"
[ $# -eq 0 ] || $A/sdk/platform-tools/adb -s "$1" install -r kumikumi.apk
