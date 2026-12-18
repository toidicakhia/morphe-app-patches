"""Tests for .github/scripts/check_app_versions.py.

Run with:

    python3 -m unittest discover -s .github/scripts/tests
"""

from __future__ import annotations

import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import check_app_versions as cav  # noqa: E402


def make_patches_list(patches: list[dict], version: str = "9.9.9") -> str:
    return json.dumps({"version": version, "patches": patches})


def patch(name: str, packages: list[dict]) -> dict:
    return {"name": name, "compatiblePackages": packages}


def package(package_name: str, app_name: str, versions: list[str]) -> dict:
    return {
        "packageName": package_name,
        "name": app_name,
        "targets": [{"version": version} for version in versions],
    }


def app(package_name: str, app_name: str, versions: tuple[str, ...] = ("1.0",)) -> cav.App:
    return cav.App(package=package_name, name=app_name, supported=versions)


class VersionKeyTests(unittest.TestCase):
    def test_numeric_segments_compare_numerically(self) -> None:
        self.assertLess(cav.version_key("1.261211.51"), cav.version_key("1.261216.19"))
        self.assertLess(cav.version_key("2.5.2"), cav.version_key("2.6.0"))
        self.assertLess(cav.version_key("4.30.0"), cav.version_key("4.31.0"))

    def test_trailing_zero_segments_are_equal(self) -> None:
        self.assertEqual(cav.compare_versions("2.8", "2.8.0"), 0)
        self.assertEqual(cav.compare_versions("2.8.0", "2.8"), 0)

    def test_release_sorts_above_its_own_suffix(self) -> None:
        self.assertGreater(cav.compare_versions("3.1.1", "3.1.1-ad_mob"), 0)
        self.assertLess(cav.compare_versions("3.1.1-ad_mob", "3.1.1"), 0)

    def test_extra_numeric_segment_is_newer(self) -> None:
        self.assertGreater(cav.compare_versions("2.8.1", "2.8"), 0)

    def test_empty_version_sorts_lowest(self) -> None:
        self.assertEqual(cav.newest([]), "")
        self.assertLess(cav.version_key(""), cav.version_key("0.0.1"))

    def test_newest_picks_highest_not_last(self) -> None:
        self.assertEqual(cav.newest(["2.5.2", "2.5.10", "2.6.0"]), "2.6.0")


class LoadAppsTests(unittest.TestCase):
    def load(self, payload: str) -> tuple[list[cav.App], str]:
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "patches-list.json"
            path.write_text(payload, encoding="utf-8")
            return cav.load_apps(path)

    def test_merges_packages_and_sorts_versions(self) -> None:
        payload = make_patches_list(
            [
                patch("one", [package("com.b.app", "B App", ["2.8", "2.7"])]),
                patch("two", [package("com.a.app", "A App", ["1.0.12"])]),
                patch("three", [package("com.b.app", "B App", ["2.8"])]),
            ]
        )
        apps, version = self.load(payload)

        self.assertEqual(version, "9.9.9")
        self.assertEqual([app.package for app in apps], ["com.a.app", "com.b.app"])
        self.assertEqual(apps[1].supported, ("2.7", "2.8"))
        self.assertEqual(apps[1].latest_supported, "2.8")

    def test_packages_without_targets_report_any_version(self) -> None:
        payload = make_patches_list([patch("one", [package("com.a.app", "A App", [])])])
        apps, _ = self.load(payload)
        self.assertEqual(apps[0].supported, ())
        self.assertEqual(cav.supported_label(apps[0]), "any")

    def test_entries_without_a_package_name_are_skipped(self) -> None:
        payload = make_patches_list([patch("one", [{"name": "Broken"}])])
        apps, _ = self.load(payload)
        self.assertEqual(apps, [])


