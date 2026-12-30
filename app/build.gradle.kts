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
        versionCode = 12
        versionName = "0.8.1"
    }

    // Keys are kept outside the repo: local.properties names the file with the data of each.
    // Without that entry the build is unsigned, never signed with the debug key by accident.
    val keyFiles = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    fun signingKey(name: String, entry: String) = keyFiles.getProperty(entry)?.let { file(it) }?.takeIf { it.exists() }?.let { file ->
        val p = Properties().apply { file.inputStream().use { load(it) } }
        signingConfigs.create(name) {
            storeFile = file.resolveSibling(p.getProperty("storeFile"))
            storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias")
            keyPassword = p.getProperty("keyPassword")
        }
    }
    // What users install, from the website and from Google Play (uploaded there for Play App Signing).
    val appKey = signingKey("app", "appSigning.keystoreProperties")
    // Only for uploading bundles to the Play Console.
    val uploadKey = signingKey("upload", "upload.keystoreProperties")

    buildTypes {
        all {
            // Whether the settings ask clearlauncher.eu for a new version. Never for Google Play.
            buildConfigField("boolean", "UPDATE_CHECK", "true")
            // Searching Unsplash from the wallpaper settings. Off in what users get until Unsplash
            // grants the production rate limit; then true everywhere (demo: 50 requests an hour for all).
            buildConfigField("boolean", "WALLPAPER_SEARCH", "true")
            // Installed from a file, Android blocks the access to notifications at first: explain the way.
            buildConfigField("boolean", "SIDELOAD_HELP", "true")
            // Where tasks for the agenda may come from, the first one installed counts.
            buildConfigField("String", "CLEARTASKS_PACKAGES", "\"eu.cleartasks.app\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            buildConfigField("boolean", "WALLPAPER_SEARCH", "false")
            // -PdebugKey: installs over older builds, which had the debug key. Never publish such an APK.
            signingConfig = if (providers.gradleProperty("debugKey").isPresent) signingConfigs.getByName("debug") else appKey
        }
        // What goes to Google Play: bundlePlay. Like release, but without the right to see
        // all apps, which Play does not grant a launcher (see src/play/AndroidManifest.xml).
        create("play") {
            initWith(getByName("release"))
            buildConfigField("boolean", "UPDATE_CHECK", "false")
            buildConfigField("boolean", "SIDELOAD_HELP", "false")
            signingConfig = uploadKey
            matchingFallbacks += "release"
        }
        // The play build with its own package name and the debug key, to try it next to the daily one.
        create("playTest") {
            initWith(getByName("play"))
            applicationIdSuffix = ".playtest"
            // -PsideloadHelp: to try the help of the website version next to the real app.
            buildConfigField("boolean", "SIDELOAD_HELP", "${providers.gradleProperty("sideloadHelp").isPresent}")
            buildConfigField("String", "CLEARTASKS_PACKAGES", "\"eu.cleartasks.app.debug,eu.cleartasks.app\"")
            buildConfigField("boolean", "WALLPAPER_SEARCH", "true")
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

// The builds for testing also know "dev cleartasks".
androidComponents {
    onVariants { if (it.buildType == "playTest") it.sources.manifests.addStaticManifestFile("src/dev/AndroidManifest.xml") }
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
