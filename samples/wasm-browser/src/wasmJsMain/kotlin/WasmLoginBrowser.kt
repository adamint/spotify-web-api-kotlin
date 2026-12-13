@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

@JsFun("() => location.origin")
private external fun browserOrigin(): String

@JsFun("() => location.pathname === '/callback'")
private external fun onCallbackPath(): Boolean

@JsFun("(name) => { const values = new URLSearchParams(location.search).getAll(name); return values.length > 1 ? '' : (values[0] ?? null); }")
private external fun queryParam(name: String): String?

@JsFun("(key) => sessionStorage.getItem(key)")
private external fun readSession(key: String): String?

@JsFun("(key, value) => value == null ? sessionStorage.removeItem(key) : sessionStorage.setItem(key, value)")
private external fun storeSession(key: String, value: String?)

@JsFun("() => Array.from(crypto.getRandomValues(new Uint8Array(32)), b => b.toString(16).padStart(2, '0')).join('')")
private external fun randomHexString(): String

@JsFun("(url) => location.assign(url)")
private external fun navigateTo(url: String)

@JsFun("() => history.replaceState(null, '', '/')")
private external fun replaceCallbackUrl()

@JsFun("""(html, signIn, signOut) => {
    document.body.insertAdjacentHTML('beforeend', html);
    document.getElementById('spotify-sign-in').addEventListener('click', signIn);
    document.getElementById('spotify-sign-out').addEventListener('click', signOut);
}""")
private external fun mountAccount(html: String, signIn: () -> Unit, signOut: () -> Unit)

@JsFun("""(message, canSignIn, canSignOut) => {
    document.getElementById('spotify-login-status').textContent = message;
    document.getElementById('spotify-sign-in').hidden = !canSignIn;
    document.getElementById('spotify-sign-out').hidden = !canSignOut;
}""")
private external fun renderAccount(message: String, canSignIn: Boolean, canSignOut: Boolean)

internal object WasmLoginBrowser : LoginBrowser {
    override val origin get() = browserOrigin()
    override val isCallback get() = onCallbackPath()
    override fun query(name: String) = queryParam(name)
    override fun read(key: String) = readSession(key)
    override fun store(key: String, value: String?) = storeSession(key, value)
    override fun randomHex() = randomHexString()
    override fun navigate(url: String) = navigateTo(url)
    override fun clearCallbackUrl() = replaceCallbackUrl()
    override fun mount(html: String, signIn: () -> Unit, signOut: () -> Unit) = mountAccount(html, signIn, signOut)
    override fun render(message: String, canSignIn: Boolean, canSignOut: Boolean) = renderAccount(message, canSignIn, canSignOut)
}
