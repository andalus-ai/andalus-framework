# Execution Graph Ownership Audit

**Audit date:** 2026-12-18  
**Scope:** Focused source and repository-search audit of the two Framework graph APIs and the scheduler types with overlapping names. This is not a complete downstream/runtime audit or build verification.

## Executive decision

The Framework currently contains two distinct graph models under the same simple type names. They are not source-, binary-, or semantically interchangeable. The declarative graph in `andalus-workflow` is the canonical graph representation for workflow composition and deterministic dependency readiness. The executable-node graph in `andalus-engine` is a legacy/parallel API whose downstream compatibility status is not yet established.

Do not delete, merge, relocate, or annotate the legacy API as deprecated solely on the evidence in this audit. First complete the consumer and artifact map described below, including the separate `andalus` runtime repository and published JAR consumers.

## 1. Graph model comparison

| Concern | `andalus-workflow.graph` | `andalus-engine.execution` |
|---|---|---|
| Primary abstraction | Declarative graph of operations and data flow | Executable graph whose nodes own execution |
| Graph identity | Typed `ExecutionGraphId`, `GraphVersion` | `UUID` |
| Node identity | Typed `NodeId` | `UUID` |
| Node content | `NodeType`, optional operation descriptor, constraints and metadata | Type/name/status, config, timeout, retry policy, parallelizable flag |
| Node execution | Not embedded in graph node contract | `ExecutionNode.execute(GraphExecutionContext)` |
| Edge semantics | Typed edge, condition, binding and `DependencySemantics` | Condition, optional label and weight |
| Graph policies | `GraphConstraints` | `validate()`, start/end node queries and metadata |
| Scheduling | `GraphScheduler` computes ready set and graph state from node states | `ExecutionScheduler` schedules executable nodes and mutates execution state |
| Default implementation found | `DefaultExecutionGraph`, `DefaultGraphScheduler` | No implementation found by focused code search; absence from search is not proof of no downstream implementation |

### Canonical ownership

Use `tech.kayys.andalus.workflow.graph.ExecutionGraph` for declarative workflow dependency/data-flow graphs. Its `GraphScheduler` owns graph readiness and graph-state derivation. This is the best fit for agent plans that must be validated before execution and for workflow definitions that are executed by an engine/worker.

The `tech.kayys.andalus.execution.ExecutionGraph` family describes a different execution model: executable nodes carry their own asynchronous behavior and mutable status. It cannot be replaced by a declarative graph without defining operation adapters, state ownership, timeout/retry mapping, edge-condition semantics, serialization and lifecycle behavior.

## 2. Scheduler names and responsibilities

Three contracts must remain distinct until a call-path audit proves otherwise:

1. `tech.kayys.andalus.workflow.graph.GraphScheduler`: computes graph readiness, terminal completion and derived graph state from node-state snapshots.
2. `tech.kayys.andalus.execution.control.ExecutionScheduler`: admits/prioritizes whole executions across runtime capacity. It is used by execution-control composition and is not a graph scheduler.
3. `tech.kayys.andalus.execution.ExecutionScheduler`: schedules graph nodes against an `ExecutionGraph` and `ExecutionState`. It is separate from whole-execution admission and is not the same contract as `GraphScheduler`.

Do not consolidate these interfaces by name. A future adapter between graph scheduling APIs would need explicit state/identity mapping and conformance tests.

## 3. Focused source evidence

Inspected source files:

- `framework/andalus-engine/.../execution/ExecutionEngine.java`
- `framework/andalus-engine/.../execution/ExecutionGraph.java`
- `framework/andalus-engine/.../execution/ExecutionNode.java`
- `framework/andalus-engine/.../execution/ExecutionEdge.java`
- `framework/andalus-engine/.../execution/ExecutionScheduler.java`
- `framework/andalus-workflow/.../workflow/WorkflowEngine.java`
- `framework/andalus-workflow/.../workflow/graph/ExecutionGraph.java`
- `framework/andalus-workflow/.../workflow/graph/ExecutionNode.java`
- `framework/andalus-workflow/.../workflow/graph/ExecutionEdge.java`
- `framework/andalus-workflow/.../workflow/graph/GraphScheduler.java`
- `framework/andalus-workflow/.../workflow/graph/DefaultGraphScheduler.java`

Repository search found a concrete `DefaultExecutionGraph` implementation for the declarative workflow graph and tests using `DefaultGraphScheduler`. Focused search did not find a concrete implementation of the legacy `andalus-engine.execution.ExecutionGraph` or its `ExecutionScheduler`. GitHub code search is not a complete proof of non-use: reflection, generated sources, service loading, runtime wiring, published artifacts and external consumers remain to be checked.

The `ExecutionEngine` interface itself exposes agent, workflow and skill execution methods; it does not accept the legacy `ExecutionGraph` as a method parameter. This is evidence of a weakly integrated legacy graph surface, not sufficient evidence to remove it.

## 4. Required follow-up before code deprecation/removal

- Search the `andalus` runtime and Wayang repositories for fully qualified imports, implementations, adapters, CDI producers, service-loader entries, reflection strings and serialization codecs.
- Inspect all modules and tests, not only indexed code-search results.
- Inspect Maven dependency trees and packaged JAR contents for the legacy graph family.
- Identify external/public consumers and any persisted graph representation.
- Decide whether the legacy graph is retained as a distinct lower-level execution API, adapted to the declarative graph, or deprecated with a compatibility bridge.
- If deprecating, add a documented migration adapter and compile-time compatibility tests before setting `forRemoval` or deleting anything.

## 5. Current compatibility decision

This change is documentation-only. No graph interface, node/edge contract, scheduler, workflow engine, serialized type or runtime behavior is modified. No API is marked deprecated. The ownership clarification is intentionally conservative until downstream evidence is available.
