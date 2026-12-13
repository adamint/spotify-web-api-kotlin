// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

class LoginCallbackTest {
    @Test
    fun acceptsCodeOnlyWithMatchingState() {
        assertEquals(LoginCallback.Code("returned+code"), parse("expected", "state" to "expected", "code" to "returned+code"))
    }

    @Test
    fun rejectsUnexpectedStateBeforeInterpretingCallback() {
        for ((stored, returned) in listOf("expected" to "WRONG", "expected" to "", "expected" to null, null to null)) {
            val params = mapOf("state" to returned, "error" to "access_denied")
            assertEquals(LoginCallback.StateMismatch, parseLoginCallback(stored, params::get))
        }
    }

    @Test
    fun distinguishesDenialFromMalformedCallback() {
        val denied = assertIs<LoginCallback.Error>(parse("expected", "state" to "expected", "error" to "access_denied"))
        assertContains(denied.message, "cancelled")
        val invalid =
            assertIs<LoginCallback.Error>(
                parse("expected", "state" to "expected", "code" to "code", "error" to "access_denied"),
            )
        assertContains(invalid.message, "invalid callback")
        assertContains(assertIs<LoginCallback.Error>(parse("expected", "state" to "expected")).message, "invalid callback")
    }

    private fun parse(
        state: String,
        vararg params: Pair<String, String>,
    ) = parseLoginCallback(state, mapOf(*params)::get)
}
