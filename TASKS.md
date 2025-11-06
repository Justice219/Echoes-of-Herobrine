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
- [ ] Implement ritual crafting + Echo structure placement respecting worldgen tags.
- [ ] Add lore compendium/journal UI that pulls base + imported entries.
- [ ] Deliver sandbox/test scenarios covering each manifestation & ritual via command-driven harness.
- [ ] Ship Herobrine apparition entity that uses the dedicated skin asset and ties into shrine/manifestation flow.
- [ ] Build canonical shrine summoning flow (netherrack + gold) that ties into encounter triggers and loot.

## M3 — Multiplayer Harden + Tooling
- [ ] Finalize admin dashboard commands (`/echoes status | pause | setstate`) with audit logs.
- [ ] Integrate claim-mod APIs and cross-dimension synchronization.
- [ ] Implement performance telemetry + profiling scripts (<1 ms/tick target validation).
- [ ] Provide Fabric API/webhook events for external mods + creator tools.
- [x] Ship in-game operator config menu to tweak intensity/modules without editing files.

## M4 — Polish & Beta Readiness
- [ ] Accessibility + intensity controls per player + server overrides.
- [ ] Localization-ready strings for journals, whispers, UI.
- [ ] Beta feedback pipeline + documentation refresh (`docs/PRD.md`, tutorials, migration guide).

Keep this tracker synchronized with PRD milestones before implementing features.
