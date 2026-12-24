#!/usr/bin/env python3
"""Verify the Android toolchain <queries> list and bundled catalog against Core.

The eleven extension package IDs are owned by Core's generated catalog
(qflistudio-core/lib/interop/src/toolchain_products.g.dart). The Android
manifest <queries> and the app's bundled catalog.json must carry exactly those
IDs. Run from the repository root after qflistudio-core is checked out beside
the app (CI does this).

Stdlib only. Exits non-zero with a concrete message on any drift.
"""
from __future__ import annotations

import json
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ANDROID_NS = "http://schemas.android.com/apk/res/android"


def main() -> int:
    repo = pathlib.Path(__file__).resolve().parents[2]
    core_catalog = repo.parent / "qflistudio-core" / "lib" / "interop" / "src" / "toolchain_products.g.dart"
    if not core_catalog.is_file():
        print(f"Core catalog not found: {core_catalog}", file=sys.stderr)
        return 2
    core_rows = re.findall(
        r"\{\s*'id':\s*'([^']+)',\s*'primaryLanguage':\s*'([^']+)',\s*"
        r"'androidExtensionId':\s*'([^']+)',\s*'ohosBundleName':\s*'([^']+)',?\s*\}",
        core_catalog.read_text(encoding="utf-8"),
    )
    if len(core_rows) != 11:
        print(f"Expected 11 Core catalog rows, found {len(core_rows)}", file=sys.stderr)
        return 1
    expected_ids = [row[2] for row in core_rows]

    manifest = repo / "android" / "app" / "src" / "main" / "AndroidManifest.xml"
    root = ET.parse(manifest).getroot()
    queries = root.find("queries")
    if queries is None:
        print("AndroidManifest.xml has no <queries> element", file=sys.stderr)
        return 1
    queried = [pkg.get(f"{{{ANDROID_NS}}}name") for pkg in queries.findall("package")]
    if queried != expected_ids:
        print("Manifest <queries> packages drifted from Core catalog", file=sys.stderr)
        for index in range(max(len(queried), len(expected_ids))):
            have = queried[index] if index < len(queried) else None
            want = expected_ids[index] if index < len(expected_ids) else None
            if have != want:
                print(f"  [{index}] manifest={have} core={want}", file=sys.stderr)
        return 1
    intents = queries.findall("intent")
    if not any(
        action.get(f"{{{ANDROID_NS}}}name") == "android.intent.action.PROCESS_TEXT"
        for intent in intents
        for action in intent.findall("action")
    ):
        print("Existing PROCESS_TEXT query intent was removed", file=sys.stderr)
        return 1

    bundled = repo / "android" / "app" / "src" / "main" / "resources" / "qfli-toolchain" / "catalog.json"
    document = json.loads(bundled.read_text(encoding="utf-8"))
    rows = document.get("products")
    if document.get("schema") != 1 or not isinstance(rows, list):
        print("Bundled catalog.json is malformed", file=sys.stderr)
        return 1
    bundled_rows = [
        [row.get("id"), row.get("primaryLanguage"), row.get("androidExtensionId"), row.get("ohosBundleName")]
        for row in rows
    ]
    if bundled_rows != [list(row) for row in core_rows]:
        print("Bundled catalog.json drifted from Core catalog", file=sys.stderr)
        return 1
    if any(sorted(row.keys()) != ["androidExtensionId", "id", "ohosBundleName", "primaryLanguage"] for row in rows):
        print("Bundled catalog.json rows have unexpected keys", file=sys.stderr)
        return 1
    print(f"toolchain_catalog_rows={len(rows)} queries=11")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())