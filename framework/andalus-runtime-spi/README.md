# Andalus Runtime SPI

## Purpose

`andalus-runtime-spi` contains portable Java contracts and lightweight support/default
implementations used by the Andalus runtime. It is not a contract-only artifact:
the current module includes both interfaces/value types and selected in-memory or
default implementations.

The module currently spans several runtime-facing concerns, including execution,
context planning, event/ledger support, governance and approvals, audit, quotas,
turn state, and tool routing. Keep this scope description aligned with the actual
source inventory; do not infer that every class is an SPI from the artifact name.

## Dependency boundary

The module currently depends on:

- `andalus-core`
- `andalus-agent`
- `andalus-tool`
- `andalus-provider`

It does not declare CDI or persistence-driver dependencies. Runtime-specific
composition, CDI wiring, service deployment, transport endpoints, operational
services, and infrastructure-backed persistence adapters belong in the Andalus
runtime repository.

## Compatibility and evolution

Public contracts and any default implementations shipped in this artifact are
part of its consumer surface. Before moving a type or splitting this module:

1. Inventory source and binary consumers in the runtime and other repositories.
2. Separate contract ownership from default implementation ownership by package
   and dependency, not by class name alone.
3. Preserve source/binary compatibility through an explicit migration or versioning
   decision.
4. Add contract/conformance tests and packaged-artifact checks.
5. Verify the resolved runtime classpath before deleting compatibility copies.

The long-term direction may be to extract cohesive contract and implementation
areas into smaller artifacts, but do so only after the consumer map and dependency
graph justify the split. Do not create a module per package or perform a mechanical
139-file split.

## Testing

Use the Framework Maven Wrapper and Java version declared by the parent POM.
Targeted module tests are useful, but a successful module test does not substitute
for the full Framework reactor and runtime consumer validation.
