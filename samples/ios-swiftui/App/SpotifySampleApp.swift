import SwiftUI

@main
struct SpotifySampleApp: App {
    @StateObject private var login = SpotifyLogin()

    var body: some Scene {
        WindowGroup {
            Group {
                if login.isSignedIn {
                    SampleTabs(login: login)
                } else {
                    NavigationStack {
                        ContentUnavailableView {
                            Label("Spotify library", systemImage: "music.note.list")
                        } description: {
                            Text("Sign in to browse your library and control playback.")
                        } actions: {
                            if login.isBusy {
                                ProgressView("Signing in…")
                            } else {
                                Button(login.isFixture ? "Sign in to fixture" : "Sign in with Spotify", action: login.signIn)
                                    .buttonStyle(.borderedProminent)
                            }
                        }
                        .navigationTitle("Spotify sample")
                    }
                }
            }
            .task { await login.restore() }
            .alert("Spotify sample", isPresented: Binding(
                get: { login.errorMessage != nil },
                set: { if !$0 { login.errorMessage = nil } }
            )) {
                Button("OK", role: .cancel) {}
            } message: {
                Text(login.errorMessage ?? "")
            }
        }
    }
}

struct SampleTabs: View {
    @ObservedObject var login: SpotifyLogin

    var body: some View {
        TabView {
            NavigationStack { ProfileScreen(login: login) }
                .tabItem { Label("Profile", systemImage: "person.crop.circle") }
            NavigationStack { LibraryScreen(login: login) }
                .tabItem { Label("Library", systemImage: "music.note.list") }
            NavigationStack { CatalogScreen(login: login) }
                .tabItem { Label("Search", systemImage: "magnifyingglass") }
            NavigationStack { PlayerScreen(login: login) }
                .tabItem { Label("Player", systemImage: "play.circle") }
        }
        .disabled(login.isBusy)
    }
}

struct ProfileScreen: View {
    @ObservedObject var login: SpotifyLogin

    var body: some View {
        List {
            Section("Account") {
                if let profile = login.profile {
                    Text(profile.displayName)
                        .font(.headline)
                    LabeledContent("Spotify ID", value: profile.userId)
                    if let product = profile.product {
                        LabeledContent("Plan", value: product.capitalized)
                    }
                } else {
                    Button("Load profile") { Task { await login.loadProfile() } }
                }
                if login.isFixture {
                    Label("Fixture mode", systemImage: "testtube.2")
                        .foregroundStyle(.secondary)
                }
            }
            Section("Session") {
                Text(login.expiry.map {
                    "Expires \($0.formatted(date: .abbreviated, time: .standard))"
                } ?? "Expiry is unknown")
                .accessibilityIdentifier("token-expiry")
                Button("Force token refresh") { Task { _ = await login.run { try await $0.forceRefresh() } } }
                Button("Sign out", role: .destructive, action: login.signOut)
            }
        }
        .navigationTitle("Profile")
    }
}
