"""Detect official changelog revisions; never change SDK code or the baseline."""

import argparse
import datetime
import hashlib
import json
import re
import subprocess
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen


ORIGIN = "https://developer.spotify.com"
TIERS = ("personal", "business")
MONTHS = (
    "january", "february", "march", "april", "may", "june",
    "july", "august", "september", "october", "november", "december",
)
PAGE_PATH = r"/(personal|business)/documentation/web-api/references/changes/(" + "|".join(MONTHS) + r")-\d{4}"
PAGE_URL = re.compile(re.escape(ORIGIN) + PAGE_PATH)
PAGE_LINK = re.compile(r"(?:\]\(|<)(?:" + re.escape(ORIGIN) + r")?(" + PAGE_PATH + r")(?:\.md)?(?:[)#> \t]|$)")


def validate_url(url):
    if not PAGE_URL.fullmatch(url):
        raise ValueError(f"Not a canonical Spotify changelog URL: {url}")


def content_hash(content):
    return hashlib.sha256(content.encode("utf-8")).hexdigest()


def candidate_urls(baseline, today):
    urls = set(baseline)
    date = today
    for _ in range(3):
        for tier in TIERS:
            urls.add(f"{ORIGIN}/{tier}/documentation/web-api/references/changes/{MONTHS[date.month - 1]}-{date.year}")
        date = date.replace(day=1) - datetime.timedelta(days=1)
    for url in urls:
        validate_url(url)
    return sorted(urls)


def fetch_page(url):
    validate_url(url)
    request = Request(url + ".md", headers={"User-Agent": "spotify-sdk-changelog-check"})
    try:
        with urlopen(request, timeout=30) as response:
            content = response.read().decode("utf-8")
    except HTTPError as error:
        if error.code == 404:
            return None
        raise
    if not content.startswith("# Web API Changelog"):
        raise ValueError(f"Expected Spotify changelog Markdown at {url}.md")
    return content


def check_pages(baseline, today):
    changes = []
    pending = set(candidate_urls(baseline, today))
    visited = set()
    while pending:
        url = min(pending)
        pending.remove(url)
        visited.add(url)
        content = fetch_page(url)
        if content is None:
            if url in baseline:
                raise ValueError(f"Reviewed page is missing: {url}")
            continue
        for match in PAGE_LINK.finditer(content):
            path = match[1]
            for tier in TIERS:
                linked = f"{ORIGIN}/{tier}/{path.split('/', 2)[2]}"
                if linked not in visited:
                    pending.add(linked)
        digest = content_hash(content)
        if digest != baseline.get(url):
            changes.append({
                "url": url,
                "sha256": digest,
                "body": (
                    f"Spotify published or revised {url}.\n\n"
                    f"Observed Markdown SHA-256: `{digest}`\n\n"
                    "Review `docs/api-compatibility.md`: endpoint routes, access tiers, "
                    "scopes, response fields, and offline fixtures may need updates. "
                    "A changed page is a triage signal, not proof of an SDK defect.\n\n"
                    "After reviewing the diff, update this page's hash in "
                    "`.github/spotify-api-changelog-state.json` in a reviewed PR. "
                    "This monitor does not change code or accept the baseline automatically."
                ),
            })
    return changes


def issue_marker(url):
    validate_url(url)
    tier = url.split("/")[3]
    month = url.rsplit("/", 1)[1]
    key = month if tier == "personal" else f"{tier}/{month}"
    return f"<!-- spotify-changelog:{key} -->"


def publish_changes(changes, repository):
    for change in changes:
        url = change["url"]
        marker = issue_marker(url)
        result = subprocess.run(
            [
                "gh", "issue", "list", "--repo", repository, "--state", "open",
                "--search", f'"{url}" in:body', "--limit", "100", "--json", "body",
            ],
            check=True, text=True, stdout=subprocess.PIPE,
        )
        if any(marker in (issue["body"] or "") for issue in json.loads(result.stdout)):
            print(f"An open triage issue already tracks {url}")
            continue
        subprocess.run(
            [
                "gh", "issue", "create", "--repo", repository,
                "--title", f"Review Spotify changelog: {url.rsplit('/', 1)[1]} ({url.split('/')[3]})",
                "--body", f"{marker}\n\n{change['body']}",
            ],
            check=True,
        )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", type=Path, default=Path(".github/spotify-api-changelog-state.json"))
    parser.add_argument("--output", type=Path, default=Path("changelog-report.json"))
    parser.add_argument("--publish", action="store_true", help="Publish an existing report; do not fetch Spotify")
    parser.add_argument("--repository", default="adamint/spotify-web-api-kotlin")
    args = parser.parse_args()
    if args.publish:
        publish_changes(json.loads(args.output.read_text()), args.repository)
    else:
        baseline = json.loads(args.baseline.read_text())
        for url, digest in baseline.items():
            validate_url(url)
            if not re.fullmatch(r"[a-f0-9]{64}", digest):
                raise ValueError(f"Invalid reviewed SHA-256 for {url}")
        changes = check_pages(baseline, datetime.datetime.now(datetime.timezone.utc).date())
        args.output.write_text(json.dumps(changes, indent=2) + "\n")
        print(f"Found {len(changes)} new or revised changelog pages.")


if __name__ == "__main__":
    main()
