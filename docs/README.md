# Echoes of Herobrine — Documentation Hub

This folder collects every design note, operator guide, and integration reference that keeps Echoes aligned with the horror pillars defined in `docs/PRD.md`. Use this file to figure out where to look next and how the moving pieces fit together.

## How the mod is structured
- **Core runtime (server + shared):** `src/main/java/...` hosts the Fabric entrypoint, suspicion tracker, encounter director, persona registry, and ritual logic. Every systemic scare—apparitions, sabotage, whispers—flows through the director so encounters remain data-driven and multiplayer-safe.
- **Client layer:** `src/client/java/...` wires accessibility screens, journal UI, renderer hooks, and dev tooling. Nothing gameplay-critical stays client-authoritative; clients only render or request state changes.
- **Data & assets:** `src/main/resources/` contains mixins, Fabric metadata, manifestation datapacks (`data/echoes/hauntings/*.json`), languages, models, and the canonical shrine structure templates. Keeping modules in data lets servers hot-swap encounters without patches.
- **Generated outputs:** `run/` and `build/` are Gradle artifacts/play folders. They stay ignored—never edit lore or configs here.

## Key gameplay systems
1. **Suspicion Tracker** – Monitors player actions, structures, and rituals to decide when the director should escalate. Suspicion values serialize with the world so long-term legends persist.
2. **Aggression Pressure** – A new scheduler watches average/max suspicion plus idle time since the last scare, building “pressure” until it auto-triggers high-intensity manifestations (favoring Hunter/violent tags) with no operator input. If players refuse to engage, Herobrine escalates on his own.
3. **Encounter Director & Personas** – The director consumes datapack modules tagged for personas like *Watcher*, *Trickster*, or *Hunter*. Weighting, cooldowns, and sandbox commands (`/echoes trigger`, `/echoes persona`, `/echoes sandbox`) all route through this API so designers can extend content without code.
4. **Manifestation Library** – Each manifestation JSON describes timers, suspicion deltas, audio cues, replication requirements, tag-driven environmental effects, and optional `command` aliases so `/echoes trigger glass_tap` no longer needs the full identifier. Every tag under `data/herobrine/echoes/encounters/*.json` maps to a concrete behavior in `EnvironmentalManifestations`, so modules never silently “do nothing.” Module toggles live in `config/echoes-of-herobrine.json` and can be flipped live via `/echoes config module <id> enable|disable`.
5. **Shrines & Rituals** – The canonical netherrack-on-gold ritual spikes suspicion, summons the apparition entity, and ties into loot + journal unlocks. Claim-aware placement and cooldown messaging ensure the scare stays fair for SMPs.
6. **Operator Controls** – `/echoes status|pause|resume|config` plus the in-game config UI give admins deterministic control. `/echoes suspicion` now reports the caller’s suspicion, `/echoes suspicion player <name>` inspects others, `/echoes suspicion report` dumps the global intensity + tracker variables, `/echoes trigger list [player]` shows every module with per-player readiness, and `/echoes debug hud on|off [player]` toggles a scoreboard-style overlay for live stats. Every action is logged to `world/echoes/audit.log` for moderation and streamer safety.
7. **Migration & Compatibility** – `/echoes migrate preview|apply` reads legacy *From the Fog* configs, maps them into Echoes, and reports unsupported keys. The datapack-first content system ensures Sodium/Iris/claim-mod compatibility remains intact.
8. **Observability** – `/echoes perf dump`, Gradle’s `perfBudget` task, optional webhook payloads, and opt-in telemetry help keep tick cost under 1 ms while providing data to beta testers.

## Build, test, and profiling workflow
| Command | Purpose |
| --- | --- |
| `./gradlew build` | Compiles the Fabric mod, runs unit tests, and validates resources. Run after every change. |
| `./gradlew test` | Executes the dedicated test suite (when present) without rebuilding assets. |
| `./gradlew runClient` / `./gradlew runServer` | Spins up dev instances pointing at the `run/` directory. Keep experimental configs out of Git. |
| `./gradlew perfBudget` | Profiles the build and fails if it exceeds the configured `echoesPerfBudgetMs` (default 1000 ms). |
| `/echoes perf dump` | In-world command that reports encounter timings so you can confirm server TPS stays healthy. |

