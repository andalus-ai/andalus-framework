# Andalus Orchestration

The `andalus-orchestration` module coordinates agent execution across plans,
tasks, providers, tools, and workflow boundaries. It contains orchestration
contracts and default coordination support for multi-step agent work.

Use the orchestration API when a request spans multiple agent operations or
requires centralized lifecycle and result handling.


## Decision architecture

This module is the initial home for portable decision/orchestration contracts after reviewing existing API ownership. The framework should expose a small, composable deterministic Decision Engine and an optional Decision Model SPI. The Decision Model is advisory: its structured proposal must be validated and approved by deterministic policy, authorization and budget enforcement before a workflow is executable.

Do not duplicate existing inference/provider, workflow DAG, capability, security, or policy contracts. Keep deployment-specific bootstrap configuration and concrete inference adapters in the Andalus runtime. See [Decision Engine architecture](../../docs/architecture/DECISION_ENGINE.md).
