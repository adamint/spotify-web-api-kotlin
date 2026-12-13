#!/usr/bin/env python3
"""Run the SwiftUI sample's credential-free Spotify fixture on loopback."""

import argparse
import json
import os
import subprocess
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Lock, Thread
from urllib.parse import parse_qs, urlsplit

FIXTURES = Path(__file__).resolve().parent
PROFILE = {**json.loads((FIXTURES / "profile.json").read_text()), "product": "premium"}
ARTIST = json.loads((FIXTURES / "artist.json").read_text())


def item(kind, id, name):
    return dict(external_urls={}, href=f"https://api.spotify.com/v1/{kind}s/{id}",
                uri=f"spotify:{kind}:{id}", id=id, name=name, type=kind)


def track(id, name):
    album = dict(item("album", "fixture-album", "Offline Album"), album_type="album", artists=[ARTIST])
    return dict(item("track", id, name), album=album, artists=[ARTIST], disc_number=1,
                duration_ms=180000, explicit=False, track_number=1)


FIRST = track("saved-one", "Offline Saved Track")
SECOND = track("saved-two", "Offline Second Saved Track")
SEARCH = track("catalog-one", "Offline Catalog Track")
EPISODE = dict(track("fixture-episode", "Offline Podcast Episode"),
               type="episode", uri="spotify:episode:fixture-episode", popularity=0)
LOCAL_TRACK = dict(album={"type": "album"}, artists=[], type="track", name="Offline Local Track",
                   uri="spotify:local:Fixture:Album:Track:180")
PLAYLIST = dict(item("playlist", "fixture-playlist", "Offline Playlist"), collaborative=False, owner=PROFILE,
                description="Made for this sample", snapshot_id="fixture-snapshot",
                items={"href": "https://api.spotify.com/v1/playlists/fixture-playlist/items", "total": 2})


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_args):
        pass

    def reply(self, code, value=None):
        body = json.dumps(value).encode() if value is not None else b""
        self.send_response(code)
        if body:
            self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        if body:
            self.wfile.write(body)

    def error(self, code, message, reason=None):
        self.reply(code, {"error": {"status": code, "message": message, "reason": reason}})

    def page(self, path, items, offset=0, next_offset=None):
        origin = f"http://127.0.0.1:{self.server.server_port}"
        next_url = f"{origin}{path}?offset={next_offset}" if next_offset is not None else None
        return dict(href=f"{origin}{path}?offset={offset}", items=items, limit=len(items), offset=offset,
                    next=next_url, total=2 if next_url or offset else len(items))

    def do_GET(self):
        self.api()

    def do_PUT(self):
        self.api()

    def do_POST(self):
        if self.path != "/api/token":
            self.api()
            return
        form = parse_qs(self.rfile.read(int(self.headers.get("Content-Length", 0))).decode())
        if form.get("grant_type") != ["refresh_token"] or form.get("client_id") != ["fixture-client"]:
            self.reply(400, {"error": "invalid_request"})
            return
        grant = form.get("refresh_token", [""])[0]
        if grant not in ("fixture-normal", "fixture-player", "fixture-no-device", "fixture-no-premium",
                         "fixture-episode", "fixture-local-track", "fixture-untitled-local", "fixture-idle"):
            self.reply(400, {"error": "invalid_grant", "error_description": "Fixture grant revoked"})
            return
        with self.server.lock:
            sequence = self.server.refreshes.get(grant, 0) + 1
            self.server.refreshes[grant] = sequence
            access = f"{grant}-access-{sequence}"
            self.server.tokens[access] = grant
        # Omit the refresh token and scopes as Spotify may do on refresh.
        self.reply(200, dict(access_token=access, token_type="Bearer", expires_in=3600 + sequence * 60))

    def api(self):
        url = urlsplit(self.path)
        path = url.path
        query = parse_qs(url.query)
        with self.server.lock:
            access = self.headers.get("Authorization", "").removeprefix("Bearer ")
            grant = self.server.tokens.get(access)
            if not grant:
                self.error(401, "Fixture access token required")
                return
            if self.command == "GET":
                if path == "/v1/me":
                    self.reply(200, PROFILE)
                elif path == "/v1/me/tracks":
                    offset = query.get("offset", ["0"])[0]
                    if offset not in ("0", "1"):
                        self.error(400, "Unexpected saved track page")
                        return
                    saved = {"added_at": "2026-01-01T00:00:00Z", "track": FIRST if offset == "0" else SECOND}
                    self.reply(200, self.page(path, [saved], int(offset), 1 if offset == "0" else None))
                elif path == "/v1/me/top/artists":
                    self.reply(200, self.page(path, [ARTIST]))
                elif path == "/v1/me/playlists":
                    self.reply(200, self.page(path, [PLAYLIST]))
                elif path == "/v1/search" and query.get("type") == ["track"]:
                    matches = [SEARCH] if query.get("q", [""])[0].lower() == "offline" else []
                    self.reply(200, {"tracks": self.page(path, matches)})
                elif path == "/v1/me/player/currently-playing":
                    playing, advanced = self.server.playback.get(grant, (True, False))
                    current = {
                        "fixture-episode": EPISODE,
                        "fixture-local-track": LOCAL_TRACK,
                        "fixture-untitled-local": dict(LOCAL_TRACK, name=None),
                        "fixture-idle": None,
                    }.get(grant, SECOND if advanced else FIRST)
                    self.reply(200, dict(timestamp=1, is_playing=playing and current is not None, item=current,
                                         currently_playing_type=current["type"] if current else "unknown", actions={}))
                else:
                    self.error(404, "Unknown fixture route")
                return
            if (self.command, path) not in (("PUT", "/v1/me/player/play"), ("PUT", "/v1/me/player/pause"),
                                             ("POST", "/v1/me/player/next")):
                self.error(404, "Unknown fixture route")
            elif grant == "fixture-no-device":
                self.error(404, "Player command failed: No active device found", "NO_ACTIVE_DEVICE")
            elif grant == "fixture-no-premium":
                self.error(403, "Player command failed: Premium required", "PREMIUM_REQUIRED")
            else:
                playing, advanced = self.server.playback.get(grant, (True, False))
                if path.endswith("/next"):
                    advanced = True
                else:
                    playing = path.endswith("/play")
                self.server.playback[grant] = (playing, advanced)
                self.reply(204)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int)
    parser.add_argument("command", nargs=argparse.REMAINDER)
    args = parser.parse_args()
    command = args.command[1:] if args.command[:1] == ["--"] else args.command
    port = args.port if args.port is not None else (0 if command else 18765)
    with ThreadingHTTPServer(("127.0.0.1", port), Handler) as server:
        server.lock = Lock()
        server.refreshes = {}
        server.tokens = {}
        server.playback = {}
        print(f"iOS fixture: http://127.0.0.1:{server.server_port}", flush=True)
        if not command:
            try:
                server.serve_forever()
            except KeyboardInterrupt:
                pass
            return 0
        worker = Thread(target=server.serve_forever, daemon=True)
        worker.start()
        try:
            env = dict(os.environ, TEST_RUNNER_SPOTIFY_FIXTURE_PORT=str(server.server_port))
            return subprocess.call(command, env=env)
        finally:
            server.shutdown()
            worker.join()


if __name__ == "__main__":
    raise SystemExit(main())
