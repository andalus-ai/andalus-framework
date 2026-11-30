# Andalus MCP — Wayang compatibility bridge

This module adapts discovered MCP tools to Wayang's `AgentSkill` and `SkillRegistry` contracts. It is an optional cross-project compatibility adapter, not part of the portable Andalus Framework default build.

## Build boundary

The module is excluded from the default Framework reactor because it requires the Wayang `agent-spi` snapshot artifact. Build it explicitly with the `wayang-mcp-compat` profile after installing the matching Wayang SPI artifact locally:

```bash
mvn -Pwayang-mcp-compat -pl framework/andalus-mcp -am test
```

The adapter depends on `tech.kayys.wayang:agent-spi`; it does not require `wayang-skill-spi`. Product-specific integrations should depend on the smallest SPI artifact they actually use.

## Scope

- HTTP and STDIO MCP transports
- MCP JSON-RPC tool discovery and invocation
- Mapping MCP tools to Wayang AgentSkill instances
- Registration and lifecycle bridging through Wayang SkillRegistry

Portable Framework skill contracts live in `andalus-skill`. Do not add Wayang types to those contracts or make this adapter a transitive dependency of core Framework modules.
