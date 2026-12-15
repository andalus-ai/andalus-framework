# Framework Side of Andalus Foundation Consolidation

**Status:** M0 coordinated audit  
**Date:** 2026-12-15  
**Companion plan:** [Runtime foundation consolidation audit](https://github.com/andalus-ai/andalus/blob/main/docs/architecture/FOUNDATION_CONSOLIDATION_AUDIT.md)

## 1. Framework mission

Andalus Framework is the portable foundation used by the Andalus Runtime and independent consumers. It owns stable, transport-neutral contracts and reusable semantics. It is not the deployment runtime, a product framework, or a mandatory Quarkus application.

The Framework must remain usable in embedded Java applications and alternative runtimes without requiring Andalus Runtime, Quarkus, CDI, a particular provider SDK, a database, a broker, AQLI, Aljabr, or Gamelan.

## 2. Ownership rules

| Concern | Framework ownership | Runtime ownership |
|---|---|---|
| Agent, tool, workflow and execution contracts | Canonical portable contracts and semantics | Composition and operational execution |
| Execution lifecycle/checkpoint | Versioned values, transition semantics, conformance tests | Durable stores, transactions, recovery workers, leases and fencing |
| Context and identity | Portable context/identity contracts | Authentication binding, tenant resolution and propagation |
| Capability | Capability identity, descriptors and portable routing semantics | Registration lifecycle, provider health and operational selection |
| Inference | Provider-neutral request/response and planning contracts | Provider/model catalog refresh, credentials, routing policy, dispatch and usage reconciliation |
| Policy/security | Portable policy and authorization contracts | Identity integration, enforcement wiring, audit persistence and secrets |
| Events | Versioned event contracts and compatibility semantics | Outbox/inbox, delivery, retries, retention and transport |
| Extensions | Narrow SPIs and conformance suites | Discovery, lifecycle management, composition and adapter implementations |
| Observability | Optional portable telemetry abstractions | Concrete metrics/tracing backends and operational dashboards |

## 3. Existing consolidation constraints

- Reuse the existing ExecutionGraph/ExecutionNode/ExecutionEdge and WorkflowEngine; do not introduce a parallel plan graph or workflow engine.
- Preserve the distinct meanings of the existing agent-turn and knowledge-reasoning `DecisionEngine` APIs. Do not add a third unqualified `DecisionEngine`.
- Reuse CapabilityRegistry/CapabilityRouter for capability selection; keep capability, model, and agent routing distinct.
- Reuse InferenceProvider and the existing inference-planner/catalog contracts. Do not create a second provider invocation SPI or model catalog.
- Keep exact provider/model identity, provider pins, unknown metadata, provenance, and deterministic candidate ordering intact.
- Existing inference planner/runtime compatibility copies in `andalus-harness` and `andalus-inference-api` must remain behaviorally aligned until a reviewed source/binary/artifact migration is approved.
- Framework public contracts must not expose Quarkus, CDI, database, transport, or provider SDK types.
- Preserve public constructors, serialized forms, and legacy behavior with adapters and deprecation windows where needed.

## 4. Current checkpoint source state (2026-12-15)

The earlier same-FQN collision between the engine and Runtime-SPI `tech.kayys.andalus.execution.CheckpointStore` declarations is no longer present in current Framework source. The former engine declaration path is absent; the engine-local snapshot port is now `tech.kayys.andalus.engine.snapshot.EngineSnapshotStore`. Do not repeat that completed rename or describe the historical collision as a current source defect.

Several distinct checkpoint/state contracts remain and must not be conflated:

- `andalus-execution-api`: portable `ExecutionCheckpoint` persistence contract with atomic sequencing semantics.
- `andalus-state-api`: state-layer checkpoint persistence contract.
- `andalus-runtime-spi`: legacy `AgentContext` snapshot contract still consumed by Runtime.
- `andalus-engine`: engine-local `ExecutionSnapshot` port under the distinct `EngineSnapshotStore` name.

Runtime currently has a compatibility path that prefers its lifecycle `ExecutionCheckpointStore` and falls back to the legacy `AgentContext` store when no lifecycle checkpoint exists. This means the Framework ownership migration is partially complete, while Runtime recovery still has two representations. The next task is writer/reader/codec/store mapping and a coordinated migration decision—not another Framework checkpoint interface.

## 5. M0 source inventory

The source audit must enumerate, for each module:

- Artifact ID, packaging, Java baseline, direct dependencies, transitive dependencies and downstream consumers.
- Public packages and public/protected types; SPI implementers and extension points.
- Duplicate or overlapping types by semantic responsibility, not just matching names.
- Serialization formats, schema versions, configuration keys and compatibility expectations.
- Runtime-specific dependencies, service-loader/CDI discovery assumptions, reflection and native-image requirements.
- Test coverage, contract/conformance coverage, and optional infrastructure requirements.

The initial review has already identified the need to investigate `andalus-runtime-spi` and `andalus-spi` as possible contract-boundary candidates. Their names are not evidence that their dependency surfaces are portable. Inspect their actual dependency trees and consumers before moving or merging anything.

## 6. M1 contract consolidation sequence

1. Map each contract declaration to all implementations, adapters, callers, tests, and published artifacts.
2. Choose one canonical owner based on semantics and dependency direction.
3. Define compatibility adapters for existing implementations and consumers.
4. Add contract conformance tests, including lifecycle, cancellation, concurrency, timeout, resource cleanup, serialization, and error mapping.
5. Update Runtime in a paired change and validate against the exact Framework revision/artifact.
6. Deprecate duplicate contracts only after downstream adoption is demonstrated.
7. Remove legacy contracts only in an explicitly versioned breaking release with migration notes.

## 7. Quality gates

- Framework core/API modules compile and test without Quarkus or Runtime artifacts on the classpath.
- Dependency graph is acyclic and follows the published module ownership policy.
- Public API and persisted/transported schema changes have compatibility evidence.
- Every public SPI has documented lifecycle, thread-safety, nullability, errors, cancellation and resource ownership.
- Contract tests are deterministic and do not require live model providers or production infrastructure.
- Runtime implementations pass the Framework conformance suite in cross-repository CI.
- API compatibility tooling remains report-only until a valid immutable release baseline exists.

## 8. Out of scope

Do not move application workflows or product-specific behavior into Framework. Do not make the Framework a Quarkus extension-only library. Do not add a second plugin system, capability registry, workflow engine, provider SPI, inference planner, checkpoint API, or general-purpose decision engine to work around unfinished consolidation.
