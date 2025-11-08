# Echoes of Herobrine — Product Requirements Document

## Vision
Deliver the most advanced, atmospheric, and replayable Herobrine experience on Fabric by fusing dynamic horror storytelling with modern AI-driven encounters. The mod should feel like the canonical sequel to community favorites such as *From the Fog*: fully compatible, remixable, and terrifying in both single-player and multiplayer survival worlds without breaking progression or server stability.

## Goals
- Establish Echoes of Herobrine as the definitive Fabric Herobrine mod by surpassing *From the Fog* in believability, encounter variety, and multiplayer-readiness.
- Provide systemic scares that respond to player actions, base-building, and combat proficiency, ensuring each world tells a unique legend.
- Ship with turnkey compatibility layers so servers using *From the Fog* can migrate and retain configuration, lore items, and custom assets.
- Maintain survival balance: no unavoidable griefing, clear recovery mechanics, and zero dupes/crashes.
- Ensure every subsystem (AI, manifestations, rituals, audio, UI) is modular, hot-swappable, and testable through commands, datapacks, and APIs.

### Non-Goals
- Recreating Java-exclusive story modes or scripted campaigns.
- Supporting Forge at launch (Fabric-first; Forge can be an expansion).
- Implementing VR-specific interactions (ensure it doesn't break, but no VR features yet).

## Success Metrics
- 95% of beta players report “Herobrine feels unpredictable and reactive” in surveys.
- Server TPS impact < 5% at 30 concurrent players with horror systems enabled.
- 80% reuse rate of *From the Fog* config/lore assets via migration wizard.
- 10k CurseForge downloads in first 60 days with average rating ≥ 4.6/5.

## Target Audience
- **Lore-driven survival players** who want ambient horror woven into normal gameplay.
- **Server owners & content creators** seeking configurable scares for streams/events.
- **Modpack curators** who want an “S-tier” Herobrine module with minimal balancing work.

## Product Pillars
1. **Adaptive Haunting** – AI-driven escalation that studies player behavior, colonies, and rituals.
2. **Shared Legends** – Multiplayer-aware manifestations where all players witness consistent events to avoid gaslighting confusion.
3. **Lore-first Modularity** – Data-driven rituals, artifacts, and structures compatible with other mods (especially *From the Fog* resources).
4. **Respectful Horror** – Scares that feel fair, foreshadowed, and resettable so the world remains playable long-term.

## Implementation Status (Nov 2025 Snapshot)
- Suspicion tracker, encounter director shell, and `/echoes` command suite landed; config migration from *From the Fog* is live.
- Canonical shrine ritual now fully gates the experience: nothing escalates until operators perform it, at which point the lone global broadcast “Herobrine joined the game.” fires and the apparition loop begins.
- Runtime config service, `/echoes debug hud` overlay toggle, and shrine/manifestation controls are implemented. Manifestations no longer spam chat—only the shrine announcement appears globally, preserving the myth for survival players.
- Modrinth deploy automation in place for every build to speed beta iteration.
- QA harness seeded with `/echoes test <scenario>` so designers can trigger suspicion spikes or encounter pings without external tooling.
- Aggression scheduler sits beside the director but now respects the summoning gate and day-based caps (Day 0 = 1 ambient encounter, +1 per in-game day up to 5). This lets us deliver the requested “slow corruption” arc over multiple Minecraft weeks.

## Near-Term Deliverables
- **Shrine & Apparition Loop** – Finalize the shrine summoning flow with a bespoke apparition entity that leverages the dedicated skin, scripted spawn VO/SFX, loot hooks, and deterministic despawn logic tied to encounter director phases.
- **Encounter Personas v1** – Wire persona-specific behaviors (Watcher sightings, Trickster sabotage, Hunter chases) into the director with config-driven weighting to exercise the migration/command tooling.
- **Operator UX** – Expand the current chat-based config helper into an interactive UI surface (screen or custom widget) while retaining `/echoes config` parity; document hot-reload semantics.
- **Manifestation Library** – Stand up an initial pack of scare templates (auditory, environmental, NPC possession) with data-driven parameters so the director can cycle content during internal tests.
- **Multiplayer Hardening** – Design replication rules for hallucinations/apparitions, add claim-mod shims, and capture load-test targets (<1 ms tick, <5% TPS impact at 30 players).

## Competitive / Inspiration Notes
| Mod | Strengths | Gaps to Exploit |
| --- | --- | --- |
| *From the Fog* | Atmospheric sightings, config depth | Limited multiplayer sync, predictable escalation, lighter AI |
| *Herobrine Reborn* | Aggressive combat, items | Lacks subtle horror, poor Fabric support |
| Adventure datapacks | Story moments | Not systemic, high maintenance |

Echoes should import *From the Fog*’s lore files, sound banks, and config toggles through a migration wizard, while extending them with richer AI states and server replication.

## Experience Overview
1. **Dormant Legend (Pre-Summon)** – The world is calm. No manifestations play, but villages, journals, and ruins whisper about Herobrine. Only lore drops and migration content appear.
2. **First Omen Days (0‑3 in-game days after the shrine)** – Ritual success spawns the apparition, plays one Enderman-stare sting, and posts “Herobrine joined the game.” to chat. All other encounters are silent world changes (leafless trees, misplaced blocks, sightings behind trees). Aggression scheduler allows one ambient event on Day 0, two on Day 1, etc.
3. **Escalation (Week 1‑2)** – Personas assert themselves with differentiated behaviors (Watcher stalking beds, Trickster slipping diaries into chests, Hunter engaging in mines). Multiplayer experiences stay synchronized without ever dumping text in chat; operators rely on `/echoes debug hud` or audit logs.
4. **Corruption Arc (Week 3+)** – If ignored, Herobrine becomes destructive: sand pyramids consume villages, Nether veins bleed into forests, and optional “save corruption” sequences scramble chunks. This arc is opt-in via config but forms the canonical finale after roughly three in-game weeks.

## Feature Requirements

### Core Systems
- [ ] World-state tracker storing suspicion level per chunk, structure, and player.
- [ ] Event scheduler that blends deterministic triggers (rituals, artifacts) with weighted randomness so scares never repeat verbatim.
- [ ] Lore compendium accessible via in-game journal, pulling entries from bundled + imported (*From the Fog*) datasets.

### Herobrine AI & Encounter Director
- [ ] Behavior tree with distinct personas (Watcher, Trickster, Hunter) unlocked by player actions.
- [ ] Machine-learning-inspired “interest model” that records what scares each player responds to (sound, mobs, inventory theft) and biases future encounters.
- [ ] Shared hallucination engine ensuring multiple players see the same apparitions/timestamps to prevent desync.
- [ ] Optional *From the Fog* compatibility mode where legacy events are reinterpreted through the new director.

### Manifestations & Content
- [ ] 30+ scare templates (apparitions, environmental glitches, NPC possession) each with tuning parameters.
- [ ] Ritual crafting system with multi-block setups, requiring reagents sourced from Nether, End, and overworld ruins.
- [ ] “Echo structures” (abandoned shrines, redstone scribbles, void rifts) procedurally inserted into unexplored chunks; configurably rare to avoid world clutter.
  - [ ] Abandoned shrine remnants unlocked once the ritual fires; golden crosses half-buried in moss, occasionally hiding village diaries.
  - [ ] “Redstone scribbles” that braid dust/repeaters across the landscape during the escalation phase.
  - [ ] Late-game void rifts (crying obsidian + soul fire) that only appear during the corruption stage and optionally corrupt terrain.
- [ ] Banishment arcs split into research, preparation, encounter, aftermath; each arc spans several in-game days.
- [ ] Canonical shrine summoning (netherrack-on-gold altar) that allows players to intentionally invoke Herobrine, spawning bespoke manifestations and loot hooks.
- [ ] Lore artifacts seeded in-world (villager diaries, journals in strongholds) that unlock progressively grimmer entries the longer Herobrine remains summoned.
- [ ] Ambient persona behaviors (footsteps, bedside sightings, hunter taps) that scale with corruption stages and never rely on chat spam.

### Modularity & Developer Tooling
- [ ] Every manifestation, ritual, persona, and lore entry defined via discrete data modules (`data/echoes/<module>/...`) so content can be added/removed without code changes.
- [ ] Command suite (`/echoes trigger <event>`, `/echoes persona <state>`, `/echoes ritual simulate`) enabling QA, creators, and automated tests to spawn specific encounters on demand.
- [ ] Scenario scripting engine that loads JSON test plans (seed, weather, players, triggers) for deterministic regression suites.
- [ ] Toggleable “sandbox mode” where Herobrine systems run in isolation for validation packs and tutorials.
- [ ] Fabric API hooks + events emitted for each module stage so downstream mods/tests can listen and assert outcomes.

### Multiplayer & Server Support
- [ ] Server-authoritative replication for all manifestations, with delta compression to keep bandwidth low.
- [ ] Admin dashboard commands (`/echoes status`, `/echoes setstate`) for debugging, pausing, or forcing phases.
- [ ] Cross-dimension synchronization so players in Nether/End still feel global hauntings.
- [ ] Grief guardrails: possessions never break protected claims, sabotage actions respect server claim APIs (e.g., FTB Chunks, Lands).

### Integration & Extensibility
- [ ] Config migration wizard that reads *From the Fog* JSON/TOML and maps settings to Echoes equivalents; produce report of unsupported keys.
- [ ] Data pack hooks for custom sightings, soundscapes, and loot tables; document schema.
- [ ] Public Fabric API entrypoints so other mods can raise Herobrine suspicion or subscribe to events.
- [ ] Resource pack overlay pipeline enabling creators to ship alternate Herobrine skins/voices.

### UX, Audio, and Accessibility
- [ ] Horror intensity slider per player plus server override.
- [ ] Subtitle support for whispers/ambience, color-blind safe particles, and motd warnings for sensitive players.
- [ ] Replay-friendly logging (toggleable) to help creators capture evidence without spoiling hidden mechanics.
- [ ] Minimal HUD clutter; use diegetic cues (flickering lanterns, entity eyes) whenever possible.
- [ ] Dedicated “evidence mode” overlay that can be toggled via command to show internal module ids/state for QA builds only.
- [ ] In-game operator config menu surfaced via UI so admins can tune intensity/modules without editing files or restarting servers.

### Performance & Quality
- [ ] Target <1 ms/tick on server thread at 30 players; stress-test scripts required.
- [ ] Automated regression pack ensuring core encounters replay deterministically for QA.
- [ ] Crash-safe persistence: partial events roll back if the server restarts mid-scare.

## Technical Requirements

### Architecture
- Fabric Loader ≥ 0.15; Minecraft 1.21 baseline with rapid backports as feasible.
- Kotlin + Java mix allowed; central “Encounter Director” module exposes async-safe API.
- Dedicated data-driven definition files stored under `data/echoes/hauntings/*.json`.

### Data & Config
- TOML config for server defaults; per-player client config stored locally.
- Config hot-reload command to avoid restarts during balancing.
- Built-in validation to prevent impossible parameter combos (e.g., 0 cooldown + high intensity).

### Compatibility
- Works with Sodium, Iris, OptiFine alternatives—no reliance on unsupported mixins.
- Hooks into popular claim mods and Fabric API events to respect protections.
- Provide patch notes & detection for conflicting Herobrine mods (option to disable them or run in compatibility mode).

- `/echoes debug hud on|off [player]` renders a top-left overlay (suspicion, director phase, deltas) for QA without spoiling immersion. Only players with the HUD enabled receive manifestation text.
- Dev command `/echoes debug` enabling free-cam spectating of Herobrine entity.
- Content creator sandbox world plus documentation for adding scares.
- Optional analytics hook (event counts, scare success) via server log emitters; no external network calls unless server explicitly enables webhooks.
- `/echoes perf dump` surfaces encounter timings + suspicion rates; CI `gradlew perfBudget` runs Gradle profiles with a <1s budget gate.
- Webhook schema documented in `docs/webhooks.md`; endpoints receive manifestation/shrine payloads when `webhookEndpoints` are configured.
- Test harness entrypoints that can be invoked headlessly (`/echoes test <scenario>`) to validate modules during CI and manual QA.
- Localization & translation workflow captured in `docs/localization.md`; `./gradlew lintLang` guards key ordering.
- Server operator + player-facing knobs documented in `docs/configuration.md`, migrations in `docs/migration-guide.md`.

## UX Copy & Narrative Beats
- Key phrases (e.g., “He sees the watchers”) pre-written in multiple variations to avoid repetition.
- Journal entries unlock as players collect artifacts; ensure localization-ready strings.
- Event breadcrumbs (scratched messages, redstone pulses) logically tie into Herobrine mythos and *From the Fog* references.

## Testing Strategy
- Unit tests for AI state transitions and scheduler weight calculations.
- Integration harness simulating multi-player nights with recorded seeds.
- Multiplayer soak tests (≥ 8 concurrent) validating synchronized hallucinations.
- Compatibility suite verifying migration of at least 5 real-world *From the Fog* server configs.
- Command-driven acceptance tests that trigger each manifestation/ritual/module and assert expected world state for deterministic verification.

## Feedback & Telemetry
- `docs/beta-feedback.md` defines the release candidate feedback loop (perfBudget, perf dump, shared form).
- Telemetry is opt-in via `docs/telemetry-opt-in.md` (audit logs, webhooks, `/echoes perf dump`), satisfying privacy requirements.

## Timeline (T-shirt sizes)
- **M1 – Foundations (4 weeks)**: Core director, suspicion tracker, minimal manifestations, config loader.
- **M2 – Content Burst (6 weeks)**: Rituals, structures, 20 scare templates, migration wizard alpha.
- **M3 – Multiplayer Harden (4 weeks)**: Replication, admin tools, grief guardrails, load testing.
- **M4 – Polish & Beta (3 weeks)**: Accessibility, localization, documentation, beta feedback loop.

## Risks & Mitigations
- **Server performance regressions** – Mitigate with profiling harness, opt-in heavy scares.
- **Content exhaustion** – Ship data-pack hooks + procedural variations to keep scares fresh.
- **Player griefing perception** – Provide transparent intensity controls, clear opt-out instructions.
- **Compatibility drift with *From the Fog*** – Maintain automated diffs vs. upstream configs each release.

## Open Questions
- Should we bundle bespoke soundtrack assets or rely on ambient cues only?
- Do we support Fabric Quests integration for story arcs at launch?
- What telemetry (if any) are server owners comfortable enabling for balancing?
