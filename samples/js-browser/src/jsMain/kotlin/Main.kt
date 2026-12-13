// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import kotlinx.coroutines.MainScope

fun main() {
    BrowserLogin(JsLoginBrowser, MainScope()).start()
}
