package eu.clearlauncher.app.music

import kotlinx.serialization.json.Json
import java.io.File

/** Keeps the last song and its picture on the phone, so the widget is not empty after a restart. */
class LastSongStore(private val dir: File) {
    private val songFile = File(dir, "last.json")
    private val coverFile = File(dir, "cover.jpg")

    fun load(): LastSong? = runCatching { Json.decodeFromString(LastSong.serializer(), songFile.readText()) }.getOrNull()

    fun save(song: LastSong, cover: ByteArray?) {
        dir.mkdirs()
        // The old picture goes first: a crash in between must not leave it with the new song.
        coverFile.delete()
        songFile.writeText(Json.encodeToString(LastSong.serializer(), song))
        if (cover != null) coverFile.writeBytes(cover)
    }

    fun cover(): File? = coverFile.takeIf { it.isFile }

    fun clear() {
        songFile.delete()
        coverFile.delete()
    }
}
