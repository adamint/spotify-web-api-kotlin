package sample.mobile

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

fun createIosPlaylistController(): PlaylistController =
    PlaylistController(HttpClient(Darwin) { expectSuccess = true })

object PlaylistControllerFactory {
    fun create(): PlaylistController = createIosPlaylistController()
}
