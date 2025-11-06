# Echoes of Herobrine — Task Tracker

- [x] Draft comprehensive PRD aligning Echoes vision with *From the Fog* improvements (`docs/PRD.md`).
- [x] Refresh `AGENTS.md` to reflect workflow, structure, and security guidelines.
- [x] Restore Gradle wrapper scripts + binaries so `./gradlew build` works cross-platform.
- [x] Run `./gradlew build` after wrapper restoration to verify repo health.
- [x] Stand up suspicion tracker + `/echoes` admin toolchain for QA baselines.
- [x] Architect Encounter Director API + datapack loader + persona/sandbox commands.
- [x] Prototype *From the Fog* config migration service + `/echoes migrate` workflows.

## M1 — Foundations (Adaptive Mod Core)
- [x] Implement world-state suspicion tracker across chunks, structures, and players with serialization hooks.
- [x] Architect modular Encounter Director API (personas, triggers, outcomes) with datapack-backed definitions.
- [x] Stand up command suite (`/echoes trigger`, `/echoes persona`, `/echoes sandbox`) for QA and automation.
- [x] Build compatibility/migration loader for *From the Fog* configs + assets with diff reporting.
- [x] Harden multiplayer replication primitives (shared manifestation feed + global broadcasts; hook deeper logic later).

## M2 — Content Burst (Rituals & Manifestations)
- [ ] Create minimum 30 manifestation modules with tuning knobs exposed via data + config.
  - [ ] Define manifestation JSON schema (timers, suspicion deltas, persona tags).
  - [ ] Prototype 5 apparition/audio templates to validate scheduler integration.
  - [ ] Build automation to ingest custom datapack manifestations for QA.
- [ ] Implement ritual crafting + Echo structure placement respecting worldgen tags.
  - [ ] Author structure templates + processors.
  - [ ] Register placement rules + density configs tied to suspicion tiers.
- [ ] Add lore compendium/journal UI that pulls base + imported entries.
  - [ ] MVP client screen rendering unlocked entries.
  - [ ] Hook migration/import pipeline to populate journal datasets.
- [ ] Deliver sandbox/test scenarios covering each manifestation & ritual via command-driven harness.
  - [x] Integrate `/echoes test <scenario>` harness with initial shrine + manifestation pings.
  - [ ] Record additional scripts for apparition sightings, sabotage events.
- [ ] Ship Herobrine apparition entity that uses the dedicated skin asset and ties into shrine/manifestation flow.
  - [ ] Implement Fabric entity + renderer using `textures/entity/herobrine.png`.
  - [ ] Drive spawn/despawn via shrine ritual + encounter director personas.
  - [ ] Emit loot/aftermath hooks (totems, journal unlocks).
- [ ] Build canonical shrine summoning flow (netherrack + gold) that ties into encounter triggers and loot.
  - [ ] Add ritual failure states (wrong materials, cooldown messaging).
  - [ ] Reward loop (loot table, lore unlock, suspicion bursts).

## M3 — Multiplayer Harden + Tooling
- [ ] Finalize admin dashboard commands (`/echoes status | pause | setstate`) with audit logs.
  - [x] `/echoes pause` + `/echoes resume` gating encounter scheduler.
  - [ ] Persistent audit log entries (command source, timestamp, action).
- [ ] Integrate claim-mod APIs and cross-dimension synchronization.
  - [ ] Adapter layer for FTB Chunks / Lands / WorldGuard.
  - [ ] Nether/End echo broadcast tests (manifestations visible cross-dimension).
- [ ] Implement performance telemetry + profiling scripts (<1 ms/tick target validation).
  - [ ] Add `/echoes perf dump` instrumentation for suspicion/encounter timings.
  - [ ] Capture regression budget in CI (Gradle profile task + thresholds).
- [ ] Provide Fabric API/webhook events for external mods + creator tools.
  - [ ] Publish `EchoesEvents` API (manifestation start/end, shrine triggered).
  - [ ] Document webhook payload schema + sample consumer.
- [x] Ship in-game operator config menu to tweak intensity/modules without editing files.

## M4 — Polish & Beta Readiness
- [ ] Accessibility + intensity controls per player + server overrides.
  - [ ] Client settings screen (per-player tone dialing).
  - [ ] Server broadcast to inform players of intensity shifts.
- [ ] Localization-ready strings for journals, whispers, UI.
  - [ ] Externalize strings to resource bundles, run i18n linter.
- [ ] Beta feedback pipeline + documentation refresh (`docs/PRD.md`, tutorials, migration guide).
  - [ ] Publish migration + configuration guide in `docs/`.
  - [ ] Set up feedback form + telemetry opt-in docs.

Keep this tracker synchronized with PRD milestones before implementing features.
