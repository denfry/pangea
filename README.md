# Pangea

Write a Minecraft plugin or mod once, run it on every server platform.

A developer writes, say, a homes plugin against the Pangea API and ships one jar. The same jar runs on
Paper, Folia, Fabric, NeoForge and on proxies such as Velocity. There is no second project per
platform and no worrying about which one a server uses.

## Principles

- **No patching of platforms.** Pangea runs as an ordinary plugin or mod on each platform and uses
  only that platform's public API (plus mixins inside its own adapters on mod loaders). It does not
  fork Paper or patch the server the way hybrid servers do.
- **Vanilla clients.** Anything a Pangea plugin does has to work for a player with a vanilla client:
  commands, events, inventories used as menus, items with components and resource packs, boss bars,
  data, and scoreboards where the platform allows them (Folia does not). New client-side content is
  out of scope.
- **Honest capabilities.** When a platform cannot do something, the API says so; it does not pretend.
- **Threading is designed for Folia first.** An API that is correct on regionised threads is correct
  everywhere; the reverse does not hold.

## Status

Research done, design proposed; no code yet. See [docs/research](docs/research) and the decisions in
[docs/adr](docs/adr). Next step: a vertical slice (a homes plugin running unchanged on Paper, Folia,
Fabric, NeoForge and Velocity) that has to pass the gates in
[04-risks.md](docs/research/04-risks.md#gates-for-the-vertical-slice) before the API is frozen.
