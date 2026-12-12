#!/usr/bin/env python3
"""Run the staged Native consumer against an authorization-checked loopback fixture."""

import json
import subprocess
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from threading import Thread


class Fixture(BaseHTTPRequestHandler):
    seen = []

    def reply(self, status, value):
        body = json.dumps(value).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def check_request(self, path, expected, response):
        if self.path != path or self.headers.get("Authorization") != "Bearer offline-native-token":
            self.reply(403, {"error": {"status": 403, "message": "Unexpected path or authorization"}})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 1024:
                raise ValueError("Unexpected content length")
            actual = json.loads(self.rfile.read(length))
            if not self.headers.get("Content-Type", "").startswith("application/json") or actual != expected:
                raise ValueError(f"Unexpected JSON body: {actual!r}")
        except ValueError as error:
            self.reply(400, {"error": {"status": 400, "message": str(error)}})
            return
        self.seen.append(self.command)
        print(f"PASS: {self.command} {path}, authorization and JSON validated", flush=True)
        self.reply(200, response)

    def do_PUT(self):
        self.check_request(
            "/v1/playlists/sample-playlist",
            {"name": "Edited playlist", "description": "Edited on Native"},
            {},
        )

    def do_DELETE(self):
        self.check_request(
            "/v1/playlists/sample-playlist/items",
            {"snapshot_id": "old-snapshot", "items": [{"uri": "spotify:track:sample-track"}]},
            {"snapshot_id": "new-snapshot"},
        )


def main(command):
    if not command:
        raise SystemExit("Usage: run_with_fixture.py <consumer command> [arguments]")
    with ThreadingHTTPServer(("127.0.0.1", 8766), Fixture) as server:
        thread = Thread(target=server.serve_forever)
        thread.start()
        try:
            subprocess.run(command, check=True)
            if Fixture.seen != ["PUT", "DELETE"]:
                raise SystemExit(f"Expected both Native HTTP requests, saw {Fixture.seen!r}")
        finally:
            server.shutdown()
            thread.join()


if __name__ == "__main__":
    main(sys.argv[1:])
