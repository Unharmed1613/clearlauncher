import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "eu.clearlauncher.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "eu.clearlauncher.app"
        minSdk = 31
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"

        // Unsplash access key from local.properties (never in git); empty without it.
        val local = Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
        }
        val unsplashKey = local.getProperty("unsplash.accessKey", "").trim()
        buildConfigField("String", "UNSPLASH_ACCESS_KEY", "\"$unsplashKey\"")
    }

    // Upload key for Google Play, kept outside the repo: local.properties names the file with its
    // data. What users install is signed with the app signing key held by Play App Signing.
    val keyFile = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }.getProperty("upload.keystoreProperties")?.let { file(it) }
    val uploadKey = keyFile?.takeIf { it.exists() }?.let { file ->
        val p = Properties().apply { file.inputStream().use { load(it) } }
        signingConfigs.create("upload") {
            storeFile = file.resolveSibling(p.getProperty("storeFile"))
            storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias")
            keyPassword = p.getProperty("keyPassword")
        }
    }

    buildTypes {
        // Whether this build may ask for "Zugriff auf alle Dateien" to read the wallpaper.
        all {
            buildConfigField("boolean", "WALLPAPER_ACCESS", "true")
            // Whether the settings ask clearlauncher.eu for a new version. Never for Google Play.
            buildConfigField("boolean", "UPDATE_CHECK", "true")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Until a real release key exists: signed with the debug key so it installs
            // over debug builds on the test device.
            signingConfig = signingConfigs.getByName("debug")
        }
        // What goes to Google Play: bundlePlay. Like release, but without the two rights Play
        // does not grant a launcher (see src/play/AndroidManifest.xml).
        create("play") {
            initWith(getByName("release"))
            buildConfigField("boolean", "WALLPAPER_ACCESS", "false")
            buildConfigField("boolean", "UPDATE_CHECK", "false")
            signingConfig = uploadKey
            matchingFallbacks += "release"
        }
        // The play build with its own package name and the debug key, to try it next to the daily one.
        create("playTest") {
            initWith(getByName("play"))
            applicationIdSuffix = ".playtest"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets.getByName("playTest").manifest.srcFile("src/play/AndroidManifest.xml")

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("io.coil-kt.coil3:coil-compose:3.7.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.7.0")
    // Agenda page: Google sign-in for Google Tasks.
    implementation("com.google.android.gms:play-services-auth:22.0.0")

    testImplementation("junit:junit:4.13.2")
    // A real XmlPullParser for unit tests of the icon pack reader.
    testImplementation("net.sf.kxml:kxml2:2.3.0")
    // Real JSON classes for unit tests (the Android stub is empty).
    testImplementation("org.json:json:20250517")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
}

// StringFilesTest reads the language files itself: a changed text must run the tests again.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/res").withPathSensitivity(PathSensitivity.RELATIVE)
}
