package eu.clearlauncher.app.update

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val HOUR = 3600_000L
private const val START = 1_800_000_000_000L

class UpdateCheckerTest {
    private class Memory : UpdateMemory {
        override var enabled = true
        override var lastCheck = 0L
        override var found: Release? = null
    }

    private val memory = Memory()
    private var now = START
    private var requests = 0
    private var answer: () -> String? = { file(2) }

    private fun file(code: Int, version: String = "0.2.0") =
        """{"version":"$version","versionCode":$code,"date":"2026-12-20","url":"https://clearlauncher.eu/#download","sha256":"ab"}"""

    private fun checker(installed: Int = 1) = UpdateChecker(installed, memory, { now }) {
        requests++
        answer()
    }

    @Test
    fun showsANewerVersion() = runBlocking {
        val checker = checker()
        assertNull(checker.available.value)
        checker.check()
        assertEquals(Release("0.2.0", 2), checker.available.value)
    }

    @Test
    fun staysQuietForTheSameOrAnOlderVersion() = runBlocking {
        for (code in listOf(1, 2)) {
            memory.lastCheck = 0
            answer = { file(code) }
            val checker = checker(installed = 2)
            checker.check()
            assertNull(checker.available.value)
        }
    }

    @Test
    fun asksAtMostOnceADay() = runBlocking {
        checker().check()
        now += 23 * HOUR
        checker().check()
        assertEquals(1, requests)
        now += HOUR
        checker().check()
        assertEquals(2, requests)
    }

    @Test
    fun asksAgainWhenTheClockWasSetBack() = runBlocking {
        checker().check()
        now -= 48 * HOUR
        checker().check()
        assertEquals(2, requests)
    }

    @Test
    fun remembersTheVersionBetweenChecks() = runBlocking {
        checker().check()
        assertEquals("0.2.0", checker().available.value?.version)
    }

    @Test
    fun hintIsGoneAfterUpdating() = runBlocking {
        checker().check()
        assertNull(checker(installed = 2).available.value)
    }

    @Test
    fun aWithdrawnVersionIsNoLongerShown() = runBlocking {
        val checker = checker()
        checker.check()
        now += 24 * HOUR
        answer = { file(1, "0.1.0") }
        checker.check()
        assertNull(checker.available.value)
    }

    @Test
    fun switchedOffItNeitherAsksNorShows() = runBlocking {
        val checker = checker()
        checker.check()
        checker.setEnabled(false)
        assertFalse(checker.enabled.value)
        assertNull(checker.available.value)
        now += 48 * HOUR
        checker.check()
        assertEquals(1, requests)
        assertFalse(checker().enabled.value)
        assertNull(checker().available.value)
    }

    @Test
    fun switchedOnAgainItShowsWhatItKnows() = runBlocking {
        val checker = checker()
        checker.check()
        checker.setEnabled(false)
        checker.setEnabled(true)
        assertEquals(2, checker.available.value?.versionCode)
    }

    @Test
    fun missingOrBrokenFilesKeepTheLastResult() = runBlocking {
        val checker = checker()
        checker.check()
        for (body in listOf(null, "", "<html>", "{}", file(0), file(3, "<b>9</b>"), file(3, "1".repeat(40)))) {
            now += 24 * HOUR
            answer = { body }
            checker.check()
            assertEquals(2, checker.available.value?.versionCode)
        }
    }

    @Test
    fun withoutInternetItTriesAgainNextTime() = runBlocking {
        answer = { throw UnknownHostException() }
        checker().check()
        answer = { file(2) }
        val checker = checker()
        checker.check()
        assertEquals(2, checker.available.value?.versionCode)
    }

    @Test
    fun aRequestThatMayHaveReachedTheServerCounts() = runBlocking {
        answer = { throw SocketTimeoutException() }
        checker().check()
        answer = { throw IOException() }
        checker().check()
        assertEquals(1, requests)
    }

    @Test
    fun fetchesTheFileWithoutPersonalData() = runBlocking {
        val headers = mutableListOf<Pair<String, String>>()
        var body = file(2)
        var code = 200
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/version.json") { exchange ->
            headers.clear()
            exchange.requestHeaders.forEach { (name, values) -> values.forEach { headers += name.lowercase() to it } }
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            runCatching { exchange.responseBody.use { it.write(bytes) } }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/version.json"
            assertEquals(file(2), fetchRelease(OkHttpClient(), url))
            assertEquals(setOf("accept-encoding", "connection", "host", "user-agent"), headers.map { it.first }.toSet())
            assertEquals("clearlauncher", headers.first { it.first == "user-agent" }.second)
            code = 404
            assertNull(fetchRelease(OkHttpClient(), url))
            code = 200
            body = "x".repeat(100_000)
            assertTrue((fetchRelease(OkHttpClient(), url)?.length ?: 0) <= 10_000)
        } finally {
            server.stop(0)
        }
    }
}
