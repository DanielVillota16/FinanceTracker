#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
for tool in git python3; do
    command -v "$tool" >/dev/null || { echo "Missing $tool" >&2; exit 1; }
done
python3 -c 'import sys; sys.exit(0 if sys.version_info >= (3, 9) else "Use Python 3.9+")'
if [[ ${1:-} == --quick ]]; then exit 0; fi
java_cmd=java
if [[ -n ${JAVA_HOME:-} ]]; then java_cmd="$JAVA_HOME/bin/java"; fi
"$java_cmd" -version
[[ -x ./gradlew && -f gradle/wrapper/gradle-wrapper.jar ]] || { echo "Missing Gradle wrapper"; exit 1; }
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [[ -z "$sdk" && -f local.properties ]]; then
    sdk=$(sed -n 's/^sdk\.dir=//p' local.properties | head -1)
fi
if [[ ! -f "$sdk/platforms/android-37.0/android.jar" && ! -f "$sdk/platforms/android-37/android.jar" ]]; then
    echo "Set ANDROID_HOME or sdk.dir to an Android SDK with platform 37 (see docs/development/setup.md)." >&2
    exit 1
fi
if [[ ${1:-} == --emulator ]]; then
    command -v adb >/dev/null || { echo 'Add Android platform-tools to PATH.' >&2; exit 1; }
    [[ ${ANDROID_SERIAL:-} =~ ^emulator-[0-9]+$ ]] || { echo 'Set ANDROID_SERIAL to a disposable emulator.' >&2; exit 1; }
    [[ $(adb shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]] || { echo 'Expected an Android emulator.' >&2; exit 1; }
fi
