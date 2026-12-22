# Release signing recovery



Keep the original release keystore in an encrypted backup separate from this Mac.
Store its alias and passwords in a password manager. Never commit the keystore
or local.properties. Before distributing a new build, restore the backup to a
temporary private directory and compare its SHA-256 certificate fingerprint
(`keytool -list -v -keystore <restored-file>`) with the previous APK
(`apksigner verify --print-certs <previous.apk>`). Increment versionCode and
test an in-place update on a disposable device. Uninstalling the old app can
erase unsynced records and local evidence.
