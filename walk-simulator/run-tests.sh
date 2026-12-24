#!/bin/sh
# Runs the tests on a computer, against Android 14's own framework classes and a stand-in for
# Health Connect. Needs a build first, Robolectric's jars in LIBS and android-all in SDK_DIR.
set -e
cd "$(dirname "$0")"
OUT=$(mktemp -d)
CP="build/classes:$FRAMEWORK:$LIBS/*"
mkdir -p "$OUT/com/android/tools" build/shots
cat > "$OUT/com/android/tools/test_config.properties" <<P
android_custom_package=com.jainz.walksimulator
android_merged_manifest=$PWD/app/AndroidManifest.xml
android_resource_apk=$PWD/build/base.apk
P
javac -nowarn -proc:none -classpath "$CP" -d "$OUT" $(find tests -name '*.java')
java -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false \
  -Drobolectric.dependency.dir="$SDK_DIR" ${CURVES:+-Dcurves="$CURVES"} -Dshots="$PWD/build/shots" -Dclasses="$PWD/build/classes" \
  -cp "$OUT:build/classes:$LIBS/*:$FRAMEWORK" org.junit.runner.JUnitCore ${@:-com.jainz.walksimulator.PlanTest \
  com.jainz.walksimulator.RecordsTest com.jainz.walksimulator.ScreensTest \
  com.jainz.walksimulator.demo.DemoTest com.jainz.walksimulator.SeveralTest}
