#!/usr/bin/env python3
"""Report upstream app versions that the patch bundle cannot patch yet.

`patches-list.json` is the source of truth for what this bundle supports: every
patch declares the packages it targets and the exact versions it was written
against. This script turns that into a per-app table, asks the upstream stores
what the latest published version is, and reports the apps whose upstream
version moved past the newest supported one.

Version sources, tried in order per package:

1. Play Store listing page (the `[[["<version>"]]]` data block). Covers most
   apps and needs no credentials.
2. APKPure's app API (`tapi.pureapk.com`), which is not behind Cloudflare and
   still knows about apps whose Play listing hides the version block.

Outputs:

* a Markdown table on stdout and in `$GITHUB_STEP_SUMMARY`;
* a JSON report (`--json-out`), uploaded as a workflow artifact;
* one tracking issue, created or updated through the `gh` CLI, plus a comment
  for every version that appeared since the previous report. When nothing is
  behind, an open tracking issue is closed again;
* an optional Discord webhook post (`DISCORD_WEBHOOK_URL`), only for versions
  that were not in the previous report.

Usage:

    python3 .github/scripts/check_app_versions.py [--dry-run] [--json-out PATH]
        [--patches-list PATH] [--packages PKG,PKG] [--no-issue] [--no-discord]
        [--timeout SECONDS] [--delay SECONDS]
"""

from __future__ import annotations

import argparse
import functools
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_PATCHES_LIST = REPO_ROOT / "patches-list.json"
DEFAULT_JSON_OUT = Path("app-version-report.json")

# Hidden marker so the tracking issue can be found again after its title or
# labels change.
REPORT_MARKER = "<!-- app-version-report -->"
REPORT_LABEL = "app-version-report"
REPORT_TITLE = "New app versions available"
WORKFLOW_FILE = "app-version-check.yml"

STATUS_UPDATE = "update-available"
STATUS_CURRENT = "up-to-date"
STATUS_ANY = "any-version"
STATUS_UNKNOWN = "unknown"

BROWSER_HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    ),
    "Accept-Language": "en-US,en;q=0.9",
}

PLAY_URL = "https://play.google.com/store/apps/details?id={package}&hl=en&gl=US"
# The version sits in an AF_initDataCallback blob shaped like
# [[["2.6.0"]],[[[36]],[[[27,"8.1"]]]]]. Requiring a dotted numeric run keeps
# unrelated ids from the same blob (uuids, build hashes) out.
PLAY_VERSION_RE = re.compile(r'\[\[\["(\d+(?:\.\d+)+(?:[-+_][0-9A-Za-z._+-]+)?)"\]\]')

# APKPure serves this endpoint to its Android client; the project headers are
# the client's anonymous identity and are required (the API answers 400
# without them).
APKPURE_URL = "https://tapi.pureapk.com/v3/get_app_his_version"
APKPURE_HEADERS = {
    "User-Agent": "APKPure/3.20.34 (Aegon)",
    "Ual-Access-Businessid": "projecta",
    "Ual-Access-ProjectA": json.dumps(
        {
            "device_info": {
                "abis": ["arm64-v8a"],
                "android_id": "50f838123d9a9c94",
                "brand": "google",
                "country": "United States",
                "country_code": "US",
                "imei": "",
                "language": "en-US",
                "manufacturer": "Google",
                "mode": "Pixel 5",
                "os_ver": "33",
                "os_ver_name": "13",
                "platform": 1,
                "product": "redfin",
                "screen_height": 1080,
                "screen_width": 1920,
            },
            "host_app_info": {
                "build_no": "468",
                "channel": "",
                "md5": "6756e53158d6f6c013650a40d8f1147b",
                "pkg_name": "com.apkpure.aegon",
                "sdk_ver": "3.20.34",
                "version_code": 3203427,
                "version_name": "3.20.34",
            },
        },
        separators=(",", ":"),
    ),
}

_VERSION_TOKEN_RE = re.compile(r"\d+|[A-Za-z]+")


