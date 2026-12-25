# Maven Artifact Version Policy

## Current baseline

The Framework root build POM (andalus-framework-build) is version 0.0.1. The
framework/andalus-framework-parent inherits that version. Ordinary child
modules inherit it unless their own project POM declares a direct <version>.

The current source contains three explicit child-project overrides:

| Artifact | Project version | POM |
|---|---:|---|
| andalus-command | 1.0.0-SNAPSHOT | framework/andalus-command/pom.xml |
| andalus-guardrails | 1.0.0-SNAPSHOT | framework/andalus-guardrails/pom.xml |
| andalus-schema-core | 1.0.0-SNAPSHOT | framework/andalus-schema-core/pom.xml |

These overrides are recorded in docs/governance/maven-artifact-version-overrides.json.
They are retained during consolidation. Their existence is evidence of coordinate
divergence, not proof of an independently supported release lifecycle. Do not
silently normalize them to 0.0.1 or remove them during parent-coordinate cleanup.

## Rules for future changes

1. New child modules inherit the parent version by default. Add an explicit
   project version only for a documented artifact-level release reason.
2. Every explicit child-project version must have a manifest entry with its exact
   POM path, artifactId, version, and reason.
3. A version change must inspect consumers, dependency management, publication
   workflows, release/tag behavior, and Runtime/product compatibility.
4. Do not confuse a POM parent version, dependency version, plugin version, or
   dependency-management version with the direct project version.
5. Source POMs alone do not prove resolved reactor coordinates. Validate effective
   POMs, Maven reactor selection, and dependency trees before claiming coherence.
6. Release/version commands must be checked against the manifest so they do not
   accidentally erase intentional artifact boundaries or leave undocumented versions.

## Automated check

CI runs python3 scripts/verify-maven-artifact-version-overrides.py.

The check parses direct project-level <version> elements only. It does not mistake
parent, dependency, plugin, profile, or dependency-management versions for a module's
own artifact version. It enforces inventory completeness; it does not prove that the
listed coordinates resolve or that modules publish successfully.
