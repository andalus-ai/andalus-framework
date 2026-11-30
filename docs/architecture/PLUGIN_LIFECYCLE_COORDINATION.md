# Plugin lifecycle and capability publication

## Purpose

A plugin lifecycle transition and publication of the plugin's capabilities are one
runtime concern. A plugin must not be discoverable through the capability registry
before it has started successfully, and its capabilities must not remain discoverable
after a successful stop.

PluginLifecycleCoordinator composes the existing PluginLifecycleManager,
PluginRegistry, and PluginCapabilityRegistrar without making the registry itself
responsible for plugin startup or shutdown.

## Composition

\`\`\`mermaid
flowchart TD
    Caller[Runtime / Application] --> Coordinator[PluginLifecycleCoordinator]
    Coordinator --> Lifecycle[PluginLifecycleManager]
    Coordinator --> Registry[PluginRegistry]
    Coordinator --> Registrar[PluginCapabilityRegistrar]
    Registrar --> Discovery[PluginCapabilityDiscovery]
    Registrar --> Capabilities[MutableCapabilityRegistry]
\`\`\`

## Enable sequence

\`\`\`mermaid
sequenceDiagram
    participant App as Runtime
    participant C as Lifecycle Coordinator
    participant L as Lifecycle Manager
    participant R as Plugin Registry
    participant D as Capability Registrar
    participant CR as Capability Registry

    App->>C: enablePlugin(pluginId)
    C->>R: getPlugin(pluginId)
    R-->>C: Plugin
    C->>L: enablePlugin(pluginId)
    L-->>C: started
    C->>D: register(plugin)
    D->>CR: register capabilities
    CR-->>D: registered
    D-->>C: success
    C-->>App: enabled and published
\`\`\`

## Failure and disable semantics

- Enabling a plugin may activate its dependency closure; the coordinator publishes capabilities for every plugin that is ACTIVE after the transition, not only the requested root.
- If a later plugin in the activation order fails after dependencies have started, capabilities for the dependencies that remain ACTIVE are still published; a failed publication triggers rollback and cleanup.
- If capability registration fails after startup, the coordinator attempts to stop
  the plugin. A rollback failure is attached to the original registration failure
  as a suppressed exception.
- On disable, the coordinator stops the plugin first. It withdraws capabilities
  only after a successful stop. If stop fails, capabilities remain published because
  the plugin may still be running.
- A lifecycle manager may stop dependent plugins as part of disabling or unloading
  a dependency. The coordinator therefore reconciles every previously published
  provider in the pre-transition plugin set and withdraws capabilities for all
  providers now stopped or removed, not only the explicitly requested plugin.
- RuntimePluginManager uninstall delegates to `unloadPlugin`, not merely
  `disablePlugin`, before unregistering the plugin and closing its classloader.
- Per-plugin locks serialize enable, disable, and unload operations for one plugin;
  unrelated plugins can progress independently.
- Repeated enable calls do not duplicate capability registrations within the
  coordinator instance.
- Unload delegates resource/lifecycle teardown first and then withdraws any
  provider-owned capabilities.

## Wiring

Compose the coordinator at the runtime composition root and pass it anywhere a
PluginLifecycleManager is expected:

\`\`\`java
PluginCapabilityRegistrar registrar =
        new PluginCapabilityRegistrar(capabilityRegistry);

PluginLifecycleManager coordinatedLifecycle =
        new PluginLifecycleCoordinator(
                defaultLifecycleManager,
                pluginRegistry,
                registrar);

RuntimePluginManager pluginManager =
        new RuntimePluginManager(loader, pluginRegistry, coordinatedLifecycle);
\`\`\`

The coordinator is optional for applications that do not expose plugin-provided
capabilities. It is deliberately an adapter over existing contracts, not a new
product-specific runtime subsystem.

## Operational boundary

The coordinator's provider publication set is process-local. The capability
registry remains the source of truth for current provider visibility. Durable
plugin state, crash recovery, cross-process lifecycle coordination, and distributed
leases are separate concerns and are not implied by this class.
