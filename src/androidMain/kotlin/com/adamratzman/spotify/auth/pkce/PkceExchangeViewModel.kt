// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.auth.pkce

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adamratzman.spotify.SpotifyClientApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class PkceExchangeViewModel : ViewModel() {
    sealed interface State {
        data object Idle : State

        data object Running : State

        data class Finished(
            val result: Result<SpotifyClientApi>,
        ) : State

        data object Delivered : State
    }

    private val mutableState = MutableStateFlow<State>(State.Idle)
    val state = mutableState.asStateFlow()

    fun start(exchange: suspend () -> SpotifyClientApi) {
        if (state.value != State.Idle) return
        mutableState.value = State.Running
        viewModelScope.launch {
            val result =
                try {
                    Result.success(exchange())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    Result.failure(exception)
                }
            ensureActive()
            mutableState.value = State.Finished(result)
        }
    }

    fun takeResult(): Result<SpotifyClientApi>? {
        val finished = state.value as? State.Finished ?: return null
        mutableState.value = State.Delivered
        return finished.result
    }
}
