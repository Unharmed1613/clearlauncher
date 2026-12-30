package eu.clearlauncher.app.agenda

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Test

class TaskCheckOffsTest {
    private val bin = CleartasksRef("eu.cleartasks.app.tasks", 7, 0)
    private val call = GoogleTaskRef("list", "call", null)
    private val steps = mutableListOf<String>()
    private var answer = CompletableDeferred(true)
    private var reopens = true

    private val checkOffs = TaskCheckOffs(
        CoroutineScope(Dispatchers.Unconfined),
        canReopen = { reopens },
        complete = { answer.await().also { ok -> steps += "complete $ok" } },
        reopen = { steps += "reopen"; true },
        onDone = { steps += "reload" },
    )

    @Test
    fun aCheckOffCanBeTakenBackOnce() {
        checkOffs.checkOff(bin, "Bin")
        assertEquals("Bin", checkOffs.offer.value?.title)
        checkOffs.undo()
        checkOffs.undo()
        assertNull(checkOffs.offer.value)
        assertEquals(listOf("complete true", "reload", "reopen", "reload"), steps)
    }

    @Test
    fun undoWaitsForTheCheckOff() {
        answer = CompletableDeferred()
        checkOffs.checkOff(call, "Call")
        assertEquals("Call", checkOffs.offer.value?.title)
        checkOffs.undo()
        assertEquals(emptyList<String>(), steps)
        answer.complete(true)
        assertEquals(listOf("complete true", "reopen", "reload"), steps.filterIndexed { i, s -> s != "reload" || i == steps.lastIndex })
    }

    @Test
    fun aRefusedCheckOffOffersNothing() {
        answer = CompletableDeferred()
        checkOffs.checkOff(bin, "Bin")
        answer.complete(false)
        assertNull(checkOffs.offer.value)
        checkOffs.undo()
        assertEquals(listOf("complete false", "reload"), steps)
    }

    @Test
    fun aRefusalLeavesTheOfferOfTheNextTask() {
        val first = CompletableDeferred<Boolean>()
        answer = first
        checkOffs.checkOff(bin, "Bin")
        answer = CompletableDeferred(true)
        checkOffs.checkOff(call, "Call")
        first.complete(false)
        assertEquals("Call", checkOffs.offer.value?.title)
    }

    @Test
    fun nothingIsOfferedForAnAppThatCannotReopen() {
        reopens = false
        checkOffs.checkOff(bin, "Bin")
        assertNull(checkOffs.offer.value)
        assertEquals(listOf("complete true", "reload"), steps)
    }

    @Test
    fun theSameTaskTickedAgainIsANewOffer() {
        checkOffs.checkOff(bin, "Bin")
        val first = checkOffs.offer.value
        checkOffs.checkOff(bin, "Bin")
        assertNotSame(first, checkOffs.offer.value)
    }
}
