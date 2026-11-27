# Stage 1: prior art

Research date: 2026-11-27. Current Minecraft release: 26.3 (Paper lists 26.3 as latest; Fabric API
and Sponge already build 26.4 snapshots). Status facts come from GitHub (`gh api`), Modrinth's
version API and project sites on that date. Anything not checked against a primary source is marked
*unverified*. Scope and constraints: [00-scope.md](00-scope.md).

## Verdict

Nobody ships what Pangea describes: one public, stable API with one jar that runs unchanged on the
Bukkit family, the mod loaders and proxies, using only public platform APIs. The space has three kinds of
neighbours:

1. **Direct attempts** at a cross-platform plugin API. They exist, but they are small, alpha or stalled.
   The most complete one, TaterLib, already ships one jar per Minecraft version that loads on every
   platform. So the single-jar mechanism is achievable. Breadth is what killed these projects.
2. **Mature multi-platform plugins** (LuckPerms, spark, WorldEdit, BlueMap, Chunky, Plan). Each
   builds a small project-private abstraction plus per-platform bootstraps and ships per-platform
   jars. They prove the adapter shape works and show where it hurts: scheduling on Folia, worlds and
   entities, events.
3. **Hybrid servers** (Arclight, Cardboard, Youer, Ketting, Magma). They patch a platform to host
   foreign plugins. This is exactly what Pangea rejects. Their history is the evidence for that choice.

The niche is open. The risks it carries are known and specific: an unproven one-jar loader, version
churn, Folia semantics and scope creep. None of them looks fatal, but the one-jar mechanism needs a
spike before the API design hardens.

## 1. Direct attempts at "write once, run everywhere"

