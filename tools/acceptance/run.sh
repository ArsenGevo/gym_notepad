#!/usr/bin/env bash
# Run from the repository root on a dedicated Android device.
set -euo pipefail
serial=${1:?Specify the test device serial from adb devices}
device() { adb -s "$serial" "$@"; }
pkg=com.gymnotepad.app.qa95
if device shell pm list packages "$pkg" | grep -q "^package:$pkg"; then
    echo "QA installation already exists. Use a fresh test device." >&2
    exit 1
fi
old=$(mktemp -d)
git archive 4d10f0d app gradle gradle.properties settings.gradle.kts build.gradle.kts | tar -x -C "$old"
sed -i 's/applicationId = "com.gymnotepad.app"/applicationId = "com.gymnotepad.app.qa95"/; /androidx.room:room-testing/d' "$old/app/build.gradle.kts"
sed -i 's/>Gym Notepad</>Gym Notepad QA</' "$old/app/src/main/res/values/strings.xml"
cp tools/acceptance/Seed.kt "$old/app/src/androidTest/java/"
./gradlew -p "$old" assembleDebug assembleDebugAndroidTest
./gradlew -Pacceptance=true -PupgradeTest=true assembleDebug assembleDebugAndroidTest

install_pair() {
    local dir=$1
    shift
    grep -Fq '"applicationId": "com.gymnotepad.app.qa95"' "$dir/debug/output-metadata.json"
    grep -Fq '"applicationId": "com.gymnotepad.app.qa95.test"' "$dir/androidTest/debug/output-metadata.json"
    device install "$@" "$dir/debug/app-debug.apk"
    device install "$@" "$dir/androidTest/debug/app-debug-androidTest.apk"
}
check_test() {
    local output
    output=$(device shell am instrument -w "$@" "$pkg.test/androidx.test.runner.AndroidJUnitRunner")
    echo "$output"
    grep -Eq '^OK \([1-9][0-9]* tests?\)' <<<"$output"
}
install_pair "$old/app/build/outputs/apk"
check_test -e class com.gymnotepad.app.Seed
install_pair app/build/outputs/apk -r
check_test -e class com.gymnotepad.app.VerifyUpgrade#migrated
check_test -e package com.gymnotepad.app.data
check_test -e package com.gymnotepad.app.ui
check_test -e class com.gymnotepad.app.VerifyUpgrade#repeat
device shell am force-stop "$pkg"
check_test -e class com.gymnotepad.app.VerifyUpgrade#resume
