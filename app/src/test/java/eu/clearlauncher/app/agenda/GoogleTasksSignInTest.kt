package eu.clearlauncher.app.agenda

import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleTasksSignInTest {
    /** Like Google Play services: keeps handing out [cached], even after access was removed in the Google account. */
    private class Google(var cached: String?, val allowed: Boolean) {
        fun authorize(answer: (Access<String>) -> Unit) {
            if (cached == null && allowed) cached = "fresh"
            answer(if (cached != null) Access(null, cached) else Access("dialog", null))
        }

        fun clearToken(token: String, done: () -> Unit) {
            if (token == cached) cached = null
            done()
        }
    }

    private fun signIn(google: Google): List<String> = buildList {
        signIn(google::authorize, google::clearToken, onAsk = { add("ask $it") }, onSignedIn = { add("signed in") })
    }

    @Test
    fun `access removed in the Google account asks again although a token is cached`() {
        assertEquals(listOf("ask dialog"), signIn(Google(cached = "old", allowed = false)))
    }

    @Test
    fun `access that still exists signs in without asking`() {
        assertEquals(listOf("signed in"), signIn(Google(cached = "old", allowed = true)))
    }

    @Test
    fun `first sign-in asks`() {
        assertEquals(listOf("ask dialog"), signIn(Google(cached = null, allowed = false)))
    }
}
