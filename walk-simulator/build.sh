#!/bin/sh
# Builds dist/WalkSimulator.apk with Ubuntu's Android tools, no Android Studio needed.
# Needs: JDK, aapt2 (package aapt), dalvik-exchange, zipalign, apksigner,
# and FRAMEWORK pointing at an Android 14 android.jar or Robolectric's android-all jar.
set -e
cd "$(dirname "$0")"
: "${FRAMEWORK:?Set FRAMEWORK to an Android 14 framework jar}"
VERSION_CODE=5
VERSION_NAME=1.4
rm -rf build && mkdir -p build/gen build/classes dist
aapt2 compile --dir app/res -o build/res.zip
aapt2 link -o build/base.apk -I "$FRAMEWORK" --manifest app/AndroidManifest.xml --java build/gen \
  --min-sdk-version 34 --target-sdk-version 34 \
  --version-code $VERSION_CODE --version-name $VERSION_NAME build/res.zip
# The bundled dex tool predates lambdas, so the source is plain Java 8 without them.
javac -nowarn --release 8 -classpath "$FRAMEWORK" -d build/classes \
  $(find app/src build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=28 --output=build/classes.dex build/classes
cp build/base.apk build/unsigned.apk
(cd build && zip -q -X unsigned.apk classes.dex)
zipalign -f 4 build/unsigned.apk build/aligned.apk
[ -f signing/test.keystore ] || { mkdir -p signing; keytool -genkeypair -keystore signing/test.keystore \
  -storepass android -keypass android -alias test -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Walk Simulator test key"; }
apksigner sign --ks signing/test.keystore --ks-pass pass:android --min-sdk-version 34 \
  --out dist/WalkSimulator.apk build/aligned.apk
apksigner verify --min-sdk-version 34 dist/WalkSimulator.apk && ls -l dist
