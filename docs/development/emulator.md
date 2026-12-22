# Isolated Android checks

Create a disposable phone AVD in Android Studio with a plain AOSP API 34 image, SMS and sqlite3. Use a separate emulator with no accounts or private messages. Boot it and find the serial with `adb devices`. Set ANDROID_SERIAL explicitly. Never use a phone for this script.
Run `ANDROID_SERIAL=emulator-5580 scripts/test-emulator.sh` with its actual serial.
The script clears only the .uitest package and leaves a synthetic SMS in the
emulator inbox. Reimport is limited to the current run. The debug-only
`-PfinanceDeviceTest=true` option sets a separate package and disables Supabase.
The suite checks navigation, duplicate ingestion, explicit confirmation, SMS
broadcast delivery and inbox reimport after confirmation. Repeat at large
font sizes and in Spanish. Do not distribute the .uitest APK.

Read the [suite launcher](../../scripts/test-emulator.sh) and [instrumentation cases](../../app/src/androidTest/java/doug/financetracker/ReviewFlowTest.kt) before changing coverage. The voice cases require an emulator without a preconfigured recognizer. Check the actual list of executed cases in the log.

## What the UI checks establish

In [ReviewFlowTest](../../app/src/androidTest/java/doug/financetracker/ReviewFlowTest.kt), `categoryChoice` selects an icon and checks persistence after recreation. `chartOptions` toggles filters and checks whether the type controls appear. Its selected-state assertions target Search. To verify icon spacing and the filter highlight, inspect the rendered dialog and both filter states on the emulator. Check large fonts and both languages. These tests do not measure gaps or colors.

Run either the full `scripts/verify.sh --emulator` or just the Android suite via `scripts/test-emulator.sh` with the serial set. The former calls the latter.

## Voice entry

Run SpanishVoiceParserTest for amount, date, category and account suggestions.
On a disposable AOSP emulator with no speech provider, scripts/test-emulator.sh
exercises long press, typed fallback, duplicate checks and explicit confirmation.
FixtureSpeechService lives in the instrumentation APK and delivers synthetic
partial and final results through Android's recognition service. These tests
do not measure transcription accuracy. To check actual dictation, grant microphone
access on a device with a Spanish model, dictate a short expense, check the
editable review and cancel. Verify that a short tap still opens manual entry.