# ---------------------------------------------------------------------------
# Versions
# ---------------------------------------------------------------------------
def version_key(value: str) -> tuple[tuple[int, int, str], ...]:
    """Token key for the version strings stores publish.

    Numeric runs compare numerically ("1.261216.19" > "1.261216.2") and letters
    alphabetically; numeric tokens sort above letter tokens. Trailing zero
    segments are dropped so that "2.8" and "2.8.0" produce the same key.
    compare_versions() is the only place that decides the suffix rules.
    """
    key: list[tuple[int, int, str]] = []
    for token in _VERSION_TOKEN_RE.findall(value or ""):
        if token.isdigit():
            key.append((1, int(token), ""))
        else:
            key.append((0, 0, token.lower()))
    while key and key[-1] == (1, 0, ""):
        key.pop()
    return tuple(key)


def compare_versions(left: str, right: str) -> int:
    """Return -1, 0 or 1 for left < right, left == right, left > right."""
    a, b = version_key(left), version_key(right)
    for token_a, token_b in zip(a, b):
        if token_a != token_b:
            return -1 if token_a < token_b else 1
    if len(a) == len(b):
        return 0
    shorter_is_left = len(a) < len(b)
    rest = (b if shorter_is_left else a)[min(len(a), len(b)):]
    # A plain release outranks its own suffix ("3.1.1" > "3.1.1-ad_mob"), but
    # any extra numeric segment is a real increment ("2.8.1" > "2.8").
    if all(token[0] == 0 for token in rest):
        return 1 if shorter_is_left else -1
    return -1 if shorter_is_left else 1


def newest(versions: list[str]) -> str:
    best = ""
    for version in versions:
        if not best or compare_versions(version, best) > 0:
            best = version
    return best


def sorted_versions(versions: list[str]) -> list[str]:
    return sorted(versions, key=functools.cmp_to_key(compare_versions))


# ---------------------------------------------------------------------------
# Bundle metadata
# ---------------------------------------------------------------------------
@dataclass(frozen=True)
class App:
    package: str
    name: str
    supported: tuple[str, ...]

    @property
    def latest_supported(self) -> str:
        return newest(list(self.supported))


def load_apps(path: Path) -> tuple[list[App], str]:
    """Return the apps declared by patches-list.json plus the bundle version."""
    data = json.loads(path.read_text(encoding="utf-8"))
    bundle_version = str(data.get("version") or "")

    names: dict[str, str] = {}
    supported: dict[str, set[str]] = {}
    for patch in data.get("patches") or []:
        for entry in patch.get("compatiblePackages") or []:
            package = str(entry.get("packageName") or "").strip()
            if not package:
                continue
            names.setdefault(package, str(entry.get("name") or package).strip())
            bucket = supported.setdefault(package, set())
            for target in entry.get("targets") or []:
                version = str(target.get("version") or "").strip()
                if version:
                    bucket.add(version)

    apps = [
        App(
            package=package,
            name=names[package],
            supported=tuple(sorted_versions(list(supported.get(package, ())))),
        )
        for package in sorted(names, key=lambda pkg: names[pkg].lower())
    ]
    return apps, bundle_version


# ---------------------------------------------------------------------------
# Upstream lookups
# ---------------------------------------------------------------------------
def fetch(url: str, headers: dict[str, str], timeout: float, attempts: int = 2) -> str:
    last_error: Exception | None = None
    for attempt in range(1, attempts + 1):
        try:
            request = urllib.request.Request(url, headers=headers)
            with urllib.request.urlopen(request, timeout=timeout) as response:
                return response.read().decode("utf-8", "replace")
        except (urllib.error.URLError, TimeoutError, OSError) as error:
            last_error = error
            if attempt < attempts:
                time.sleep(1.5 * attempt)
    raise RuntimeError(f"request failed: {last_error}")


def latest_on_play(package: str, timeout: float) -> str:
    html = fetch(PLAY_URL.format(package=urllib.parse.quote(package)), BROWSER_HEADERS, timeout)
    match = PLAY_VERSION_RE.search(html)
    if match is None:
        raise RuntimeError("Play listing has no version block")
    return match.group(1)


def latest_on_apkpure(package: str, timeout: float) -> str:
    query = urllib.parse.urlencode({"package_name": package, "hl": "en"})
    payload = json.loads(fetch(f"{APKPURE_URL}?{query}", APKPURE_HEADERS, timeout))
    if str(payload.get("retcode")) not in ("0", "None"):
        raise RuntimeError(str(payload.get("errmsg") or "APKPure returned an error"))
    versions = [
        str(entry.get("version_name") or "").strip()
        for entry in payload.get("version_list") or []
    ]
    versions = [version for version in versions if version]
    if not versions:
        raise RuntimeError("APKPure returned no versions")
    return newest(versions)


