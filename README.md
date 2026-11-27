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

Early and unstable (API 0.1). A first vertical slice runs one plugin jar (a homes plugin) unchanged
on Paper, Folia, Fabric and NeoForge 26.3, with its proxy part on Velocity, checked by a bot that
plays it through a vanilla client. See
[docs/research/05-vertical-slice.md](docs/research/05-vertical-slice.md) for what is verified and
what is not, [docs/research](docs/research) for the research behind the design, and
[docs/adr](docs/adr) for decisions.

```sh
export JAVA_HOME=<JDK 25>
./gradlew build
scripts/smoke-paper.sh && scripts/smoke-fabric.sh && scripts/smoke-neoforge.sh && scripts/smoke-velocity.sh
scripts/conformance.sh paper   # or folia, fabric, neoforge, velocity: a vanilla-protocol bot plays homes
```
