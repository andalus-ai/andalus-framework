#!/usr/bin/env python3
"""Validate that every literal Maven reactor module path points to a local POM."""

from __future__ import annotations

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def main() -> int:
    failures: list[str] = []
    skipped: list[str] = []
    pom_files = sorted(
        path for path in ROOT.rglob("pom.xml")
        if "target" not in path.parts and ".git" not in path.parts
    )

    for pom_file in pom_files:
        try:
            root = ET.parse(pom_file).getroot()
        except ET.ParseError as error:
            failures.append(f"{pom_file.relative_to(ROOT)}: invalid XML: {error}")
            continue

        for module in root.findall(".//m:modules/m:module", NS):
            value = (module.text or "").strip()
            if not value:
                failures.append(f"{pom_file.relative_to(ROOT)}: empty <module> entry")
                continue
            if "${" in value:
                skipped.append(f"{pom_file.relative_to(ROOT)}: {value} (property expression)")
                continue

            target = (pom_file.parent / value).resolve()
            pom_target = target if target.name == "pom.xml" else target / "pom.xml"
            if not pom_target.is_file():
                failures.append(
                    f"{pom_file.relative_to(ROOT)}: module '{value}' "
                    f"does not resolve to a POM (expected {pom_target.relative_to(ROOT)})"
                )

    if skipped:
        print("Skipped property-based module paths (Maven resolves these at build time):")
        for item in skipped:
            print(f"  - {item}")

    if failures:
        print("Maven reactor module path validation failed:", file=sys.stderr)
        for item in failures:
            print(f"  - {item}", file=sys.stderr)
        return 1

    print(
        f"Validated {len(pom_files)} Maven POM files; "
        "all literal reactor module paths resolve to local POMs."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
