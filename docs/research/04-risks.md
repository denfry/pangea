# Stage 4: risks and feasibility

Research date: 2026-11-27. Builds on [scope](00-scope.md), [prior art](01-prior-art.md),
[capability matrix](02-capability-matrix.md), [architecture](03-architecture.md) and
[community feedback](03b-community-feedback.md).

## Verdict

**Feasible, if the scope discipline holds.** No risk found is fatal. Three need active management
from day one:

1. **Release cadence** (R1). Minecraft ships quarterly, and the runtime sits under every Pangea
   plugin. A late runtime means every plugin is late.
2. **One maintainer** (R8). A runtime that others depend on, run by one person, is the classic way
   such projects die. TaterLib is the precedent.
3. **Adoption** (R9). The technical design is sound, but plugin authors need servers and servers
   need plugins.

Everything else is an engineering risk with a known mitigation that the vertical slice can confirm
or refute cheaply.

## Risk register

Likelihood and impact: H/M/L. "Gate" means the vertical slice must prove the mitigation before the
API is frozen.

| ID | Risk | L | I | Mitigation | Gate |
|---|---|---|---|---|---|
| R1 | Runtime lags Minecraft releases; every plugin waits | H | H | Thin adapters, CI on pre-releases, follow each platform's own channel (below) | yes |
| R2 | Licensing conflict (GPL platform APIs, plugin authors' freedom) | M | H | API never links platform code; per-module licenses (below) | ADR |
| R3 | Adventure version skew between platforms | M | M | Minimum Adventure version per API release, runtime check, plugins can't bundle Adventure | yes |
| R4 | Strict mode too slow to keep on | M | L | `ScopedValue` context, guard only handle methods, JMH benchmark | yes |
| R5 | Pangea mixins conflict with popular server mods | M | M | Two or three narrow injection points, MixinExtras-style composable injectors, compatibility test set | yes |
| R6 | Semantics drift between adapters (menus, block events) | H | M | Conformance suite is the specification | yes |
| R7 | Platform APIs change under us (Folia gains or removes APIs, Fabric API's new permission module, Paper experimental APIs) | M | M | Capabilities absorb it, `@Experimental` on our side, pinned platform versions per runtime release | no |
| R8 | Bus factor 1 | H | H | Small scope, automation, early co-maintainers, docs good enough to contribute | no |
| R9 | Chicken-and-egg adoption | H | H | Flagship plugins, Fabric-first pitch (below) | no |
| R10 | CI cost: real servers × 5 platforms | M | M | Tiered CI: unit + testkit on every push, real-server conformance nightly and on release | yes |
| R11 | Security: plugins run with full JVM rights | — | M | Not a sandbox, documented. HMAC for messaging. No downloads at boot | no |
| R12 | Data doesn't migrate between platform families | L | L | Documented. Optional export/import later | no |
| R13 | Per-event wrapping and allocation overhead | M | L | Benchmark in the slice, lazy wrappers | yes |

## R1. Release cadence

Data from the 26.x cycle (Mojang version manifest, fill.papermc.io, Modrinth, NeoForge maven):

| | 26.1 | 26.2 | 26.3 |
|---|---|---|---|
| Minecraft release | 2026-03-24 | 2026-06-16 | 2026-09-15 |

So Minecraft releases about every 12 weeks: four ports a year.

How fast each dependency followed 26.3:

| Dependency | First 26.3 build | First stable |
|---|---|---|
| Fabric API | 2026-09-14 (−1 day, built on the RC) | same |
| adventure-platform-mod | 2026-09-16 (+1 day) | same |
| Paper | 2026-09-15 (same day) | 2026-10-11 (+26 days) |
| Folia | 2026-10-14 (+29 days) | 2026-11-15 (+61 days) |
| NeoForge | betas from 26.3.0.0-beta; stable 26.3.0.118 now | date not determined |

What this means:

- **"Ship on Minecraft release day" (03 §1) is the wrong target.** The right one is to ship within
  days of each platform's own build, at the same stability level. Fabric can be day one, Paper is
  experimental until Paper goes stable, and Folia comes when Folia does. Pangea never claims to be
  more stable than the platform under it.
- **Pre-release CI is what makes this cheap.** Fabric API built 26.3 from the RC. 26.4-pre-1 is out
  now (2026-11-24). Conformance runs on pre-releases turn porting into small daily breakages instead
  of one big quarterly breakage.
- **Adapter size is the lever.** Most mod-tier code is vanilla calls, and unobfuscated 26.x means no
  mapping churn. Paper's adapter uses only public API. The expected port per release is
  measured in days, not weeks. The slice must confirm that by carrying the homes plugin from 26.3 to
  26.4.
- **Dependency chain:** adventure-platform-mod (one project, PaperMC org) sits on the critical path
  for Fabric and NeoForge. If it ever lags, Pangea needs its own minimal component converter as a
  fallback. That is small for the subset we use.

## R2. Licensing

Verified licenses:

| Component | License |
|---|---|
| Paper (and paper-api) | GPL-3.0 inherited from Bukkit; some contributors MIT (`LICENSE.md`) |
| Folia | GPL-3.0 |
| Velocity proxy | GPL-3.0 |
| **Velocity API** (`api/LICENSE`) | **MIT** |
| Fabric API, Fabric Loader | Apache-2.0 |
| NeoForge | LGPL-2.1 |
| Adventure, adventure-platform-mod, Brigadier | MIT |

**The key property: plugins never link platform code.** A Pangea plugin compiles against
`pangea-api`, Adventure and Brigadier, which are all permissive, so its author can pick any license.
Bukkit plugins don't have that clarity. "Must a Bukkit plugin be GPL?" is an old, unresolved
argument.

Proposal (needs an ADR; this is an engineering reading, not legal advice):

| Module | License | Why |
|---|---|---|
| `pangea-api`, `pangea-runtime`, `pangea-testkit`, `pangea-platform-mod`, Fabric/NeoForge/Velocity adapters | **MIT** | Matches the ecosystem (Adventure, LuckPerms, cloud, BlueMap). Links only Apache, LGPL or MIT code |
| `pangea-platform-paper` | **GPL-3.0** | Links paper-api, which is GPL. This is the conservative choice, and it costs nothing: plugins don't link the adapter, and MIT code combines into a GPL distribution |

The alternative is MIT everywhere, as LuckPerms and BlueMap do on Bukkit. It is common practice,
but it rests on the unresolved question above.

Mojang's side: Pangea distributes no Minecraft code. Mod-tier jars contain only our classes and
mixins. Unobfuscated 26.x doesn't change what may be redistributed.

## R3. Adventure version skew

Right now Paper, Velocity and adventure-platform-mod all build against Adventure **5.2.0**
(`paper-api/build.gradle.kts`, Velocity `libs.versions.toml`, adventure-platform-mod
`libs.versions.toml`). Skew is low today, but it is structural. Each platform bumps on its own
schedule, and a plugin compiled against a newer Adventure fails with `NoSuchMethodError` on an older
platform.

Mitigation:

- Each Pangea API release declares a minimum Adventure version.
- The runtime checks it at startup on each platform and reports clearly.
- Plugins compile against that minimum (the Pangea Gradle plugin pins it).
- The loader refuses plugins that bundle Adventure (03 §1). That rule removes the main real-world
  source of the problem ([03b](03b-community-feedback.md): unrelocated shading).

## R4. Strict mode overhead

Context tracking uses `ScopedValue`, final in JDK 25 (JEP 506). It is cheap to read and doesn't
leak the way ThreadLocals do. Only methods on live handles (`Block`, `Entity`, `World` views) are
guarded, and value types are not.

Expected cost: a scoped-value read and a region comparison per guarded call. That is nanoseconds,
next to the tens-to-hundreds of nanoseconds the guarded operations already cost. Not yet measured.

Gate: a JMH benchmark on the homes slice. If overhead stays below about 5 % on guarded paths, strict
mode can default to on in development servers and stay optional in production.

## R5. Mixin conflicts

Pangea's mixin set is small (02, finding 3):

1. the player-movement handler;
2. the resource-pack status handler;
3. later, non-player block placement paths.

Movement handling is a popular mixin target for anti-cheat, performance and protection mods.

Mitigation:

- Inject at narrow points (head-cancellable or wrap-operation style), never `@Overwrite`.
- Prefer MixinExtras' composable injectors (bundled with Fabric Loader; NeoForge bundling to verify)
  so stacked mods don't fight.
- Keep a **compatibility test set**: the most-downloaded server-side mods on Modrinth for the
  current version, started together with Pangea in CI. The list is picked during the slice from
  Modrinth download counts, not from memory.

## R6. Semantics drift

This is the risk that would quietly turn Pangea into "almost the same on every platform", the thing
admins already distrust. The only real defence is the conformance suite as the specification (03 §6),
run on every adapter. It costs CI time (R10) and test-writing time. Budget it as part of every
feature, not as a phase at the end.

## R8 and R9. Maintenance capacity and adoption

These are not engineering risks, but they decide the outcome more than any engineering risk does.

- **Scope is the only thing a single maintainer controls.** ADR 0001's platform cut and "current
  release only" are what make the workload plausible. Every addition (Forge, Sponge, Spigot,
  economy, raw inventories) is a recurring cost, not a one-time one, and needs a reason.
- **The pitch has a natural first audience: Fabric and NeoForge server owners.** Their server-side
  tooling (essentials-style commands, protection, shops, menus) is thinner than Bukkit's. Pangea
  lets one plugin serve both them and Paper. Paper owners have plenty of plugins, so for them
  Pangea is a nice-to-have until the plugins exist.
- **Flagship plugins break the chicken-and-egg.** The reference scenarios (homes, GUI shop,
  protection, chat, scoreboards, cross-server messaging) are useful plugins in their own right.
  Shipping them as real plugins on all v1 platforms proves the API and fills the empty shelf.
- **Contribution has to be possible.** Good docs, the testkit, and a conformance suite that tells a
  contributor exactly what an adapter must do are what make co-maintainers possible.

## R10. CI cost

Tiers:

1. Every push: unit tests and testkit tests (in-memory platform, strict mode on). Minutes.
2. Nightly and pre-release: the conformance suite on real Paper, Folia, Fabric, NeoForge and
   Velocity servers, plus the mixin compatibility set.
3. Release: everything, plus binary-compatibility checks of the API.

Folia's lag (R1) means Folia conformance runs against the newest Folia build, not the newest
Minecraft.

## R11. Security model

Java has no sandbox: the Security Manager is permanently disabled since JDK 24 (JEP 486). A Pangea
plugin runs with the same rights as any plugin or mod. The docs must say so plainly. Pangea isolates
classloaders for correctness, not for security.

What Pangea does control:

- HMAC-authenticated messaging with a network secret.
- No downloads at boot.
- No auto-updates.

## Gates for the vertical slice

The architecture freezes only when the homes slice shows:

1. One jar runs unchanged on Paper, Folia, Fabric and NeoForge, with its proxy part on Velocity.
2. Paper's `LifecycleEvents.COMMANDS` ordering works with Pangea's plugin loading (03 §7).
3. The conformance suite runs in CI on all five platforms.
4. Strict mode overhead is measured (R4) and per-event overhead is measured (R13).
5. Pangea's mixins load next to the compatibility set (R5).
6. The slice ports from 26.3 to 26.4 and the effort is recorded (R1). This is the number that
   decides whether a single maintainer can sustain four ports a year.

## Decisions requested

- **Licensing** (R2): MIT everywhere except GPL-3.0 for the Paper adapter, or MIT everywhere.
- **Release policy** (R1): follow each platform's own channel and stability, instead of the
  release-day promise in 03 §1. That section gets updated once this is accepted.