class SourceParsingTests(unittest.TestCase):
    def test_app_slug(self) -> None:
        self.assertEqual(cav.app_slug("Scientific Calculator 991+"), "scientific-calculator-991-plus")
        self.assertEqual(cav.app_slug("1.1.1.1"), "1-1-1-1")
        self.assertEqual(cav.app_slug("G Navigation"), "g-navigation")
        self.assertEqual(cav.app_slug("W3Schools"), "w3schools")
        self.assertEqual(cav.app_slug("HTTP Sniffer"), "http-sniffer")

    def test_apkcube_version_regex(self) -> None:
        html = '<script type="application/ld+json">{"softwareVersion":"2.9.1"}</script>'
        match = cav.APKCUBE_VERSION_RE.search(html)
        self.assertIsNotNone(match)
        self.assertEqual(match.group(1), "2.9.1")
        self.assertIsNone(cav.APKCUBE_VERSION_RE.search("<html>generic downloader</html>"))

    def test_parse_apkmirror_search_rows(self) -> None:
        html = (
            '<div class="appRow">'
            '<img src="https://downloadr2.apkmirror.com/x/6a18_com.locket.Locket.png?w=32">'
            '<h5 title="Locket Widget" class="appRowTitle wrapText">'
            '<a class="fontBlack" href="/apk/locket-labs-inc/locket-widget/">Locket Widget</a>'
            "</h5></div>"
            '<div class="appRow">'
            '<img src="https://downloadr2.apkmirror.com/x/generic.png">'
            '<h5 title="EZVIZ TV (Android TV)" class="appRowTitle">'
            '<a href="/apk/ezviz-inc/ezviz-android-tv/">EZVIZ TV</a>'
            "</h5></div>"
        )
        rows = cav.parse_apkmirror_search(html)
        self.assertEqual(len(rows), 2)
        self.assertEqual(rows[0]["title"], "Locket Widget")
        self.assertEqual(rows[0]["link"], "/apk/locket-labs-inc/locket-widget/")
        self.assertEqual(rows[0]["package"], "com.locket.Locket")
        self.assertEqual(rows[1]["package"], "")

    def test_select_apkmirror_prefers_matching_package(self) -> None:
        rows = [
            {"title": "EZVIZ TV (Android TV)", "link": "/apk/ezviz-inc/ezviz-android-tv/", "package": ""},
            {"title": "EZVIZ hd", "link": "/apk/ezviz-inc/ezviz-hd/", "package": "com.ezviz.hd"},
            {"title": "EZVIZ", "link": "/apk/ezviz-inc/ezviz/", "package": ""},
        ]
        link = cav.select_apkmirror_app(rows, app("com.ezviz", "EZVIZ"))
        self.assertEqual(link, "/apk/ezviz-inc/ezviz/")

    def test_select_apkmirror_rejects_unrelated_names(self) -> None:
        rows = [
            {"title": "Chess Rush", "link": "/apk/tencent-games/chess-rush/", "package": ""},
            {"title": "Happy: Codex & Claude Code App", "link": "/apk/bulka-llc/happy-coder/", "package": "com.ex3ndr.happy"},
        ]
        self.assertEqual(cav.select_apkmirror_app(rows, app("com.proxyman.proxymanandroid", "Proxyman")), "")
        self.assertEqual(cav.select_apkmirror_app(rows, app("com.anthropic.claude", "Claude")), "")

    def test_select_apkmirror_uses_title_prefix_when_icon_missing(self) -> None:
        rows = [
            {"title": "1.1.1.1 + WARP: Safer Internet", "link": "/apk/cloudflare/1-1-1-1-faster-safer-internet/", "package": ""},
        ]
        link = cav.select_apkmirror_app(rows, app("com.cloudflare.onedotonedotonedotone", "1.1.1.1"))
        self.assertEqual(link, "/apk/cloudflare/1-1-1-1-faster-safer-internet/")

    def test_parse_apkmirror_feed_skips_beta_and_strips_developer(self) -> None:
        html = (
            "<item><title>Locket Widget 2.7.0-beta by Locket Labs, Inc.</title></item>"
            "<item><title>Locket Widget 2.6.0 by Locket Labs, Inc.</title></item>"
            "<item><title>Locket Widget 2.5.2 by Locket Labs, Inc.</title></item>"
        )
        self.assertEqual(cav.parse_apkmirror_feed(html), "2.6.0")

    def test_parse_apkmirror_page_reads_row_titles(self) -> None:
        html = (
            '<h5 class="appRowTitle"><a href="/x">Locket Widget 2.7.0</a></h5>'
            '<h5 class="appRowTitle"><a href="/x">Locket Widget 2.6.0</a></h5>'
        )
        self.assertEqual(cav.parse_apkmirror_page(html), "2.7.0")


