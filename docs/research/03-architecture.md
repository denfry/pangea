# Stage 3: API architecture

Status: **proposal for review**. Decisions marked *(ADR)* become ADRs once accepted.
Inputs: [scope](00-scope.md), [prior art](01-prior-art.md), [capability matrix](02-capability-matrix.md),
[ADR 0001](../adr/0001-v1-platforms.md) (v1 = Paper/Folia, Fabric, NeoForge, Velocity).

Fixed facts this design relies on:

- Minecraft 26.3 requires Java 25 (`javaVersion.majorVersion = 25` in Mojang's version manifest),
  and Velocity 4.x requires Java 25.
- Minecraft is unobfuscated since 26.1.
- Every v1 platform has Brigadier.
- Adventure is native or available through adventure-platform-mod on every v1 platform.

## 1. Delivery model *(ADR)*

Three options were open.

**A. Shaded library.** Each plugin bundles Pangea and every platform adapter, and carries every
platform's metadata.

This fails on its own terms:

- Every plugin jar would contain Pangea's mixins. Two Pangea plugins on one Fabric server apply the
  same mixins twice.
- Each plugin would register its own platform listeners and scoreboard packet handlers, and they
  would fight over per-player sidebars.
- Ten plugins could carry ten Pangea versions.
- Capability state, the scheduler and the strict-mode checks (section 5) would all be duplicated.

**B. Runtime.** The admin installs Pangea once, as an ordinary plugin or mod for their platform.
Pangea plugins are platform-neutral jars with only a `pangea-plugin.json` descriptor, placed in
`pangea/plugins/`. The Pangea runtime loads them with its own classloaders.

**C. Hybrid.** Runtime by default, with an optional shaded mode. It inherits A's problems the moment
two shaded plugins meet, and doubles the test matrix.

**Decision: B.** It also changes what "one jar" means:

- **The plugin jar is platform-neutral by construction.** It contains no platform metadata, no
  adapters and no mixins, only code against `pangea-api`. "Write once, ship one jar" holds for every
  plugin, permanently and trivially. That is the promise that matters to plugin authors.
- **The runtime can ship one jar per platform**, as LuckPerms and Chunky do. A single universal
  runtime jar (TaterLib-style: all platform metadata in one jar) is an admin convenience. It is no
  longer a requirement, so the one-jar spike drops from a blocker to an optional experiment.
- **Pangea plugins cannot touch platform classes.** The plugin classloader only sees the JDK,
  `pangea-api`, Adventure and the plugin's own dependencies. Accidentally importing
  `org.bukkit.*` fails at load time on every platform, not only on the platform the author forgot to
  test.

Costs we accept:

- The admin installs one extra component. That is common practice (LuckPerms, ProtocolLib, Fabric
  API).
- Pangea plugins don't appear in the platform's `/plugins` or mod list. `/pangea plugins` lists them,
  and the runtime registers under its own name.
- Pangea owns plugin loading: discovery, dependency order, lifecycle, classloader isolation, and
  library resolution (v1: plugins shade their libraries; Maven resolution later).
- Plugins can't ship mixins or platform code. That is the intended boundary. The escape hatch for
  knowingly platform-specific code is in section 12.

## 2. Modules

```
pangea-api              public API, pure Java; depends on adventure-api and brigadier only
  ├─ core               plugins, scheduler, commands, permissions, text, players, messaging,
  │                     services, capabilities, config/data directory
  ├─ server             worlds, blocks, entities, menus, items, persistent data, scoreboards,
  │                     boss bars, server events
  └─ proxy              servers, connections, proxy events
pangea-runtime          platform-neutral implementation: plugin loader, event bus, capability
                        registry, command compiler, strict mode
pangea-platform-paper   Paper + Folia adapter (Paper API only)
pangea-platform-mod     shared mod tier: vanilla-facing code + the one mixin set
pangea-platform-fabric  thin loader adapter over pangea-platform-mod
pangea-platform-neoforge
pangea-platform-velocity
pangea-testkit          in-memory platform for plugin unit tests + the conformance suite
```

`server` and `proxy` are packages in one API artifact, not separate artifacts. A plugin declares the
environments it runs in, and the runtime refuses to load a server entrypoint on a proxy.

Forge (later) is one more thin adapter over `pangea-platform-mod`. Sponge and Spigot (later) are
full adapters like Paper's.

## 3. Plugin model

`pangea-plugin.json`:

```json
{
  "id": "homes",
  "version": "1.2.0",
  "api": "1.0",
  "entrypoints": { "server": "dev.example.homes.HomesServer", "proxy": "dev.example.homes.HomesProxy" },
  "dependencies": { "economy-bridge": { "version": ">=2.0", "optional": true } },
  "requires": ["pangea:menus", "pangea:persistent-data"]
}
```

- **Entrypoints per environment.** A plugin can run only on servers, only on proxies, or on both
  with separate code paths.
- **`requires`** lists capabilities the plugin can't run without. A missing one stops loading with
  a message naming the platform and the capability. Everything else is checked at runtime
  (section 4).
- **Lifecycle:** `load` (register services and capabilities it provides), `enable`, `disable`. No
  hot reload in v1. Paper's own `/reload` is unsupported territory anyway.
- **One classloader per plugin.** Its parent is a filtering loader that exposes the JDK,
  `dev.pangea.api.*`, `net.kyori.adventure.*` and `com.mojang.brigadier.*`. Hard dependencies can
  see each other's exported packages.

## 4. Capabilities *(ADR)*

This is the core of "honest capabilities", modelled on WorldEdit's `Capability`/`Preference` but
exposed to plugins.

```java
Optional<Scoreboards> boards = pangea.capability(Capabilities.SCOREBOARDS);
boards.ifPresentOrElse(b -> b.sidebar(player).title(...),
                       () -> player.showBossBar(fallback));
```

- **Optional features come only from `capability(...)`.** There is no `player.getScoreboard()`
  that throws on Folia. The type system makes the plugin handle absence.
- **Capabilities can carry limits** as well as presence. For example `Chat` reports
  `canCancel()`, which is false on a proxy. `BlockEvents` reports which causes it covers: player
  only, or also pistons, dispensers and fluids.
- **Universal features stay plain methods**: identity, messages, permissions, scheduler, commands.
  A capability lookup for something that always exists is noise.
- **v1 capability catalogue**, derived from the matrix:

  | Capability | Absent or limited on |
  |---|---|
  | `scoreboards` | Folia |
  | `world-lifecycle` (create/unload worlds) | Folia |
  | `chat.cancel` | Velocity |
  | `block-events.non-player-causes` | until the mod-tier mixins land |
  | `resource-pack.status` | — |
  | `regionized` (informational) | true on Folia only |
  | `messaging.player-independent` | true only with a broker |

- **The README gets fixed.** "Vanilla clients can see scoreboards" becomes "scoreboards where the
  platform allows them; Folia does not".

## 5. Threading: execution contexts *(ADR)*

Folia-first, per the principle. The API has no "main thread".

```java
Scheduler s = pangea.scheduler();
s.global().run(task);                 // global region: game rules, weather, console
s.region(location).run(task);         // owner of that chunk
s.entity(entity).run(task, retired);  // follows the entity; `retired` if it is removed
s.async().run(task);                  // never touches world state
// each context: run, later(ticks), every(ticks), and supply(...) -> CompletableFuture
```

Mapping:

| Context | Paper/Folia | Fabric / NeoForge | Velocity |
|---|---|---|---|
| global | `GlobalRegionScheduler` | server thread | n/a |
| region | `RegionScheduler` | server thread | n/a |
| entity | `Entity#getScheduler` | server thread + removal check | n/a |
| async | `AsyncScheduler` | Pangea executor | proxy scheduler |

The rules:

- **Events run in the context of their subject.** A block event runs in that block's region and a
  player event in that player's context. Handlers may touch that subject and its neighbourhood,
  nothing else.
- **Cross-region operations are asynchronous on every platform**: teleport, chunk loading, anything
  touching two places. They return `CompletableFuture`. On Fabric the future may complete in the
  same tick, but the API shape doesn't change.
- **Value types cross threads freely.** These are `Location`, `BlockPos`, `ItemStack`, `Component`,
  UUIDs. Live handles (`Entity`, `Block`, `World` views) are confined to their context. A small set
  of handle methods is documented as safe from any thread: `uuid()`, `name()`, `sendMessage(...)`.

**Strict mode** is the safeguard that makes "Folia-first" testable without a Folia server. The
runtime always knows which context it is executing: it set up the event or task itself. In strict
mode (default in testkit, opt-in on servers), touching a block, entity or world outside the current
context throws, even on Fabric, where it would happen to work. A plugin that passes its tests in
strict mode on any platform has no Folia threading bugs of that class. Cost: one context lookup per
guarded call. Off by default in production, measured in stage 4.

## 6. Events *(ADR)*

- **Pangea owns its event types.** `BlockBreakEvent`, `PlayerJoinEvent`, `EntityDamageEvent` and the
  rest are API interfaces. They are not wrappers that leak platform types, and they are not
  generated from platform events. Each adapter maps its platform hooks onto them.
- **Semantics live in the API and are proven by tests.** Cancellation, priority order, what
  `ignoreCancelled` means, and which causes fire the event are specified in javadoc. The
  **conformance suite** (`pangea-testkit`) runs the same scenarios against every adapter on a real
  server: Paper and Folia via run-paper, Fabric and NeoForge via their gametest frameworks,
  Velocity with a bot client. Where the matrix found different behaviour (menu clicks, block
  causes), the suite is the specification.
- Subscription is plain code, with no annotations or reflection:
  `events.on(BlockBreakEvent.class, Priority.NORMAL, e -> ...)`.
- **Coexistence with native plugins.** On Paper, Pangea listens at the matching Bukkit priority. A
  native protection plugin and a Pangea one cancel each other's events as they would natively. On
  mod loaders, Pangea is one more callback in the loader's event chain.

## 7. Commands *(ADR)*

All v1 platforms have Brigadier, so Pangea uses it, behind its own thin layer:

- **`pangea-api` exposes a builder** that compiles to Brigadier nodes. The plugin writes
  `command("home").then(argument("name", word()).executes(ctx -> ...))` with a Pangea
  `CommandSource` (player, console, proxy player), Pangea argument types (player, location, item,
  component) and `.permission("homes.use")`.
- **Brigadier types appear in the API but platform source types don't.** The runtime wraps the
  platform's source.
- **cloud is not used in the API.** It is MIT and solid, but its API generations would leak into
  ours, and we don't need its platform modules.
- **Registration timing:**
  - On Paper, the runtime registers every Pangea command through `LifecycleEvents.COMMANDS` during
    startup, which matches Pangea plugin enable.
  - Mod loaders register through their command callbacks and resend the tree.
  - Registering after startup becomes the capability `commands.dynamic`. Paper supports it only
    through the legacy `CommandMap`.

## 8. Text and chat

- **Adventure (`adventure-api`) is the public text type.** It is MIT and native on Paper, Folia and
  Velocity, and available through adventure-platform-mod 7.x on Fabric and NeoForge.
- **The plugin classloader exposes the platform's own Adventure** where it is native, so components
  pass through without conversion.
- **Version skew is a real risk.** A plugin compiled against a newer Adventure can fail on a platform
  that bundles an older one. The runtime declares and checks a minimum Adventure version per Pangea
  API version. Stage 4 sizes the risk.
- **The chat API is deliberately narrow** (matrix finding 6): observe, cancel (capability
  `chat.cancel`) and **render per viewer** (Paper's `ChatRenderer` model). There is no "rewrite the
  player's message", because signed chat makes that a lie on every platform.

## 9. Server features

- **Menus, not raw inventories.** The API offers `Menu`: type and size, title, slots with items and
  click handlers, close callback, live updates. Clicks are cancelled by default, because menus are
  UI, not storage. On Paper a menu is built from `MenuType`/inventories and Bukkit click events. On
  the mod tier it is a `ChestMenu` subclass. Narrow semantics are what make the two identical.
  General inventory access (real chests, player inventories) comes later, as a separate API.
- **Items.** `ItemStack` is an immutable value with typed component accessors for the common set:
  name, lore, item model, custom model data, glint, persistent data. A raw component escape uses
  the resource id and JSON, subject to a capability while Paper's data-component API status is
  unverified.
- **Persistent data.** `DataKey<T>` with a codec, on items, entities, chunks and worlds. Paper uses
  PDC. The mod tier uses `custom_data` and the loaders' attachment APIs. Data does not migrate when a
  world moves between platform families, and the docs say so.
- **Scoreboards and boss bars.** Boss bars are universal. Scoreboards are a capability: Paper uses
  its scoreboard API, the mod tier sends per-player packets, Folia has none.
- **Worlds and entities.** Read and write through context-confined handles (section 5), plus
  spawning of vanilla entity types. World creation is the capability `world-lifecycle`.

## 10. Proxies and messaging

- **One `Player` interface** carries identity, audience, permission and kick. `ServerPlayer` adds
  location, inventory and gamemode. `ProxyPlayer` adds current server and `connect(server)`.
  Plugins with a `proxy` entrypoint get the `proxy` package. There is no "half a world" on the proxy.
- **`Messaging`** gives channels with typed payloads between Pangea runtimes on a network:
  - **v1 transport:** plugin messaging. It needs an online player, which is reported as
    `messaging.player-independent = false`.
  - **Later:** an optional broker transport behind the same interface.
  - **Messages are signed with HMAC** using a network secret from Pangea's config, because plugin
    messages are spoofable.
- **Modded backends behind Velocity** need a forwarding mod (FabricProxy-Lite on Fabric). That is
  the admin's setup, and Pangea's docs say so.

## 11. Services

- A **service registry** in core: register an implementation of an interface, look it up, and get
  notified when providers change.
- The **economy** interface is not part of v1 core. There is no cross-platform standard to bridge to
  (matrix finding 9). If it comes, it ships as a Pangea-defined interface that economy plugins
  implement, not a Vault bridge.

## 12. Escape hatch

Authors will sometimes need platform-specific code: Vault on Paper, a specific Fabric mod. The
alternatives are forbidding that, or letting the plugin see platform classes.

Proposal:

- A plugin may declare `"platforms": ["paper"]` in its descriptor. The runtime then exposes that
  platform's API packages to it and loads it only there.
- The plugin is visibly non-portable: the runtime prints a notice on load, and listings mark it.
- Portability stays the default, and going around it is explicit and honest.

## 13. Versioning and compatibility *(ADR)*

- **The API follows semver**, independent of Minecraft versions. A plugin built for API 1.x keeps
  working across Minecraft updates as long as the runtime still offers API 1.x.
  **This is Pangea's main promise to authors: your plugin survives Minecraft updates without a
  rebuild.** It is what neither Bukkit plugins on mod loaders nor per-loader mods offer today.
- **The runtime is released per Minecraft version**, following releases forward (the scope rule).
- **New API surface lands as `@Experimental`** for at least one Minecraft release before it is
  frozen.
- **Capabilities absorb platform churn.** When Folia gains scoreboards, the capability becomes
  present, and the API doesn't change.

## 14. Language and tooling *(ADR)*

- **Java 25**, the floor set by Minecraft 26.3 and Velocity 4.x.
- **The API is written in Java**, because it has to be equally comfortable from Java and Kotlin.
  A Kotlin extensions module (coroutines bound to execution contexts) can come later as a separate
  artifact.
- **Gradle multi-project:**
  - `paper-api` dependency only, with no paperweight internals (the no-patching principle).
  - Fabric's Loom (`net.fabricmc.fabric-loom`, no remapping since 26.1).
  - NeoForge's ModDevGradle.
  - Plugin version verified when the build is set up.
- **Tests:** the testkit in-memory platform for plugin unit tests, plus the conformance suite on
  real servers in CI.

## Open points for stage 4 (risks)

- Strict mode overhead and whether it can stay on in production.
- Adventure version skew between platforms.
- Mixin conflicts with popular server mods: the move handler and the resource-pack response handler.
- Licensing: the API's license, and coding against GPL platform APIs (Velocity, Bukkit) inside
  adapters.
- Upstream churn per Minecraft release and the maintenance budget per adapter.
- Adoption: the runtime is one more thing admins must install.

## Validation before freezing

One vertical slice proves the design cheaply. The **homes** reference plugin (commands,
persistent data, async teleport, a confirmation menu) runs unchanged from one jar on Paper, Folia,
Fabric and NeoForge, with a proxy-side `/network-homes` on Velocity. This replaces the one-jar spike
as the next practical step.
