# Dependency ownership review — initial findings

**Status:** evidence-based first pass; review required before enforcement.

This review separates module naming from actual dependency direction. CI generates a direct first-party Maven dependency graph. It is intentionally not a resolved transitive graph and must be read alongside the Maven dependency-tree artifact.

## Framework

| Module | Initial ownership | Observation | Action |
|---|---|---|---|
| andalus-inference-api | Contract candidate | Its POM currently has no production dependencies on other Framework modules. | Keep as a strong candidate for a stable, provider-neutral API boundary. |
| andalus-execution-api | Contract candidate | Depends on communication and security API modules. | Plausible contract-to-contract dependency; verify package exports and semantic ownership. |
| andalus-runtime-spi | Runtime integration contracts plus default/reference implementations | Its POM depends on andalus-core, andalus-agent, andalus-tool, andalus-provider. Public contracts consume types from those modules, but the source tree also contains concrete classes such as DefaultToolPolicyEvaluator, DefaultApprovalService, InMemoryApprovalStore, DefaultToolRouter and InMemoryTurnStore. This contradicts the POM description that promises only interfaces/value types and no implementations. | Retain dependencies justified by public signatures. Inventory each type by contract/default/in-memory role and map consumers before considering an implementation split. Correct the module description after that inventory; do not move public classes without compatibility analysis. |
| andalus-spi | Shared extension SPI | Mutiny is used directly in public Uni/Multi signatures; andalus-extension supplies public resource/version contracts. Jackson databind and YAML were declared but were not used by the module's source (the Manifest interface contained stale parser imports only). | Retain Mutiny and andalus-extension. Remove unused Jackson databind/YAML compile dependencies and stale imports. Keep parsing/serialization in implementation or adapter modules. |
| andalus-schemas module path | Contract/schema candidate | Its actual artifactId is andalus-client-schemas, not andalus-schemas. | Keep module paths and artifact coordinates distinct in inventories; correct the provisional API manifest. |

The concern is not that all SPI dependencies are necessarily invalid. A dependency is justified when a public signature exposes that type; it is unnecessary when it exists only as an unused compile dependency. Module names alone do not establish correct dependency direction.

### Source evidence and boundary decision

The andalus-runtime-spi source references the four declared Framework modules through public contracts. Removing those dependencies without first relocating the referenced types would make the SPI less usable or break its public API. This PR therefore does not split or rename that artifact.

The andalus-spi source uses Mutiny in AgentSkill, WorkflowBackend, InferenceBackend and SkillRegistry. That is an intentional API-level dependency today. In contrast, Manifest is a value contract extending Resource; its Jackson/YAML imports were unused, and it contains no parsing implementation. Removing those two dependencies narrows the compile/runtime graph without changing public method signatures.

A future, separately reviewed design may offer a JDK-only asynchronous SPI variant, but converting Mutiny signatures is an API migration and is not part of this cleanup.

## Runtime

| Module | Initial ownership | Observation | Action |
|---|---|---|---|
| andalus-sdk | Client SDK candidate | Depends on andalus-spi, andalus-core, execution/state APIs, and AQLI SDK. | Verify whether AQLI SDK belongs in the base SDK or an optional inference extension. |
| andalus-api-rest | Server transport/composition adapter | Depends on Framework API/core modules, knowledge/memory runtime modules, and andalus-runtime-core. | Keep server composition separate from transport DTO/schema contracts; do not present the deployable adapter as a lightweight client contract. |
| andalus-api-grpc | Server transport/composition adapter | Depends on orchestration, project, HITL, knowledge/memory and runtime-facing Framework modules. | Isolate protobuf/service contracts from the server assembly if external clients need a stable contract artifact. |
| runtime/* | Runtime implementation | Runtime services and backend adapters are expected to depend on Framework contracts and concrete infrastructure. | Map each implementation module to the minimal Framework contract set it implements or consumes. |
| modules/* | Feature integration | Product-neutral feature capabilities may have different deployment and dependency needs. | Classify as feature adapters/extensions, not automatically as public APIs. |

## Immediate governance decisions

1. Do not add a blanket *-api/*-spi dependency ban. Names alone do not establish correct dependency direction.
2. Preserve the existing targeted Gamelan engine-core exclusion.
3. Review direct Framework dependencies of Runtime transport modules separately from the public transport schema surface.
4. Decide whether the base Runtime SDK should require AQLI SDK or expose it as an optional integration.
5. Define minimal-contract rules from package/API classification and actual consumer needs, not module naming alone.
6. Revisit this review after M0 module ownership and transitive dependency findings are available.

## Evidence and limitations

The POMs and cited Java sources were inspected directly. CI additionally generates:
- first-party-dependency-graph.json and first-party-dependency-graph.md: direct first-party declarations found by scanning Maven POMs;
- dependency-tree.txt and effective-pom.xml: Maven resolution evidence, where the workflow can resolve dependencies.

The Python graph does not resolve properties, parent dependency management, transitive dependencies, or cross-repository artifacts. It must not be used alone to assert that a module is dependency-free or that a particular version is resolved. This source review is targeted; the full external consumer and binary-compatibility graph remains incomplete.


### Runtime SPI contents follow-up

The source inventory confirms that `andalus-runtime-spi` is currently a mixed contract-and-implementation artifact, not a pure SPI. This is a naming/documentation and ownership-clarity issue; it is not sufficient evidence to extract every `Default*` or `InMemory*` class. Some defaults may intentionally be reusable, dependency-light reference implementations. The next step is a type-level consumer map and explicit classification, followed by an additive migration proposal only if a real consumer or packaging benefit is demonstrated.

### Runtime SPI consumer and approval-domain findings

The module contains 139 production Java source files and spans multiple concerns (execution contracts, context planning, event ledgers, governance, approvals, audit, quotas, turn state and tool routing). Runtime Core has a direct compile dependency and the existing execution-recovery map documents a concrete consumer of the Runtime-SPI `CheckpointStore` carrying `AgentContext`; the artifact is therefore not safely removable as an unused dependency.

A same-simple-name `InMemoryApprovalStore` also exists in `andalus-execution-api`, but the stores are not equivalent:

- Runtime-SPI approval records are tied to a `ToolInvocation` plus tenant/user/agent/execution/correlation identity and expose create/get/update/delete.
- Execution API interaction approvals carry run ID, reason, capability and context, with a separate `ApprovalDecision` and save/find/decide/decision operations.

Do not consolidate these based on their simple class names. The ownership question is whether they represent distinct tool-governance and human-interaction domains (current evidence supports that distinction), not whether one class should be mechanically deleted. The accurate next step is to document their boundary and consider clearer naming/package documentation, with compatibility analysis before any public rename.

### Checkpoint artifact collision — unresolved

`andalus-runtime-spi` and `andalus-engine` both still declare `tech.kayys.andalus.execution.CheckpointStore` with incompatible method signatures and payloads (`String`/`AgentContext` versus `UUID`/`ExecutionSnapshot`). Runtime Core directly depends on both artifacts. The engine's replacement `EngineSnapshotStore` now exists, but the old engine declaration remains in the source tree; the migration is incomplete.

This is a concrete classpath collision risk and should be treated as a P1 integration blocker until the dependency graph and JAR contents can be inspected. Do not use dependency order/exclusions as a permanent fix. After external consumer and release-compatibility review, remove the stale engine declaration without a same-FQN alias, then add duplicate-FQN artifact verification. The Runtime-SPI AgentContext recovery contract is a separate live migration and should not be removed as part of this engine cleanup.
