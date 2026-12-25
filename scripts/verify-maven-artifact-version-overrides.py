#!/usr/bin/env python3
"""Keep explicit child-project Maven version overrides visible and reviewed."""
from __future__ import annotations
import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
MANIFEST = ROOT / "docs/governance/maven-artifact-version-overrides.json"

def main() -> int:
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    expected = {entry["path"]: (entry["artifactId"], entry["version"])
                for entry in manifest.get("overrides", [])}
    actual: dict[str, tuple[str, str]] = {}
    errors: list[str] = []

    for pom in sorted(ROOT.rglob("pom.xml")):
        if "target" in pom.parts or ".git" in pom.parts or pom == ROOT / "pom.xml":
            continue
        try:
            document = ET.parse(pom).getroot()
        except ET.ParseError as error:
            errors.append(f"{pom.relative_to(ROOT)}: invalid XML: {error}")
            continue
        # Direct project child only: not parent, dependency, plugin or profile versions.
        version = document.findtext("m:version", namespaces=NS)
        if version is None:
            continue
        artifact_id = document.findtext("m:artifactId", namespaces=NS)
        if not artifact_id:
            errors.append(f"{pom.relative_to(ROOT)}: explicit project version has no artifactId")
            continue
        actual[pom.relative_to(ROOT).as_posix()] = (artifact_id.strip(), version.strip())

    for path, coordinate in sorted(actual.items()):
        if path not in expected:
            errors.append(f"{path}: unregistered explicit project version {coordinate[0]}:{coordinate[1]}")
        elif expected[path] != coordinate:
            errors.append(f"{path}: manifest expects {expected[path][0]}:{expected[path][1]}, found {coordinate[0]}:{coordinate[1]}")
    for path, coordinate in sorted(expected.items()):
        if path not in actual:
            errors.append(f"{path}: stale manifest entry for {coordinate[0]}:{coordinate[1]}; review the artifact migration before removing it")

    if errors:
        print("Maven artifact-version override policy failed:", file=sys.stderr)
        for error in errors:
            print(f"  - {error}", file=sys.stderr)
        return 1
    print(f"Validated {len(actual)} explicit child-project version overrides against the reviewed manifest.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
