# Andalus Inference API

This module contains the provider-agnostic inference request, response, planning, runtime, and provider-adapter contracts used across Andalus integrations.

## Design intent

The inference contract is a foundational SPI. Consumers that only need to submit an inference request or implement a provider adapter should not have to depend on the full agent harness, knowledge graph, RAG, embedding, model runtime, or execution environment.

The module therefore:
- uses only the JDK;
- preserves the existing Java package names under `tech.kayys.andalus.harness.inference` for source/binary compatibility;
- owns `InferenceRuntime`, `InferenceProviderAdapter`, request/plan/result/usage contracts, and the default runtime/router;
- includes the inference planning contracts used to choose an execution plan;
- does not contain concrete model-provider integrations or credentials.

## Dependency direction

```mermaid
flowchart TB
    K["Kallam / other inference consumers"] --> I["andalus-inference-api"]
    H["andalus-harness"] --> I
    P["Concrete provider modules"] --> I
    I --> J["JDK only"]
```

The full `andalus-harness` retains its broader agent orchestration, workspace, memory, knowledge, and governance capabilities. It depends on this module for inference contracts; the reverse dependency is forbidden.

## Maven coordinates

```xml
<dependency>
  <groupId>tech.kayys.andalus</groupId>
  <artifactId>andalus-inference-api</artifactId>
  <version>0.0.1</version>
</dependency>
```

## Build

From the repository root:

```bash
mvn -pl framework/andalus-inference-api -am -B -ntp clean verify
```

The module has no runtime dependencies and can be built without Gamelan, Aqli, Quarkus, or the rest of the Andalus runtime.

## Compatibility note

The inference classes were previously packaged inside `andalus-harness`. They are moved without changing their package or public type names. `andalus-harness` now depends on `andalus-inference-api`, preserving the types on its transitive classpath for existing consumers. Consumers should migrate their direct Maven dependency to this focused module to avoid pulling the full harness dependency graph.


## Deterministic inference planning

`InferencePlanner` and `DefaultInferencePlanner` provide a deterministic, model-independent candidate selection layer.

- `DIRECT` honors an explicit model and/or provider as a hard constraint. Both identifiers are matched exactly.
- When a model is shared by multiple providers, a caller-supplied provider ID is required to disambiguate the target. The planner never silently chooses another provider.
- A requested provider without a model constrains selection to candidates registered by that provider.
- If the requested model is absent, planning returns `MODEL_UNAVAILABLE`; if the requested model/provider pair is not registered, it returns `PROVIDER_UNAVAILABLE`; if the target exists but violates a hard requirement, it returns `CONSTRAINT_CONFLICT`.
- With no explicit target, `DIRECT` uses stable candidate-ID ordering rather than registry iteration order.
- `ADAPTIVE` filters hard constraints first and then ranks eligible candidates by observed latency, estimated cost and stable candidate ID.

The planner is deliberately deterministic and does not call an LLM. Candidate metadata is supplied by the embedding runtime/adapter; it is not inferred from model names. Unknown telemetry remains unknown and sorts behind candidates with known latency/cost in adaptive mode.

This is a focused planning primitive, not yet the complete cross-provider orchestration control plane. Runtime integration still needs to populate candidate metadata from trusted provider/model registrations and enforce organization/tenant policy, privacy, pricing provenance, budget reservations, availability and resource constraints before dispatch. Explicit pin semantics must remain hard constraints across that integration.
