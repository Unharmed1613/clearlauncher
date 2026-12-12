package eu.clearlauncher.app.data

import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads a value per key once and keeps it: callers asking while it loads wait for the same
 * load. After [invalidate] a load still running does not count; its callers load again.
 */
class LoadOnce<K : Any, V>(private val load: suspend (K) -> V) {
    private val entries = ConcurrentHashMap<K, CompletableDeferred<V>>()

    suspend fun get(key: K): V {
        while (true) {
            val entry = entries[key] ?: CompletableDeferred<V>().let { fresh ->
                val running = entries.putIfAbsent(key, fresh)
                if (running != null) return@let running
                try {
                    fresh.complete(load(key))
                } catch (e: Throwable) {
                    entries.remove(key, fresh)
                    fresh.completeExceptionally(e)
                    throw e
                }
                fresh
            }
            val value = entry.await()
            if (entries[key] === entry) return value
        }
    }

    fun isLoading(key: K): Boolean = entries[key]?.isActive == true

    fun invalidate(key: K) {
        entries.remove(key)
    }
}
