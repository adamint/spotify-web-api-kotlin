# Migration notes

The library's Maven coordinates remain unchanged. Review the root
[migration guide](https://github.com/adamint/spotify-web-api-kotlin/blob/main/MIGRATION.md) before upgrading.

This modernization updates Spotify playlist, library, and Search contracts. The most visible source-level change is
that `Playlist.items` is nullable because Spotify may omit editorial playlist contents. Older typed library helpers
remain deprecated compatibility forwarders; generic library requests use Spotify's 40-URI request limit.

Spotify is deprecating Implicit Grant. New browser, Android, desktop, and other public clients should use PKCE.
See the [authorization guide](authorization.md) and [API compatibility ledger](../api-compatibility.md) for details.