| Project | Platforms | Model | Status | License |
|---|---|---|---|---|
| [TaterLib](https://github.com/p0t4t0sandwich/TaterLib) | Bukkit, Bungee, Fabric, Forge, NeoForge, Sponge, Velocity | One jar per MC version, loads on all platforms (latest release has 20 jars, e.g. `taterlib-1.10-1.1.0.jar`) | Last release v1.1.0 on 2024-02-27; version tables stop at 1.21.4; last commit 2026-02-10; README admits missing abstractions | MIT |
| [MagicUtils](https://modrinth.com/mod/magicutils) | Bukkit/Paper/Folia, Bungee, Velocity, Fabric, Quilt, NeoForge | Shared SDK, apparently a bundle per platform (*unverified*) | Alpha; about 300 downloads; MC 1.20 to 26.2 | MPL-2.0 |
| [Platform Abstraction Layer](https://github.com/plan-player-analytics/Platform-abstraction-layer) (Plan) | Spigot, Folia, Sponge, Nukkit, Bungee, Velocity; no mod loaders | Library | 2 stars, pushed 2026-09-24; its predecessor Abstract-Plugin-Framework was archived in 2021 | MIT |
| [Alexandria](https://github.com/aecsocket/alexandria) | Paper, Fabric | API + implementations | Dead since 2023-07 | MIT |
| [Osmium](https://github.com/kmecpp/Osmium) | Bukkit, Sponge, Bungee | Library | Low activity | GPL-3.0 |
| [MultiPlatformCore](https://github.com/AuraDevelopmentTeam/MultiPlatformCore) | several | Each platform isolated in its own classloader | Dead since 2024-04 | MIT |

**Lessons**

- TaterLib proves that one jar can carry several platform adapters and load on each of them. How
  it does that (entry points for every platform in one jar, adapters selected at runtime) is worth
  reading in detail before Pangea's own spike.
- Every stalled attempt tried to cover many Minecraft versions as well as many platforms. TaterLib
  went from Beta 1.7.3 to 1.21.4 across seven platform families and stopped. Pangea's
  "current release only" rule is the main thing that separates it from these projects. It should
  stay non-negotiable.
- None of them is an API that third parties build on at scale. Adoption, not just engineering, is
  the open problem.

## 2. Sponge: the original "one API, many hosts"

[Sponge](https://github.com/SpongePowered/Sponge) (MIT) defines SpongeAPI and implements it as
SpongeVanilla, SpongeForge and SpongeNeo. The implementations mix into Minecraft itself.

- **Status.** The latest GitHub release is v17.0.0 (2026-01-11). SpongeVanilla has 26.3 builds on
  API 21 as non-recommended release candidates, plus 26.4 snapshots
  ([downloads API](https://dl-api.spongepowered.org/v2/groups/org.spongepowered/artifacts/spongevanilla)).
  Development tracks Minecraft closely, but stable releases lag.
- **Why it is not Pangea.** Sponge is a server platform. Admins have to switch to it, and it has no
  Paper or Folia story. The Bukkit ecosystem never moved over, and it went through more than ten
  incompatible API generations (api-8 … api-22).
- **What to take.** Its API design (events with causes, data, transactions, registries) is a
  reference. Sponge is also a *candidate target platform*: LuckPerms, spark, WorldEdit, Chunky and
  BlueMap all ship Sponge modules. Whether it earns a slot in v1 is decided in stage 2.

## 3. How mature multi-platform plugins are built

| Project | License | Platforms (verified) | Notable |
|---|---|---|---|
| [LuckPerms](https://github.com/LuckPerms/LuckPerms) | MIT | Bukkit, Paper, Folia, Spigot, Bungee, Waterfall, Velocity, Fabric, Forge, NeoForge, Sponge; 26.3 builds on Modrinth | `common` + bootstrap per platform; `SchedulerAdapter`, `FoliaSchedulerAdapter` |
| [spark](https://github.com/lucko/spark) | GPL-3.0 | Modrinth: Fabric, Forge, NeoForge, Quilt on 26.1.2–26.3; repo also has Bukkit, Paper, Bungee, Velocity, Sponge modules | `spark-common` + `spark-minecraft` (shared MC tier) + platform modules |
| [WorldEdit](https://github.com/EngineHub/WorldEdit) | GPL-3.0 | Bukkit/Paper/Folia on 26.3; repo has Fabric, NeoForge, Sponge, CLI | `Platform`, `Capability`, `Preference`, `PlatformManager` |
| [BlueMap](https://github.com/BlueMap-Minecraft/BlueMap) | MIT | Paper, Fabric, Sponge and others on 26.3 | Pure-Java `core` that also runs as a CLI; Folia isolated in one `FoliaSupport` class |
| [Chunky](https://github.com/pop4959/Chunky) | GPL-3.0 | Bukkit, Paper, Fabric, Forge, NeoForge, Sponge on 26.3 | Minimal own `World`/`Player`/`Sender` interfaces |
| [Plan](https://github.com/plan-player-analytics/Plan) | LGPL-3.0 | Bukkit, Folia (own module), proxies, Fabric | Separate `folia` module instead of reflection |

**The shared shape.** Every one of them has a common core with no platform imports, small
project-owned interfaces (sender, scheduler, config, event bus, world) and a thin bootstrap per
platform. Several add a middle tier for code shared by all Minecraft-based mod platforms
(`spark-minecraft`, `worldedit-core-mc`, `mod-shared` in adventure-platform-mod). None of them ships
one jar for all platforms. They publish one artifact per platform.

**Where it hurts**, in order of how much evidence there is:

1. **Scheduling under Folia.** LuckPerms needs a dedicated adapter. WorldEdit, BlueMap and Chunky isolate
   Folia in special classes. Plan has a separate module. PacketEvents carries its own scheduler shim.
   The LuckPerms shape is the right one: run work *in the context of* a sender, entity or location,
   instead of "sync vs async".
2. **Worlds and entities.** Nobody abstracts these deeply. Chunky defines the minimum, and WorldEdit
   needs version-specific internals per platform.
3. **Events.** LuckPerms has its own event bus and does not map platform events. Architectury maps a
   curated list. Sponge's rich model sits at the heavy end.
4. **Permissions.** Always delegated to a native backend, such as Bukkit permissions, LuckPerms or
   [fabric-permissions-api](https://github.com/lucko/fabric-permissions-api) (MIT, v0.7.2 on
   2026-11-26). Nobody invents a permission store.
5. **Inventories.** None of the projects reviewed abstracts them. Pangea's "inventories as menus"
   promise has no precedent to copy, which makes it a stage 2 question.

**WorldEdit already has "honest capabilities".** Its `Capability` + `Preference` model registers
several platforms and picks one per capability. That is the closest existing design to Pangea's
principle and should be studied before designing our own. It is GPL, so we study the design and do
not copy code.

## 4. Building blocks Pangea could reuse

| Library | What | Status | License | Recommendation |
|---|---|---|---|---|
| [Adventure](https://github.com/KyoriPowered/adventure) | Text, audiences, titles, boss bars, sounds, MiniMessage | 5.2.0 on 2026-06-27 | MIT | Strong candidate for the public text API. Paper, Velocity and Sponge implement it natively |
| [adventure-platform-mod](https://github.com/PaperMC/adventure-platform-mod) | Adventure on Fabric/NeoForge | 7.2.0 on 2026-09-16 | MIT | Use for mod-loader adapters |
| [adventure-platform](https://github.com/PaperMC/adventure-platform) | Adventure on Spigot/Bungee | **Archived** 2026-05-18; Bungee/Spigot implementations unmaintained | MIT | Do not depend on it. Spigot/Bungee need our own thin renderer or a "limited" capability |
| [cloud](https://github.com/Incendo/cloud) + [cloud-minecraft](https://github.com/Incendo/cloud-minecraft) + [cloud-minecraft-modded](https://github.com/Incendo/cloud-minecraft-modded) | Command framework with per-platform managers | core 2.1.0 (2026-07-20); modded repo pushed 2026-11-27 | MIT | Candidate command engine, vs. a Pangea-owned API over Brigadier. Decided in stage 3. Folia safety of its Bukkit executors is *unverified* |
| [Configurate](https://github.com/SpongePowered/Configurate) | Config (YAML, HOCON, JSON…) | 4.2.0 on 2025-02-26, active | Apache-2.0 | Safe to reuse |
| [PacketEvents](https://github.com/retrooper/packetevents) | Cross-platform packets | 2.14.0 on 2026-09-23 | GPL-3.0 | Do not bundle. Packets are outside Pangea's core scope anyway |
| [Architectury API](https://github.com/architectury/architectury-api) | Fabric/NeoForge common API | 26.3 builds (2026-11-24) | LGPL-3.0 | Do not depend on it. Copy the build pattern (common + per-loader, Loom is MIT) |

**Licensing.** If Pangea uses a permissive license (MIT or Apache-2.0; decided in stage 4), its
bundled dependencies must stay in the MIT/Apache set above. GPL projects (spark, WorldEdit, Chunky,
PacketEvents, Velocity itself) are design references only. LGPL ones (Architectury, Plan, Polymer)
may at most be optional runtime dependencies. Coding against GPL platform APIs such as Velocity or
Bukkit inside our adapters is a separate question, and it gets a proper answer in stage 4. This is
an engineering reading, not legal advice.

## 5. Hybrid servers: the approach Pangea rejects

| Project | What | Status |
|---|---|---|
| [Arclight](https://github.com/IzzelAliz/Arclight) | Bukkit/Paper API on Forge/NeoForge/Fabric via mixins | Active, GPL-3.0, separate branches per MC version |
| [Cardboard](https://github.com/CardboardPowered/cardboard) | Bukkit/Paper API on Fabric | Active on 26.1.2; 26.3 "TBD"; 202 open issues |
| [Youer](https://github.com/MohistMC/Youer) | NeoForge + Paper/Purpur API (Mohist successor) | Active on 26.3 |
| [Ketting](https://github.com/kettingpowered/Ketting-1-20-x) | Forge + Bukkit, 1.20.1 | Old MC line only |
| [Magma-Neo](https://github.com/magmafoundation/Magma-Neo) | NeoForge + Spigot, 1.21.1 | No releases |
| [Mohist](https://github.com/Mohist-Community/Mohist) (original) | Forge hybrid | Archived 2021 |

Documented failure modes
([Madeline Miller, "hybrid servers"](https://madelinemiller.dev/blog/minecraft-hybrid-servers), a
secondary source updated 2024):

- Bukkit's API hard-codes vanilla blocks, entities and biomes, so plugins can't see modded content.
- Protection plugins become unreliable.
- Hybrids patch plugins and mods they don't understand.
- Plugin authors refuse support on hybrids.
- Some distribute modified third-party plugin copies, which is a security problem.

Each hybrid is tied to one loader and one Minecraft line, and each needs per-version branches.

**Lessons**

- Pangea's "no patching" principle is well founded. Keeping it also means Pangea plugins never meet
  the "unsupported on hybrids" stigma, as long as each adapter behaves like a normal plugin or mod.
- [Ignite](https://github.com/vectrix-space/ignite) (MIT) is a mixin loader that replaces the
  Paper/Velocity launcher. It is a platform patcher, so it is out for the same reason.

## 6. Folia

Sources: [Folia overview](https://docs.papermc.io/folia/reference/overview),
[Paper's Folia support guide](https://docs.papermc.io/paper/dev/folia-support),
[Folia README](https://github.com/PaperMC/Folia).

- **Model.** The world is split into regions that tick in parallel and merge or split dynamically.
  Region data may only be touched by the owning thread. A global region owns game rules, weather,
  world border and console commands.
- **Schedulers.** Global, region (by location), entity (follows the entity across regions) and
  async. They also work on plain Paper, so one code path serves both. Plugins opt in with
  `folia-supported: true`.
- **What Folia removes.** All scoreboard API, world load/unload, most portal and respawn API, the
  `BukkitScheduler`, and synchronous `Entity#teleport` (replaced by `teleportAsync`). Folia is not
  merging into Paper "for the foreseeable future" and tells users to expect compatibility "at 0".
- **Compatibility libraries.** [FoliaLib](https://github.com/TechnicallyCoded/FoliaLib) (MIT, early
  stage, breaking changes) and [UniversalScheduler](https://github.com/Anon8281/UniversalScheduler)
  (MIT, Bukkit only, last push 2025-06). FoliaLib's `runNextTick()` uses the global scheduler on
  Folia, which is unsafe for player or block changes. It shows how a "main thread" API leaks into
  wrong behaviour.

**What this means for Pangea's design**

- The scheduler API takes an *execution context*: global, region(location), entity(entity) or
  async. It never offers a bare "main thread".
- On Fabric, NeoForge, Spigot and Sponge every context maps to the single server thread. The API
  says so (`regionized = false`) and does not fake parallelism.
- Cross-region operations (teleport, anything touching two regions) are asynchronous by contract on
  every platform. That keeps behaviour identical whether or not the platform is regionised.
- Scoreboards are in Pangea's own README as a vanilla-client feature, yet Folia removes the whole
  API. Stage 2 has to say what "scoreboards on Folia" means: unsupported, or done some other way.

## 7. Proxies

- **Velocity** ([repo](https://github.com/PaperMC/Velocity), GPL-3.0) is active, v4.3.1 on
  2026-10-27. It is the primary proxy.
- **BungeeCord** ([repo](https://github.com/SpigotMC/BungeeCord)) is still active (build b2114 on
  2026-11-21).
- **Waterfall** has reached end of life
  ([README](https://github.com/PaperMC/Waterfall): "no longer maintained", points to Velocity). It
  drops off the candidate list. BungeeCord stays a candidate for stage 2.
- **Cross-server messaging.**
  [Plugin messaging](https://docs.papermc.io/velocity/developers/plugin-messaging) rides on a
  connected player. It cannot deliver when nobody is online, and backends must treat messages as
  spoofable unless only the proxy can send them. Broker-based messaging (Redis libraries such as
  [ValioBungee](https://github.com/ProxioDev/ValioBungee), EPL-1.0) needs infrastructure the admin
  must run.
- **Implication.** One messaging interface with two honest backends: plugin messaging, which needs
  an online player, and an optional broker. Messages from untrusted directions are authenticated.

## 8. Adjacent precedents

- **[Polymer](https://github.com/Patbox/polymer)** (LGPL-3.0, active on 26.3) shows server-side
  content for vanilla clients is workable with an auto-hosted resource pack. It is out of scope for
  v1, but relevant if "items with resource packs" ever needs pack hosting.
- **[Minestom](https://github.com/Minestom/Minestom)** (Apache-2.0) is a library for writing your own
  server, not a plugin host. It is not a target.

## Inputs to the next stages

**Stage 2 (capability matrix)** must settle:

- Platform shortlist. Waterfall is out. Still open: Spigot (no Adventure, no Folia schedulers),
  BungeeCord, Forge, Quilt (spark ships Quilt builds), and Sponge (stable releases lag the current
  MC).
- Inventories-as-menus and scoreboards on every target, Folia especially.
- Permission backends per platform, including what plain Fabric/NeoForge offer without LuckPerms.
- Text: native Adventure vs. adapter vs. our own renderer per platform.

**Stage 3 (architecture)** starts from:

- core + per-platform adapters + a shared "mod" tier for Fabric/NeoForge (Quilt/Forge if kept);
- a scheduler built on execution contexts, as above;
- typed capabilities modelled after WorldEdit's `Capability`/`Preference`, but queryable by plugins;
- delivery: runtime, shaded library or hybrid. TaterLib's one-jar-per-MC-version layout is the
  first data point;
- commands: cloud vs. own API over Brigadier;
- Adventure as the public text type.

**Spike to run before stage 3 is finalised:** one jar that boots as a Paper plugin, a Fabric mod
and a NeoForge mod, and selects its adapter at runtime. It must check mod-metadata coexistence
(`plugin.yml`/`paper-plugin.yml`, `fabric.mod.json`, `neoforge.mods.toml`), classloading and
mixin config isolation.

## Unverified

- MagicUtils' build layout.
- Banner and current Mohist status (repo 404 / archived).
- Folia safety of cloud's Bukkit executors.
- Exact licensing of WorldEdit's sub-parts (GitHub reports NOASSERTION).
- spark's Paper/Folia support on 26.3 (its Modrinth page lists only mod loaders).
- Forum and Reddit discussions of similar projects: searches returned nothing relevant, which is not
  proof that nothing exists.
