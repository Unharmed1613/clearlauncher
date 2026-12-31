package eu.clearlauncher.app.info

import eu.clearlauncher.app.R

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