SOURCES = (("play", latest_on_play), ("apkpure", latest_on_apkpure))


@dataclass
class AppResult:
    app: App
    latest: str | None
    source: str
    error: str

    @property
    def status(self) -> str:
        if not self.latest:
            return STATUS_UNKNOWN
        if not self.app.supported:
            return STATUS_ANY
        return (
            STATUS_UPDATE
            if compare_versions(self.latest, self.app.latest_supported) > 0
            else STATUS_CURRENT
        )


def check_app(app: App, timeout: float) -> AppResult:
    errors: list[str] = []
    for source, lookup in SOURCES:
        try:
            return AppResult(app=app, latest=lookup(app.package, timeout), source=source, error="")
        except Exception as error:  # one dead source must not stop the run
            errors.append(f"{source}: {error}")
    return AppResult(app=app, latest=None, source="", error="; ".join(errors))


def check_all(apps: list[App], timeout: float, delay: float) -> list[AppResult]:
    results: list[AppResult] = []
    for index, app in enumerate(apps, start=1):
        result = check_app(app, timeout)
        print(f"[{index}/{len(apps)}] {app.name} ({app.package}): {result.status}", flush=True)
        if result.error:
            print(f"    {result.error}", flush=True)
        results.append(result)
        if delay and index < len(apps):
            time.sleep(delay)
    return results


# ---------------------------------------------------------------------------
# Rendering
# ---------------------------------------------------------------------------
def supported_label(app: App) -> str:
    return ", ".join(app.supported) if app.supported else "any"


def results_table(results: list[AppResult]) -> str:
    rows = [
        "| App | Package | Supported | Latest | Source |",
        "| --- | --- | --- | --- | --- |",
    ]
    for result in results:
        rows.append(
            f"| {result.app.name} | `{result.app.package}` | {supported_label(result.app)} "
            f"| {result.latest or '—'} | {result.source or 'unavailable'} |"
        )
    return "\n".join(rows)


def render_summary(results: list[AppResult], bundle_version: str, generated: str) -> str:
    updates = [r for r in results if r.status == STATUS_UPDATE]
    unknown = [r for r in results if r.status == STATUS_UNKNOWN]
    lines = [
        f"## App version check — bundle {bundle_version or 'unknown'}",
        "",
        f"{len(updates)} of {len(results)} supported apps have a newer upstream version.",
        "",
    ]
    if updates:
        lines += [results_table(updates), ""]
    else:
        lines += ["Every supported app is at its newest published version.", ""]
    if unknown:
        lines += [
            "### Could not be checked",
            "",
            *[f"- {r.app.name} (`{r.app.package}`) — {r.error}" for r in unknown],
            "",
        ]
    lines.append(f"<sub>Checked {generated}.</sub>")
    return "\n".join(lines)


def render_issue_body(
    results: list[AppResult],
    bundle_version: str,
    generated: str,
    run_url: str,
) -> str:
    updates = [r for r in results if r.status == STATUS_UPDATE]
    unknown = [r for r in results if r.status == STATUS_UNKNOWN]
    lines = [
        REPORT_MARKER,
        "## New upstream app versions",
        "",
        f"Patch bundle **{bundle_version or 'unknown'}** supports the versions below. "
        "These apps have published something newer, so their patches have not been "
        "checked against it yet.",
        "",
        results_table(updates),
        "",
        "Supporting a newer version means re-checking every patch against the new APK; "
        "it is not guaranteed and has no timeline.",
    ]
    if unknown:
        lines += [
            "",
            "<details><summary>Could not be checked</summary>",
            "",
            *[f"- {r.app.name} (`{r.app.package}`) — {r.error}" for r in unknown],
            "",
            "</details>",
        ]
    footer = f"Updated {generated}"
    if run_url:
        footer += f" · [workflow run]({run_url})"
    footer += f" · refreshed daily by `.github/workflows/{WORKFLOW_FILE}`"
    lines += ["", f"<sub>{footer}</sub>"]
    return "\n".join(lines)


