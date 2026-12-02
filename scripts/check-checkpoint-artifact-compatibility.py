#!/usr/bin/env python3
"""Verify that the AgentContext checkpoint contract has one owning artifact."""

from collections import Counter
from pathlib import Path
import sys
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
CHECKPOINT_CLASS = "tech/kayys/andalus/execution/CheckpointStore.class"
ENGINE_SNAPSHOT_CLASS = "tech/kayys/andalus/engine/snapshot/EngineSnapshotStore.class"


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


def class_entries(jar_path: Path) -> tuple[set[str], list[str]]:
    with ZipFile(jar_path) as jar:
        names = [entry.filename for entry in jar.infolist()]
    duplicates = sorted(
        name for name, count in Counter(names).items()
        if count > 1 and name.endswith(".class")
    )
    return {name for name in names if name.endswith(".class")}, duplicates


def main() -> int:
    try:
        runtime_spi = main_jar("framework/andalus-runtime-spi", "andalus-runtime-spi")
        engine = main_jar("framework/andalus-engine", "andalus-engine")
        runtime_classes, runtime_duplicates = class_entries(runtime_spi)
        engine_classes, engine_duplicates = class_entries(engine)
    except (OSError, RuntimeError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 2

    failures: list[str] = []
    if runtime_duplicates:
        failures.append(f"Runtime-SPI JAR contains duplicate class entries: {runtime_duplicates}")
    if engine_duplicates:
        failures.append(f"Engine JAR contains duplicate class entries: {engine_duplicates}")
    if CHECKPOINT_CLASS not in runtime_classes:
        failures.append(f"Runtime-SPI JAR is missing its owned checkpoint contract: {CHECKPOINT_CLASS}")
    if CHECKPOINT_CLASS in engine_classes:
        failures.append(f"Engine JAR still contains the colliding checkpoint FQN: {CHECKPOINT_CLASS}")
    if ENGINE_SNAPSHOT_CLASS not in engine_classes:
        failures.append(f"Engine JAR is missing its distinct snapshot port: {ENGINE_SNAPSHOT_CLASS}")

    if failures:
        for failure in failures:
            print(f"ERROR: {failure}", file=sys.stderr)
        return 1

    print(f"Runtime-SPI artifact: {runtime_spi}")
    print(f"Engine artifact: {engine}")
    print("Verified the AgentContext CheckpointStore is owned only by Runtime-SPI.")
    print("Verified the engine snapshot port retains its distinct FQN.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
