---
name: finance-release
description: Prepare a FinanceTracker signed Android update and check data-preserving upgrade compatibility before authorized distribution.
---

# Prepare an update

1. Inspect the clean commit, [release notes](../../../docs/development/release-notes.md) and [app build configuration](../../../app/build.gradle.kts). Check the production application ID, increasing versionCode, versionName and any Room or server prerequisites.
2. Follow [verification](../finance-testing/SKILL.md). Confirm the migration path on disposable data. Keep signing material outside Git and CI logs.
3. For an authorized signed build use `./gradlew :app:assembleRelease` without the instrumentation property. An unsigned build is possible when settings are absent. Use [signing recovery](../../../docs/development/releasing.md) and compare certificates before installation.
4. Check an in-place upgrade on a disposable device with synthetic offline records. Stop if the application ID, certificate or version is incompatible. Never uninstall to resolve an update error.

Report version, commit, APK path and SHA-256, verification results and pending actions. Publishing a tag, installing on a phone and changing production are separate user decisions.
