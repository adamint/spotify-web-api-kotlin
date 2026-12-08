import SwiftUI
import SpotifyMobile

struct ContentView: View {
    @State private var accessToken = ""
    @State private var message = "Paste a user access token to create a private playlist."
    private let controller = PlaylistControllerFactory.shared.create()

    var body: some View {
        VStack(spacing: 16) {
            Text("Top tracks playlist").font(.title)
            Text("Client ID configured: \(clientId.isEmpty ? "no" : "yes")")
            SecureField("User access token", text: $accessToken)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
            Button("Create private playlist") {
                message = "Creating playlist…"
                controller.createPlaylist(
                    accessToken: accessToken,
                    playlistName: "My top tracks"
                ) { url, error in
                    message = url ?? error ?? "Playlist creation failed"
                }

                private var clientId: String {
                    Bundle.main.object(forInfoDictionaryKey: "SpotifyClientId") as? String ?? ""
                }
            }
            Text(message).textSelection(.enabled)
        }
        .padding()
        .onOpenURL { url in
            let components = URLComponents(url: url, resolvingAgainstBaseURL: false)
            if let code = components?.queryItems?.first(where: { $0.name == "code" })?.value {
                message = "Authorization callback received. Complete the PKCE token exchange for code: \(code)"
            } else if let error = components?.queryItems?.first(where: { $0.name == "error" })?.value {
                message = "Spotify authorization failed: \(error)"
            }
        }
    }
}
