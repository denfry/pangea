# Stage 3b: what admins and developers complain about

Research date: 2026-11-27. Purpose: test three proposals from [03-architecture.md](03-architecture.md)
against real complaints before freezing them. The three proposals are the runtime delivery model,
the escape hatch and the command API.

**Coverage caveat.** Reddit blocks direct fetching. A little r/admincraft content came through an
archive API, and everything else comes from GitHub issues, project docs and forum snippets.
Developer *sentiment* is therefore underrepresented, while *failure reports* are well covered.
Signal: **R** = recurring across sources, **O** = one-off.

## Admins

| Finding | Evidence | Signal |
|---|---|---|
| A shared dependency that lags a Minecraft release breaks everything that uses it | r/admincraft "protocolLib broke", 2025-04-26 (https://reddit.com/r/admincraft/comments/1k8l71o/); ProtocolLib wiki "Common Errors" | R |
| Admins blame the shared layer for its dependents' bugs and can't tell which layer broke | ProtocolLib wiki: "A lot of errors that seem to be caused by ProtocolLib are caused by a plugin that uses it", advice to binary-search plugins | R |
| One more well-known dependency is accepted | r/admincraft on running ProtocolLib and PacketEvents together, 2025-07-10 (https://reddit.com/r/admincraft/comments/1lvwl4a/) | mild R |
| Runtime updates break the content they host | Skript 2.7 warned "some addons may no longer work properly"; Fabric Language Kotlin [#183](https://github.com/FabricMC/fabric-language-kotlin/issues/183) (2026-03-31), [#187](https://github.com/FabricMC/fabric-language-kotlin/issues/187) (crash with no error message) | R |
| Downloading libraries at boot adds an outside failure mode | Paper [#12824](https://github.com/PaperMC/Paper/issues/12824), 2025-07-10: library resolution failed because the Maven mirror lacked artifacts | O |
| Silent auto-updates of the platform layer break servers | r/admincraft, 2026-10-18 (https://reddit.com/r/admincraft/comments/1x8iggd/): host auto-installed a newer NeoForge, fixed by pinning | O |
| Shading without relocation causes "jar hell"; relocating Adventure breaks Paper's native API | ChatControl "jar hell" docs; PaperMC forum thread on relocating Adventure; ProtocolLib wiki on plugins bundling parts of ProtocolLib | R |
| Admins distrust anything that sounds like a bridge or hybrid | r/admincraft 2026-07-14 (https://reddit.com/r/admincraft/comments/1uwatlr/), 2025-06-11 (https://reddit.com/r/admincraft/comments/1l8fu0v/) | R |
| spark only attributes classes to Bukkit's and Paper's plugin classloaders | `BukkitClassSourceLookup#identify` in lucko/spark returns null for other classloaders (read in source) | verified in code |

No complaint was found about plugins missing from `/plugins`. That is a gap in the evidence, not
proof that admins don't care.

## Developers

| Finding | Evidence | Signal |
|---|---|---|
| Going below an abstraction is routine, and the breakage is structural | Paper docs: internals "may change at any time"; removal of CB package relocation (2024); Paper hard fork and paperweight-userdev (2024-12) | R |
| Abstractions built on platform internals break when the platform moves | CommandAPI [#554](https://github.com/CommandAPI/CommandAPI/issues/554), 2024-05-12: `NoSuchFieldError` after Paper's Brigadier PR | R |
| Mature multi-platform projects keep explicit platform layers, they don't hide them | LuckPerms (common + per-platform + loader), Grim's platform refactor ([#2024](https://github.com/GrimAnticheat/Grim/pull/2024), 2025-04), Architectury `@ExpectPlatform` | R (design evidence) |
| cloud's main pain is docs and the v1→v2 rewrite | [cloud #646](https://github.com/Incendo/cloud/issues/646) (2024-01): "outdated documentation"; maintainer: v1 docs won't be fixed; 2.0.0 was a full rewrite with new packages | R |
| Runtime command registration is a recurring hole | [cloud-minecraft-modded #152](https://github.com/Incendo/cloud-minecraft-modded/issues/152) (2026-10): runtime registration on Fabric; [Lamp #157](https://github.com/Revxrsal/Lamp/issues/157) (2026-04): Paper Brigadier hook works only at startup | R |
| Paper's Brigadier API is lifecycle-bound, and `/reload` is unsupported | [Paper #12766](https://github.com/PaperMC/Paper/issues/12766) (2025-06); [#13163](https://github.com/PaperMC/Paper/issues/13163) (2025-10): NPE registering commands of disabled plugins | R |
| Exceptions in Brigadier-registered commands go unhandled | [cloud-minecraft #110](https://github.com/Incendo/cloud-minecraft/issues/110), 2025-03 | O |
| Developers and admins want a readable command list | [Paper #8859](https://github.com/PaperMC/Paper/issues/8859) (2023), after paper-plugins dropped `plugin.yml` commands | R |
| Developers like Brigadier's features, not its boilerplate | dev.to "You're writing Paper commands wrong" (2026): praises `.requires()` hiding suggestions and argument-bound suggestions; notes resolver boilerplate | O |
| Folia rules are hard to learn | [Folia #285](https://github.com/PaperMC/Folia/issues/285) (2024-09): "hard … to tell what the do's and don'ts are"; FoliaLib and similar wrappers exist because of it | R |
| Adventure version clashes from shading | [Artillex #1229](https://github.com/Artillex-Studios/Issues/issues/1229) (2026-10); [Arclight #1939](https://github.com/IzzelAliz/Arclight/issues/1939) | R (thin) |

No explicit "I wish there were a cross-platform plugin API" post was found (Reddit and the Spigot
forums were unreachable). Status in 2026: cloud, Lamp and CommandAPI are active. ACF is dormant (no
release since 2020) rather than archived.

## Verdicts on the three proposals

1. **Runtime model: kept, with hard requirements.** Admins accept one well-known dependency. They
   suffer when it lags Minecraft, when it updates under them, and when they can't tell which layer
   broke. The real downside: a runtime that lags a Minecraft release takes down *every* Pangea plugin
   at once, while a broken shaded library takes down one. Shading would not fix that, because the
   adapters inside every shaded copy lag in the same way. It would add jar hell and duplicate
   mixins. The answer is the requirements in [03-architecture.md §1](03-architecture.md#1-delivery-model-adr).
2. **Escape hatch: kept and redesigned.** Developers need it, and abstractions that sit on internals
   break. The new design uses per-platform modules inside a portable plugin, version-pinned
   declarations, and no access to platform internals through Pangea
   ([§12](03-architecture.md#12-platform-modules-escape-hatch-adr)).
3. **Commands: own builder over Brigadier confirmed, with requirements added.** The holes others
   fell into become requirements from day one: registration timing, unhandled exceptions, a command
   listing and documentation ([§7](03-architecture.md#7-commands-adr)).
