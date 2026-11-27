# Vertical slice, step 1: Paper/Folia and Fabric

Date: 2026-11-27. Branch `slice/paper-fabric`. It checks the architecture
([03](03-architecture.md)) against real servers before more of the API is written. Platform order
as agreed: Paper and Fabric first, then NeoForge, Velocity and the rest of Folia's checks.

## What exists

| Module | Contents |
|---|---|
| `pangea-api` | Plugin entry point and context, execution-context scheduler, command tree builder, permissions with defaults, persistent data keys and types, join/quit events, `Location`, `ServerPlayer` (Adventure `Audience`) |
| `pangea-runtime` | Plugin discovery in `pangea/plugins`, descriptor parsing, API version check, isolating class loader, event bus, per-plugin scheduler with cancellation, command registry and compiler to Brigadier, data codec, `/pangea plugins` and `/pangea commands` |
| `pangea-platform-paper` | One adapter for Paper and Folia: regionised schedulers, PDC storage, commands through `LifecycleEvents.COMMANDS`, Bukkit permission defaults |
| `pangea-platform-fabric` | Server-thread tick scheduler, data attachment storage, Fabric permission API, adventure-platform-fabric bundled jar-in-jar |
| `example-homes` | `/sethome`, `/home`, `/delhome`, `/homes`: a 12 KB jar with one class and `pangea-plugin.json`, with no platform metadata |
| `pangea-conformance` | Test harness, not shipped: a headless vanilla 26.3 client (protocol 777, offline mode, plain JDK) and the homes scenario. It owns the server process, so it can restart it |

## Verified

| Check | How | Result |
|---|---|---|
| Runtime behaviour | `./gradlew build`: 26 unit tests (loader, class isolation, API versions, codec, events, command compiler) | pass |
| The same homes jar loads and enables on Paper 26.3 (build 263), Folia 26.3 (build 28), Fabric 26.3 (Loader 0.20.1, Fabric API 0.166.2) | `scripts/smoke-paper.sh`, `PROJECT=folia scripts/smoke-paper.sh 28`, `scripts/smoke-fabric.sh` | pass on all three |
| Gate 2 of [04-risks](04-risks.md#gates-for-the-vertical-slice): Paper's `LifecycleEvents.COMMANDS` sees commands registered during Pangea plugin enable | console `/pangea commands` on Paper and Folia lists all homes commands | pass |
| Command failures stay inside Pangea | console `/homes` → "Only players have homes." (`CommandException` path) on all three | pass |
| A plugin importing a non-API class is refused at load with a readable reason | unit test `referencingClassesOutsideTheApiIsRefusedAtLoad` | pass |
| A plugin jar bundling Adventure is refused | unit test `bundledAdventureIsRejected`. The check also caught test plugins placed in the runtime's own package, which is the intended behaviour | pass |
| Player flows, seen from a vanilla client: commands and their replies, suggestions, a permission refused and then granted through operator status, data across a rejoin and a server restart, the join event reading stored data, teleports within and across dimensions, errors reported to the player, no exception from Pangea in the log | `scripts/conformance.sh paper\|folia\|fabric`: 15 checks | 15/15 on Paper, Folia and Fabric |

## Not verified yet

- Permission checks through LuckPerms. The conformance run covers vanilla operator status only.
- Player death and respawn while a plugin holds a player handle.
- Strict mode, menus, capabilities: not implemented yet.
- NeoForge, Velocity, Quilt Loader: not started.
- Gates 1 and 3–6 of [04-risks](04-risks.md#gates-for-the-vertical-slice).

## Deviations from the architecture

1. **The API does not expose Brigadier types.** [03 §7](03-architecture.md#7-commands-adr) allowed
   them. The slice showed that the immutable `CommandNode` tree with Pangea argument types covers
   the reference commands. Keeping Brigadier out means a Brigadier update can never break a plugin.
   The plugin class loader therefore shares only `pangea.api` and `net.kyori`.
2. **Command name clashes on Fabric.** Brigadier merges two literals with the same name, so the
   Fabric adapter does not add a Pangea command whose name vanilla or another mod already uses. It
   logs a warning instead. Paper resolves clashes itself (`plugin:command` namespacing).
3. **Storage layout.**
   - Each data key is stored as one JSON string. On Paper it goes into the PDC under the key's own
     namespace.
   - On Fabric all keys share one persistent, copy-on-death attachment `pangea:data`.
   - The JSON format is part of the compatibility contract (`DataCodec`).

## Findings worth keeping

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
- On Fabric the vanilla `ServerPlayer` object is replaced on respawn. Pangea handles therefore look
  players up by UUID, and "entity retired" means "player left", not "object replaced".
- Both platforms compile cleanly under `-Xlint:all -Werror` against the real 26.3 APIs. The adapters
  are small: Paper about 550 lines, Fabric about 700.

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
```

The smoke scripts download the servers into `run/` (git-ignored) and accept the Minecraft EULA for
those local test servers.
