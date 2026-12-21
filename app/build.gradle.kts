plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

import java.util.Properties

// Local secrets (Supabase URL/key, release signing). Gitignored; missing
// values degrade gracefully (sync disabled, unsigned release).
val localProps = Properties().apply {
    rootDir.resolve("local.properties").takeIf { it.exists() }
        ?.inputStream()?.use(::load)
}

val deviceTest = providers.gradleProperty("financeDeviceTest").orNull == "true"

android {
    namespace = "doug.financetracker"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "doug.financetracker"
        minSdk = 26
        targetSdk = 37
        versionCode = 10
        versionName = "1.6.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Supabase client config comes from gitignored local.properties
        // (SUPABASE_URL, SUPABASE_KEY). Empty means sync is disabled.
        val supabaseUrl: String = localProps.getProperty("SUPABASE_URL", "")
        val supabaseKey: String = localProps.getProperty("SUPABASE_KEY", "")
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_KEY", "\"$supabaseKey\"")
    }

    buildTypes {
        debug {
            if (deviceTest) {
                applicationIdSuffix = ".uitest"
                buildConfigField("String", "SUPABASE_URL", "\"\"")
                buildConfigField("String", "SUPABASE_KEY", "\"\"")
            }
        }
        release {
            // Release signing comes from gitignored local.properties
            // (RELEASE_STORE_FILE/PASSWORD, RELEASE_KEY_ALIAS/PASSWORD).
            // Missing keys = unsigned release build (uninstallable).
            val keystoreFile = localProps.getProperty("RELEASE_STORE_FILE")?.let { rootDir.resolve(it) }
            if (keystoreFile?.exists() == true) {
                signingConfig = signingConfigs.maybeCreate("release").apply {
                    storeFile = keystoreFile
                    storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD")
                    keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS")
                    keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD")
                }
            }
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        // Room schema exports double as MigrationTestHelper assets in JVM tests.
        getByName("test").assets.srcDirs("schemas")
    }
}

// Room schema export (committed; future migrations are tested against these).
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Robolectric sandboxes are picky about runtimes (SDK 36 needs Java 21);
// the Gradle daemon here may run much newer, so pin unit-test execution
// to JDK 21 (auto-provisioned if missing).
tasks.withType<Test>().configureEach {
    javaLauncher.set(
        javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    )
}

dependencies {
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth.kt)
    implementation(libs.supabase.postgrest.kt)
    // Ktor engine required by supabase-kt (OkHttp is the Android engine).
    implementation(libs.ktor.client.okhttp)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.kotlinx.coroutines.android)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.robolectric)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}