import Foundation
import SpotifySample
@testable import SpotifySampleApp
import XCTest

final class SpotifySampleClientTests: XCTestCase {
    private let client = SpotifySampleClient(clientId: "fixture-client")
    private let redirect = "spotify-api-kotlin-sample://callback"

    func testAuthorizationURLUsesSDKChallengeAndCallback() throws {
        let url = try client.authorizationUrl(
            verifier: "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk", state: "fixture-state"
        )
        let items = try XCTUnwrap(URLComponents(string: url)?.queryItems)
        func value(_ name: String) -> String? { items.first { $0.name == name }?.value }
        XCTAssertEqual(value("redirect_uri"), redirect)
        XCTAssertEqual(value("code_challenge"), "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
        XCTAssertEqual(value("code_challenge_method"), "S256")
        let scopes = value("scope")?.replacingOccurrences(of: "+", with: " ").split(separator: " ").map(String.init)
        XCTAssertEqual(Set(scopes ?? []), [
            "user-read-private", "user-library-read", "user-top-read", "playlist-read-private",
            "playlist-read-collaborative", "user-read-playback-state", "user-modify-playback-state"
        ])
        XCTAssertEqual(value("state"), "fixture-state")
    }

    func testCallbackFixtureDecodesCodeOnlyForMatchingState() throws {
        let callback = "\(redirect)?code=fixture%2Bcode%3D&state=fixture-state"
        XCTAssertEqual(
            try client.authorizationCode(callbackUrl: callback, expectedState: "fixture-state"), "fixture+code="
        )
        // Spotify's live redirect adds a trailing slash and extra parameters.
        XCTAssertEqual(
            try client.authorizationCode(
                callbackUrl: "\(redirect)/?code=live&state=fixture-state&ubi=extra", expectedState: "fixture-state"
            ),
            "live"
        )
        for invalidCallback in [
            "\(redirect)?code=fixture&state=other",
            "\(redirect)?code=fixture&state=fixture-state&state=fixture-state",
            "\(redirect)?code=one&code=two&state=fixture-state",
            "\(redirect)?error=access_denied&state=fixture-state",
            "\(redirect)/other?code=fixture&state=fixture-state",
            "other-scheme://callback?code=fixture&state=fixture-state"
        ] {
            XCTAssertThrowsError(
                try client.authorizationCode(callbackUrl: invalidCallback, expectedState: "fixture-state"),
                invalidCallback
            )
        }
    }

    @MainActor
    func testSavedTracksFollowSDKNextPage() async throws {
        let sdk = SpotifySampleClient.companion.fixture(port: SampleFixture.port)
        let token = SpotifySampleClient.companion.fixtureToken(grant: "fixture-normal")
        let session = try await sdk.restore(token: token)
        defer { session.close() }

        let first = try await session.savedTracks()
        XCTAssertEqual(first.tracks.map(\.title), ["Offline Saved Track"])
        XCTAssertTrue(first.hasNext)
        let next = try await session.nextSavedTracks(page: first)
        let second = try XCTUnwrap(next)
        XCTAssertEqual(second.tracks.map(\.title), ["Offline Second Saved Track"])
        XCTAssertFalse(second.hasNext)
    }

    @MainActor
    func testExpiredTokenRefreshPersistsNewTokenInKeychain() async throws {
        let keychain = TokenKeychain(service: "spotify.sample.test.\(UUID().uuidString)")
        defer { try? keychain.clear() }
        let sdk = SpotifySampleClient.companion.fixture(port: SampleFixture.port)
        let expired = SpotifySampleClient.companion.fixtureToken(grant: "fixture-normal")
        try keychain.write(StoredToken(expired))

        let connection = SpotifySession(keychain: keychain)
        try await connection.restore(with: sdk)
        let profile = try await connection.perform { try await $0.profile() }

        XCTAssertEqual(profile.displayName, "Offline Spotify Listener")
        let persisted = try XCTUnwrap(keychain.read())
        XCTAssertNotEqual(persisted.accessToken, expired.accessToken)
        XCTAssertGreaterThan(persisted.expiryMillis, Int64(Date().timeIntervalSince1970 * 1000))
        XCTAssertEqual(persisted.refreshToken, expired.refreshToken)
        XCTAssertEqual(persisted.scopes, expired.scopes)

        let restored = SpotifySession(keychain: keychain)
        try await restored.restore(with: sdk)
        XCTAssertEqual(restored.token, persisted)
    }

    @MainActor
    func testLiveKeychainDoesNotRestoreAnotherClientIDsSession() async throws {
        let first = SpotifyLogin.liveKeychain(clientId: "first-\(UUID())")
        let second = SpotifyLogin.liveKeychain(clientId: "second-\(UUID())")
        guard first.service != second.service else {
            XCTFail("Both client IDs use the same Keychain service")
            return
        }
        defer { try? first.clear() }
        let token = StoredToken(SpotifySampleClient.companion.fixtureToken(grant: "fixture-normal"))
        try first.write(token)

        let sdk = SpotifySampleClient.companion.fixture(port: SampleFixture.port)
        let restored = SpotifySession(keychain: first)
        try await restored.restore(with: sdk)
        XCTAssertEqual(restored.token, token)
        let other = SpotifySession(keychain: second)
        try await other.restore(with: sdk)
        XCTAssertFalse(other.isSignedIn)
    }

    @MainActor
    func testInvalidGrantClearsPersistedSession() async throws {
        let keychain = TokenKeychain(service: "spotify.sample.test.\(UUID().uuidString)")
        defer { try? keychain.clear() }
        let sdk = SpotifySampleClient.companion.fixture(port: SampleFixture.port)
        try keychain.write(StoredToken(SpotifySampleClient.companion.fixtureToken(grant: "fixture-revoked")))
        let connection = SpotifySession(keychain: keychain)
        try await connection.restore(with: sdk)
        do {
            _ = try await connection.perform { try await $0.profile() }
            XCTFail("Expected invalid_grant to end the session")
        } catch {
            XCTAssertEqual(error.localizedDescription, "Your Spotify session expired. Sign in again.")
        }
        XCTAssertFalse(connection.isSignedIn)
        XCTAssertNil(try keychain.read())
    }

    @MainActor
    func testPlayer404ExplainsHowToStartADevice() async throws {
        try await assertPlayerError(grant: "fixture-no-device", message:
            "No active Spotify device. Start Spotify on a device and try again.")
    }

    @MainActor
    func testPlayer403ExplainsPremiumRequirement() async throws {
        try await assertPlayerError(grant: "fixture-no-premium", message:
            "Playback control needs Spotify Premium and access to this device.")
    }

    @MainActor
    func testPlayerCommandsUpdatePlaybackAfterNoContentResponse() async throws {
        let sdk = SpotifySampleClient.companion.fixture(port: SampleFixture.port)
        let session = try await sdk.restore(token: SpotifySampleClient.companion.fixtureToken(grant: "fixture-player"))
        defer { session.close() }

        let paused = try await session.playerCommand(command: .pause)
        XCTAssertFalse(paused.isPlaying)
        let resumed = try await session.playerCommand(command: .play)
        XCTAssertTrue(resumed.isPlaying)
        let next = try await session.playerCommand(command: .next)
        XCTAssertEqual(next.title, "Offline Second Saved Track")
    }

    @MainActor
    func testNowPlayingShowsPodcastEpisodeTitle() async throws {
        let playback = try await nowPlaying(grant: "fixture-episode")
        XCTAssertEqual(playback.title, "Offline Podcast Episode")
        XCTAssertTrue(playback.isPlaying)
    }

    @MainActor
    func testNowPlayingShowsLocalTrackTitleAndFallback() async throws {
        let named = try await nowPlaying(grant: "fixture-local-track")
        XCTAssertEqual(named.title, "Offline Local Track")
        let untitled = try await nowPlaying(grant: "fixture-untitled-local")
        XCTAssertEqual(untitled.title, "Local track")
        let idle = try await nowPlaying(grant: "fixture-idle")
        XCTAssertEqual(idle.title, "Nothing playing")
        XCTAssertFalse(idle.isPlaying)
    }

    @MainActor
    private func nowPlaying(grant: String) async throws -> SamplePlayback {
        let sdk = SpotifySampleClient.companion.fixture(port: SampleFixture.port)
        let session = try await sdk.restore(token: SpotifySampleClient.companion.fixtureToken(grant: grant))
        defer { session.close() }
        return try await session.nowPlaying()
    }

    @MainActor
    private func assertPlayerError(grant: String, message: String) async throws {
        let sdk = SpotifySampleClient.companion.fixture(port: SampleFixture.port)
        let session = try await sdk.restore(token: SpotifySampleClient.companion.fixtureToken(grant: grant))
        defer { session.close() }
        do {
            _ = try await session.playerCommand(command: .play)
            XCTFail("Expected the player command to fail")
        } catch {
            XCTAssertEqual(error.localizedDescription, message)
            XCTAssertFalse(session.needsSignIn)
        }
    }
}
