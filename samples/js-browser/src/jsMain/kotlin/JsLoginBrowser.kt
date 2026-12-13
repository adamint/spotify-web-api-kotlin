import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement

internal object JsLoginBrowser : LoginBrowser {
    override val origin get() = window.location.origin
    override val isCallback get() = window.location.pathname == "/callback"

    override fun query(name: String): String? {
        val values = js("new URLSearchParams(window.location.search)").getAll(name)
        return when (values.length as Int) {
            0 -> null
            1 -> values[0] as String
            else -> ""
        }
    }

    override fun read(key: String): String? = window.sessionStorage.getItem(key)
    override fun store(key: String, value: String?) {
        if (value == null) window.sessionStorage.removeItem(key) else window.sessionStorage.setItem(key, value)
    }

    override fun randomHex(): String =
        js("Array.from(crypto.getRandomValues(new Uint8Array(32)), b => b.toString(16).padStart(2, '0')).join('')") as String

    override fun navigate(url: String) = window.location.assign(url)
    override fun clearCallbackUrl() = window.history.replaceState(null, "", "/")

    private fun element(id: String) = document.getElementById(id) as HTMLElement

    override fun mount(html: String, signIn: () -> Unit, signOut: () -> Unit) {
        checkNotNull(document.body).insertAdjacentHTML("beforeend", html)
        element("spotify-sign-in").addEventListener("click", { signIn() })
        element("spotify-sign-out").addEventListener("click", { signOut() })
    }

    override fun render(message: String, canSignIn: Boolean, canSignOut: Boolean) {
        element("spotify-login-status").textContent = message
        element("spotify-sign-in").hidden = !canSignIn
        element("spotify-sign-out").hidden = !canSignOut
    }
}
