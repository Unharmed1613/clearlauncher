package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotosTest {
    private fun Layout.photosOf(id: Long) = (item(id) as BuiltinWidgetItem).photos

    @Test
    fun anotherPhotoEachDayAndTap() {
        assertEquals(0, photoIndex(3, 9, 0))
        assertEquals(1, photoIndex(3, 10, 0))
        assertEquals(2, photoIndex(3, 10, 1))
        assertEquals(0, photoIndex(1, 12345, 7))
        assertEquals(0, photoIndex(0, 5, 0))
    }

    @Test
    fun everyDayShowsTheNextPhotoAndStartsOver() =
        assertEquals(listOf(0, 1, 2, 0, 1), (9L..13L).map { photoIndex(3, it, 0) })

    @Test
    fun photosHeldByUndoStay() {
        val (empty, id) = Layout().addBuiltinWidget(BuiltinKind.Photo, 2, 2, 0)
        val with = empty.setPhotos(id, listOf("a.jpg"))
        val without = with.removeItem(id)
        val offer = UndoOffer(UndoKind.Removed, null, with, without)
        val all = setOf("a.jpg", "new.jpg", "old.jpg")
        assertEquals(setOf("old.jpg"), unusedPhotos(all, without, offer, pending = setOf("new.jpg")))
        assertEquals(setOf("a.jpg", "old.jpg"), unusedPhotos(all, without, null, pending = setOf("new.jpg")))
    }

    @Test
    fun atMostTenPhotos() {
        val (empty, id) = Layout().addBuiltinWidget(BuiltinKind.Photo, 2, 2, 0)
        val names = (1..12).map { "$it.jpg" }
        assertEquals(names.take(10), empty.setPhotos(id, names).photosOf(id))
    }

    @Test
    fun missingPhotosAreDropped() {
        val (empty, id) = Layout().addBuiltinWidget(BuiltinKind.Photo, 2, 2, 0)
        val kept = empty.setPhotos(id, listOf("a.jpg", "b.jpg")).keepPhotos { it == "a.jpg" }
        assertEquals(listOf("a.jpg"), kept.photosOf(id))
        assertEquals(emptyList<String>(), kept.keepPhotos { false }.photosOf(id))
    }

    @Test
    fun photoSizes() {
        assertEquals(2 to 2, BuiltinKind.Photo.defaultSize())
        assertEquals(1 to 1, BuiltinKind.Photo.minSize())
    }
}