_TABLE_ROW_RE = re.compile(
    r"^\|\s*[^|]+\s*\|\s*`([^`]+)`\s*\|([^|]*)\|([^|]*)\|", re.MULTILINE
)


def parse_previous_latest(body: str) -> dict[str, str]:
    """Map package -> latest version from an earlier report body."""
    previous: dict[str, str] = {}
    for match in _TABLE_ROW_RE.finditer(body or ""):
        package = match.group(1).strip()
        latest = match.group(3).strip()
        if latest and latest != "—":
            previous[package] = latest
    return previous


# ---------------------------------------------------------------------------
# Reporting side effects
# ---------------------------------------------------------------------------
def gh_env() -> dict[str, str]:
    env = os.environ.copy()
    if not env.get("GH_TOKEN") and env.get("GITHUB_TOKEN"):
        env["GH_TOKEN"] = env["GITHUB_TOKEN"]
    return env


def gh(*args: str) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["gh", *args],
        capture_output=True,
        text=True,
        env=gh_env(),
        check=False,
    )


def find_tracking_issue() -> dict | None:
    listed = gh(
        "issue", "list",
        "--state", "open",
        "--limit", "50",
        "--json", "number,body,title,url",
    )
    if listed.returncode != 0:
        print(f"gh issue list failed: {listed.stderr.strip()}", file=sys.stderr)
        return None
    for issue in json.loads(listed.stdout or "[]"):
        if REPORT_MARKER in (issue.get("body") or ""):
            return issue
    return None


def ensure_label() -> None:
    created = gh(
        "label", "create", REPORT_LABEL,
        "--force",
        "--color", "0e8a16",
        "--description", "Automated upstream app version report",
    )
    if created.returncode != 0:
        print(f"Could not ensure label {REPORT_LABEL}: {created.stderr.strip()}", file=sys.stderr)


def write_temp(text: str) -> str:
    handle = tempfile.NamedTemporaryFile("w", suffix=".md", delete=False, encoding="utf-8")
    with handle:
        handle.write(text)
    return handle.name


def publish_issue(
    results: list[AppResult],
    bundle_version: str,
    generated: str,
    run_url: str,
    previous: dict[str, str],
) -> None:
    updates = [r for r in results if r.status == STATUS_UPDATE]
    body = render_issue_body(results, bundle_version, generated, run_url)
    body_file = write_temp(body)
    existing = find_tracking_issue()

    if not updates:
        if existing is None:
            print("No open tracking issue and nothing to report.")
            return
        closed = gh(
            "issue", "close", str(existing["number"]),
            "--comment", f"All supported apps are up to date again ({generated}).",
        )
        if closed.returncode == 0:
            print(f"Closed issue #{existing['number']}.")
        else:
            print(f"gh issue close failed: {closed.stderr.strip()}", file=sys.stderr)
        return

    if existing is None:
        ensure_label()
        created = gh(
            "issue", "create",
            "--title", f"{REPORT_TITLE} ({len(updates)})",
            "--body-file", body_file,
            "--label", REPORT_LABEL,
        )
        if created.returncode != 0:
            print(f"gh issue create failed: {created.stderr.strip()}", file=sys.stderr)
        else:
            print(f"Opened tracking issue: {created.stdout.strip()}")
        return

    edited = gh(
        "issue", "edit", str(existing["number"]),
        "--title", f"{REPORT_TITLE} ({len(updates)})",
        "--body-file", body_file,
    )
    if edited.returncode != 0:
        print(f"gh issue edit failed: {edited.stderr.strip()}", file=sys.stderr)
        return
    print(f"Updated issue #{existing['number']}.")

    appeared = [
        result for result in updates if previous.get(result.app.package) != result.latest
    ]
    if appeared:
        comment_file = write_temp(
            "New since the last report:\n\n"
            + "\n".join(
                f"- **{r.app.name}** `{r.app.package}`: "
                f"{r.app.latest_supported or 'any'} → **{r.latest}**"
                for r in appeared
            )
        )
        gh("issue", "comment", str(existing["number"]), "--body-file", comment_file)


