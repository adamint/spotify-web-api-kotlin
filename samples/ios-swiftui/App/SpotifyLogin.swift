import AuthenticationServices
import Combine
import Security
import SpotifySample
import UIKit

@MainActor
final class SpotifyLogin: NSObject, ObservableObject, ASWebAuthenticationPresentationContextProviding {
    @Published private(set) var library: SampleLibrary?
    @Published private(set) var isSigningIn = false
    @Published var errorMessage: String?

    private var session: ASWebAuthenticationSession?

    func signIn() {
        guard !isSigningIn else { return }
        let clientId = (Bundle.main.object(forInfoDictionaryKey: "SpotifyClientID") as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !clientId.isEmpty else {
            errorMessage = "Set SPOTIFY_CLIENT_ID in Local.xcconfig and rebuild the app."
            return
        }

        let client = SpotifySampleClient(clientId: clientId)
        guard let verifier = Self.randomURLToken(), let state = Self.randomURLToken(),
              let urlString = try? client.authorizationUrl(verifier: verifier, state: state),
              let url = URL(string: urlString) else {
            errorMessage = "Couldn't start Spotify sign-in."
            return
        }

        isSigningIn = true
        let session = ASWebAuthenticationSession(
            url: url, callbackURLScheme: "spotify-api-kotlin-sample"
        ) { [weak self] callbackURL, error in
            Task { @MainActor in
                guard let self else { return }
                defer {
                    self.session = nil
                    self.isSigningIn = false
                }

                if let callbackURL {
                    do {
                        let code = try client.authorizationCode(
                            callbackUrl: callbackURL.absoluteString, expectedState: state
                        )
                        self.library = try await client.loadLibrary(authorizationCode: code, verifier: verifier)
                    } catch {
                        self.errorMessage = error.localizedDescription
                    }
                } else if (error as? ASWebAuthenticationSessionError)?.code == .canceledLogin {
                    self.errorMessage = "Spotify sign-in was canceled."
                } else {
                    self.errorMessage = "The sign-in browser didn't return a Spotify callback."
                }
            }
        }
        session.presentationContextProvider = self
        session.prefersEphemeralWebBrowserSession = true
        self.session = session
        if !session.start() {
            self.session = nil
            isSigningIn = false
            errorMessage = "Couldn't open the Spotify sign-in browser."
        }
    }

    func signOut() {
        library = nil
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