Always rerun `./gradlew build` before opening a PR, and capture a `perf dump` if you touched encounter logic or datapacks.

## Document map
- `docs/PRD.md` – The master product requirements (vision, pillars, success metrics, and phased roadmap). Reference section IDs when filing issues or TODOs.
- `docs/configuration.md` – Operator + player knobs: config file schema, `/echoes config ...` commands, shrine toggles, and accessibility sliders.
- `docs/migration-guide.md` – Step-by-step workflow for importing *From the Fog* configs, validating the conversion, and rolling back safely.
- `docs/localization.md` – How to manage lang bundles, run `./gradlew lintLang`, and add new locales for journals/UI.
- `docs/telemetry-opt-in.md` – Privacy-safe profiling hooks, webhook enablement, Gradle budget gates, and audit trail expectations.
- `docs/webhooks.md` – JSON schema + sample consumer for manifestation/shrine events once `webhookEndpoints` are configured.
- `docs/beta-feedback.md` – Required beta loop: local build, perf budget check, `/echoes perf dump`, evidence checklist, and submission form.
- `docs/beta-feedback.md` references `world/echoes/audit.log`, `/echoes feed`, and the profile HTML reports under `build/reports/profile`.

## Working guidelines
- Keep new scares data-driven: prefer `data/echoes/...` JSON over hard-coded behaviors.
- Respect claim APIs and multiplayer replication rules—server is always the source of truth.
- When expanding scope, update `docs/PRD.md` and add/complete tasks in `TASKS.md` so the roadmap mirrors reality.
- Document new systems here or in a child file inside `docs/` so contributors never have to reverse-engineer features from code alone.

## Summoning Herobrine — Canonical Shrine Ritual
1. **Prerequisites**
   - Server config must have `shrineEnabled = true`. Operators can toggle it via `/echoes config shrine enable|disable`.
   - Perform the ritual in the Overworld; other dimensions are ignored.
   - Carry the activation item (`flint_and_steel`) plus the reagents: 1× `ghast_tear` and 1× `ender_eye`.
2. **Build the shrine**
   - Place a `netherrack` block at the center (this is the anchor the ritual scans).
   - Directly beneath it, embed a `gold_block`.
   - Form a gold “plus” in the same layer: add four more `gold_block`s one block out on the +X, -X, +Z, and -Z axes (see `data/herobrine/echoes/rituals/canonical_shrine.json` for the exact template).
   - Keep the block above the netherrack clear so the fire + lightning effect has space.
   - Server operators can skip manual building via `/echoes shrine spawn [x y z]` (defaults to the caller’s feet). `/echoes ritual spawn <namespace:path> [x y z]` works for any ritual template, not just the canonical shrine.
3. **Light the shrine**
   - Right-click the netherrack with flint and steel while holding the reagents. Claim protections or anti-grief mods must allow the action.
   - Echoes validates the shape, dimension, cooldown (2 400 ticks ≈ 2 minutes), and reagents. On success it consumes one ghast tear + ender eye, damages the flint and steel, and logs the event to `world/echoes/audit.log`.
4. **Aftermath**
   - The shrine ignites, cosmetic lightning strikes, and the encounter director triggers `herobrine:echoes/encounters/shrine_manifest`, summoning the apparition tied to the current persona.
   - Players gain +18 suspicion (fueling escalation) and roll on the reward table (totem of undying + echo shards by default). Failed attempts apply a -6 suspicion penalty and display the failure message from the ritual definition.
   - Cooldown messaging (“The ritual energy hasn’t reset yet”) prevents spam; operators can also pause encounters with `/echoes pause` if testing.

Use `/echoes test shrine_manifest` or `/echoes sandbox` flows when verifying datapack changes before asking players to perform the ritual in survival.

Staying disciplined about docs ensures Echoes remains the most advanced, respectful Herobrine experience on Fabric while keeping migration paths and performance guarantees intact.
