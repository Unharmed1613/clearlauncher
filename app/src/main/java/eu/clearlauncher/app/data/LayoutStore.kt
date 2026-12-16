package eu.clearlauncher.app.data

import android.util.AtomicFile
import android.util.Log
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.UndoKind
import eu.clearlauncher.app.model.UndoOffer
import eu.clearlauncher.app.model.UndoableLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    /** Called with the ids of widgets that are no longer part of the layout (held ones once the undo offer ends). */
    onWidgetsRemoved: (Set<Int>) -> Unit,
) {
    private val file = AtomicFile(File(dir, "layout.json"))
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val writeLock = Mutex()

    private val memory = UndoableLayout(load(), onWidgetsRemoved)
    val layout: StateFlow<Layout> = memory.layout

    /** The last removing or hiding step, while it can still be taken back. */
    val undo: StateFlow<UndoOffer?> = memory.undo

    private fun load(): Layout = try {
        if (file.baseFile.exists()) json.decodeFromString(Layout.serializer(), file.readFully().decodeToString()) else Layout()
    } catch (e: Exception) {
        Log.e(TAG, "Layout unreadable, starting empty", e)
        Layout()
    }

    /** Applies [transform]; a null result leaves the layout unchanged. Returns true if it changed. */
    fun update(transform: (Layout) -> Layout?): Boolean =
        memory.update(transform).also { if (it) save(layout.value) }

    /** Drops an uninstalled package everywhere and ends the undo offer. */
    fun removePackage(packageName: String, userSerial: Long): Boolean =
        memory.removePackage(packageName, userSerial).also { if (it) save(layout.value) }

    /**
     * Like [update], but offers to take the step back. Widgets it removes stay allocated until the
     * offer ends; if Android ends the app before, the cleanup at start releases them.
     */
    fun updateUndoable(kind: UndoKind, name: String?, page: Int? = null, transform: (Layout) -> Layout?): Boolean =
        memory.updateUndoable(kind, name, page, transform).also { if (it) save(layout.value) }

    /** Takes the last step back if nothing has changed since; returns the offer (null if there was none). */
    fun undo(): UndoOffer? {
        val old = layout.value
        return memory.undo().also { if (layout.value != old) save(layout.value) }
    }

    fun dismissUndo() = memory.dismissUndo()

    private fun save(layout: Layout) {
        scope.launch(Dispatchers.IO) {
            writeLock.withLock {
                if (this@LayoutStore.layout.value != layout) return@withLock // a newer save follows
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
