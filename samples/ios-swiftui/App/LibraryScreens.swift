import SpotifySample
import SwiftUI

struct LibraryScreen: View {
    let login: SpotifyLogin

    var body: some View {
        List {
            NavigationLink("Saved tracks") { SavedTracksScreen(login: login) }
            NavigationLink("Top artists") {
                SampleRowsScreen(title: "Top artists", login: login) { try await $0.topArtists() }
            }
            NavigationLink("Playlists") {
                SampleRowsScreen(title: "Playlists", login: login) { try await $0.playlists() }
            }
        }
        .navigationTitle("Library")
    }
}

struct SavedTracksScreen: View {
    let login: SpotifyLogin
    @State private var page: SampleTrackPage?
    @State private var tracks: [SampleRow] = []

    var body: some View {
        List {
            Rows(items: tracks)
            if let page {
                if tracks.isEmpty { Text("No saved tracks yet.") }
                if page.hasNext {
                    Button("Load more") { Task { await loadNext(page) } }
                }
            } else {
                Button("Load saved tracks") { Task { await loadFirst() } }
            }
        }
        .navigationTitle("Saved tracks")
        .task { if page == nil { await loadFirst() } }
    }

    private func loadFirst() async {
        if let result = await login.run({ try await $0.savedTracks() }) {
            tracks = result.tracks
            page = result
        }
    }

    private func loadNext(_ page: SampleTrackPage) async {
        if let result = await login.run({ try await $0.nextSavedTracks(page: page) }), let next = result {
            tracks += next.tracks
            self.page = next
        }
    }
}

struct SampleRowsScreen: View {
    let title: String
    let login: SpotifyLogin
    let load: (SampleSession) async throws -> [SampleRow]
    @State private var items: [SampleRow]?

    var body: some View {
        List {
            if let items {
                Rows(items: items)
                if items.isEmpty { Text("Nothing to show yet.") }
            } else {
                Button("Load \(title.lowercased())") { Task { await reload() } }
            }
        }
        .navigationTitle(title)
        .task { if items == nil { await reload() } }
    }

    private func reload() async {
        if let result = await login.run(load) { items = result }
    }
}

struct CatalogScreen: View {
    let login: SpotifyLogin
    @FocusState private var searchFocused: Bool
    @State private var query = ""
    @State private var results: [SampleRow]?

    var body: some View {
        List {
            Section {
                TextField("Search tracks", text: $query)
                    .focused($searchFocused)
                    .submitLabel(.search)
                    .onSubmit(search)
                Button("Search tracks", action: search)
                    .disabled(query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            if let results {
                Section("Results") {
                    Rows(items: results)
                    if results.isEmpty { Text("No tracks found.") }
                }
            }
        }
        .navigationTitle("Catalog search")
    }

    private func search() {
        let term = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !term.isEmpty else { return }
        searchFocused = false
        Task {
            if let result = await login.run({ try await $0.search(query: term) }) { results = result }
        }
    }
}

struct PlayerScreen: View {
    let login: SpotifyLogin
    @State private var playback: SamplePlayback?

    var body: some View {
        List {
            Section("Now playing") {
                if let playback {
                    Text(playback.title)
                    Text(playback.isPlaying ? "Playing" : "Not playing")
                        .foregroundStyle(.secondary)
                }
                Button("Reload playback") { Task { await load() } }
            }
            Section("Controls") {
                Button("Play") { command(.play) }
                Button("Pause") { command(.pause) }
                Button("Next track") { command(.next) }
            }
        }
        .navigationTitle("Player")
        .task { if playback == nil { await load() } }
    }

    private func load() async {
        if let result = await login.run({ try await $0.nowPlaying() }) { playback = result }
    }

    private func command(_ action: SamplePlayerCommand) {
        Task {
            if let result = await login.run({ try await $0.playerCommand(command: action) }) { playback = result }
        }
    }
}

private struct Rows: View {
    let items: [SampleRow]

    var body: some View {
        ForEach(items.indices, id: \.self) { index in
            let item = items[index]
            VStack(alignment: .leading) {
                Text(item.title)
                if let subtitle = item.subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            }
        }
    }
}
