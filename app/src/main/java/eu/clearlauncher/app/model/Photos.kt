package eu.clearlauncher.app.model

/** Photos one photo widget can show in turn. */
const val MAX_PHOTOS = 10

/** Which of [count] photos to show: another one every day, and one further with every tap. */
fun photoIndex(count: Int, epochDay: Long, taps: Int): Int =
    if (count <= 1) 0 else Math.floorMod(epochDay + taps, count.toLong()).toInt()

/** Every photo file a widget of this layout shows. */
fun Layout.photoFiles(): Set<String> =
    items.filterIsInstance<BuiltinWidgetItem>().flatMap { it.photos }.toSet()

/** Replaces the photos of one widget, at most [MAX_PHOTOS]. */
fun Layout.setPhotos(itemId: Long, files: List<String>): Layout = copy(
    items = items.map { if (it.id == itemId && it is BuiltinWidgetItem) it.copy(photos = files.take(MAX_PHOTOS)) else it },
)

/** Drops photos whose file is missing; the widget stays and asks for new ones. */
fun Layout.keepPhotos(exists: (String) -> Boolean): Layout = copy(
    items = items.map { if (it is BuiltinWidgetItem) it.copy(photos = it.photos.filter(exists)) else it },
)

/** Files of [all] that nothing needs: not the layout, not an open "Rückgängig" offer, not a choice being saved ([pending]). */
fun unusedPhotos(all: Set<String>, layout: Layout, undo: UndoOffer?, pending: Set<String>): Set<String> =
    all - layout.photoFiles() - undo?.before?.photoFiles().orEmpty() - pending
