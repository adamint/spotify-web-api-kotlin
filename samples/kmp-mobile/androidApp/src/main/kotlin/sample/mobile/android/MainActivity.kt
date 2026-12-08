package sample.mobile.android

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import sample.mobile.PlaylistController

class MainActivity : Activity() {
    private val http = HttpClient(OkHttp) { expectSuccess = true }
    private val controller = PlaylistController(http)
    private lateinit var status: TextView
    private lateinit var tokenInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val padding = (20 * resources.displayMetrics.density).toInt()
        status = TextView(this).apply {
            text = "Client ID configured: ${BuildConfig.SPOTIFY_CLIENT_ID.isNotBlank()}"
        }
        tokenInput = EditText(this).apply {
            hint = "Paste a user access token"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val createButton = Button(this).apply {
            text = "Create private top-tracks playlist"
            setOnClickListener {
                status.text = "Creating playlist..."
                controller.createPlaylist(tokenInput.text.toString(), "My top tracks") { url, error ->
                    status.text = url ?: error ?: "Playlist creation failed"
                }
            }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(padding, padding, padding, padding)
            addView(status, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(tokenInput, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(createButton, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        setContentView(root)
        handleCallback(intent)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallback(intent)
    }

    private fun handleCallback(intent: android.content.Intent?) {
        intent?.data?.getQueryParameter("code")?.let {
            status.text = "Authorization callback received. Complete the PKCE token exchange for this code."
        }
        intent?.data?.getQueryParameter("error")?.let {
            status.text = "Spotify authorization failed: $it"
        }

        override fun onDestroy() {
            http.close()
            super.onDestroy()
        }
    }
}
