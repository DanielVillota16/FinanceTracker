# Release signing recovery

See the [release procedure](../../.agents/skills/finance-release/SKILL.md) for build and upgrade checks.

For every new FinanceTracker release increase `versionCode` and keep the same application ID and signing identity. A different ID selects a different app. Check the previous artifact and the newly signed APK before a disposable upgrade.

[Android versioning](https://developer.android.com/studio/publish/versioning) distinguishes downgrade protection from Google Play publication rules. Android normally blocks a lower version code. Google Play disallows reusing a published code. Equal codes alone do not establish that an in-place sideload will fail.

Keep the original release keystore in an encrypted backup separate from the build machine.
Store its alias and passwords in a password manager. Never commit the keystore
or local.properties. Before distributing a new build, restore the backup to a
temporary private directory and compare its SHA-256 certificate fingerprint
(`keytool -list -v -keystore <restored-file>`) with the previous APK
(`apksigner verify --print-certs <previous.apk>`). Test an in-place update on a disposable device. Uninstalling the old app can
erase unsynced records and local evidence.
