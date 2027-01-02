package eu.clearlauncher.app.model

/** Every file in [eu.clearlauncher.app.data.LookFiles] this layout needs, also an own font not chosen right now. */
fun Layout.lookFiles(): Set<String> = setOfNotNull(appearance.ownFont?.file)

/** Forgets an own font whose file is missing; if it was the chosen one, the system's font takes over. */
private fun Appearance.keepFontFile(exists: (String) -> Boolean): Appearance {
    val own = ownFont
    if (own != null && exists(own.file)) return this
    return copy(ownFont = null, font = if (font == AppFont.Own) AppFont.System else font)
}

/** Drops what refers to files that are not there, such as after an incomplete backup. */
fun Layout.keepLookFiles(exists: (String) -> Boolean): Layout = copy(appearance = appearance.keepFontFile(exists))

/** Files of [all] that nothing needs: not the layout, not an open "Rückgängig" offer, not one being saved ([pending]). */
fun unusedLookFiles(all: Set<String>, layout: Layout, undo: UndoOffer?, pending: Set<String>): Set<String> =
    all - layout.lookFiles() - undo?.before?.lookFiles().orEmpty() - pending
