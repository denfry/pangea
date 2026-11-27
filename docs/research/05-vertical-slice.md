# Vertical slice: Paper/Folia, Fabric, NeoForge and Velocity

Date: 2026-11-27. Branch `slice/paper-fabric`. It checks the architecture
([03](03-architecture.md)) against real servers before more of the API is written. Platform order
as agreed: Paper and Fabric first, then NeoForge, Velocity and the rest of Folia's checks.

## What exists

| Module | Contents |
|---|---|
| `pangea-api` | Plugin entry point and context, execution-context scheduler, command tree builder, permissions with defaults, persistent data keys and types, join/quit events, `Location`, `Player` (an Adventure `Audience`), with `ServerPlayer` and the proxy's `ProxyPlayer` (current server, `connect`), `ProxyJoinEvent`, and the `SERVER`/`PROXY` environments |
| `pangea-runtime` | Plugin discovery in `pangea/plugins`, descriptor parsing, API version check, isolating class loader, event bus, per-plugin scheduler with cancellation, command registry and compiler to Brigadier, data codec, `/pangea plugins` and `/pangea commands` |
| `pangea-platform-paper` | One adapter for Paper and Folia: regionised schedulers, PDC storage, commands through `LifecycleEvents.COMMANDS`, Bukkit permission defaults |
| `pangea-platform-modded` | The shared mod tier, compiled against plain vanilla 26.3 classes (ModDevGradle in vanilla mode): runtime lifecycle, server-thread tick scheduler, player handles, command source bridge, command registration. A loader supplies a `LoaderHooks` with permissions, data storage and log format |
| `pangea-platform-fabric` | Fabric API events wired to the shared tier (about 100 lines), data attachment storage, Fabric permission API, adventure-platform-fabric bundled jar-in-jar |
| `pangea-platform-velocity` | Velocity 4.3 plugin: loads `proxy` entrypoints, Brigadier commands through Velocity's command manager, Velocity permission providers, Velocity's scheduler as the async context (a proxy has no game contexts) |
| `pangea-platform-neoforge` | NeoForge events wired to the shared tier (about 180 lines), data attachment storage, NeoForge `PermissionAPI`, adventure-platform-neoforge bundled jar-in-jar |
| `example-homes` | One 10 KB jar, two classes and `pangea-plugin.json`, no platform metadata. The server entrypoint has `/sethome`, `/home`, `/delhome`, `/homes`; the proxy entrypoint has `/network-homes` (remember the backend you are on, go back there from anywhere) |
| `pangea-conformance` | Test harness, not shipped: a headless vanilla 26.3 client (protocol 777, offline mode, plain JDK) and the homes scenario. It owns the server process, so it can restart it |

## Verified