class StatusTests(unittest.TestCase):
    def result(self, supported: tuple[str, ...], versions: dict[str, str]) -> cav.AppResult:
        errors = {} if versions else {"play": "404"}
        return cav.AppResult(
            app=app("com.a.app", "A App", supported),
            versions=versions,
            errors=errors,
        )

    def test_newer_upstream_is_reported(self) -> None:
        result = self.result(("2.5.2",), {"play": "2.6.0"})
        self.assertEqual(result.status, cav.STATUS_UPDATE)
        self.assertEqual(result.latest, "2.6.0")
        self.assertEqual(result.source, "play")

    def test_same_upstream_is_current(self) -> None:
        result = self.result(("2.8",), {"play": "2.8.0"})
        self.assertEqual(result.status, cav.STATUS_CURRENT)

    def test_older_upstream_is_current(self) -> None:
        # The store can lag behind a version the bundle already supports.
        self.assertEqual(self.result(("2.8", "2.9"), {"play": "2.8"}).status, cav.STATUS_CURRENT)

    def test_unpinned_package_is_not_reported(self) -> None:
        self.assertEqual(self.result((), {"play": "9.9.9"}).status, cav.STATUS_ANY)

    def test_missing_lookup_is_unknown(self) -> None:
        self.assertEqual(self.result(("2.5.2",), {}).status, cav.STATUS_UNKNOWN)

    def test_newest_source_wins_across_sources(self) -> None:
        result = self.result(("2.5.2",), {"play": "2.6.0", "apkcube": "2.7.0"})
        self.assertEqual(result.latest, "2.7.0")
        self.assertEqual(result.source, "apkcube")
        self.assertEqual(result.status, cav.STATUS_UPDATE)

    def test_tied_sources_are_all_named(self) -> None:
        result = self.result(("2.5.2",), {"play": "2.6.0", "apkcube": "2.6.0"})
        self.assertEqual(result.source, "play, apkcube")

    def test_failed_source_does_not_discard_other_sources(self) -> None:
        with mock.patch.object(cav, "SOURCES", (
            ("play", lambda app, timeout: "2.6.0"),
            ("apkslow", lambda app, timeout: (_ for _ in ()).throw(RuntimeError("timeout"))),
        )):
            result = cav.check_app(app("com.a.app", "A App", ("2.5.2",)), 1.0)
        self.assertEqual(result.versions, {"play": "2.6.0"})
        self.assertEqual(result.errors, {"apkslow": "timeout"})
        self.assertEqual(result.status, cav.STATUS_UPDATE)


class RenderingTests(unittest.TestCase):
    def results(self) -> list[cav.AppResult]:
        return [
            cav.AppResult(
                app=app("com.locket.Locket", "Locket Widget", ("2.5.2",)),
                versions={"play": "2.6.0", "apkcube": "2.6.0"},
            ),
            cav.AppResult(
                app=app("com.w3schools.app.prod", "W3Schools", ("1.0.12",)),
                versions={"play": "1.0.12"},
            ),
            cav.AppResult(
                app=app("com.gnavigation.mobile", "G Navigation", ("2.8",)),
                versions={},
                errors={"play": "no version block", "apkpure": "HTTP 400"},
            ),
        ]

    def test_app_issue_body_renders_only_that_app(self) -> None:
        results = self.results()
        body = cav.render_app_issue_body(results[0], "1.15.4", "2026-01-01 00:00 UTC", "")

        self.assertIn(cav.app_marker("com.locket.Locket"), body)
        self.assertNotIn(cav.REPORT_MARKER, body)
        self.assertIn("Locket Widget", body)
        self.assertIn("2.6.0", body)
        self.assertIn("play 2.6.0, apkcube 2.6.0", body)
        self.assertNotIn("com.w3schools.app.prod", body)
        self.assertNotIn("G Navigation", body)
        self.assertEqual(
            cav.parse_previous_latest(body), {"com.locket.Locket": "2.6.0"}
        )

    def test_app_issue_body_lists_source_errors(self) -> None:
        results = self.results()
        body = cav.render_app_issue_body(results[2], "1.15.4", "2026-01-01 00:00 UTC", "")

        self.assertIn("G Navigation", body)
        self.assertIn("apkpure: HTTP 400", body)
        self.assertEqual(cav.parse_previous_latest(body), {})

    def test_issue_title_shows_supported_and_latest(self) -> None:
        results = self.results()
        self.assertEqual(
            cav.issue_title(results[0]),
            "App update available: Locket Widget 2.5.2 → 2.6.0",
        )

    def test_app_marker_does_not_match_legacy_marker(self) -> None:
        self.assertIsNone(cav.APP_MARKER_RE.search(cav.REPORT_MARKER))
        match = cav.APP_MARKER_RE.search(cav.app_marker("com.locket.Locket"))
        self.assertIsNotNone(match)
        self.assertEqual(match.group(1), "com.locket.Locket")

    def test_summary_reports_counts(self) -> None:
        summary = cav.render_summary(self.results(), "1.15.4", "2026-01-01 00:00 UTC")

        self.assertIn("1 of 3 supported apps", summary)
        self.assertIn("Could not be checked", summary)


