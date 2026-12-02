#!/usr/bin/env python3
"""Guard the documented inference compatibility copies against source drift.

The harness module intentionally carries compatibility copies of the inference
API package. This check does not decide whether that arrangement should remain;
it ensures the copies stay byte-for-byte aligned while the migration is assessed.
"""

from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
HARNESS_MAIN = ROOT / "framework/andalus-harness/src/main/java/tech/kayys/andalus/harness/inference"
API_MAIN = ROOT / "framework/andalus-inference-api/src/main/java/tech/kayys/andalus/harness/inference"
HARNESS_TEST = ROOT / "framework/andalus-harness/src/test/java/tech/kayys/andalus/harness/inference/planning"
API_TEST = ROOT / "framework/andalus-inference-api/src/test/java/tech/kayys/andalus/harness/inference/planning"

# These tests intentionally exercise the same planner contract in both
# compatibility locations. Other tests are module-specific and must remain so.
SHARED_TESTS = (
    "InferenceCandidateMetadataTest.java",
    "InferencePlannerCandidateReplacementTest.java",
    "ProviderHealthPlanningTest.java",
)

def java_files(directory: Path) -> dict[str, Path]:
    if not directory.is_dir():
        raise RuntimeError(f"Expected source directory does not exist: {directory}")
    return {
        path.relative_to(directory).as_posix(): path
        for path in directory.rglob("*.java")
        if path.is_file()
    }

def compare_tree(source: Path, canonical: Path, label: str) -> int:
    source_files = java_files(source)
    canonical_files = java_files(canonical)
    failures: list[str] = []

    missing = sorted(set(source_files) - set(canonical_files))
    for relative in missing:
        failures.append(f"{label}: missing canonical counterpart: {relative}")

    # The API intentionally owns one additional type that is not part of the
    # Harness compatibility surface. Any other API-only source needs review.
    api_only = sorted(set(canonical_files) - set(source_files))
    expected_api_only = ["InferenceMetadata.java"]
    if api_only != expected_api_only:
        failures.append(
            f"{label}: unexpected API-only source set {api_only}; "
            f"expected {expected_api_only}"
        )

    for relative in sorted(set(source_files) & set(canonical_files)):
        if source_files[relative].read_bytes() != canonical_files[relative].read_bytes():
            failures.append(f"{label}: compatibility copy differs: {relative}")

    if failures:
        for failure in failures:
            print(f"ERROR: {failure}", file=sys.stderr)
        return 0

    print(f"OK: {label}: {len(source_files)} compatibility files match byte-for-byte")
    return len(source_files)

def compare_shared_tests() -> int:
    failures: list[str] = []
    for name in SHARED_TESTS:
        harness_file = HARNESS_TEST / name
        api_file = API_TEST / name
        if not harness_file.is_file():
            failures.append(f"missing Harness compatibility test: {name}")
        elif not api_file.is_file():
            failures.append(f"missing inference API test counterpart: {name}")
        elif harness_file.read_bytes() != api_file.read_bytes():
            failures.append(f"shared test differs between modules: {name}")

    if failures:
        for failure in failures:
            print(f"ERROR: {failure}", file=sys.stderr)
        return 0

    print(f"OK: shared inference planning tests: {len(SHARED_TESTS)} match byte-for-byte")
    return len(SHARED_TESTS)

def main() -> int:
    try:
        source_count = compare_tree(HARNESS_MAIN, API_MAIN, "inference production sources")
        test_count = compare_shared_tests()
    except RuntimeError as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 2

    if source_count == 0 or test_count == 0:
        return 1

    print(f"Inference compatibility parity passed ({source_count} production sources, {test_count} shared tests).")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
