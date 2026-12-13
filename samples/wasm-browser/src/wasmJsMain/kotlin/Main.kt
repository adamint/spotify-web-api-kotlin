// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

import com.adamratzman.spotify.getSpotifyPkceCodeChallenge
import kotlinx.coroutines.MainScope

fun main() {
    check(
        getSpotifyPkceCodeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk") ==
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
    ) { "PKCE challenge did not match the RFC 7636 test vector" }
    BrowserLogin(WasmLoginBrowser, MainScope()).start()
}

@JsFun("() => location.origin")
private external fun browserOrigin(): String

@JsFun("() => location.pathname === '/callback'")
private external fun onCallbackPath(): Boolean

@JsFun(
    "(name) => { const values = new URLSearchParams(location.search).getAll(name); return values.length > 1 ? '' : (values[0] ?? null); }",
)
private external fun queryParam(name: String): String?

@JsFun("(key) => sessionStorage.getItem(key)")
private external fun readSession(key: String): String?

@JsFun("(key, value) => value == null ? sessionStorage.removeItem(key) : sessionStorage.setItem(key, value)")
private external fun storeSession(
    key: String,
    value: String?,
)

@JsFun("() => Array.from(crypto.getRandomValues(new Uint8Array(32)), b => b.toString(16).padStart(2, '0')).join('')")
private external fun randomHexString(): String

@JsFun("(url) => location.assign(url)")
private external fun navigateTo(url: String)

@JsFun("() => history.replaceState(null, '', '/')")
private external fun replaceCallbackUrl()

@JsFun("(html) => document.body.insertAdjacentHTML('beforeend', html)")
private external fun mountDashboard(html: String)

@JsFun("(id, action) => { document.getElementById(id).onclick = action; }")
private external fun onElementClick(
    id: String,
    action: () -> Unit,
)

@JsFun("(id) => document.getElementById(id).value")
private external fun inputValue(id: String): String

@JsFun("(id, text) => { document.getElementById(id).textContent = text; }")
private external fun setText(
    id: String,
    text: String,
)

@JsFun("(id, visible) => { document.getElementById(id).hidden = !visible; }")
private external fun setVisible(
    id: String,
    visible: Boolean,
)

@JsFun("(id, disabled) => { document.getElementById(id).disabled = disabled; }")
private external fun setDisabled(
    id: String,
    disabled: Boolean,
)

@JsFun("(id, text) => { const li = document.createElement('li'); li.textContent = text; document.getElementById(id).append(li); }")
private external fun appendListItem(
    id: String,
    text: String,
)

@JsFun(
    "(id, url) => { const element = document.getElementById(id); if (url == null) element.removeAttribute('src'); else element.src = url; element.hidden = url == null; }",
)
private external fun setImage(
    id: String,
    url: String?,
)

private object WasmLoginBrowser : LoginBrowser {
    override val origin get() = browserOrigin()
    override val isCallback get() = onCallbackPath()

    override fun query(name: String) = queryParam(name)

    override fun read(key: String) = readSession(key)

    override fun store(
        key: String,
        value: String?,
    ) = storeSession(key, value)

    override fun randomHex() = randomHexString()

    override fun navigate(url: String) = navigateTo(url)

    override fun clearCallbackUrl() = replaceCallbackUrl()

    override fun mount(html: String) = mountDashboard(html)

    override fun onClick(
        id: String,
        action: () -> Unit,
    ) = onElementClick(id, action)

    override fun input(id: String) = inputValue(id)

    override fun text(
        id: String,
        message: String,
    ) = setText(id, message)

    override fun visible(
        id: String,
        visible: Boolean,
    ) = setVisible(id, visible)

    override fun disabled(
        id: String,
        disabled: Boolean,
    ) = setDisabled(id, disabled)

    override fun appendItem(
        id: String,
        text: String,
    ) = appendListItem(id, text)

    override fun image(
        id: String,
        url: String?,
    ) = setImage(id, url)
}
