import datetime
import hashlib
import io
import json
import subprocess
import unittest
from unittest.mock import patch
from urllib.error import HTTPError, URLError

from scripts import check_spotify_changelog as checker


ROOT = checker.ORIGIN + "/personal/documentation/web-api/references/changes/"
URL = ROOT + "december-2026"
BUSINESS_URL = URL.replace("/personal/", "/business/")
CONTENT = "# Web API Changelog - December 2026\n\nReviewed changes.\n"


class ChangelogTests(unittest.TestCase):
    def test_checks_reviewed_pages_and_year_boundary(self):
        baseline = {URL: checker.content_hash(CONTENT)}
        candidates = checker.candidate_urls(baseline, datetime.date(2027, 1, 3))
        self.assertEqual(len(candidates), 6)
        self.assertIn(ROOT + "january-2027", candidates)
        self.assertIn(ROOT + "november-2026", candidates)
        self.assertIn(BUSINESS_URL, candidates)

    def test_unchanged_pages_and_absent_month_do_not_create_reports(self):
        baseline = {URL: checker.content_hash(CONTENT)}
        with patch.object(checker, "fetch_page", side_effect={URL: CONTENT}.get):
            self.assertEqual(
                checker.check_pages(baseline, datetime.date(2027, 1, 3)), []
            )

    def test_changed_page_reports_canonical_source_and_observed_hash(self):
        baseline = {URL: "0" * 64}
        with patch.object(checker, "fetch_page", side_effect={URL: CONTENT}.get):
            changes = checker.check_pages(baseline, datetime.date(2027, 1, 3))
        self.assertEqual(len(changes), 1)
        self.assertEqual(changes[0]["url"], URL)
        self.assertEqual(
            changes[0]["sha256"], hashlib.sha256(CONTENT.encode()).hexdigest()
        )
        self.assertIn("docs/api-compatibility.md", changes[0]["body"])

    def test_new_page_is_reported(self):
        with patch.object(checker, "fetch_page", side_effect={URL: CONTENT}.get):
            changes = checker.check_pages({}, datetime.date(2026, 12, 11))
        self.assertEqual([change["url"] for change in changes], [URL])

    def test_unchanged_page_discovers_older_pages_in_both_tiers(self):
        older = ROOT + "may-2026"
        older_business = older.replace("/personal/", "/business/")
        linked = CONTENT + f"\n[May]({older}.md#profile)\n"
        baseline = {URL: checker.content_hash(linked)}
        pages = {URL: linked, older: CONTENT, older_business: CONTENT}
        with patch.object(checker, "fetch_page", side_effect=pages.get):
            changes = checker.check_pages(baseline, datetime.date(2026, 12, 11))
        self.assertEqual({change["url"] for change in changes}, {older, older_business})

    def test_issue_markers_distinguish_tiers(self):
        self.assertEqual(checker.issue_marker(URL), "<!-- spotify-changelog:december-2026 -->")
        self.assertNotEqual(checker.issue_marker(URL), checker.issue_marker(BUSINESS_URL))

    def test_reviewed_page_disappearing_is_an_error(self):
        with patch.object(checker, "fetch_page", return_value=None):
            with self.assertRaisesRegex(ValueError, "Reviewed page is missing"):
                checker.check_pages({URL: "0" * 64}, datetime.date(2026, 12, 11))

    def test_only_404_is_treated_as_an_absent_page(self):
        for status in (404, 403, 429, 500):
            with self.subTest(status=status):
                error = HTTPError(URL + ".md", status, "error", {}, None)
                with patch.object(checker, "urlopen", side_effect=error):
                    if status == 404:
                        self.assertIsNone(checker.fetch_page(URL))
                    else:
                        with self.assertRaises(HTTPError):
                            checker.fetch_page(URL)

    def test_network_and_invalid_content_fail_visibly(self):
        with patch.object(checker, "urlopen", side_effect=URLError("offline")):
            with self.assertRaises(URLError):
                checker.fetch_page(URL)
        for body in (b"<html>not a changelog</html>", b""):
            with self.subTest(body=body):
                with patch.object(checker, "urlopen", return_value=io.BytesIO(body)):
                    with self.assertRaisesRegex(ValueError, "Expected Spotify changelog"):
                        checker.fetch_page(URL)

    def test_valid_markdown_is_fetched(self):
        with patch.object(
            checker, "urlopen", return_value=io.BytesIO(CONTENT.encode())
        ):
            self.assertEqual(checker.fetch_page(URL), CONTENT)

    def test_rejects_noncanonical_sources(self):
        for url in ("https://example.com/december-2026", URL + "?x=1"):
            with self.subTest(url=url):
                with self.assertRaises(ValueError):
                    checker.fetch_page(url)

    def test_issue_deduplication_uses_exact_page_marker(self):
        change = {"url": URL, "sha256": "0" * 64, "body": "Review the ledger"}
        existing = [{"body": "Related source " + URL}]
        with patch.object(
            checker.subprocess,
            "run",
            return_value=subprocess.CompletedProcess([], 0, json.dumps(existing)),
        ) as run:
            checker.publish_changes([change], "adamint/spotify-web-api-kotlin")
        self.assertEqual(run.call_count, 2)
        self.assertIn("create", run.call_args.args[0])

        marker = checker.issue_marker(URL)
        with patch.object(
            checker.subprocess,
            "run",
            return_value=subprocess.CompletedProcess(
                [], 0, json.dumps([{"body": marker}])
            ),
        ) as run:
            checker.publish_changes([change], "adamint/spotify-web-api-kotlin")
        self.assertEqual(run.call_count, 1)

    def test_github_errors_are_not_suppressed(self):
        with patch.object(
            checker.subprocess,
            "run",
            side_effect=subprocess.CalledProcessError(1, ["gh"]),
        ):
            with self.assertRaises(subprocess.CalledProcessError):
                checker.publish_changes(
                    [{"url": URL, "sha256": "0" * 64, "body": ""}],
                    "adamint/spotify-web-api-kotlin",
                )


if __name__ == "__main__":
    unittest.main()
