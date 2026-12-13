// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLButtonElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLImageElement
import org.w3c.dom.HTMLInputElement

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

    override fun store(
        key: String,
        value: String?,
    ) {
        if (value == null) window.sessionStorage.removeItem(key) else window.sessionStorage.setItem(key, value)
    }

    override fun randomHex(): String =
        js("Array.from(crypto.getRandomValues(new Uint8Array(32)), b => b.toString(16).padStart(2, '0')).join('')") as String

    override fun navigate(url: String) = window.location.assign(url)

    override fun clearCallbackUrl() = window.history.replaceState(null, "", "/")

    private fun element(id: String) = document.getElementById(id) as HTMLElement

    override fun mount(html: String) {
        checkNotNull(document.body).insertAdjacentHTML("beforeend", html)
    }

    override fun onClick(
        id: String,
        action: () -> Unit,
    ) {
        element(id).onclick = { action() }
    }

    override fun input(id: String) = (element(id) as HTMLInputElement).value

    override fun text(
        id: String,
        message: String,
    ) {
        element(id).textContent = message
    }

    override fun visible(
        id: String,
        visible: Boolean,
    ) {
        element(id).hidden = !visible
    }

    override fun disabled(
        id: String,
        disabled: Boolean,
    ) {
        (element(id) as HTMLButtonElement).disabled = disabled
    }

    override fun appendItem(
        id: String,
        text: String,
    ) {
        element(id).appendChild(document.createElement("li").apply { textContent = text })
    }

    override fun image(
        id: String,
        url: String?,
    ) {
        val image = element(id) as HTMLImageElement
        if (url == null) image.removeAttribute("src") else image.src = url
        image.hidden = url == null
    }
}
