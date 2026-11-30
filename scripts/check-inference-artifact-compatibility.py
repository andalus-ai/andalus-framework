#!/usr/bin/env python3
"""Inspect packaged inference classes in the Harness and Inference API JARs."""

from collections import Counter
from pathlib import Path
import sys
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
PACKAGE_PREFIX = "tech/kayys/andalus/harness/inference/"
API_ONLY_PREFIX = PACKAGE_PREFIX + "InferenceMetadata"

def main_jar(module: str, artifact: str) -> Path:
    target = ROOT / module / "target"
    candidates = [
        path for path in target.glob(f"{artifact}-*.jar")
        if not any(classifier in path.stem for classifier in ("-sources", "-javadoc", "-tests"))
    ]
    if len(candidates) != 1:
        raise RuntimeError(
            f"Expected exactly one main {artifact} JAR in {target}, found: "
            f"{[path.name for path in candidates]}"
        )
    return candidates[0]

def inference_classes(jar_path: Path) -> tuple[dict[str, bytes], list[str]]:
    with ZipFile(jar_path) as jar:
        names = [entry.filename for entry in jar.infolist()]
        duplicates = sorted(
            name for name, count in Counter(names).items()
            if count > 1 and name.endswith(".class")
        )
        classes = {
            name: jar.read(name)
            for name in names
            if name.startswith(PACKAGE_PREFIX) and name.endswith(".class")
        }
    return classes, duplicates

def main() -> int:
    try:
        harness_jar = main_jar("framework/andalus-harness", "andalus-harness")
        api_jar = main_jar("framework/andalus-inference-api", "andalus-inference-api")
        harness_classes, harness_internal_duplicates = inference_classes(harness_jar)
        api_classes, api_internal_duplicates = inference_classes(api_jar)
    except (OSError, RuntimeError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 2

    failures: list[str] = []
    if harness_internal_duplicates:
        failures.append(f"Harness JAR contains duplicate class entries: {harness_internal_duplicates}")
    if api_internal_duplicates:
        failures.append(f"Inference API JAR contains duplicate class entries: {api_internal_duplicates}")

    missing = sorted(set(harness_classes) - set(api_classes))
    if missing:
        failures.append(f"Harness classes missing from Inference API JAR: {missing}")

    api_only = sorted(set(api_classes) - set(harness_classes))
    unexpected_api_only = [name for name in api_only if not name.startswith(API_ONLY_PREFIX)]
    if unexpected_api_only:
        failures.append(f"Unexpected API-only inference classes: {unexpected_api_only}")

    shared = sorted(set(harness_classes) & set(api_classes))
    different = [name for name in shared if harness_classes[name] != api_classes[name]]
    if different:
        failures.append(f"Compatibility class bytecode differs between JARs: {different}")

    if failures:
        for failure in failures:
            print(f"ERROR: {failure}", file=sys.stderr)
        return 1

    print(f"Harness artifact: {harness_jar}")
    print(f"Inference API artifact: {api_jar}")
    print(f"Verified {len(shared)} shared inference class entries have identical bytecode.")
    print(f"Verified {len(api_only)} API-only inference class entries are limited to InferenceMetadata.")
    print("NOTE: Shared FQNs across two separate artifacts are an intentional compatibility risk, not a duplicate entry inside either JAR.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
