#!/usr/bin/env python3
"""Serve the browser sample and an explicitly offline, authorization-checked fixture."""

import argparse
import json
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Lock
from urllib.parse import parse_qs, urlsplit

SAMPLES = Path(__file__).resolve().parent
ARTIST_PATH = "/v1/artists/sample-artist"
API_PATHS = {ARTIST_PATH, "/v1/search", "/v1/me", "/v1/me/tracks", "/v1/me/top/artists", "/v1/me/playlists",
             "/v1/me/player/currently-playing"}
PLAYBACK_METHODS = {"/v1/me/player/play": "PUT", "/v1/me/player/pause": "PUT", "/v1/me/player/next": "POST"}
TOKENS = {"Bearer offline-sample-token", "Bearer offline-refreshed-token"}


def fixture(name):
    return json.loads((SAMPLES / "fixtures" / f"{name}.json").read_text())


class SampleServer(ThreadingHTTPServer):
    playing = True
    next_track = False
    playback_lock = Lock()
    advertised_port = None


class SampleHandler(SimpleHTTPRequestHandler):
    def do_OPTIONS(self):
        if urlsplit(self.path).path not in API_PATHS:
            self.send_error(404)
            return
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Authorization, Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET, OPTIONS")
        self.end_headers()

    def do_GET(self):
        url = urlsplit(self.path)
        if not url.path.startswith("/v1/"):
            super().do_GET()
        elif url.path not in API_PATHS:
            self.send_error(404)
        elif not self.authorized():
            return
        elif url.path == "/v1/search":
            self.search(parse_qs(url.query))
        elif url.path == "/v1/me/tracks":
            query = parse_qs(url.query)
            try:
                offset = int(query.get("offset", [0])[0])
                limit = int(query.get("limit", [5])[0])
            except ValueError:
                self.send_error(400)
                return
            if limit <= 0 or offset < 0:
                self.send_error(400)
                return
            tracks = [{"added_at": "2025-01-01T00:00:00Z", "track": self.track(i)} for i in range(6)]
            self.reply(200, self.page(url.path, tracks, limit, offset))
        elif url.path == "/v1/me/top/artists":
            self.reply(200, self.page(url.path, [fixture("artist")]))
        elif url.path == "/v1/me/playlists":
            playlist = {
                "id": "sample-playlist", "uri": "spotify:playlist:sample-playlist", "type": "playlist",
                "href": "https://api.spotify.com/v1/playlists/sample-playlist", "external_urls": {},
                "name": "Offline Sample Playlist", "collaborative": False, "owner": fixture("profile"),
                "snapshot_id": "offline-snapshot", "items": {"href": "/v1/playlists/sample-playlist/items"},
            }
            self.reply(200, self.page(url.path, [playlist]))
        elif url.path == "/v1/me/player/currently-playing":
            with self.server.playback_lock:
                item = self.track(1 if self.server.next_track else 0)
                playing = self.server.playing
            self.reply(200, {"item": item, "currently_playing_type": "track", "is_playing": playing,
                             "timestamp": 1000, "actions": {"disallows": {}}})
        else:
            self.reply(200, fixture("artist" if url.path == ARTIST_PATH else "profile"))

    def do_POST(self):
        if urlsplit(self.path).path != "/api/token":
            self.control_playback()
            return
        fields = parse_qs(self.rfile.read(int(self.headers.get("Content-Length", 0))).decode())
        if fields != {"grant_type": ["refresh_token"], "refresh_token": ["offline-sample-grant"]}:
            self.reply(400, {"error": "invalid_grant"})
            return
        self.reply(200, {"access_token": "offline-refreshed-token", "token_type": "Bearer",
                         "expires_in": 7200, "refresh_token": "offline-sample-grant"})

    def do_PUT(self):
        self.control_playback()

    def authorized(self):
        if self.headers.get("Authorization") in TOKENS:
            return True
        self.reply(401, {"error": {"status": 401, "message": "Offline fixture token required"}})
        return False

    def control_playback(self):
        path = urlsplit(self.path).path
        if PLAYBACK_METHODS.get(path) != self.command:
            self.send_error(404)
            return
        if not self.authorized():
            return
        with self.server.playback_lock:
            if path.endswith("/next"):
                self.server.next_track = not self.server.next_track
            else:
                self.server.playing = path.endswith("/play")
        self.send_response(204)
        self.end_headers()

    def page(self, path, items, limit=10, offset=0):
        url = f"{self.fixture_base()}{path}"
        separator = "&" if "?" in path else "?"
        page = f"{url}{separator}limit={limit}&offset="
        return {"href": f"{page}{offset}", "items": items[offset:offset + limit], "limit": limit,
                "offset": offset, "next": f"{page}{offset + limit}" if offset + limit < len(items) else None,
                "total": len(items)}

    def track(self, index):
        track = fixture("track")
        if index:
            track.update(id=f"sample-track-{index + 1}", name=f"Offline Sample Track {index + 1}",
                         uri=f"spotify:track:sample-track-{index + 1}",
                         href=f"https://api.spotify.com/v1/tracks/sample-track-{index + 1}")
        return track

    def fixture_base(self):
        return f"http://127.0.0.1:{self.server.advertised_port or self.server.server_port}"

    def reply(self, status, value):
        body = json.dumps(value).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def search(self, query):
        term = query.get("q", [""])[0]
        if query.get("type") == ["track"]:
            items = [self.track(0)] if "sample" in term.lower() else []
            self.reply(200, {"tracks": self.page("/v1/search?q=sample&type=track", items, limit=5)})
            return
        offset = query.get("offset", ["0"])[0]
        if query.get("type") != ["artist"] or query.get("limit") != ["1"] or offset not in ("0", "1"):
            self.reply(400, {"error": {"status": 400, "message": "Expected a one-item artist page"}})
            return
        if term == "unavailable":
            self.reply(403, {"error": {"status": 403, "message": "Catalog unavailable in this fixture"}})
            return
        page = f"{self.fixture_base()}/v1/search?q=sample&type=artist&limit=1"
        items = []
        if term == "sample":
            artist = fixture("artist")
            if offset == "1":
                artist.update(id="second-artist", name="Offline Second Artist",
                              uri="spotify:artist:second-artist", href="https://api.spotify.com/v1/artists/second-artist")
            items.append(artist)
        self.reply(200, {"artists": {
            "href": f"{page}&offset={offset}", "items": items, "limit": 1, "offset": int(offset),
            "next": f"{page}&offset=1" if items and offset == "0" else None,
            "total": 2 if items else 0,
        }})


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--advertised-port", type=int, help="Port the client uses for pagination through adb reverse")
    parser.add_argument("--directory", type=Path, default=SAMPLES / "js-browser/build/dist/js/developmentExecutable")
    args = parser.parse_args()
    server = SampleServer(("127.0.0.1", args.port), partial(SampleHandler, directory=str(args.directory)))
    server.advertised_port = args.advertised_port
    print(f"Offline sample server: http://127.0.0.1:{server.server_port}", flush=True)
    server.serve_forever()
