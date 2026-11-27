# ADR 0001: Platforms supported in v1

- Status: accepted
- Date: 2026-11-27
- Evidence: [capability matrix](../research/02-capability-matrix.md),
  [prior art](../research/01-prior-art.md)

## Context

The scope listed ten candidate platforms. Supporting all of them in v1 would repeat the mistake that
stalled earlier cross-platform attempts (TaterLib, Alexandria): breadth that cannot be maintained
through quarterly Minecraft releases.

## Decision

v1 ships adapters for:

- **Paper and Folia**, as one adapter. Folia's differences are reported as capabilities.
- **Fabric**
- **NeoForge**
- **Velocity**

**Quilt** gets no adapter. Quilt Loader runs Fabric mods and QSL is archived, so the Fabric runtime
is expected to work there. That has to be tested before Quilt is advertised.

Deferred, with the architecture keeping room for them:

- **Forge**: alive, but its ecosystem is a third of Fabric's on 26.x and it has no
  adventure-platform-mod build. Cheap to add once the shared mod tier exists.
- **Sponge**: added after a stable 26.x release. On 26.3 it has release candidates only.
- **Spigot**: only on demand. It needs shims for text, commands, items and the scheduler.

Not planned:

- **BungeeCord**: no Adventure, no Brigadier, no resource-pack API. Velocity covers the proxy features.
- **Waterfall**: end of life.

## Consequences

- Every v1 platform has native Brigadier. Paper, Folia, Velocity and Sponge have native Adventure,
  Fabric and NeoForge get it through adventure-platform-mod.
- One shared "mod tier" serves Fabric and NeoForge, and later Forge.
- Scoreboards are absent on Folia, so they must be an optional capability.
