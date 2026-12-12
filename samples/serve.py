#!/usr/bin/env python3
"""Serve the browser sample and an explicitly offline, authorization-checked fixture."""

import argparse
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

SAMPLES = Path(__file__).resolve().parent


class SampleHandler(SimpleHTTPRequestHandler):
    def do_OPTIONS(self):
        if self.path != "/v1/artists/sample-artist":
            self.send_error(404)
            return
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Authorization, Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET, OPTIONS")
        self.end_headers()

    def do_GET(self):
        if self.path.startswith("/v1/"):
            if self.path != "/v1/artists/sample-artist":
                self.send_error(404)
                return
            authorized = self.headers.get("Authorization") == "Bearer offline-sample-token"
            body = (SAMPLES / "fixtures/artist.json").read_bytes() if authorized else b'{"error":{"status":401,"message":"Offline fixture token required"}}'
            self.send_response(200 if authorized else 401)
            self.send_header("Content-Type", "application/json")
            self.send_header("Access-Control-Allow-Origin", "*")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
        else:
            super().do_GET()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--directory", type=Path, default=SAMPLES / "js-browser/build/dist/js/developmentExecutable")
    args = parser.parse_args()
    server = ThreadingHTTPServer(("127.0.0.1", args.port), partial(SampleHandler, directory=str(args.directory)))
    print(f"Offline sample server: http://127.0.0.1:{server.server_port}", flush=True)
    server.serve_forever()
