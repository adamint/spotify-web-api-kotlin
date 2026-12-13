import Foundation
import Security
import SpotifySample

enum SampleFixture {
    static var port: Int32 {
        let env = ProcessInfo.processInfo.environment
        return env["SPOTIFY_FIXTURE_PORT"].flatMap(UInt16.init).map(Int32.init) ?? 18765
    }
}

struct StoredToken: Codable, Equatable {
    let accessToken: String
    let refreshToken: String?
    let expiryMillis: Int64
    let scopes: [String]

    init(_ token: SampleToken) {
        accessToken = token.accessToken
        refreshToken = token.refreshToken
        expiryMillis = token.expiryMillis
        scopes = token.scopes
    }

    var sdkToken: SampleToken {
        SampleToken(accessToken: accessToken, refreshToken: refreshToken, expiryMillis: expiryMillis, scopes: scopes)
    }

    var expiry: Date? {
        expiryMillis == .max ? nil : Date(timeIntervalSince1970: Double(expiryMillis) / 1000)
    }
}

struct TokenKeychain {
    let service: String

    private var query: [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: "spotify-session"
        ]
    }

    func read() throws -> StoredToken? {
        var result: CFTypeRef?
        let status = SecItemCopyMatching(query.merging([
            kSecReturnData as String: true, kSecMatchLimit as String: kSecMatchLimitOne
        ]) { _, new in new } as CFDictionary, &result)
        if status == errSecItemNotFound { return nil }
        try check(status)
        guard let data = result as? Data else { throw SessionError.keychain }
        return try JSONDecoder().decode(StoredToken.self, from: data)
    }

    func write(_ token: StoredToken) throws {
        let values = [kSecValueData as String: try JSONEncoder().encode(token)]
        let status = SecItemUpdate(query as CFDictionary, values as CFDictionary)
        if status == errSecItemNotFound {
            let item = query.merging(values) { _, new in new }.merging([
                kSecAttrAccessible as String: kSecAttrAccessibleWhenUnlockedThisDeviceOnly
            ]) { _, new in new }
            try check(SecItemAdd(item as CFDictionary, nil))
        } else {
            try check(status)
        }
    }

    func clear() throws {
        let status = SecItemDelete(query as CFDictionary)
        if status != errSecItemNotFound { try check(status) }
    }

    private func check(_ status: OSStatus) throws {
        guard status == errSecSuccess else { throw SessionError.keychain }
    }
}

enum SessionError: LocalizedError {
    case keychain
    case signedOut

    var errorDescription: String? {
        switch self {
        case .keychain: "Couldn't access the Spotify session in Keychain."
        case .signedOut: "Your Spotify session expired. Sign in again."
        }
    }
}

@MainActor
final class SpotifySession {
    let keychain: TokenKeychain
    private(set) var token: StoredToken?
    private var client: SampleSession?

    var isSignedIn: Bool { client != nil }

    init(keychain: TokenKeychain) {
        self.keychain = keychain
    }

    func restore(with sdk: SpotifySampleClient) async throws {
        guard let stored = try keychain.read() else { return }
        client = try await sdk.restore(token: stored.sdkToken)
        token = stored
    }

    func open(_ client: SampleSession) throws {
        let snapshot = StoredToken(client.tokenSnapshot())
        try keychain.write(snapshot)
        self.client = client
        token = snapshot
    }

    func perform<T>(_ operation: (SampleSession) async throws -> T) async throws -> T {
        guard let client else { throw SessionError.signedOut }
        let result: Result<T, Error>
        do {
            result = .success(try await operation(client))
        } catch {
            result = .failure(error)
        }

        if client.needsSignIn {
            try signOut()
            throw SessionError.signedOut
        }
        let current = StoredToken(client.tokenSnapshot())
        if current != token {
            try keychain.write(current)
            token = current
        }
        return try result.get()
    }

    func signOut() throws {
        client?.close()
        client = nil
        token = nil
        try keychain.clear()
    }
}