def notify_discord(
    webhook: str,
    results: list[AppResult],
    bundle_version: str,
    previous: dict[str, str],
) -> None:
    appeared = [
        result
        for result in results
        if result.status == STATUS_UPDATE and previous.get(result.app.package) != result.latest
    ]
    if not appeared:
        return
    description = "\n".join(
        f"**{r.app.name}** — `{r.app.latest_supported or 'any'}` → **{r.latest}**"
        for r in appeared[:20]
    )[:3900]
    payload = {
        "embeds": [
            {
                "title": f"{REPORT_TITLE} ({len(appeared)})",
                "description": description,
                "color": 0x2EA44F,
                "footer": {"text": f"morphe-app-patches {bundle_version or 'unknown'}"},
            }
        ]
    }
    request = urllib.request.Request(
        webhook,
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "Content-Type": "application/json",
            "User-Agent": BROWSER_HEADERS["User-Agent"],
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            response.read()
        print("Posted to Discord.")
    except Exception as error:
        print(f"Discord webhook failed: {error}", file=sys.stderr)


# ---------------------------------------------------------------------------
# Entry point
# ---------------------------------------------------------------------------
def parse_args(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--patches-list", type=Path, default=DEFAULT_PATCHES_LIST)
    parser.add_argument("--json-out", type=Path, default=DEFAULT_JSON_OUT)
    parser.add_argument(
        "--packages",
        default="",
        help="Comma separated package names to check (default: every supported app)",
    )
    parser.add_argument("--timeout", type=float, default=30.0, help="Per-request timeout in seconds")
    parser.add_argument("--delay", type=float, default=0.4, help="Pause between apps in seconds")
    parser.add_argument("--dry-run", action="store_true", help="Do not touch issues or webhooks")
    parser.add_argument("--no-issue", action="store_true", help="Skip the tracking issue")
    parser.add_argument("--no-discord", action="store_true", help="Skip the Discord webhook")
    return parser.parse_args(argv)


def main(argv: list[str]) -> int:
    args = parse_args(argv)
    if not args.patches_list.exists():
        print(
            f"Missing {args.patches_list}; run ./gradlew :patches:generatePatchesList first.",
            file=sys.stderr,
        )
        return 1

    apps, bundle_version = load_apps(args.patches_list)
    wanted = {name.strip() for name in args.packages.split(",") if name.strip()}
    if wanted:
        apps = [app for app in apps if app.package in wanted]
        for package in sorted(wanted - {app.package for app in apps}):
            print(f"Not a supported package: {package}", file=sys.stderr)
    if not apps:
        print("No apps to check.", file=sys.stderr)
        return 1

    generated = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    results = check_all(apps, args.timeout, args.delay)

    report = {
        "generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "bundle_version": bundle_version,
        "counts": {
            status: sum(1 for result in results if result.status == status)
            for status in (STATUS_UPDATE, STATUS_CURRENT, STATUS_ANY, STATUS_UNKNOWN)
        },
        "apps": [
            {
                "name": result.app.name,
                "package": result.app.package,
                "supported": list(result.app.supported),
                "latest": result.latest,
                "source": result.source,
                "status": result.status,
                "error": result.error,
            }
            for result in results
        ],
    }
    args.json_out.parent.mkdir(parents=True, exist_ok=True)
    args.json_out.write_text(
        json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )

    summary = render_summary(results, bundle_version, generated)
    print()
    print(summary)
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_path:
        with open(summary_path, "a", encoding="utf-8") as handle:
            handle.write(summary + "\n")

    run_url = ""
    server = os.environ.get("GITHUB_SERVER_URL")
    repository = os.environ.get("GITHUB_REPOSITORY")
    run_id = os.environ.get("GITHUB_RUN_ID")
    if server and repository and run_id:
        run_url = f"{server}/{repository}/actions/runs/{run_id}"

    existing = None if args.dry_run else find_tracking_issue()
    previous = parse_previous_latest((existing or {}).get("body") or "")

    if args.dry_run:
        print()
        print(render_issue_body(results, bundle_version, generated, run_url))
        return 0

    if not args.no_issue:
        publish_issue(results, bundle_version, generated, run_url, previous)

    webhook = os.environ.get("DISCORD_WEBHOOK_URL", "").strip()
    if webhook and not args.no_discord:
        notify_discord(webhook, results, bundle_version, previous)

    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))