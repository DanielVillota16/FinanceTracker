#!/usr/bin/env bash
# Run only on a disposable, empty Android emulator. Never touch the normal app.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_SERIAL:?Set ANDROID_SERIAL to your disposable emulator serial}"
[[ "$ANDROID_SERIAL" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
package=doug.financetracker.uitest
suite=doug.financetracker.ReviewFlowTest
run_test() {
    local result
    printf 'Running %s\n' "$*"
    result=$(adb shell am instrument -w "$@" "$package.test/androidx.test.runner.AndroidJUnitRunner")
    printf '%s\n' "$result"
    grep -Eq '^OK \([1-9][0-9]* tests?\)' <<<"$result"
}
./gradlew -PfinanceDeviceTest=true :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
# The emulator may auto-select the test APK's synthetic recognizer when
# there is no provider installed. Remove the fixture on exit in that case.
fixture="$package.test/doug.financetracker.FixtureSpeechService"
original=$(adb shell settings get secure voice_recognition_service | tr -d '\r')
if [[ -z "$original" || "$original" == null || "$original" == "$fixture" ]]; then
    restore_recognizer() {
        adb uninstall "$package.test"
        adb shell settings delete secure voice_recognition_service
    }
    trap restore_recognizer EXIT
fi
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell pm clear "$package"
run_test -e class "$suite#categoryChoice"
adb shell pm clear "$package"
run_test -e class "$suite#groupedAmount"
adb shell pm clear "$package"
run_test -e class "$suite#chartOptions"
adb shell pm clear "$package"
run_test -e class "$suite#dailySchedule"
adb shell pm clear "$package"
run_test -e class "$suite#customDaysAndEdit"
adb shell pm clear "$package"
if [[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]]; then
    adb shell pm grant "$package" android.permission.POST_NOTIFICATIONS
fi
run_test -e class "$suite#pendingBadge"
adb shell pm clear "$package"
run_test -e class "$suite#doubleSave"
adb shell pm clear "$package"
run_test -e class "$suite#nequiEvidence"
adb shell pm clear "$package"
run_test -e class "$suite#navigateToAdd,$suite#purchaseRequiresExplicitConfirmation"
adb shell pm grant "$package" android.permission.RECEIVE_SMS
adb shell pm grant "$package" android.permission.READ_SMS
since=$(adb shell date +%s | tr -d '\r')000
adb emu sms send 85540 'Bancolombia: Compraste $12.345,00 en PRUEBA con tu T.Deb *8494, el 15/12/2026 a las 09:27. Estamos cerca'
for attempt in {1..20}; do
    if adb shell "run-as $package sqlite3 databases/finance_tracker.db \"SELECT COUNT(*) FROM pending_reviews WHERE status='PENDING'\"" | grep -q '^1'; then break; fi
    sleep 1
done
run_test -e liveSms true -e since "$since" -e class "$suite#deliveredSmsIsNotReimported"
if [[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]]; then
    run_test -e class "$suite#spanishReviewAfterRecreation"
fi

# No microphone audio is used. Only run with the deterministic test provider
# on an emulator without a built-in recognizer.
if [[ -z "$original" || "$original" == null || "$original" == "$fixture" ]]; then
    adb shell settings put secure voice_recognition_service "$fixture"
    adb shell pm clear "$package"
    run_test -e class "$suite#voiceWithoutService"
    adb shell pm clear "$package"
    adb shell pm grant "$package" android.permission.RECORD_AUDIO
    adb shell pm grant "$package.test" android.permission.RECORD_AUDIO
    run_test -e class "$suite#voiceEntry"
    adb shell settings put secure voice_recognition_service "$package.test/doug.financetracker.ArepaSpeechService"
    adb shell pm clear "$package"
    adb shell pm grant "$package" android.permission.RECORD_AUDIO
    run_test -e class "$suite#voiceArepa"
fi