| Check | How | Result |
|---|---|---|
| Runtime behaviour | `./gradlew build`: 29 unit tests (loader, class isolation, API versions, entrypoints per environment, codec, events, command compiler) | pass |
| The same homes jar loads and enables on Paper 26.3 (build 263), Folia 26.3 (build 28), Fabric 26.3 (Loader 0.20.1, Fabric API 0.166.2), NeoForge 26.3.0.118 | `scripts/smoke-paper.sh`, `PROJECT=folia scripts/smoke-paper.sh 28`, `scripts/smoke-fabric.sh`, `scripts/smoke-neoforge.sh` | pass on all four |
| Gate 2 of [04-risks](04-risks.md#gates-for-the-vertical-slice): Paper's `LifecycleEvents.COMMANDS` sees commands registered during Pangea plugin enable | console `/pangea commands` on Paper and Folia lists all homes commands | pass |
| Command failures stay inside Pangea | console `/homes` → "Only players have homes." (`CommandException` path) on all four | pass |
| A plugin importing a non-API class is refused at load with a readable reason | unit test `referencingClassesOutsideTheApiIsRefusedAtLoad` | pass |
| A plugin jar bundling Adventure is refused | unit test `bundledAdventureIsRejected`. The check also caught test plugins placed in the runtime's own package, which is the intended behaviour | pass |
| Player flows, seen from a vanilla client: commands and their replies, suggestions, a permission refused and then granted through operator status, data across a rejoin and a server restart, the join event reading stored data, teleports within and across dimensions, errors reported to the player, no exception from Pangea in the log | `scripts/conformance.sh paper\|folia\|fabric\|neoforge`: 15 checks | 15/15 on Paper, Folia, Fabric and NeoForge |
| Gate 1 of [04-risks](04-risks.md#gates-for-the-vertical-slice): one jar on Paper, Folia, Fabric and NeoForge, with its proxy part on Velocity | the same `homes.jar` in every `pangea/plugins` directory | pass |
| A network, seen from a vanilla client behind Velocity 4.3.1 with two Paper backends (modern forwarding): the proxy join event, backend commands through the proxy, `/network-homes` refusing, saving and connecting, its data across a proxy restart, the proxy console, no exception from Pangea | `scripts/conformance.sh velocity`: 11 checks | 11/11 |
| A vanilla client can join a NeoForge server running Pangea (gate 3 of [04-risks](04-risks.md#gates-for-the-vertical-slice) for NeoForge) | the conformance bot is a vanilla 26.3 client | pass |

## Not verified yet

- Permission checks through LuckPerms. The conformance run covers vanilla operator status only.
- Player death and respawn while a plugin holds a player handle.
- Strict mode, menus, capabilities: not implemented yet.
- Permission checks through NeoForge's `PermissionAPI` with a real handler (LuckPerms). Only the
  default handler ran.
- Permission checks through Velocity's providers with LuckPerms. Without a provider, nodes fall
  back to their defaults, which is what ran.
- Messaging between the proxy and backends (03 §10). `/network-homes` moves players between
  servers but does not carry a position; a home on another server needs messaging.
- Modded backends behind Velocity (they need a forwarding mod such as FabricProxy-Lite).
- Quilt Loader: not started.
- Gates 3–6 of [04-risks](04-risks.md#gates-for-the-vertical-slice). Gate 3 asks for CI; the
  suite runs locally on all five platforms but no CI is set up.

## Deviations from the architecture

1. **The API does not expose Brigadier types.** [03 §7](03-architecture.md#7-commands-adr) allowed
   them. The slice showed that the immutable `CommandNode` tree with Pangea argument types covers
   the reference commands. Keeping Brigadier out means a Brigadier update can never break a plugin.
   The plugin class loader therefore shares only `pangea.api` and `net.kyori`.
2. **Command name clashes on Fabric.** Brigadier merges two literals with the same name, so the
   Fabric adapter does not add a Pangea command whose name vanilla or another mod already uses. It
   logs a warning instead. Paper resolves clashes itself (`plugin:command` namespacing).
3. **`ProxyJoinEvent` fires on the first backend connection**, not at proxy login. Before a
   backend accepts the player, messages to them are lost, so a join event at login would be a trap
   for the most common handler (a greeting).
4. **`CommandSource.player()` returns the common `Player`**, with `serverPlayer()` and
   `proxyPlayer()` for the environment-specific types. One command API serves both environments.
5. **Storage layout.**
   - Each data key is stored as one JSON string. On Paper it goes into the PDC under the key's own
     namespace.
   - On Fabric all keys share one persistent, copy-on-death attachment `pangea:data`.
   - The JSON format is part of the compatibility contract (`DataCodec`).

## Findings worth keeping

- **Velocity rate-limits commands per client** (50 ms by default) and forwards the excess to the
  backend instead of running it, even its own `/server`. The conformance bot hit that and now
  types at most every 200 ms. A plugin that sees "unknown command" for a proxy command under
  load should look here first.
- Velocity merges proxy commands into the tree each backend sends; there is no call to resend it.
  A proxy command registered while players are online reaches their tab completion with the next
  server switch.
- Velocity ships the same Adventure (5.2.0) and Gson as Paper, and its Brigadier fork has every
  method Pangea's command compiler uses, so the runtime runs on it unchanged.

- **NeoForge gathers permission nodes once.** `PermissionGatherEvent.Nodes` fires during server
  start, after worlds load and before `ServerStartedEvent`, and `PermissionAPI` throws for nodes
  it did not gather. Plugins declare permissions while enabling, so on NeoForge Pangea enables
  plugins inside that event; otherwise LuckPerms and other handlers would never see their nodes.
  Calling `PermissionAPI.initializePermissionAPI()` again is reserved for NeoForge and logs a
  warning, so it is not an option. A node declared after the gathering (a command registered at
  runtime) falls back to its default until the next restart.
- **The shared mod tier is real.** Fabric and NeoForge share everything except permissions, data
  storage and event wiring. The NeoForge adapter took about 180 lines on top of it, and it passed
  the conformance run on its first full attempt. Both loaders run unobfuscated Mojang names, so
  the shared module compiles against vanilla classes without remapping.
- adventure-platform-neoforge 7.2.0 is self-contained (Adventure inside through jar-in-jar) and
  makes `ServerPlayer` and `CommandSourceStack` audiences, like its Fabric sibling. Pangea's
  NeoForge jar embeds it non-transitively.
- On Windows, NeoForge's debug log appender records netty failing to load macOS and Linux native
  transports. That is noise, unrelated to Pangea; the NeoForge smoke check therefore counts only
  exceptions with Pangea frames.
- Fabric prints "Done" before `SERVER_STARTED`, which is when Pangea enables plugins. The harness
  waits for Pangea's plugin summary rather than "Done": one restart check failed when the bot
  joined in that window.

- **The conformance run found a bug the smoke tests could not.** Fabric API fires its play-join
  event before vanilla adds the player to the player list. Pangea's Fabric handles looked players
  up there, so every join handler that touched the player failed with "not online". Handles now
  keep the player object from join to quit and switch to the replacement after a respawn.
- The harness drives the server through a real client rather than in-process fake players, so one
  scenario runs unchanged on every platform, proxies included later. In-process fakes (Fabric
  gametest, NMS players on Paper) would have needed a separate harness per platform, and they skip
  the network path admins actually use.
- Vanilla 26.3 generates `server.properties` with `white-list=true`. Test servers have to switch it
  off explicitly.
- A 26.3 server accepts one client position per client tick and disconnects a client that sends
  two. Movement from the bot also trips "moved too quickly" heuristics that differ between
  platforms, so the scenario places the player with console `tp`, as an admin would.

- adventure-platform-fabric injects `Audience` into `ServerPlayer` and a forwarding audience into
  `CommandSourceStack`, so the Fabric adapter needs no text conversion code.
- Fabric's console format omits logger names. Plugin log lines carry an explicit `[Pangea] [id]`
  prefix there, otherwise admins can't tell plugins apart.
- Vanilla replaces the `ServerPlayer` object on respawn. Pangea handles on the mod loaders follow
  the replacement by UUID, and "entity retired" means "player left", not "object replaced".
- Every platform compiles cleanly under `-Xlint:all -Werror` against the real 26.3 APIs. The
  adapters are small: Paper about 550 lines; the shared mod tier about 790, plus 100 for Fabric
  and 180 for NeoForge.

## How to reproduce

```sh
export JAVA_HOME=<JDK 25>
./gradlew build
scripts/smoke-paper.sh                    # Paper 26.3 build 263
PROJECT=folia scripts/smoke-paper.sh 28   # Folia 26.3 build 28
scripts/smoke-fabric.sh                   # Fabric Loader 0.20.1 + Fabric API 0.166.2
scripts/conformance.sh paper              # the same three servers, driven by the bot
scripts/conformance.sh folia
scripts/conformance.sh fabric
scripts/smoke-neoforge.sh                 # NeoForge 26.3.0.118, installed with its installer
scripts/conformance.sh neoforge
scripts/smoke-velocity.sh                 # Velocity 4.3.1 alone
scripts/conformance.sh velocity           # Velocity + two Paper backends in run/network
```

The smoke scripts download the servers into `run/` (git-ignored) and accept the Minecraft EULA for
those local test servers.
