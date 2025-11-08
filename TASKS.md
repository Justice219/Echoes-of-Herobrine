# Echoes of Herobrine — Task Tracker

- [x] Investigate canonical shrine rejection spam when lighting rituals (Nov 6).
- [x] Add `/echoes trigger list` helper + tuned suspicion decay & shrine manifest pacing (Nov 6).
- [x] Add apparition whispers + toggleable debug HUD overlay (Nov 6).
- [x] Fix admin config UI so controls stay on-screen at all resolutions (Nov 6).
- [x] Strip manifestation chat spam; rely on shrine broadcast + debug HUD for telemetry (Nov 7).
- [x] Gate aggression scheduler behind ritual summoning & day-based caps (Nov 7).
- [x] Fix debug HUD overlay rendering a blank panel so QA can read telemetry again (Nov 7).
- [x] Strip shrine ritual chat spam so only “Herobrine joined the game.” appears globally (Nov 7).
- [x] Stage an on-altar apparition or escape animation immediately after shrine summoning (Nov 7).
- [x] Make suspicion ramp upward with corruption stages instead of decaying post-summon (Nov 7).
- [x] Expand the debug HUD with explicit corruption stage + baseline telemetry (Nov 7).
- [x] Persist shrine summoning state across server reloads so corruption arcs continue (Nov 7).
- [x] Seed lore drops (villager diaries, journals) that expand each in-game day post-summon.
- [x] Author corruption arc rules (week-based escalation, optional save corruption toggle).
- [x] Expand Trickster/Hunter behaviors to include footsteps, bed-side sightings, and light combat taps.
- [x] Implement abandoned shrine structure spawning in fresh chunks.
- [x] Implement redstone scribble structure spawning during escalation.
- [x] Implement void rift corruption structures for late game + HUD stats refresh.
- [ ] Haunted paintings that rotate to face players (gallery builds).
- [ ] Minecart specter encounter that hijacks existing rails.
- [ ] Waterfalls that suddenly reverse flow during corruption.
- [ ] Ghost villager traders with cursed offers.
- [ ] Endermen whisper relay (chain of teleports culminating near player).
- [ ] Herobrine silhouette projected on nearby cliff using particles.
- [ ] Randomly inverted controls “dream” state in beds.
- [ ] Nether portal sabotage encounter (obsidian replaced mid-run).
- [ ] Compass spin storm localized to single player.
- [ ] Whispered coordinates leading to staged trap rooms.
- [x] Ensure every encounter JSON tag drives an in-game effect (Nov 6).
- [x] Draft comprehensive PRD aligning Echoes vision with *From the Fog* improvements (`docs/PRD.md`).
- [x] Refresh `AGENTS.md` to reflect workflow, structure, and security guidelines.
- [x] Restore Gradle wrapper scripts + binaries so `./gradlew build` works cross-platform.
- [x] Run `./gradlew build` after wrapper restoration to verify repo health.
- [x] Stand up suspicion tracker + `/echoes` admin toolchain for QA baselines.
- [x] Architect Encounter Director API + datapack loader + persona/sandbox commands.
- [x] Prototype *From the Fog* config migration service + `/echoes migrate` workflows.
- [x] Migrate ambient persona behaviors into datapack-driven encounter modules with scheduler hooks.
- [x] Update operator config UI + module toggles to manage the migrated encounters via standard datapack switches.
- [x] Add five classic-lore apparition encounter modules (fog stalker, tunnel echoes, sand pyramid, glyph storm, eye gleam).
- [x] Keep post-summon suspicion above the corruption floor and narrate director phases via HUD/chat cues.
- [x] Deliver villager diary lore via interactive villagers and seeded village chests after summoning.
- [x] Add configurable corruption timeline speed control with admin slider and stage math updates.
- [x] Audit all encounter JSON files to ensure phase lists are defined and aligned with persona intensity.
- [x] Author five ARG-inspired encounters expanding the early Herobrine mythos catalog.
- [x] Add three physical-interference apparitions (window stare, workbench hijack, mining shadow) to the encounter datapack.
- [x] Seed deforested groves, vacant hamlets, and other classic Herobrine landmarks across the world.
- [x] Spawn white-eyed livestock attackers at high corruption nights and hook `/locate` for custom structures.
- [x] Improve structure tooling (list/locate aliases) and surface aggression timing/threshold in the debug HUD/chat feed.

## M1 — Foundations (Adaptive Mod Core)
- [x] Implement world-state suspicion tracker across chunks, structures, and players with serialization hooks.
- [x] Architect modular Encounter Director API (personas, triggers, outcomes) with datapack-backed definitions.
- [x] Stand up command suite (`/echoes trigger`, `/echoes persona`, `/echoes sandbox`) for QA and automation.
- [x] Build compatibility/migration loader for *From the Fog* configs + assets with diff reporting.
- [x] Harden multiplayer replication primitives (shared manifestation feed + global broadcasts; hook deeper logic later).

