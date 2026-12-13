import AuthenticationServices
import Combine
import Security
import SpotifySample
import UIKit

@MainActor
final class SpotifyLogin: NSObject, ObservableObject, ASWebAuthenticationPresentationContextProviding {
    @Published private(set) var isSignedIn = false
    @Published private(set) var isBusy = false
    @Published private(set) var expiry: Date?
    @Published private(set) var profile: SampleProfile?
    @Published var errorMessage: String?

    let isFixture = ProcessInfo.processInfo.arguments.contains("-spotify-fixture")
    private let clientId = (Bundle.main.object(forInfoDictionaryKey: "SpotifyClientID") as? String)?
        .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    private var didRestore = false
    private lazy var connection = SpotifySession(keychain: isFixture
        ? TokenKeychain(service: "spotify.sample.fixture.\(ProcessInfo.processInfo.environment["SPOTIFY_FIXTURE_SESSION"] ?? "manual")")
        : Self.liveKeychain(clientId: clientId)
    )
    private var session: ASWebAuthenticationSession?

    static func liveKeychain(clientId: String) -> TokenKeychain {
        TokenKeychain(service: "com.adamratzman.spotify.samples.swiftui.live.\(clientId)")
    }

    private var sdk: SpotifySampleClient {
        if isFixture {
            return SpotifySampleClient.companion.fixture(port: SampleFixture.port)
        }
        return SpotifySampleClient(clientId: clientId)
    }

    func restore() async {
        guard !didRestore, !isBusy else { return }
        didRestore = true
        guard isFixture || !clientId.isEmpty else { return }
        isBusy = true
        defer { finish() }
        do {
            try await connection.restore(with: sdk)
            if connection.isSignedIn {
                profile = try await connection.perform { try await $0.profile() }
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func signIn() {
        guard !isBusy else { return }
        if isFixture {
            isBusy = true
            let grant = ProcessInfo.processInfo.environment["SPOTIFY_FIXTURE_GRANT"] ?? "fixture-normal"
            Task {
                await completeSignIn {
                    try await self.sdk.restore(token: SpotifySampleClient.companion.fixtureToken(grant: grant))
                }
            }
            return
        }
        guard !clientId.isEmpty else {
            errorMessage = "Set SPOTIFY_CLIENT_ID in Local.xcconfig and rebuild the app."
            return
        }

        let client = sdk
        guard let verifier = Self.randomURLToken(), let state = Self.randomURLToken(),
              let urlString = try? client.authorizationUrl(verifier: verifier, state: state),
              let url = URL(string: urlString) else {
            errorMessage = "Couldn't start Spotify sign-in."
            return
        }

        isBusy = true
        let session = ASWebAuthenticationSession(
            url: url, callbackURLScheme: "spotify-api-kotlin-sample"
        ) { [weak self] callbackURL, error in
            Task { @MainActor in
                guard let self else { return }
                self.session = nil
                if let callbackURL {
                    await self.completeSignIn {
                        let code = try client.authorizationCode(
                            callbackUrl: callbackURL.absoluteString, expectedState: state
                        )
                        return try await client.signIn(authorizationCode: code, verifier: verifier)
                    }
                } else if (error as? ASWebAuthenticationSessionError)?.code == .canceledLogin {
                    self.errorMessage = "Spotify sign-in was canceled."
                    self.finish()
                } else {
                    self.errorMessage = "The sign-in browser didn't return a Spotify callback."
                    self.finish()
                }
            }
        }
        session.presentationContextProvider = self
        session.prefersEphemeralWebBrowserSession = true
        self.session = session
        if !session.start() {
            self.session = nil
            errorMessage = "Couldn't open the Spotify sign-in browser."
            finish()
        }
    }

    private func completeSignIn(_ open: () async throws -> SampleSession) async {
        defer { finish() }
        do {
            try connection.open(await open())
            profile = try await connection.perform { try await $0.profile() }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func run<T>(_ operation: (SampleSession) async throws -> T) async -> T? {
        guard !isBusy, isSignedIn else { return nil }
        isBusy = true
        defer { finish() }
        do {
            return try await connection.perform(operation)
        } catch {
            errorMessage = error.localizedDescription
            return nil
        }
    }

    func loadProfile() async {
        if let result = await run({ try await $0.profile() }) { profile = result }
    }

    func signOut() {
        guard !isBusy else { return }
        do {
            try connection.signOut()
        } catch {
            errorMessage = error.localizedDescription
        }
        finish()
    }

    private func finish() {
        isSignedIn = connection.isSignedIn
        if !isSignedIn { profile = nil }
        expiry = connection.token?.expiry
        isBusy = false
    }

    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive && $0.keyWindow != nil }?
            .keyWindow ?? ASPresentationAnchor()
    }

    private static func randomURLToken() -> String? {
        var bytes = [UInt8](repeating: 0, count: 32)
        guard SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes) == errSecSuccess else { return nil }
        return Data(bytes).base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
}