class PublishIssuesTests(unittest.TestCase):
    def result(self, package: str, name: str, supported: str, latest: str, status: str) -> cav.AppResult:
        return cav.AppResult(
            app=app(package, name, (supported,)),
            versions={"play": latest} if latest else {},
        )

    def test_creates_updates_edits_changed_and_closes_current(self) -> None:
        update = self.result("com.a.app", "A App", "1.0", "1.1", cav.STATUS_UPDATE)
        current = self.result("com.b.app", "B App", "2.0", "2.0", cav.STATUS_CURRENT)
        issues = {
            "com.a.app": {
                "number": 10,
                "body": cav.app_marker("com.a.app")
                + "\n| App | Package | Supported | Latest | Sources |\n"
                "| --- | --- | --- | --- | --- |\n"
                "| A App | `com.a.app` | 1.0 | 1.1 | play 1.1 |\n",
            },
            "com.b.app": {"number": 11, "body": cav.app_marker("com.b.app")},
        }
        calls: list[tuple[str, ...]] = []

        def fake_gh(*args: str):
            calls.append(args)
            return subprocess.CompletedProcess(["gh", *args], 0, "https://example/12\n", "")

        with mock.patch.object(cav, "gh", side_effect=fake_gh), mock.patch.object(
            cav, "ensure_label"
        ):
            cav.publish_issues(
                [update, current], "1.0.0", "2026-01-01 00:00 UTC", "", issues, []
            )

        verbs = [(args[0], args[1], args[2]) for args in calls]
        self.assertIn(("issue", "edit", "10"), verbs)
        self.assertIn(("issue", "close", "11"), verbs)
        self.assertNotIn(("issue", "create"), verbs)
        edit = next(args for args in calls if args[:3] == ("issue", "edit", "10"))
        self.assertIn("App update available: A App 1.0 → 1.1", edit)
        # The reported latest did not change, so no comment is posted.
        self.assertFalse(any(args[:2] == ("issue", "comment") for args in calls))

    def test_creates_issue_for_new_update_with_label(self) -> None:
        update = self.result("com.c.app", "C App", "3.0", "3.1", cav.STATUS_UPDATE)
        calls: list[tuple[str, ...]] = []

        def fake_gh(*args: str):
            calls.append(args)
            return subprocess.CompletedProcess(["gh", *args], 0, "https://example/12\n", "")

        with mock.patch.object(cav, "gh", side_effect=fake_gh), mock.patch.object(
            cav, "ensure_label"
        ) as ensure:
            cav.publish_issues([update], "1.0.0", "2026-01-01 00:00 UTC", "", {}, [])

        ensure.assert_called_once()
        create = next(args for args in calls if args[:2] == ("issue", "create"))
        self.assertIn("--label", create)
        self.assertIn(cav.REPORT_LABEL, create)
        self.assertIn("App update available: C App 3.0 → 3.1", create)

    def test_comments_when_reported_version_increases(self) -> None:
        update = self.result("com.a.app", "A App", "1.0", "1.2", cav.STATUS_UPDATE)
        issues = {
            "com.a.app": {
                "number": 10,
                "body": cav.app_marker("com.a.app")
                + "\n| App | Package | Supported | Latest | Sources |\n"
                "| --- | --- | --- | --- | --- |\n"
                "| A App | `com.a.app` | 1.0 | 1.1 | play 1.1 |\n",
            }
        }
        calls: list[tuple[str, ...]] = []

        def fake_gh(*args: str):
            calls.append(args)
            return subprocess.CompletedProcess(["gh", *args], 0, "", "")

        with mock.patch.object(cav, "gh", side_effect=fake_gh):
            cav.publish_issues(
                [update], "1.0.0", "2026-01-01 00:00 UTC", "", issues, []
            )
        self.assertTrue(any(args[:2] == ("issue", "comment") for args in calls))

    def test_closes_legacy_tracking_issue(self) -> None:
        legacy = [{"number": 7, "body": cav.REPORT_MARKER}]
        calls: list[tuple[str, ...]] = []

        def fake_gh(*args: str):
            calls.append(args)
            return subprocess.CompletedProcess(["gh", *args], 0, "", "")

        with mock.patch.object(cav, "gh", side_effect=fake_gh):
            cav.publish_issues([], "1.0.0", "2026-01-01 00:00 UTC", "", {}, legacy)
        self.assertTrue(
            any(args[:3] == ("issue", "close", "7") for args in calls)
        )


if __name__ == "__main__":
    unittest.main()