- [x] Create minimum 30 manifestation modules with tuning knobs exposed via data + config.
  - [x] Define manifestation JSON schema (timers, suspicion deltas, persona tags).
  - [x] Prototype 5 apparition/audio templates to validate scheduler integration.
  - [x] Build automation to ingest custom datapack manifestations for QA.
- [x] Implement ritual crafting + Echo structure placement respecting worldgen tags.
  - [x] Author structure templates + processors.
  - [x] Register placement rules + density configs tied to suspicion tiers.
- [x] Add lore compendium/journal UI that pulls base + imported entries.
  - [x] MVP client screen rendering unlocked entries.
  - [x] Hook migration/import pipeline to populate journal datasets.
- [x] Deliver sandbox/test scenarios covering each manifestation & ritual via command-driven harness.
  - [x] Integrate `/echoes test <scenario>` harness with initial shrine + manifestation pings.
  - [x] Record additional scripts for apparition sightings, sabotage events.
- [x] Ship Herobrine apparition entity that uses the dedicated skin asset and ties into shrine/manifestation flow.
  - [x] Implement Fabric entity + renderer using `textures/entity/herobrine.png`.
  - [x] Drive spawn/despawn via shrine ritual + encounter director personas.
  - [x] Emit loot/aftermath hooks (totems, journal unlocks).
- [x] Build canonical shrine summoning flow (netherrack + gold) that ties into encounter triggers and loot.
  - [x] Add ritual failure states (wrong materials, cooldown messaging).
  - [x] Reward loop (loot table, lore unlock, suspicion bursts).

## M3 — Multiplayer Harden + Tooling
- [x] Finalize admin dashboard commands (`/echoes status | pause | setstate`) with audit logs.
  - [x] `/echoes pause` + `/echoes resume` gating encounter scheduler.
  - [x] Persistent audit log entries (command source, timestamp, action).
- [x] Integrate claim-mod APIs and cross-dimension synchronization.
  - [x] Adapter layer for FTB Chunks / Lands / WorldGuard.
  - [x] Nether/End echo broadcast tests (manifestations visible cross-dimension).
- [x] Implement performance telemetry + profiling scripts (<1 ms/tick target validation).
  - [x] Add `/echoes perf dump` instrumentation for suspicion/encounter timings.
  - [x] Capture regression budget in CI (Gradle profile task + thresholds).
- [x] Provide Fabric API/webhook events for external mods + creator tools.
  - [x] Publish `EchoesEvents` API (manifestation start/end, shrine triggered).
  - [x] Document webhook payload schema + sample consumer.
- [x] Ship in-game operator config menu to tweak intensity/modules without editing files.

## M4 — Polish & Beta Readiness
- [x] Accessibility + intensity controls per player + server overrides.
  - [x] Client settings screen (per-player tone dialing).
  - [x] Server broadcast to inform players of intensity shifts.
- [x] Localization-ready strings for journals, whispers, UI.
  - [x] Externalize strings to resource bundles, run i18n linter.
- [x] Beta feedback pipeline + documentation refresh (`docs/PRD.md`, tutorials, migration guide).
  - [x] Publish migration + configuration guide in `docs/`.
  - [x] Set up feedback form + telemetry opt-in docs.

## Documentation Updates
- [x] Author `docs/README.md` describing repo docs, build/test flow, and key systems overview.

Keep this tracker synchronized with PRD milestones before implementing features.

## Active Scares & Polish
- [x] Implement environmental manifestation hooks for classic Herobrine signs and defoliated trees.
- [x] Author datapack entries for the new manifestations so directors can schedule them.
- [x] Validate the new content via `./gradlew build` and sandbox triggers once implemented.
- [x] Author lore-faithful 2x2 tunnel structure definition and placement tuning.
- [x] Add sand/sandstone pyramid markers that align with Herobrine myth sightings.
- [x] Seed ominous cross-shaped shrines to echo classic warning signs.
- [x] Create leafless watcher tree structures that strip foliage for tension.
- [x] Stage cobblestone wall/shrine variations to mimic mocked player builds.
- [x] Guarantee summoned worlds always surface villager diary drops (failsafe + higher odds).
- [x] Add world save name anomalies + inventory theft scares for long-term legends.
- [x] Scale the leafless watcher clearing into a biome-sized deforestation event.
- [x] Add five low-phase (Day 0) encounters that are subtle but lore-rich.
- [x] Let aggression fire up to three low-intensity encounters on Day 0 without escalating danger.

## Aggression Ramp
- [x] Model an aggression pressure that grows over time + suspicion to push new manifestations.
- [x] Auto-trigger high-intensity manifestations once aggression crosses thresholds.
- [x] Document the new system and re-run `./gradlew build` for validation.
