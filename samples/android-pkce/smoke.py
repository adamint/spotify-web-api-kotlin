#!/usr/bin/env python3
"""Install the minified offline sample and exercise its UI on a booted emulator."""

import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time
from urllib.request import Request, urlopen
import xml.etree.ElementTree as ET

SAMPLE = Path(__file__).resolve().parent
ROOT = SAMPLE.parents[1]
PACKAGE = "com.adamratzman.spotify.samples.pkce.smoke"
MAIN_ACTIVITY = f"{PACKAGE}/com.adamratzman.spotify.samples.pkce.MainActivity"
DUMP = "/sdcard/spotify-pkce-smoke.xml"
DEVICE_PORT = 8766
ADB = Path(os.environ["ANDROID_HOME"]) / "platform-tools/adb" if "ANDROID_HOME" in os.environ else "adb"


def adb(*args):
    return subprocess.check_output([ADB, *args], text=True).strip()


def find_text(text, exact=False):
    last_seen = []
    deadline = time.monotonic() + 15
    while time.monotonic() < deadline:
        try:
            adb("shell", "uiautomator", "dump", DUMP)
            tree = ET.fromstring(adb("exec-out", "cat", DUMP))
        except (subprocess.CalledProcessError, ET.ParseError):
            time.sleep(0.5)
            continue
        last_seen = []
        for node in tree.iter("node"):
            if node.get("package") != PACKAGE:
                continue
            label = node.get("text", "")
            if label:
                last_seen.append(label)
            matches = text == label if exact else text in label
            if matches:
                return node
    raise AssertionError(f"Missing {text!r}. Last screen: {last_seen}")


def tap(label):
    node = find_text(label, exact=True)
    assert node.get("enabled") == "true", f"{label} is disabled"
    left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def expect(label):
    find_text(label)
    print(f"PASS: {label}", flush=True)


def exercise():
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-W", "-n", MAIN_ACTIVITY)
    expect("Signed in as Offline Spotify Listener")
    tap("Force token refresh")
    expect("Token refreshed. Expires:")
    tap("Saved")
    expect("Offline Sample Track 5")
    tap("Load more")
    expect("Offline Sample Track 6")
    # Deliver the same navigation event as a successful PKCE callback, with a saved page already open.
    adb("shell", "am", "start", "-W", "--activity-clear-top", "--activity-single-top", "-n", MAIN_ACTIVITY,
        "-a", "com.adamratzman.spotify.samples.pkce.SIGN_IN_COMPLETED")
    find_text("Signed in as Offline Spotify Listener")
    tap("Saved")
    first_page = find_text("Offline Sample Track 5").attrib["text"]
    if "Offline Sample Track 6" in first_page:
        raise AssertionError("Saved tracks still show the old session's second page")
    print("PASS: successful sign-in returns from saved tracks to the profile", flush=True)
    tap("Top artists")
    expect("Offline Sample Artist")
    tap("Playlists")
    expect("Offline Sample Playlist")
    tap("Search")
    tap("Search tracks")
    expect("Offline Sample Track")
    tap("Player")
    expect("Offline Sample Track — Playing")
    tap("Pause")
    expect("Offline Sample Track — Paused")
    tap("Play")
    expect("Offline Sample Track — Playing")
    tap("Next")
    expect("Offline Sample Track 2 — Playing")
    tap("Broadcasts")
    expect("Now playing (broadcasts)")
    expect("Waiting for Spotify broadcasts")
    adb("shell", "am", "broadcast", "-p", PACKAGE, "-a", "com.spotify.music.metadatachanged",
        "--es", "id", "spotify:track:sample-track", "--es", "track", "Fixture_Track",
        "--es", "artist", "Fixture_Artist", "--es", "album", "Fixture_Album",
        "--ei", "length", "180", "--el", "timeSent", "1700000000000")
    expect("Fixture_Track — Fixture_Artist")
    expect("Album: Fixture_Album")
    expect("Length: 180 s")
    adb("shell", "am", "broadcast", "-p", PACKAGE, "-a", "com.spotify.music.playbackstatechanged",
        "--ez", "playing", "true", "--ei", "playbackPosition", "1234", "--el", "timeSent", "1700000001000")
    expect("Playing at 1234 ms")
    adb("shell", "am", "broadcast", "-p", PACKAGE, "-a", "com.spotify.music.queuechanged",
        "--el", "timeSent", "1700000002000")
    expect("Queue changed at")


def main():
    subprocess.run([ROOT / "gradlew", "-PincludeSamples=true", "-PspotifySampleSmoke=true",
                    ":samples:android-pkce:assembleRelease"], check=True, cwd=ROOT)
    output = SAMPLE / "build/outputs/apk/release"
    metadata = json.loads((output / "output-metadata.json").read_text())
    if metadata["applicationId"] != PACKAGE:
        raise RuntimeError("Refusing to overwrite the live sample")
    if (SAMPLE / "build/outputs/mapping/release/mapping.txt").stat().st_size == 0:
        raise RuntimeError("R8 did not run")
    apk = output / metadata["elements"][0]["outputFile"]
    print(adb("install", "-r", str(apk)), flush=True)
    device_port = f"tcp:{DEVICE_PORT}"
    log_path = SAMPLE / "build/offline-smoke-server.log"
    with log_path.open("w") as log:
        server = subprocess.Popen([sys.executable, "-u", ROOT / "samples/android-pkce/fixture_server.py", "--port", "0",
                                   "--advertised-port", str(DEVICE_PORT)], stdout=log, stderr=log)
        try:
            for _ in range(50):
                if server.poll() is not None:
                    raise RuntimeError("Fixture server did not start; see build/offline-smoke-server.log")
                match = re.search(r"^Offline sample server: (http://127\.0\.0\.1:(\d+))$", log_path.read_text(), re.M)
                if not match:
                    time.sleep(0.1)
                    continue
                try:
                    with urlopen(Request(f"{match[1]}/v1/me",
                                         headers={"Authorization": "Bearer offline-sample-token"}), timeout=1):
                        break
                except OSError:
                    time.sleep(0.1)
            else:
                raise RuntimeError("Fixture server did not become ready")
            adb("reverse", "--no-rebind", device_port, f"tcp:{match[2]}")
            try:
                exercise()
            finally:
                adb("reverse", "--remove", device_port)
                adb("shell", "rm", "-f", DUMP)
        finally:
            if server.poll() is None:
                server.terminate()
            server.wait()


if __name__ == "__main__":
    main()
