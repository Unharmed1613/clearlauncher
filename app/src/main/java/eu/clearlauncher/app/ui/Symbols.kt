package eu.clearlauncher.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Material symbols that are not part of material-icons-core, as 24-unit outline paths. */
private fun symbol(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
        .build()

val PushPinSymbol: ImageVector by lazy {
    symbol(
        "PushPin",
        "M14,4v5c0,1.12 0.37,2.16 1,3H9c0.65,-0.86 1,-1.9 1,-3V4H14M17,2H7C6.45,2 6,2.45 6,3" +
            "c0,0.55 0.45,1 1,1l1,0v5c0,1.66 -1.34,3 -3,3v2h5.97v7l1,1l1,-1v-7H19v-2" +
            "c-1.66,0 -3,-1.34 -3,-3V4l1,0c0.55,0 1,-0.45 1,-1C18,2.45 17.55,2 17,2L17,2z",
    )
}

/** "sort": three lines of decreasing length. */
val SortSymbol: ImageVector by lazy {
    symbol("Sort", "M3,18h6v-2H3v2zM3,6v2h18V6H3zM3,13h12v-2H3v2z")
}

/** "visibility_off" (outlined). */
val HideSymbol: ImageVector by lazy {
    symbol(
        "VisibilityOff",
        "M12,6c3.79,0 7.17,2.13 8.82,5.5c-0.59,1.22 -1.42,2.27 -2.41,3.12l1.41,1.41" +
            "c1.39,-1.23 2.49,-2.77 3.18,-4.53C21.27,7.11 17,4 12,4c-1.27,0 -2.49,0.2 -3.64,0.57" +
            "l1.65,1.65C10.66,6.09 11.32,6 12,6zM10.93,7.14L13,9.21c0.57,0.25 1.03,0.71 1.28,1.28" +
            "l2.07,2.07c0.08,-0.34 0.14,-0.7 0.14,-1.07C16.5,9.01 14.48,7 12,7c-0.37,0 -0.72,0.05 -1.07,0.14z" +
            "M2.01,3.87l2.68,2.68C3.06,7.83 1.77,9.53 1,11.5C2.73,15.89 7,19 12,19c1.52,0 2.98,-0.29 4.32,-0.82" +
            "l3.42,3.42l1.41,-1.41L3.42,2.45L2.01,3.87zM9.51,11.37l2.61,2.61c-0.04,0.01 -0.08,0.02 -0.12,0.02" +
            "c-1.38,0 -2.5,-1.12 -2.5,-2.5c0,-0.05 0.01,-0.08 0.01,-0.13zM6.11,7.97l1.75,1.75" +
            "c-0.23,0.55 -0.36,1.15 -0.36,1.78c0,2.48 2.02,4.5 4.5,4.5c0.63,0 1.23,-0.13 1.77,-0.36l0.98,0.98" +
            "c-0.88,0.24 -1.8,0.38 -2.75,0.38c-3.79,0 -7.17,-2.13 -8.82,-5.5c0.7,-1.43 1.72,-2.61 2.93,-3.53z",
    )
}

/** "visibility" (outlined). */
val ShowSymbol: ImageVector by lazy {
    symbol(
        "Visibility",
        "M12,6c3.79,0 7.17,2.13 8.82,5.5C19.17,14.87 15.79,17 12,17s-7.17,-2.13 -8.82,-5.5" +
            "C4.83,8.13 8.21,6 12,6M12,4C7,4 2.73,7.11 1,11.5C2.73,15.89 7,19 12,19s9.27,-3.11 11,-7.5" +
            "C21.27,7.11 17,4 12,4zM12,9c1.38,0 2.5,1.12 2.5,2.5S13.38,14 12,14s-2.5,-1.12 -2.5,-2.5" +
            "S10.62,9 12,9M12,7c-2.48,0 -4.5,2.02 -4.5,4.5S9.52,16 12,16s4.5,-2.02 4.5,-4.5S14.48,7 12,7z",
    )
}

/** Outlined play triangle, a plain stand-in for the Play Store logo. */
val PlayStoreSymbol: ImageVector by lazy {
    symbol("PlayStore", "M8,5.14v13.72L19,12L8,5.14zM10,8.77L15.22,12L10,15.23V8.77z")
}

/** "remove from here": a rounded square with a minus, for removing a shortcut or widget (not the app). */
val RemoveSymbol: ImageVector by lazy {
    symbol(
        "Remove",
        "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3z" +
            "M19,19H5V5h14V19zM7,11h10v2H7V11z",
    )
}

/** "library_add" (outlined): a page with a plus, for "Seite hinzufügen". */
val AddPageSymbol: ImageVector by lazy {
    symbol(
        "AddPage",
        "M4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6zM20,2H8C6.9,2 6,2.9 6,4v12c0,1.1 0.9,2 2,2h12" +
            "c1.1,0 2,-0.9 2,-2V4C22,2.9 21.1,2 20,2zM20,16H8V4h12V16zM13,15h2v-4h4V9h-4V5h-2v4H9v2h4V15z",
    )
}

/** "image" (outlined), for the wallpaper. */
val WallpaperSymbol: ImageVector by lazy {
    symbol(
        "Wallpaper",
        "M19,5v14H5V5h14m0,-2H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2z" +
            "M14.14,11.86l-3,3.87L9,13.14 6,17h12l-3.86,-5.14z",
    )
}

/** "category" (outlined): triangle, circle and square, for icon shapes. */
val ShapesSymbol: ImageVector by lazy {
    symbol(
        "Shapes",
        "M12,2l-5.5,9h11L12,2zM12,5.84L13.93,9h-3.87L12,5.84z" +
            "M17.5,13c-2.49,0 -4.5,2.01 -4.5,4.5s2.01,4.5 4.5,4.5 4.5,-2.01 4.5,-4.5 -2.01,-4.5 -4.5,-4.5z" +
            "M17.5,20c-1.38,0 -2.5,-1.12 -2.5,-2.5s1.12,-2.5 2.5,-2.5 2.5,1.12 2.5,2.5 -1.12,2.5 -2.5,2.5z" +
            "M3,21.5h8v-8H3v8zM5,15.5h4v4H5v-4z",
    )
}

/** A phone outline with a bar at the bottom, for the dock. */
val DockSymbol: ImageVector by lazy {
    symbol(
        "Dock",
        "M17,1H7C5.9,1 5,1.9 5,3v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3C19,1.9 18.1,1 17,1z" +
            "M17,21H7V3h10V21zM8.5,17h7v2h-7z",
    )
}

/** "folder" (outlined). */
val FolderSymbol: ImageVector by lazy {
    symbol(
        "Folder",
        "M9.17,6l2,2H20v10H4V6h5.17M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16" +
            "c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z",
    )
}

/** "apps": a grid of nine squares, for the app drawer. */
val DrawerSymbol: ImageVector by lazy {
    symbol(
        "Drawer",
        "M4,8h4V4H4v4zM10,20h4v-4h-4v4zM4,20h4v-4H4v4zM4,14h4v-4H4v4zM10,14h4v-4h-4v4z" +
            "M16,4v4h4V4h-4zM10,8h4V4h-4v4zM16,14h4v-4h-4v4zM16,20h4v-4h-4v4z",
    )
}

/** "replay": round arrow turning backwards, for resetting settings (like Smart Launcher). */
val ResetSymbol: ImageVector by lazy {
    symbol(
        "Reset",
        "M12,5V1L7,6l5,5V7c3.31,0 6,2.69 6,6s-2.69,6 -6,6s-6,-2.69 -6,-6H4c0,4.42 3.58,8 8,8s8,-3.58 8,-8S16.42,5 12,5z",
    )
}

/** Glass: a rounded pane with two bright streaks. */
val GlassSymbol: ImageVector by lazy {
    symbol(
        "Glass",
        "M6,3h12a3,3 0 0 1 3,3v12a3,3 0 0 1 -3,3H6a3,3 0 0 1 -3,-3V6a3,3 0 0 1 3,-3z" +
            "M6,5a1,1 0 0 0 -1,1v12a1,1 0 0 0 1,1h12a1,1 0 0 0 1,-1V6a1,1 0 0 0 -1,-1z" +
            "M7,12l5,-5h2l-7,7z" +
            "M7,17l10,-10v2l-8,8z",
    )
}

/** "cloud_upload" (outlined), for backing up the settings. */
val BackupSymbol: ImageVector by lazy {
    symbol(
        "Backup",
        "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13" +
            "c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM19,18H6c-2.21,0 -4,-1.79 -4,-4 0,-2.05 1.53,-3.76 3.56,-3.97" +
            "l1.07,-0.11 0.5,-0.95C8.08,7.14 9.94,6 12,6c2.62,0 4.88,1.86 5.39,4.43l0.3,1.5 1.53,0.11c1.56,0.1 2.78,1.41 2.78,2.96" +
            " 0,1.65 -1.35,3 -3,3zM8,13h2.55v3h2.9v-3H16l-4,-4z",
    )
}

/** "lock_open" (outlined), for "Entsperren". */
val LockOpenSymbol: ImageVector by lazy {
    symbol(
        "LockOpen",
        "M12,17c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6h1.9" +
            "c0,-1.71 1.39,-3.1 3.1,-3.1 1.71,0 3.1,1.39 3.1,3.1v2H6c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12" +
            "c1.1,0 2,-0.9 2,-2V10c0,-1.1 -0.9,-2 -2,-2zM18,20H6V10h12v10z",
    )
}

/** "smartphone" (outlined), for clearlauncher's own app icon. */
val PhoneSymbol: ImageVector by lazy {
    symbol(
        "Phone",
        "M17,1.01L7,1C5.9,1 5,1.9 5,3v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3c0,-1.1 -0.9,-1.99 -2,-1.99zM17,19H7V5h10v14z",
    )
}

/** "content_copy" (outlined). */
val CopySymbol: ImageVector by lazy {
    symbol(
        "Copy",
        "M16,1H4c-1.1,0 -2,0.9 -2,2v14h2V3h12V1zM19,5H8c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2V7" +
            "c0,-1.1 -0.9,-2 -2,-2zM19,21H8V7h11v14z",
    )
}

/** "chat_bubble_outline". */
val MessageSymbol: ImageVector by lazy {
    symbol("Message", "M20,2H4c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM20,16H6l-2,2V4h16v12z")
}

/** "text_fields": a large and a small T. */
val FontSymbol: ImageVector by lazy { symbol("Font", "M2.5,4v3h5v12h3V7h5V4H2.5zM21.5,9h-9v3h3v7h3v-7h3V9z") }

/** "bolt": charging. */
val BoltSymbol: ImageVector by lazy {
    symbol("Bolt", "M11,21h-1l1,-7H7.5c-0.58,0 -0.57,-0.32 -0.38,-0.66c0.19,-0.34 0.05,-0.08 0.07,-0.12C8.48,10.94 10.42,7.54 13,3h1l-1,7h3.5c0.49,0 0.56,0.33 0.47,0.51l-0.07,0.15C12.96,17.55 11,21 11,21z")
}

/** "battery_full" upright, outlined, for the widget list. */
val BatterySymbol: ImageVector by lazy {
    symbol("Battery", "M15.67,4H14V2h-4v2H8.33C7.6,4 7,4.6 7,5.33v15.33C7,21.4 7.6,22 8.33,22h7.33c0.74,0 1.34,-0.6 1.34,-1.33V5.33C17,4.6 16.4,4 15.67,4zM15,20H9V6h6V20zM10,11h4v8h-4V11z")
}

/** "music_note". */
val MusicSymbol: ImageVector by lazy {
    symbol("Music", "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55c-2.21,0 -4,1.79 -4,4s1.79,4 4,4s4,-1.79 4,-4V7h4V3H12z")
}

/** "play_arrow". */
val PlaySymbol: ImageVector by lazy { symbol("Play", "M8,5v14l11,-7z") }

/** "pause". */
val PauseSymbol: ImageVector by lazy { symbol("Pause", "M6,19h4V5H6V19zM14,5v14h4V5H14z") }

/** "skip_previous". */
val PreviousSymbol: ImageVector by lazy { symbol("Previous", "M6,6h2v12H6V6zM9.5,12l8.5,6V6L9.5,12z") }

/** "skip_next". */
val NextSymbol: ImageVector by lazy { symbol("Next", "M6,18l8.5,-6L6,6V18zM16,6v12h2V6H16z") }

/** "widgets" (outlined): three squares and a tilted one. */
val WidgetsSymbol: ImageVector by lazy {
    symbol(
        "Widgets",
        "M16.66,4.52l2.83,2.83l-2.83,2.83l-2.83,-2.83L16.66,4.52M9,5v4H5V5H9M19,15v4h-4v-4H19M9,15v4H5v-4H9" +
            "M16.66,1.69L11,7.34L16.66,13l5.66,-5.66L16.66,1.69zM11,3H3v8h8V3zM21,13h-8v8h8V13zM11,13H3v8h8V13z",
    )
}
