import java.util.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val keystoreProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) FileInputStream(f).use { load(it) }
}
val hasReleaseSigning = keystoreProps.getProperty("localify.keystore.path") != null
        && keystoreProps.getProperty("localify.keystore.storePassword") != null
        && keystoreProps.getProperty("localify.keystore.keyAlias") != null
        // keyPassword was read below but not part of this guard, so a missing value
        // produced a signing config with a null password and a confusing failure.
        && keystoreProps.getProperty("localify.keystore.keyPassword") != null

android {
    namespace = "com.amiya.localify"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.amiya.localify"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("localify.keystore.path")!!)
                storePassword = keystoreProps.getProperty("localify.keystore.storePassword")
                keyAlias = keystoreProps.getProperty("localify.keystore.keyAlias")
                keyPassword = keystoreProps.getProperty("localify.keystore.keyPassword")
            }
        }
    }
    buildTypes {
        release {
            // Release builds must actually be release builds: shrink + obfuscate.
            // Keep a mapping file so obfuscated crash reports stay readable.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                // Fail loudly instead of quietly emitting app-release-unsigned.apk that
                // looks like a real release build.
                logger.warn(
                    "WARNING: release signing is not configured (local.properties is " +
                        "missing localify.keystore.*). This build will NOT be installable " +
                        "as a release artifact."
                )
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    // No packaging.resources exclusions. AndroidX/Media3 AARs do not bundle META-INF
    // LICENSE/NOTICE files, so the previous explicit exclude list only risked hiding
    // third-party notices that do ship; AGP's defaults handle the genuinely colliding
    // files. Shipping licence text itself needs a licences screen (see audit notes).
}

// Export the Room schema so migrations can be diffed and tested.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Core Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose BOM
    implementation(platform(libs.compose.bom))

    // Compose
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)

    // Navigation
    implementation(libs.navigation.compose)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // DataStore
    implementation(libs.datastore.preferences)

    // Media3
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.common)

    // Coil
    implementation(libs.coil.compose)

    // Coroutines
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.core)

    // Lifecycle/ViewModel
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.runtime.ktx)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    // SongDaoTest uses Truth matchers and runTest — without these the androidTest
    // source set does not compile at all, so connectedAndroidTest could never run.
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.coroutines.test)

    // Compose preview/tooling is DEBUG-ONLY — it must never ship in the release APK.
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.tooling.preview)
}
