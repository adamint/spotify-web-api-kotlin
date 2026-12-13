// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.samples.pkce

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.adamratzman.spotify.SpotifyClientApi
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.auth.getDefaultCredentialStore
import com.adamratzman.spotify.auth.pkce.AbstractSpotifyPkceLoginActivity
import com.adamratzman.spotify.auth.pkce.startSpotifyClientPkceLoginActivity
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class MainActivity : AppCompatActivity() {
    private val offline = BuildConfig.DEBUG && BuildConfig.SPOTIFY_CLIENT_ID.isEmpty()
    private val store by lazy {
        application.getDefaultCredentialStore(BuildConfig.SPOTIFY_CLIENT_ID, BuildConfig.SPOTIFY_REDIRECT_URI_PKCE)
    }
    private lateinit var result: TextView
    private lateinit var signOut: Button
    private var profileJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        result = TextView(this)
        signOut =
            Button(this).apply {
                text = "Sign out"
                isEnabled = false
                setOnClickListener {
                    profileJob?.cancel()
                    store.spotifyToken = null
                    isEnabled = false
                    result.text = "Signed out on this device."
                }
            }
        setContentView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(
                    Button(context).apply {
                        text = if (offline) "Load offline profile" else "Sign in with Spotify"
                        isEnabled = offline || BuildConfig.SPOTIFY_CLIENT_ID.isNotEmpty()
                        setOnClickListener {
                            if (offline) {
                                loadProfile()
                            } else {
                                startSpotifyClientPkceLoginActivity(CallbackActivity::class.java)
                            }
                        }
                    },
                )
                addView(signOut)
                addView(result)
                ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                    val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                    insets
                }
            },
        )
        result.text =
            when {
                offline -> "Uses a local HTTP fixture, not a Spotify account."
                BuildConfig.SPOTIFY_CLIENT_ID.isEmpty() -> "Set spotifySampleClientId to sign in."
                else -> "Sign in to load your Spotify profile."
            }
    }

    override fun onResume() {
        super.onResume()
        if (BuildConfig.SPOTIFY_CLIENT_ID.isNotEmpty() &&
            (store.spotifyToken != null || store.spotifyRefreshToken != null)
        ) {
            signOut.isEnabled = true
            loadProfile()
        }
    }

    private fun loadProfile() {
        profileJob?.cancel()
        result.text = "Loading profile..."
        profileJob =
            lifecycleScope.launch {
                try {
                    val profile =
                        withTimeout(15_000) {
                            val api =
                                if (offline) {
                                    spotifyClientApi {
                                        authorization { token = Token("offline-sample-token", "Bearer", 3600) }
                                        options {
                                            proxyBaseUrl = "http://127.0.0.1:8765/v1"
                                            automaticRefresh = false
                                        }
                                    }.build()
                                } else {
                                    checkNotNull(store.getSpotifyClientPkceApi()) { "Sign in again." }
                                }
                            api.users.getClientProfile()
                        }
                    result.text = "Signed in as ${profile.displayName ?: profile.id}"
                    if (offline) Log.i("SpotifyPkceSample", result.text.toString())
                } catch (exception: TimeoutCancellationException) {
                    result.text = "Could not load profile: request timed out."
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    result.text = "Could not load profile. Try again."
                    Log.w("SpotifyPkceSample", "Profile request failed: ${exception::class.simpleName}")
                }
            }
    }
}

class CallbackActivity : AbstractSpotifyPkceLoginActivity() {
    override val clientId = BuildConfig.SPOTIFY_CLIENT_ID
    override val redirectUri = BuildConfig.SPOTIFY_REDIRECT_URI_PKCE
    override val scopes = listOf(SpotifyScope.UserReadPrivate)

    override fun onSuccess(api: SpotifyClientApi) = showResult("Spotify sign-in completed")

    override fun onFailure(exception: Exception) = showResult("Spotify sign-in did not complete")

    private fun showResult(message: String) {
        Log.i("SpotifyPkceSample", message)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
