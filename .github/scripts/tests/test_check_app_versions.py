"""Tests for .github/scripts/check_app_versions.py.

Run with:

    python3 -m unittest discover -s .github/scripts/tests
"""

from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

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


class StatusTests(unittest.TestCase):
    def result(self, supported: tuple[str, ...], latest: str | None) -> cav.AppResult:
        return cav.AppResult(
            app=cav.App(package="com.a.app", name="A App", supported=supported),
            latest=latest,
            source="play" if latest else "",
            error="" if latest else "play: 404",
        )

    def test_newer_upstream_is_reported(self) -> None:
        self.assertEqual(self.result(("2.5.2",), "2.6.0").status, cav.STATUS_UPDATE)

    def test_same_upstream_is_current(self) -> None:
        self.assertEqual(self.result(("2.8",), "2.8.0").status, cav.STATUS_CURRENT)

    def test_older_upstream_is_current(self) -> None:
        # The store can lag behind a version the bundle already supports.
        self.assertEqual(self.result(("2.8", "2.9"), "2.8").status, cav.STATUS_CURRENT)

    def test_unpinned_package_is_not_reported(self) -> None:
        self.assertEqual(self.result((), "9.9.9").status, cav.STATUS_ANY)

    def test_missing_lookup_is_unknown(self) -> None:
        self.assertEqual(self.result(("2.5.2",), None).status, cav.STATUS_UNKNOWN)


class RenderingTests(unittest.TestCase):
    def results(self) -> list[cav.AppResult]:
        return [
            cav.AppResult(
                app=cav.App("com.locket.Locket", "Locket Widget", ("2.5.2",)),
                latest="2.6.0",
                source="play",
                error="",
            ),
            cav.AppResult(
                app=cav.App("com.w3schools.app.prod", "W3Schools", ("1.0.12",)),
                latest="1.0.12",
                source="play",
                error="",
            ),
            cav.AppResult(
                app=cav.App("com.gnavigation.mobile", "G Navigation", ("2.8",)),
                latest=None,
                source="",
                error="play: no version block; apkpure: HTTP 400",
            ),
        ]

    def test_issue_body_lists_only_updates_and_marks_unknowns(self) -> None:
        body = cav.render_issue_body(self.results(), "1.15.4", "2026-01-01 00:00 UTC", "")

        self.assertIn(cav.REPORT_MARKER, body)
        self.assertIn("com.locket.Locket", body)
        self.assertIn("2.6.0", body)
        self.assertNotIn("com.w3schools.app.prod", body)
        self.assertIn("G Navigation", body)
        self.assertIn("apkpure: HTTP 400", body)

    def test_previous_latest_round_trips_through_the_issue_body(self) -> None:
        body = cav.render_issue_body(self.results(), "1.15.4", "2026-01-01 00:00 UTC", "")

        self.assertEqual(cav.parse_previous_latest(body), {"com.locket.Locket": "2.6.0"})

    def test_summary_reports_counts(self) -> None:
        summary = cav.render_summary(self.results(), "1.15.4", "2026-01-01 00:00 UTC")

        self.assertIn("1 of 3 supported apps", summary)
        self.assertIn("Could not be checked", summary)


if __name__ == "__main__":
    unittest.main()
