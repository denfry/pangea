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

## Verified

| Check | How | Result |
|---|---|---|
| Runtime behaviour | `./gradlew build`: 26 unit tests (loader, class isolation, API versions, codec, events, command compiler) | pass |
| The same homes jar loads and enables on Paper 26.3 (build 263), Folia 26.3 (build 28), Fabric 26.3 (Loader 0.20.1, Fabric API 0.166.2) | `scripts/smoke-paper.sh`, `PROJECT=folia scripts/smoke-paper.sh 28`, `scripts/smoke-fabric.sh` | pass on all three |
| Gate 2 of [04-risks](04-risks.md#gates-for-the-vertical-slice): Paper's `LifecycleEvents.COMMANDS` sees commands registered during Pangea plugin enable | console `/pangea commands` on Paper and Folia lists all homes commands | pass |
| Command failures stay inside Pangea | console `/homes` → "Only players have homes." (`CommandException` path) on all three | pass |
| A plugin importing a non-API class is refused at load with a readable reason | unit test `referencingClassesOutsideTheApiIsRefusedAtLoad` | pass |
| A plugin jar bundling Adventure is refused | unit test `bundledAdventureIsRejected`. The check also caught test plugins placed in the runtime's own package, which is the intended behaviour | pass |

## Not verified yet

- **Anything that needs a player**: `/sethome` and `/home` with real data, teleport across worlds,
  the join message, suggestions, permission checks through LuckPerms. The smoke tests run from the
  console. The next step is the conformance suite with fake players (Fabric gametest, Paper test
  server), and it has to cover these.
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
```

The smoke scripts download the servers into `run/` (git-ignored) and accept the Minecraft EULA for
those local test servers.
