#!/usr/bin/env python3
"""Serve a browser sample and its offline catalog fixture on loopback."""

import argparse
import json
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlencode, urlsplit

SAMPLES = Path(__file__).resolve().parent
ARTIST_PATH = "/v1/artists/sample-artist"
TOKEN_PATH = "/fixture/token"
AVATAR_PATH = "/fixture/avatar.svg"
READ_PATHS = {ARTIST_PATH, "/v1/search", "/v1/me", "/v1/me/tracks", "/v1/me/top/artists",
              "/v1/me/playlists", "/v1/me/player/currently-playing", "/v1/me/player/devices"}
PLAYER_METHODS = {"/v1/me/player/play": "PUT", "/v1/me/player/pause": "PUT", "/v1/me/player/next": "POST"}
FIXTURE_TOKENS = {"Bearer offline-sample-token", "Bearer offline-refreshed-token"}


def fixture(name):
    return json.loads((SAMPLES / "fixtures" / name).read_text())


class SampleHandler(SimpleHTTPRequestHandler):
    def translate_path(self, path):
        if urlsplit(path).path == "/callback":
            path = "/index.html"
        elif urlsplit(path).path == AVATAR_PATH:
            return str(SAMPLES / "fixtures/avatar.svg")
        return super().translate_path(path)

    def log_request(self, code="-", size="-"):
        if urlsplit(getattr(self, "path", "")).path == "/callback":
            self.log_message('"%s /callback" %s %s', self.command, str(code), str(size))
        else:
            super().log_request(code, size)

    def do_OPTIONS(self):
        if urlsplit(self.path).path not in READ_PATHS | PLAYER_METHODS.keys() | {TOKEN_PATH}:
            self.send_error(404)
            return
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Authorization, Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET, PUT, POST, OPTIONS")
        self.end_headers()

    def do_GET(self):
        url = urlsplit(self.path)
        if not url.path.startswith("/v1/"):
            super().do_GET()
        elif url.path not in READ_PATHS:
            self.send_error(404)
        elif not self.authorized():
            return
        elif url.path == "/v1/search":
            self.search(parse_qs(url.query))
        elif url.path == ARTIST_PATH:
            self.reply(200, fixture("artist.json"))
        elif url.path == "/v1/me":
            profile = fixture("profile.json")
            profile["images"] = [{"url": AVATAR_PATH, "width": 64, "height": 64}]
            self.reply(200, profile)
        elif url.path == "/v1/me/player/currently-playing":
            self.reply(200, {"timestamp": 1, "is_playing": True, "currently_playing_type": "track",
                             "item": fixture("dashboard.json")["track"], "actions": {}})
        elif url.path == "/v1/me/player/devices":
            self.reply(200, {"devices": []})
        else:
            self.dashboard_page(url.path, parse_qs(url.query))

    def authorized(self):
        if self.headers.get("Authorization") in FIXTURE_TOKENS:
            return True
        self.reply(401, {"error": {"status": 401, "message": "Offline fixture token required"}})
        return False

    def do_POST(self):
        if urlsplit(self.path).path == TOKEN_PATH:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 1024:
                self.send_error(400)
                return
            form = parse_qs(self.rfile.read(length).decode())
            if form.get("grant_type") != ["refresh_token"]:
                self.reply(400, {"error": "unsupported_grant_type"})
            elif form.get("refresh_token") == ["fixture-refresh"]:
                # Keep the original grant: Spotify can omit refresh_token from refresh responses.
                self.reply(200, {"access_token": "offline-refreshed-token", "token_type": "Bearer", "expires_in": 7200})
            else:
                self.reply(400, {"error": "invalid_grant", "error_description": "Fixture refresh grant rejected"})
        else:
            self.player_command()

    def do_PUT(self):
        self.player_command()

    def player_command(self):
        path = urlsplit(self.path).path
        if PLAYER_METHODS.get(path) != self.command:
            self.send_error(404)
        elif self.authorized():
            self.reply(404, {"error": {"status": 404, "message": "Player command failed: No active device",
                                       "reason": "NO_ACTIVE_DEVICE"}})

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
        if term == "unavailable":
            self.reply(403, {"error": {"status": 403, "message": "Catalog unavailable in this fixture"}})
            return
        self.reply(200, {
            "artists": self.page("/v1/search", query, [fixture("artist.json")] if term == "sample" else []),
            "tracks": self.page("/v1/search", query, [fixture("dashboard.json")["track"]] if term == "sample" else []),
        })

    def dashboard_page(self, path, query):
        dashboards = fixture("dashboard.json")
        offset = int(query.get("offset", ["0"])[0])
        if path == "/v1/me/top/artists":
            self.reply(200, self.page(path, query, [fixture("artist.json")]))
            return
        kind = "track" if path == "/v1/me/tracks" else "playlist"
        item = dashboards[kind]
        if offset == 1:
            item_id = f"second-{kind}"
            item.update(id=item_id, name=f"Offline Second {kind.title()}",
                        uri=f"spotify:{kind}:{item_id}",
                        href=f"https://api.spotify.com/v1/{kind}s/{item_id}")
        if kind == "track":
            item = {"added_at": "2026-01-01T00:00:00Z", "track": item}
        self.reply(200, self.page(path, query, [item], paged=True))

    def page(self, path, query, items, paged=False):
        offset = int(query.get("offset", ["0"])[0])
        limit = 1 if paged else int(query.get("limit", ["10"])[0])
        base = f"http://127.0.0.1:{self.server.server_port}{path}"
        next_url = f"{base}?{urlencode({'limit': limit, 'offset': 1})}" if paged and offset == 0 else None
        return {"href": f"{base}?{urlencode(query, doseq=True)}", "items": items, "limit": limit,
                "offset": offset, "next": next_url, "total": 2 if paged else len(items)}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--directory", type=Path, default=SAMPLES / "js-browser/build/dist/js/developmentExecutable")
    args = parser.parse_args()
    server = ThreadingHTTPServer(("127.0.0.1", args.port), partial(SampleHandler, directory=str(args.directory)))
    print(f"Offline sample server: http://127.0.0.1:{server.server_port}", flush=True)
    server.serve_forever()
