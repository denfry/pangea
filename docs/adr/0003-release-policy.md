# ADR 0003: Runtime release policy

- Status: accepted
- Date: 2026-11-27
- Evidence: [risks, R1](../research/04-risks.md#r1-release-cadence)

## Context

Minecraft ships about every 12 weeks. On 26.3 the platforms followed very differently:

| Platform | Availability on 26.3 |
|---|---|
| Fabric API | built on the release candidate, the day before the release |
| Paper | first build on release day, first stable build 26 days later |
| Folia | first stable build 61 days later |

A single release that waits for the slowest platform would have held every platform back by
two months.

## Decision

- The runtime is released **per platform**, within days of that platform's own build for a new
  Minecraft version.
- Each runtime release has **the same stability level as the platform beneath it**. Fabric can ship
  stable on release day. Paper ships experimental until Paper is stable. Folia ships when Folia
  does. Pangea never claims to be more stable than its platform.
- **CI runs the conformance suite on Minecraft pre-releases**, so a release is a version bump
  rather than a port.
- **No auto-updates.** Admins update the runtime explicitly.

## Consequences

- Plugin authors see Pangea availability differ by platform for a few weeks after each Minecraft
  release. `/pangea` and the docs show the per-platform status.
- The release-day requirement in [03-architecture.md §1](../research/03-architecture.md#1-delivery-model-adr)
  is replaced by this policy.
