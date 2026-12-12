# spotify-web-api-kotlin Android target extended features

Please also read the Android section of the spotify-web-api-kotlin readme, as it contains details about how to support
non-debug/release release types.

spotify-web-api-kotlin provides Android PKCE authentication and a legacy wrapper for Spotify's `android-auth` library.
Spotify App Remote is a separate SDK and is not included.

## Table of Contents

* [Sample application](#sample-application)
* [Authentication](#authentication)
    + [Credential store](#spotify-credential-store)
    + [Authentication prerequisites](#authentication-prerequisites)
    + [PKCE auth (refreshable client authentication)](#pkce-auth)
    + [spotify-auth integration (implicit auth)](#implicit-auth)
    + [Using SpotifyApi in your application](#using-spotifyapi-in-your-application)
* [Spotify App Remote](#spotify-app-remote)
* [Broadcast Notifications](#broadcast-notifications)
    + [JVM, Android, JS, Native](#jvm-android-js)
    + [Android information](#android)

## Sample application

Start with the [Android PKCE sample](samples/README.md#android-pkce). The
[historical Android sample](https://github.com/adamint/Spotify-Api-Test-App) uses the 3.x library and older tooling.

## Authentication

spotify-web-api-kotlin comes with two built-in authorization schemes. The library includes a full implementation of the
PKCE authorization scheme, which allows you to refresh access tokens while the refresh token is valid*, as well as wrapping around
the `spotify-auth` to provide a simple way to perform implicit grant authorization (non-refreshable tokens).

\* Spotify refresh tokens can expire. Handle reauthorization when refresh fails.

Use PKCE for new Android applications. Spotify is deprecating the Implicit Grant, so the implicit wrapper below is
documented only for existing integrations that still need to migrate.

### Spotify Credential Store

By default, credentials are stored in the `SpotifyDefaultCredentialStore`, which under-the-hood creates and updates
an `EncryptedSharedPreferences` instance.

#### Creating an instance of the credential store

```kotlin
 val credentialStore by lazy {
    SpotifyDefaultCredentialStore(
        clientId = "YOUR_SPOTIFY_CLIENT_ID",
        redirectUri = "YOUR_SPOTIFY_REDIRECT_URI",
        applicationContext = YOUR_APPLICATION.context
    )
}
```

It is recommended to maintain only one instance of the credential store.

#### Setting credentials

You can set credentials in several different ways. The first two are recommended, for simplicity.

1. You can pass an instance of `SpotifyApi` using `SpotifyDefaultCredentialStore.setSpotifyApi(api: GenericSpotifyApi)`.
   This will directly set the `token` property.
2. You can set the `token` property using `SpotifyDefaultCredentialStore.token = YOUR_TOKEN`. This will set all three
   saved properties, mentioned below.
3. You can set the `spotifyTokenExpiresAt`, `spotifyAccessToken`, and `spotifyRefreshToken` properties. Please note that
   all of them are used to create a `Token`, so failing to update any single property may result in unintended
   consequences.

Example:

```kotlin
val credentialStore = (application as MyApplication).model.credentialStore
credentialStore.setSpotifyApi(spotifyApi)
```

#### Getting an instance of SpotifyApi from the credential store

Based on the type of authorization you used to authenticate the user, you will either call `getSpotifyImplicitGrantApi`
or `getSpotifyClientPkceApi`. Both methods allow you to optionally pass parameters to configure the returned
`SpotifyApi`.

#### Saving credentials somewhere other than the credential store (TBD)

Unfortunately, you are only able to store credentials in the credential store at this time if you decide to use the
authentication features of this library. PRs are welcome to address this limitation.

### Authentication prerequisites

1. You
   must [register your application](https://developer.spotify.com/documentation/general/guides/app-settings/#register-your-app)
   on Spotify. You must specify at least one application redirect uri (such as myapp://myauthcallback) - you will need
   this later.
2. Though this is not required, for security reasons you should follow the **Register Your App** part of the Spotify
   Android guide listed
   [here](https://developer.spotify.com/documentation/android/quick-start/) to generate a fingerprint for your app.

**Note**: Ensure that you are not using the same redirect uri for both PKCE/implicit authorization. If you need to use
both, please register two distinct redirect uris.

### PKCE Auth

PKCE authorization lets you obtain a refreshable Spotify token. This means that you do not need to keep prompting your
users to re-authenticate (or force them to wait a second for automatic login). Please read the "PKCE" section of
the [README](README.md) if you'd like to learn more.

The code exchange does not block the UI. It continues across rotation and calls `onSuccess` or `onFailure` once,
when the login activity is resumed. Dismissing login cancels the exchange. If Android kills the app during the
exchange, start a new login instead of retrying the same callback. If you override `state`, use a different
value for each login so only the matching callback can use its verifier.

#### 1. Create a class implementing AbstractSpotifyPkceLoginActivity

You first need to create a class that extends AbstractSpotifyPkceLoginActivity that will be used for the actual user
authorization.

Example:

```kotlin
internal var pkceClassBackTo: Class<out Activity>? = null

class SpotifyPkceLoginActivityImpl : AbstractSpotifyPkceLoginActivity() {
    override val clientId = BuildConfig.SPOTIFY_CLIENT_ID
    override val redirectUri = BuildConfig.SPOTIFY_REDIRECT_URI_PKCE
    override val scopes = SpotifyScope.values().toList()

    override fun onSuccess(api: SpotifyClientApi) {
        val model = (application as SpotifyPlaygroundApplication).model
        model.credentialStore.setSpotifyApi(api)
        val classBackTo = pkceClassBackTo ?: ActionHomeActivity::class.java
        pkceClassBackTo = null
        toast("Authentication via PKCE has completed. Launching ${classBackTo.simpleName}..")
        startActivity(Intent(this, classBackTo))
    }

    override fun onFailure(exception: Exception) {
        exception.printStackTrace()
        pkceClassBackTo = null
        toast("Auth failed: ${exception.message}")
    }
}
```

#### 2. Register the callback in your app manifest

Set the scheme and host in your app module's `build.gradle.kts`. Use a scheme unique to your app.

```kotlin
android {
    buildFeatures {
        buildConfig = true
    }
    defaultConfig {
        val scheme = "my-app-login"
        val host = "callback"
        manifestPlaceholders["spotifyPkceScheme"] = scheme
        manifestPlaceholders["spotifyPkceHost"] = host
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"your-client-id\"")
        buildConfigField("String", "SPOTIFY_REDIRECT_URI_PKCE", "\"$scheme://$host\"")
    }
}
```

Replace `your-client-id` with your app's client ID, and register the exact redirect URI in the
[Spotify Dashboard](https://developer.spotify.com/dashboard). This example uses `my-app-login://callback`.
Do not include a Spotify client secret in an Android app.

Add a direct `androidx.appcompat:appcompat` dependency, as in the
[sample build](samples/android-pkce/build.gradle.kts).

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
          xmlns:tools="http://schemas.android.com/tools">
    <application>
        <activity android:name="com.spotify.sdk.android.auth.browser.RedirectUriReceiverActivity"
                  tools:node="remove"/>
        <activity android:name=".SpotifyPkceLoginActivityImpl"
                  android:exported="true"
                  android:launchMode="singleTop"
                  android:theme="@style/Theme.AppCompat.Light.NoActionBar">
            <intent-filter>
                <action android:name="android.intent.action.VIEW"/>
                <category android:name="android.intent.category.DEFAULT"/>
                <category android:name="android.intent.category.BROWSABLE"/>
                <data android:scheme="${spotifyPkceScheme}" android:host="${spotifyPkceHost}"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
```

The browser opens this activity from outside your app, so it must be exported and use an AppCompat theme.
For PKCE-only apps, remove the legacy Spotify Auth receiver as shown above. Its manifest otherwise requires
`redirectSchemeName` and `redirectHostName` even when you never use legacy login. If your app also uses legacy login,
keep its receiver and set those two placeholders to its separate redirect scheme and host, not the PKCE values.

#### 3. Begin Spotify authorization flow with Activity.startSpotifyClientPkceLoginActivity
Now, you just need to begin the authorization flow by calling `Activity.startSpotifyClientPkceLoginActivity` in any 
activity in your application.

Example:
```kotlin
pkceClassBackTo = classBackTo // from the previous code sample, return to an activity after auth success
startSpotifyClientPkceLoginActivity(YOUR_CLASS_IMPLEMENTING_PKCE_LOGIN_ACTIVITY::class.java)
```

#### 4. Handle the authentication result

After Spotify redirects back to this activity, the library exchanges the authorization code for a token and calls
`onSuccess(api)` with a `SpotifyClientApi`. If authentication fails, it calls `onFailure(exception)`. Store or use the
API in `onSuccess`, as shown in the example above.

### Implicit auth
This legacy wrapper around the `spotify-auth` library returns a temporary, non-refreshable access token. Do not use
the Implicit Grant for new applications; migrate to PKCE.

#### 1. Create a class implementing AbstractSpotifyAppLoginActivity or AbstractSpotifyAppCompatImplicitLoginActivity.
You first need to create a class that extends `AbstractSpotifyAppLoginActivity` or `AbstractSpotifyAppCompatImplicitLoginActivity` 
that will be used for the actual user authorization. The only difference between these two classes is that 
`AbstractSpotifyAppLoginActivity` extends from `Activity`, while `AbstractSpotifyAppCompatImplicitLoginActivity` extends 
from `AppCompatActivity`.

Example:

```kotlin
class SpotifyImplicitLoginActivityImpl : AbstractSpotifyAppImplicitLoginActivity() {
    override val state: Int = 1337
    override val clientId: String = BuildConfig.SPOTIFY_CLIENT_ID
    override val redirectUri: String = BuildConfig.SPOTIFY_REDIRECT_URI_AUTH
    override val useDefaultRedirectHandler: Boolean = false
    override fun getRequestingScopes(): List<SpotifyScope> = SpotifyScope.values().toList()

    override fun onSuccess(spotifyApi: SpotifyImplicitGrantApi) {
        val model = (application as SpotifyPlaygroundApplication).model
        model.credentialStore.setSpotifyApi(spotifyApi)
        toast("Authentication via spotify-auth has completed. Launching TrackViewActivity..")
        startActivity(Intent(this, ActionHomeActivity::class.java))
    }

    override fun onFailure(errorMessage: String) {
        toast("Auth failed: $errorMessage")
    }
}
```

#### 2. Register the legacy redirect and activity

For `myapp-legacy://authcallback`, configure the placeholders in the app module:

```kotlin
android {
    defaultConfig {
        manifestPlaceholders["redirectSchemeName"] = "myapp-legacy"
        manifestPlaceholders["redirectHostName"] = "authcallback"
    }
}
```

Use the same URI in your legacy login activity and in the Spotify Dashboard. Keep the receiver contributed by
Spotify Auth, and declare your own activity for the app to launch:

```xml
<application>
    ...
    <activity android:name=".SpotifyImplicitLoginActivityImpl"
              android:exported="false"/>
</application>
```

#### 3. Begin Spotify authorization flow with Activity.startSpotifyImplicitLoginActivity
Now, you just need to begin the authorization flow by calling `Activity.startSpotifyImplicitLoginActivity(spotifyLoginImplementationClass: Class<T>)` in any
activity in your application.

Example:
```kotlin
SpotifyDefaultCredentialStore.activityBackOnImplicitAuth = classBackTo // use if you're using guardValidSpotifyImplicitApi, though this is not recommended
startSpotifyImplicitLoginActivity(SpotifyImplicitLoginActivityImpl::class.java)
```

#### 4. Handle the authentication result

After the user completes Spotify authorization, the library calls `onSuccess(spotifyApi)` with a
`SpotifyImplicitGrantApi`. If authentication fails, it calls `onFailure(errorMessage)`. Store or use the API in
`onSuccess`, as shown in the example above; implicit-grant tokens are temporary and cannot be refreshed.


### Using SpotifyApi in your application
Based on the type of authorization you used to authenticate the user, you will either call `SpotifyDefaultCredentialStore.getSpotifyImplicitGrantApi`
or `SpotifyDefaultCredentialStore.getSpotifyClientPkceApi`. Both methods allow you to optionally pass parameters to configure the returned
`SpotifyApi`.

You will want to write a guard to handle what happens when `SpotifyException.ReAuthenticationNeededException` is thrown. 

A basic guard is `Activity.guardValidImplicitSpotifyApi`, which will launch the provided 
activity after a user authenticates successfully, if the implicit token has expired.

A more complex guard can be found in the [sample application](https://github.com/Nielssg/Spotify-Api-Test-App/blob/main/app/src/main/java/com/adamratzman/spotifyandroidexample/auth/VerifyLoggedInUtils.kt).

## Spotify App Remote

For controlling playback through the installed Spotify app, use the separate
[Spotify App Remote SDK](https://developer.spotify.com/documentation/android/tutorials/getting-started).

## Broadcast Notifications
You can easily add support for handling Spotify app broadcast notifications by implementing 
the `AbstractSpotifyBroadcastReceiver` class and registering the receiver in a Fragment or 
Activity. 

Supported broadcast types: queue changes, playback state changes, and metadata changes.

Note that "Device Broadcast Status" must be enabled in the Spotify app and the active Spotify device must be the Android 
device that your app is on to receive notifications.

This library provides a `registerSpotifyBroadcastReceiver` method that you can use to 
easily register your created broadcast receiver.

An example implementation of `AbstractSpotifyBroadcastReceiver` and use of `registerSpotifyBroadcastReceiver` 
are provided below. Please see the sample app for a complete implementation.

```kotlin
class SpotifyBroadcastReceiver(val activity: ViewBroadcastsActivity) : AbstractSpotifyBroadcastReceiver() {
    override fun onMetadataChanged(data: SpotifyMetadataChangedData) {
        activity.broadcasts += data
        println("broadcast: ${data}")
    }

    override fun onPlaybackStateChanged(data: SpotifyPlaybackStateChangedData) {
        activity.broadcasts += data
        println("broadcast: $data")
    }

    override fun onQueueChanged(data: SpotifyQueueChangedData) {
        activity.broadcasts += data
        println("broadcast: $data")
    }
}

class ViewBroadcastsActivity : BaseActivity() {
    lateinit var spotifyBroadcastReceiver: SpotifyBroadcastReceiver
    val broadcasts: MutableList<SpotifyBroadcastEventData> = mutableStateListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        spotifyBroadcastReceiver = SpotifyBroadcastReceiver(this)

        ...

        registerSpotifyBroadcastReceiver(spotifyBroadcastReceiver, *SpotifyBroadcastType.values())
    }
}

```

## Compatibility below Android API26

Older versions of Android do not include some of the required Java8 APIs. To target these older APIs, you must enable [Java8 API Desugaring](https://developer.android.com/studio/write/java8-support#library-desugaring) in your app.
