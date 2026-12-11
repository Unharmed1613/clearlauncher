package eu.clearlauncher.app.data

import android.util.AtomicFile
import android.util.Log
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.widgetIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

/** Holds the homescreen layout and writes every change to layout.json. */
class LayoutStore(
    dir: File,
    private val scope: CoroutineScope,
    /** Called with the ids of widgets that are no longer part of the layout. */
    private val onWidgetsRemoved: (Set<Int>) -> Unit,
) {
    private val file = AtomicFile(File(dir, "layout.json"))
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val writeLock = Mutex()

    private val _layout = MutableStateFlow(load())
    val layout: StateFlow<Layout> = _layout

    private fun load(): Layout = try {
        if (file.baseFile.exists()) json.decodeFromString(Layout.serializer(), file.readFully().decodeToString()) else Layout()
    } catch (e: Exception) {
        Log.e(TAG, "Layout unreadable, starting empty", e)
        Layout()
    }

    /** Applies [transform]; a null result leaves the layout unchanged. Returns true if it changed. */
    fun update(transform: (Layout) -> Layout?): Boolean {
        val old = _layout.value
        val new = transform(old) ?: return false
        if (new == old) return false
        _layout.value = new
        val removed = old.widgetIds() - new.widgetIds()
        if (removed.isNotEmpty()) onWidgetsRemoved(removed)
        save(new)
        return true
    }

    private fun save(layout: Layout) {
        scope.launch(Dispatchers.IO) {
            writeLock.withLock {
                if (_layout.value != layout) return@withLock // a newer save follows
                val stream = file.startWrite()
                try {
                    stream.write(json.encodeToString(Layout.serializer(), layout).encodeToByteArray())
                    file.finishWrite(stream)
                } catch (e: Exception) {
                    file.failWrite(stream)
                    Log.e(TAG, "Saving layout failed", e)
                }
            }
        }
    }

    companion object {
        private const val TAG = "LayoutStore"
    }
}
