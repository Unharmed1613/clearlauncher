package eu.clearlauncher.app.agenda

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The task ticked off last, as long as that can be taken back. Not a data class: each tick is an offer of its own. */
class CheckedOffTask(val ref: TaskRef, val title: String)

/**
 * Ticks tasks off and takes the last tick back. [complete] and [reopen] ask the app the task is
 * from and say whether it did it; [onDone] follows each of them.
 */
class TaskCheckOffs(
    private val scope: CoroutineScope,
    private val canReopen: (TaskRef) -> Boolean,
    private val complete: suspend (TaskRef) -> Boolean,
    private val reopen: suspend (TaskRef) -> Boolean,
    private val onDone: () -> Unit,
) {
    private val _offer = MutableStateFlow<CheckedOffTask?>(null)
    val offer: StateFlow<CheckedOffTask?> = _offer.asStateFlow()

    /** Whether the check-off that [offer] is about went through. */
    private var completed: Deferred<Boolean>? = null

    /** The offer is there at once and goes again if the check-off is refused. */
    fun checkOff(ref: TaskRef, title: String) {
        val task = CheckedOffTask(ref, title).takeIf { canReopen(ref) }
        _offer.value = task
        completed = scope.async {
            val ok = complete(ref)
            if (!ok && task != null) _offer.compareAndSet(task, null)
            onDone()
            ok
        }
    }

    /** Waits for a check-off that is still on its way, so that the two cannot overtake each other. */
    fun undo() {
        val task = _offer.value ?: return
        val done = completed
        _offer.value = null
        scope.launch {
            if (done?.await() == true) reopen(task.ref)
            onDone()
        }
    }

    fun dismiss() {
        _offer.value = null
    }
}
