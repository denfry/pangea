# ADR 0002: Licensing

- Status: accepted
- Date: 2026-11-27
- Evidence: [risks, R2](../research/04-risks.md#r2-licensing)

## Context

Pangea's adapters link platform APIs with different licenses:

| Platform API | License |
|---|---|
| paper-api, Folia | GPL-3.0, inherited from Bukkit |
| Velocity API | MIT |
| Fabric API and Loader | Apache-2.0 |
| NeoForge | LGPL-2.1 |

The public API depends only on Adventure and Brigadier, both MIT.

## Decision

- `pangea-platform-paper` is licensed **GPL-3.0**, because it links paper-api.
- Every other module is licensed **MIT**: `pangea-api`, `pangea-runtime`, `pangea-testkit`,
  `pangea-platform-mod`, and the Fabric, NeoForge and Velocity adapters.

## Consequences

- Plugin authors choose any license. Their plugins link only `pangea-api`, Adventure and Brigadier,
  never an adapter.
- A distributed Paper runtime jar is a GPL-3.0 combined work. That is allowed, because MIT code may be
  combined into it.
- External contributions to the Paper adapter are GPL-3.0. Contributions everywhere else are MIT.
- This is an engineering reading of the licenses, not legal advice.
