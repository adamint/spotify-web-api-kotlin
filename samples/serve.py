#!/usr/bin/env python3
"""Serve a browser sample and its offline catalog fixture on loopback."""

import argparse
import json
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

SAMPLES = Path(__file__).resolve().parent
ARTIST_PATH = "/v1/artists/sample-artist"
API_PATHS = {ARTIST_PATH, "/v1/search", "/v1/me"}


class SampleHandler(SimpleHTTPRequestHandler):
    def translate_path(self, path):
        if urlsplit(path).path == "/callback":
            path = "/index.html"
        return super().translate_path(path)

    def log_request(self, code="-", size="-"):
        if urlsplit(getattr(self, "path", "")).path == "/callback":
            self.log_message('"%s /callback" %s %s', self.command, str(code), str(size))
        else:
            super().log_request(code, size)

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
        elif self.headers.get("Authorization") != "Bearer offline-sample-token":
            self.reply(401, {"error": {"status": 401, "message": "Offline fixture token required"}})
        elif url.path == "/v1/search":
            self.search(parse_qs(url.query))
        else:
            filename = "artist.json" if url.path == ARTIST_PATH else "profile.json"
            self.reply(200, json.loads((SAMPLES / "fixtures" / filename).read_text()))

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
        offset = query.get("offset", ["0"])[0]
        if query.get("type") != ["artist"] or query.get("limit") != ["1"] or offset not in ("0", "1"):
            self.reply(400, {"error": {"status": 400, "message": "Expected a one-item artist page"}})
            return
        if term == "unavailable":
            self.reply(403, {"error": {"status": 403, "message": "Catalog unavailable in this fixture"}})
            return
        page = f"http://127.0.0.1:{self.server.server_port}/v1/search?q=sample&type=artist&limit=1"
        items = []
        if term == "sample":
            artist = json.loads((SAMPLES / "fixtures/artist.json").read_text())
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
    parser.add_argument("--directory", type=Path, default=SAMPLES / "js-browser/build/dist/js/developmentExecutable")
    args = parser.parse_args()
    server = ThreadingHTTPServer(("127.0.0.1", args.port), partial(SampleHandler, directory=str(args.directory)))
    print(f"Offline sample server: http://127.0.0.1:{server.server_port}", flush=True)
    server.serve_forever()
