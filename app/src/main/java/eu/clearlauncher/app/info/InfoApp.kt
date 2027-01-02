package eu.clearlauncher.app.info

import eu.clearlauncher.app.R

private val Ofl = InfoLicense("SIL Open Font License 1.1", R.raw.info_page_ofl_1_1)

/** Google Play services: the terms are on developer.android.com, no text to ship. */
private val AndroidSdk = InfoLicense("Android Software Development Kit License", null)

/** What the shared info page (InfoScreen.kt) shows about this app. */
val ThisApp = InfoApp(
    name = "clearlauncher",
    icon = R.drawable.ic_launcher_foreground,
    websiteLanguages = setOf(
        "en", "ar", "de", "es", "fr", "hi", "id", "it", "nl", "pl", "pt-br", "ru", "sl", "tr", "uk", "zh-hans", "zh-hant",
    ),
    // From `gradlew :app:dependencies --configuration playRuntimeClasspath`.
    libraries = listOf(
        // Not a library: the forecast of the weather widget. Its license asks for the name of the source.
        InfoLibrary("MET Norway", InfoLicense("CC BY 4.0", null)),
        // The fonts to choose from, unchanged from github.com/google/fonts.
        InfoLibrary("Google Sans. Copyright 2025 The Google Sans Project Authors", Ofl),
        InfoLibrary("Inter. Copyright 2020 The Inter Project Authors", Ofl),
        InfoLibrary("Nunito. Copyright 2014 The Nunito Project Authors", Ofl),
        InfoLibrary("Literata. Copyright 2017 The Literata Project Authors", Ofl),
        InfoLibrary("Atkinson Hyperlegible Next. Copyright 2020-2024 The Atkinson Hyperlegible Next Project Authors", Ofl),
        InfoLibrary("Jetpack Compose, Material 3", Apache2),
        InfoLibrary(
            "AndroidX Activity, Annotation, AppCompat Resources, Arch Core, Autofill, Collection, Concurrent, Core, " +
                "CustomView, Emoji2, ExifInterface, Fragment, Graphics, Interpolator, Lifecycle, Loader, " +
                "NavigationEvent, ProfileInstaller, SavedState, Startup, Tracing, VectorDrawable, " +
                "VersionedParcelable, ViewPager, Window",
            Apache2,
        ),
        InfoLibrary("Kotlin Standard Library", Apache2),
        InfoLibrary("kotlinx.coroutines, kotlinx.serialization", Apache2),
        InfoLibrary("JetBrains Annotations", Apache2),
        InfoLibrary("Coil", Apache2),
        InfoLibrary("Accompanist Drawable Painter", Apache2),
        InfoLibrary("OkHttp, Okio", Apache2),
        // Part of OkHttp, see the NOTICE in its package okhttp3/internal/publicsuffix.
        InfoLibrary("Public Suffix List (OkHttp), publicsuffix.org", InfoLicense("Mozilla Public License 2.0", null)),
        InfoLibrary("Guava ListenableFuture", Apache2),
        InfoLibrary("JSpecify", Apache2),
        InfoLibrary("Google Play services (Auth, Base, Basement, Fido, Tasks)", AndroidSdk),
    ),
)
