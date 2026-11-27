# Research scope

Agreed before any research starts. Later stages refer back here; if a finding contradicts this
scope, the scope gets revised explicitly instead of drifting.

## Deliverables

Each stage is a separate document in `docs/research/`, reviewed before the next one begins.

1. **Prior art.** Existing approaches to cross-platform Minecraft code (multi-platform libraries,
   loader abstraction layers, hybrid servers, projects that ship one codebase to many platforms) and
   what each gets wrong or right for Pangea's goal.
2. **Capability matrix.** Feature × platform: supported through public API, possible only through
   mixins in an adapter, or impossible. This is the factual basis for "honest capabilities".
3. **API architecture.** Modules, threading model (Folia first), plugin loading and lifecycle,
   how proxies fit next to game servers, how the API tracks Minecraft releases.
4. **Risks and feasibility.** Performance, platform divergence, licensing, maintenance cost per
   platform, upstream churn.

Key decisions get their own ADR under `docs/adr/`.

## Fixed constraints

- **Minecraft versions:** only the current release, following new releases forward. No multi-version
  support.
- **Audience:** public open source for third-party developers. The API must be stable and
  documented; licensing of every platform API we touch matters.
- **Out of scope for v1:** Bedrock players / Geyser, running existing Bukkit or Fabric plugins on
  foreign platforms (Cardboard-style), world generation, new entity or block types (including
  Polymer-style server-side substitutes).

## Open questions the research must answer

- **Platforms.** Candidates: Paper, Folia, Spigot/Bukkit, Fabric, Quilt, NeoForge, Forge, Sponge,
  Velocity, BungeeCord/Waterfall. The research decides which of them are worth supporting in v1
  (e.g. whether a platform still ships builds for the current Minecraft release) and ranks them.
- **Delivery.** Separate runtime installed on the server, a library shaded into each plugin, or a
  hybrid. Compare and recommend.
- **Proxies.** Recommended starting point: a shared core (players, commands, chat, config,
  messaging) plus capability modules for world access. Alternatives get compared in stage 3.
- **Language and tooling.** Java vs Kotlin for the API and adapters, build tooling. Decided from the
  findings, not upfront.

## Reference scenarios

Used to check that the capability matrix and the API cover real plugins:

- homes / teleports;
- GUI shop built from chest inventories;
- permissions-aware chat formatting;
- region protection / claims (block break and place, interaction, entity damage events);
- sidebar scoreboards and boss bars;
- cross-server messaging through a proxy.

## Process

Staged: prior art → capability matrix → architecture → risks, with a review stop after each stage.
At most one or two research agents at a time; the main session owns the documents.
