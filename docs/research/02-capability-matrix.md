# Stage 2: capability matrix

Research date: 2026-11-27, Minecraft 26.3. Sources: platform source trees and javadocs (Paper, Folia,
Spigot, Velocity, BungeeCord, Fabric API, NeoForge, Forge, SpongeAPI), release metadata from
fill.papermc.io, Modrinth, the NeoForge/Forge mavens and the Sponge downloads API. No server was
run. Every cell is read from source or docs, never from a test. The one-jar spike
([01-prior-art.md](01-prior-art.md#inputs-to-the-next-stages)) is where loading behaviour gets
tested. Previous stage: [01-prior-art.md](01-prior-art.md).

## Legend

| Mark | Meaning |
|---|---|
| **N** | Native public API of the platform or loader |
| **V** | No loader API needed: the adapter calls vanilla classes directly (mod loaders only) |
| **M** | Needs a mixin inside Pangea's own adapter (mod loaders only; allowed by the principles) |
| **P** | Partial. The gap is in the notes |
| **X** | Not possible through public API, or not applicable (e.g. world features on a proxy) |
| **?** | Not verified |

Quilt is not a column: QSL is archived, and Quilt Loader runs Fabric mods. See
[platform verdicts](#platform-verdicts).

## Platform liveness on 26.3

| Platform | 26.3 status | Evidence |
|---|---|---|
| Paper | Stable (build 263, 2026-11-26) | `fill.papermc.io/v3/projects/paper/versions/26.3/builds` |
| Folia | Stable (build 28, 2026-11-24) | `fill.papermc.io/v3/projects/folia/versions/26.3/builds` |
| Spigot | Builds via BuildTools only (`hub.spigotmc.org/versions/26.3.json`) | Spigot-API 26.3 javadocs |
| Fabric | Stable: Loader 0.20.1, Fabric API 0.166.2+26.3 | Modrinth, `meta.fabricmc.net` |
| Quilt | Loader live; QSL/QFAPI archived since 26.1 | `QuiltMC/quilted-fabric-api` README |
| NeoForge | Stable: 26.3.0.118 | `maven.neoforged.net` |
| Forge | Live: 26.3-66.1.9, default branch `26.3` | `files.minecraftforge.net` |
| Sponge | Release candidates only (`26.3-21.0.0-RC2815`). Last recommended build is for 1.21.10 | `dl-api.spongepowered.org` |
| Velocity | Stable: 4.3.1 (Java 25+) | GitHub releases |
| BungeeCord | Live: b2114, 26.3 protocol support | GitHub |
| Waterfall | End of life | README |

Mods tagged for 26.3 on Modrinth: Fabric 11,026, NeoForge 6,251, Quilt 3,092 (mostly Fabric mods),
Forge 3,056. At 1.21.1 NeoForge led (22,961 vs Fabric 20,669). Since the 26.x switch Fabric leads
by a wide margin.

## The matrix

| ID | Capability | Paper | Folia | Spigot | Fabric | NeoForge | Forge | Sponge | Velocity | Bungee |
|---|---|---|---|---|---|---|---|---|---|---|
| F01 | Metadata & lifecycle | N | P¹ | N | N | N | N | N | N | N² |
| F02 | Scheduler with execution contexts | N | N | P³ | V | V | V | N | P⁴ | P⁴ |
| F03 | Commands (Brigadier, completion, permission) | P⁵ | P⁵ | P⁶ | N | N | N | N | N | P⁶ |
| F04 | Permission checks | N | N | N | N | N | N | N | N | P |
| F05 | Adventure text, titles, action bar, boss bars, sounds | N | N | P⁷ | P⁸ | P⁸ | P⁷ | N | N | P⁷ |
| F06 | Chat: observe / modify / cancel | N | N | P | P⁹ | N⁹ | ? | N | P¹⁰ | P |
| F07 | Join/quit, UUID, name, locale, gamemode, health, kick | N | N | N | N | N | N | N | P¹¹ | P¹¹ |
| F08 | Teleport (cross-world) | N | N¹² | P¹² | V | V | V | N | X | X |
| F09 | Block break/place/interact, cancellable | N | N | N | P¹³ | N | N? | N | X | X |
| F10 | Entity damage, cancellable | N | N | N | N | N | N? | N | X | X |
| F11 | Player move | N | N | N | M | M | M | N | X | X |
| F12 | Chest inventories as menus | N | N? | P¹⁴ | V | V | V | N | X | X |
| F13 | Item stacks with data components | N | N | P¹⁵ | V | V | V | N | X | X |
| F14 | Persistent data (items, entities, chunks, worlds) | N¹⁶ | N¹⁶ | P | N | N | P? | N | X | X |
| F15 | Resource pack send + status | N | N | P | P¹⁷ | P¹⁷ | P¹⁷ | N | N | X |
| F16 | Sidebar / teams, per player | N | **X**¹⁸ | N | P¹⁹ | P¹⁹ | P¹⁹ | N | X | X |
| F17 | World access | N | P²⁰ | N | V | N | N? | ? | X | X |
| F18 | Spawn vanilla entities | N | P²⁰ | N | V | V | V | N | X | X |
| F19 | Data folder / config | N | N | N | N | N | N | ? | N | P |
| F20 | Service registry between plugins | N | N | N | P | P? | ? | N | X | X |
| F21 | Plugin messaging with a proxy | N | N | N | N²¹ | N²¹ | ? | N | N | N |
| F22 | Proxy: switch server, server list, network players | X | X | X | X | X | X | X | N | N |
| F23 | Economy integration | P²² | ? | P²² | ? | ? | ? | N | X | X |

### Notes

1. Plugins must declare `folia-supported: true` or Folia refuses to load them.
2. BungeeCord reads `bungee.yml` and falls back to `plugin.yml` (`PluginManager`, verified). A
   combined jar that carries a Paper `plugin.yml` but no `bungee.yml` would be loaded by BungeeCord
   with the Paper main class.
3. Spigot has only `BukkitScheduler`. Region and entity contexts have to collapse onto the main
   thread.
4. Proxy schedulers are async thread pools. Region and entity contexts don't exist there and aren't
   needed.
5. Paper's Brigadier registrar (`Commands#register` inside `LifecycleEvents.COMMANDS`) runs at
   lifecycle points. Registering at an arbitrary moment goes through the Bukkit `CommandMap` plus
   `Player#updateCommands()`. On Folia, many vanilla commands (`/scoreboard`, `/team`, `/bossbar`,
   `/data`…) are disabled, and `dispatchCommand` only works for entity or console senders.
6. No Brigadier API for plugins. Spigot commands come from `plugin.yml` or reflection on the command
   map. BungeeCord has its own `Command` class.
7. No Adventure (Spigot, BungeeCord use `BaseComponent`). Forge has no adventure-platform-mod build.
   Pangea would need its own Adventure-to-native bridge. The Bungee/Spigot part of the old
   adventure-platform is archived.
8. adventure-platform-mod 7.2.0 converts components. Titles, action bar, boss bars (`ServerBossEvent`)
   and sounds are vanilla packets.
9. Fabric's `ServerMessageEvents.ALLOW_CHAT_MESSAGE` can cancel but not modify. Modification needs a
   mixin, or cancel-and-rebroadcast, which drops the player's signature. NeoForge's
   `ServerChatEvent#setMessage` exists. What it does to signed-chat status is unverified on every
   platform.
10. Velocity: denying a signed chat message kicks the player (`PlayerChatEvent` javadoc). The proxy can
    observe chat but cannot cancel or modify it.
11. A proxy has no gamemode or health.
12. Folia: `Entity#teleport` throws, only `teleportAsync` works. Spigot: only the synchronous
    `teleport`.
13. Fabric: player breaks (`PlayerBlockBreakEvents`) and player placement (`BlockEvents.USE_ITEM_ON`,
    new in Fabric API) are cancellable. Placements by dispensers, pistons, fluids or entities have no
    event and need mixins. Whether NeoForge/Forge events cover those paths is unverified too.
14. Spigot inventory titles are `String`. `MenuType` exists, but its builder was not checked.
15. Spigot has only `ItemMeta` setters (name, lore, item model, custom model data, glint), with no
    generic data component API.
16. No persistent data on plain blocks (only `TileState`). Chunk-level PDC is the substitute.
17. Sending a pack is a vanilla packet. The client's status response has no loader event, so it needs
    a mixin.
18. **Folia throws `UnsupportedOperationException` on every scoreboard entry point**
    (`getNewScoreboard`, `setPlayerBoard`, `registerNewObjective`, `registerNewTeam`, `clearSlot`;
    verified in `paper-patches/features/0002-Region-Threading-Base.patch`). Paper has no public
    packet API, so under the no-patching principle there is no workaround.
19. Vanilla has one global `ServerScoreboard`. Per-player sidebars mean sending scoreboard packets
    directly. That is feasible and shared by all mod loaders.
20. Folia: block reads and writes and entity spawns only on the region that owns the location.
    `createWorld`/`unloadWorld` throw.
21. Fabric: `ServerPlayNetworking`. NeoForge: `PayloadRegistrar.optional()`. Velocity modern
    forwarding needs FabricProxy-Lite on Fabric. No equivalent was found for NeoForge or Forge
    (unverified).
22. Nothing native. Vault (dormant since 2020) or its forks. Sponge has `EconomyService`. No
    cross-loader standard exists on Fabric or NeoForge.

## What the matrix says

**1. Three platforms cover the README almost completely.** Paper, Fabric and NeoForge reach every
reference scenario, either natively or through vanilla calls in the adapter. The gaps are four:
player move on mod loaders (one mixin), modifying chat (signed chat, everywhere), per-player
scoreboards on mod loaders (packets) and economy (nowhere standard).

**2. Folia breaks one promise in the README.** The README lists scoreboards among the things that
work for vanilla clients. On Folia the whole scoreboard API throws, and the no-patching principle
rules out workarounds. This is the honest-capabilities case in its purest form. The API must expose
scoreboards as a capability that can be absent, and Folia must report it as absent. Boss bars and
the action bar still work on Folia and are the natural fallbacks, but switching to them is the
plugin's decision, not the API's. The README wording needs a fix in stage 3.

**3. The mod-loader side is mostly vanilla.** Since 26.1 Minecraft ships unobfuscated, and Fabric,
NeoForge and Forge all use Mojang names with no remapping. Menus (`ChestMenu`, `SimpleMenuProvider`),
item components, teleport, worlds, entity spawning and packets (titles, boss bars, per-player
sidebars, resource packs) are plain vanilla calls. One shared "mod tier" with one mixin set
(move, resource-pack status, chat modification if we want it) can serve every loader. Each loader
adapter is left with metadata, lifecycle and event wiring, config directory and networking
registration. Caveat: NeoForge and Forge patch vanilla classes, so each mixin needs testing per
loader.

**4. Paper and the mod tier differ in kind, not only in coverage.** On Paper a menu click is a
Bukkit `InventoryClickEvent` with Bukkit's semantics. On the mod tier Pangea implements click
handling itself on top of `ChestMenu`. The same goes for block events, where Bukkit's event set is
richer than the loaders' hooks. Identical behaviour across platforms therefore takes conformance
tests: one test suite run against every adapter. This matters more than any single cell in the
table.

**5. Threading.** Paper and Folia share one scheduler API (global, region, entity, async), so one
adapter serves both. Fabric, NeoForge, Forge, Spigot and Sponge collapse every context onto the
server thread. Proxies are async-only and have no world contexts. Teleport is asynchronous on Folia
by necessity. Making it asynchronous everywhere costs the other platforms nothing.

**6. Chat modification is a trap on every platform.** Signed chat means a modified message is no
longer the player's signed message. Velocity kicks the player if you deny one. The safe cross-platform
primitives are: observe; cancel (backend only); and decorate per viewer, as Paper's `ChatRenderer`
does. "Rewrite what the player said" should not be a portable promise.

**7. Text.** Adventure is native on Paper, Folia, Velocity and Sponge, and available on Fabric and
NeoForge through adventure-platform-mod. Spigot, Forge and BungeeCord would need Pangea's own bridge.
This cost is shared by exactly the platforms recommended for deferral below.

**8. Permissions are now native everywhere that matters.** Fabric API gained
`fabric-permission-api-v1` (`PermissionEvents`, `PermissionNode`; verified in the 26.3 tree), and
NeoForge and Forge have `PermissionAPI`. LuckPerms ships 26.3 builds for Fabric and NeoForge. Pangea
delegates and never stores permissions. Defaults differ: op levels on mod loaders, `plugin.yml`
defaults on Bukkit. That difference must be part of the API contract.

**9. Economy has no common ground.** Vault is dormant, its forks are unverified on 26.3, and the mod
loaders have no standard. Pangea should not promise economy in the core. A Pangea-owned service
interface that economy plugins implement is a stage 3 option.

**10. Cross-server messaging works on every v1 candidate**, with the limits already known: plugin
messaging needs an online player, and modded backends behind Velocity need a forwarding mod
(FabricProxy-Lite on Fabric; NeoForge is unverified).

## Reference scenarios against the matrix

| Scenario | Paper | Folia | Fabric | NeoForge | Velocity | Gap |
|---|---|---|---|---|---|---|
| Homes / teleports | ✓ | ✓ (async) | ✓ | ✓ | n/a | none |
| GUI shop | ✓ | ✓ | ✓ (own click handling) | ✓ (own click handling) | n/a | economy (F23) |
| Permission-aware chat format | ✓ | ✓ | decorate ✓, rewrite needs M | ✓ | observe only | signed chat |
| Region protection | ✓ | ✓ | player actions ✓, non-player placement M | ✓ (coverage ?) | n/a | non-player paths on mod loaders |
| Sidebar / boss bars | ✓ | **boss bar only** | ✓ (packets) | ✓ (packets) | n/a | Folia scoreboards |
| Cross-server messaging | ✓ | ✓ | ✓ (+FabricProxy-Lite) | ✓ (forwarding ?) | ✓ | needs online player |

## Platform verdicts

Recommendation. It needs your confirmation and will then be recorded as an ADR.

| Platform | Verdict | Why |
|---|---|---|
| **Paper** | v1 | Full coverage, native Adventure and Brigadier, Folia-style schedulers |
| **Folia** | v1 (same adapter as Paper) | Shares Paper's API. Differences become capabilities (scoreboards, world load, sync teleport) |
| **Fabric** | v1 | Largest 26.x mod ecosystem, permission API, mod-tier base |
| **NeoForge** | v1 | Broadest native events, second-largest ecosystem, shares the mod tier |
| **Velocity** | v1 | The only proxy with Adventure and Brigadier, the main proxy line |
| **Quilt** | Covered by the Fabric jar, no adapter | QSL archived. Running Fabric API 26.3 on Quilt Loader still has to be tested |
| **Forge** | Later (v1.x) | Alive but a third of Fabric's ecosystem, no adventure-platform-mod. Cheap once the mod tier exists |
| **Sponge** | Later, after a stable 26.x release | Only RCs on 26.3. API is rich, so the adapter would be thin. SpongeNeo plus `neoforge.mods.toml` in one jar risks a double load |
| **Spigot** | Later, only on demand | Needs shims for text, commands, items and the scheduler. Paper-family servers dominate |
| **BungeeCord** | Not planned | No Adventure, Brigadier or resource-pack API. The `plugin.yml` fallback makes a combined jar risky. Velocity covers proxies |
| **Waterfall** | Dropped | End of life |

The architecture in stage 3 must still keep room for Forge, Sponge and Spigot. They are deferred
because of cost, not because the design shuts them out.

## Questions handed to stage 3

- Capability model: how a plugin asks "do I have scoreboards here?", and how the README's promise
  list is rewritten around capabilities.
- Shared mod tier: module layout, the mixin set, and how per-loader mixin configs coexist in one jar.
- Event model: Pangea-owned events with a conformance test suite, vs. thin wrappers over platform
  events.
- Chat API limited to observe / cancel / decorate-per-viewer.
- Commands: Brigadier everywhere among the v1 platforms (Paper, Fabric, NeoForge, Velocity all have
  it), so cloud vs. a thin Pangea API over Brigadier becomes a simpler choice.
- Service registry and an optional economy interface owned by Pangea.
- Java baseline: Velocity 4.x needs Java 25. The other platforms' minimums still have to be checked.

## Unverified

- Combined-jar loading on every platform: whether each loader ignores the others' metadata. Code
  reading says yes, except the BungeeCord and SpongeNeo cases above. The spike must test it.
- Fabric API 26.3 on Quilt Loader.
- Folia behaviour of inventories and Bukkit `BossBar`.
- Whether Paper's data component API is still marked experimental.
- Signed-chat behaviour after modification on Paper, NeoForge and BungeeCord.
- Forge F14, F17, F19–F23 and the cancellability of its block and damage events.
- Sponge F17, F19, per-player scoreboards, boss bars.
- Whether NeoForge/Forge block events cover non-player placement paths.
- Velocity forwarding on NeoForge and Forge.
- LuckPerms and Vault forks on 26.3 Paper.
