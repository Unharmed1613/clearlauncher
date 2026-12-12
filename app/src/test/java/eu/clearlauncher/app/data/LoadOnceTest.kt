package eu.clearlauncher.app.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class LoadOnceTest {
    @Test
    fun concurrentCallersShareOneLoad() = runBlocking {
        val loads = AtomicInteger()
        val gate = CompletableDeferred<Unit>()
        val cache = LoadOnce<String, Int> { loads.incrementAndGet(); gate.await(); 42 }
        val callers = List(50) { async(Dispatchers.Default) { cache.get("pack") } }
        gate.complete(Unit)
        assertEquals(List(50) { 42 }, callers.awaitAll())
        assertEquals(1, loads.get())
    }

    @Test
    fun invalidateDuringLoadDropsTheOldResult() = runBlocking {
        var version = 1
        val gate = CompletableDeferred<Unit>()
        val cache = LoadOnce<String, Int> { val v = version; if (v == 1) gate.await(); v }
        val first = async(Dispatchers.Default) { cache.get("pack") }
        while (version == 1 && !cache.isLoading("pack")) Thread.yield()
        version = 2
        cache.invalidate("pack")
        gate.complete(Unit)
        first.await()
        assertEquals(2, cache.get("pack"))
    }
}
