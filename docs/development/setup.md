# Local setup

Open the repository root in Android Studio or use the executable Gradle wrapper. Install Git, Bash and Python 3.9+ for the repository checks. Use a JDK 21 development environment, Android SDK platform 37 and build tools 37.0.0. Gradle pins tests to Java 21. Point ANDROID_HOME at the SDK or configure sdk.dir in ignored local.properties. The initial build needs dependency downloads.

```sh
scripts/check-environment.sh
scripts/verify.sh
```

No secrets, release key, phone or Supabase account are needed. For the optional [local integration test](testing.md), supply only its disposable credentials. See [emulator setup](emulator.md) for instrumentation. Prefer the wrapper and the [version catalog](../../gradle/libs.versions.toml) over globally installed Gradle.
