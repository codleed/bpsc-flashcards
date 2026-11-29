import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// google-services.json is gitignored and added by hand (see the Firebase setup
// checklist). Apply the plugin only when the file is present so the repo builds
// without it: the app then runs on the bundled-JSON path only, and the Firestore
// sync sits idle. Once you drop the file in, this activates on the next build.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Release signing for the in-app updater. The keystore is gitignored; without it
// (e.g. a fresh clone) release builds fall back to the debug signing config.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val hasReleaseKeystore = keystoreProps.getProperty("storeFile") != null &&
    rootProject.file(keystoreProps.getProperty("storeFile")).exists()

// Parse the version out of data/AppVersion.kt so there is exactly one place to
// bump. The publish script reads the same file, so APK and manifest never disagree.
val appVersionSrc = file("src/main/java/com/bpsc/flashcards/data/AppVersion.kt").readText()
val appVersionCode = Regex("""CODE:\s*Int\s*=\s*(\d+)""").find(appVersionSrc)!!.groupValues[1].toInt()
val appVersionName = Regex("""NAME:\s*String\s*=\s*"([^"]+)"""").find(appVersionSrc)!!.groupValues[1]

android {
    namespace = "com.bpsc.flashcards"
    compileSdk = 35

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    defaultConfig {
        applicationId = "com.bpsc.flashcards"
        minSdk = 26
        targetSdk = 35

        // The single source of truth is data/AppVersion.kt, which the publish
        // script also reads to stamp version.json. Bumping a release is one edit
        // there; these values are parsed from it so they can never drift.
        versionCode = appVersionCode
        versionName = appVersionName

        buildConfigField("int", "APP_VERSION_CODE", versionCode.toString())
        buildConfigField("String", "APP_VERSION_NAME", "\"$versionName\"")
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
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
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Real backdrop sampling for the liquid-glass nav: lens + vibrancy
    // drawn from the deck list scrolling underneath the bar.
    implementation("io.github.kyant0:backdrop:1.0.1")

    // Firestore content sync. The google-services plugin (conditionally applied
    // above) supplies the config; without google-services.json the store falls
    // back to the legacy hosted-JSON updater and never touches this code.
    // BOM pinned at 34.9.0: firebase-auth 25.x (shipped by newer BOMs) is compiled
// with Kotlin 2.4 metadata, which this project's compiler cannot read.
implementation(platform("com.google.firebase:firebase-bom:34.9.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")
    // Analytics. Collects nothing until Analytics.start() flips it on, and that
    // only happens inside the app's own opt-in switch (see data/Analytics.kt).
    implementation("com.google.firebase:firebase-analytics")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")

    // Google sign-in via Credential Manager (no Play-services-auth dependency,
    // no deprecated GoogleSignInClient).
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // Mock interview: the Live API WebSocket, opened directly with the user's own key.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    // The real org.json implementation for JVM unit tests (the android.jar stub
    // only throws).
    testImplementation("org.json:json:20240303")
}