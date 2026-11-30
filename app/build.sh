#!/bin/bash
# Builds and signs the APK. Needs: JAVA_HOME (JDK 17), ANDROID_HOME (build-tools 34.0.0, platforms;android-34),
# KS (keystore path) and KS_PASS (store and key password, alias "salat"). Secrets are never stored in this repo.
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-$HOME/sdk}"; BT=$SDK/build-tools/34.0.0; AJ=$SDK/platforms/android-34/android.jar
cd "$HERE"; rm -rf out && mkdir -p out/gen out/cls out/res
VC=$(grep -o 'versionCode="[0-9]*"' AndroidManifest.xml | grep -o '[0-9]*'); VN=$(grep -o 'versionName="[^"]*"' AndroidManifest.xml | cut -d'"' -f2)
$BT/aapt2 compile --dir res -o out/res/
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java out/gen --min-sdk-version 26 --target-sdk-version 34 --version-code $VC --version-name $VN out/res/*.flat
javac -encoding UTF-8 --release 8 -Xlint:-options -cp $AJ -d out/cls out/gen/com/temzit/adan/R.java src/com/temzit/adan/*.java
$BT/d8 --release --min-api 26 --lib $AJ --output out out/cls/com/temzit/adan/*.class
cp out/base.apk out/unsigned.apk; (cd out && zip -q -j unsigned.apk classes.dex)
$BT/zipalign -f -p 4 out/unsigned.apk out/aligned.apk
: "${KS:?set KS to the keystore path}"; : "${KS_PASS:?set KS_PASS}"
[ -f "$KS" ] || { echo "Missing keystore $KS"; exit 1; }
$BT/apksigner sign --ks "$KS" --ks-key-alias salat --ks-pass env:KS_PASS --key-pass env:KS_PASS --out out/app.apk out/aligned.apk
$BT/apksigner verify --print-certs out/app.apk | head -3
echo "VERSION=$VN" 
