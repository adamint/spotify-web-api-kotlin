import SwiftUI

@main
struct SpotifySampleApp: App {
    var body: some Scene {
        WindowGroup { LibraryView() }
    }
}

struct LibraryView: View {
    @StateObject private var login = SpotifyLogin()

    var body: some View {
        NavigationStack {
            if let library = login.library {
                List {
                    Section("Signed in as \(library.displayName)") {
                        if library.tracks.isEmpty {
                            Text("No saved tracks yet.")
                        }
                        ForEach(library.tracks.indices, id: \.self) { index in
                            let track = library.tracks[index]
                            VStack(alignment: .leading) {
                                Text(track.title)
                                Text(track.artists)
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                }
                .navigationTitle("Saved tracks")
                .toolbar {
                    Button("Sign out", action: login.signOut)
                }
            } else {
                ContentUnavailableView {
                    Label("Spotify library", systemImage: "music.note.list")
                } description: {
                    Text("Sign in to see your first page of saved tracks.")
                } actions: {
                    if login.isSigningIn {
                        ProgressView("Signing in…")
                    } else {
                        Button("Sign in with Spotify", action: login.signIn)
                            .buttonStyle(.borderedProminent)
                    }
                }
                .navigationTitle("Spotify sample")
            }
        }
        .alert("Spotify sign-in", isPresented: Binding(
            get: { login.errorMessage != nil },
            set: { if !$0 { login.errorMessage = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(login.errorMessage ?? "")
        }
    }
}
