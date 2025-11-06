# Echoes of Herobrine — AGENTS GUIDE

## Mission & Context
- Read the master PRD at `docs/PRD.md` before making feature decisions. It defines vision, pillars, success metrics, and a phased roadmap for surpassing *From the Fog*.
- The mod targets Fabric 1.21+ and must remain the most advanced, multiplayer-safe Herobrine experience. Every change should reinforce adaptive horror, shared legends, lore modularity, and respectful scares.
- Reuse and improve on *From the Fog* resources: maintain migration paths, respect legacy configs, and extend—not break—existing lore content.

## Repository Map
- `src/main/java/...` – Server/shared logic (`Herobrine.java`, registry, encounter director scaffolding).
- `src/client/java/...` – Client entrypoints, render hooks, data generators.
- `src/main/resources/` – Fabric metadata, mixins, assets.
- `docs/` – Product documentation (`PRD.md`, future design notes).
- `run/`, `build/` – Generated play/run directories (ignored in Git).

## Workflow Expectations
1. **Plan first** – Capture tasks in `TASKS.md` with checkboxes. Update status as you work.
2. **Secure & performant by default** – No exposed secrets, grief-safe mechanics, respectful of server TPS.
3. **Compatibility** – Ensure migrations and configs stay in sync with *From the Fog* formats. Avoid regressions for Sodium/Iris/claim mods.
4. **Testing** – After every change run `./gradlew build` (and `./gradlew test` when tests exist). Fix issues immediately.
5. **Commits** – Never commit without explicit user approval. When approved, use imperative subject + emoji-rich detailed body per repo guidelines.

## Build & Verification Commands
- `./gradlew build` – Primary build + unit tests.
- `./gradlew test` – Dedicated test suite when implemented.
- `./gradlew runClient` / `runServer` – Optional local validation; keep configs out of Git.

## Security, QA, and Observability
- Respect claim APIs before performing world mutations.
- Ensure manifestations replicate server-authoritatively; no client trust for critical state.
- Keep logging spoiler-free; add toggles for streamers and sensitive players.
- Aim for <1 ms/tick server cost at 30 players, profile heavy scares behind config gates.

## Collaboration Norms
- Document new systems in `docs/` and update `PRD.md` when scope shifts.
- Prefer data-driven definitions (`data/echoes/hauntings/*.json`) over hard-coded scares.
- Reference `docs/PRD.md` section IDs when creating issues or TODOs for clarity.
- Surface blockers early—especially around multiplayer consistency or compatibility gaps.

Stay aligned with the horror pillars, protect server stability, and keep the legend of Herobrine unsettling yet fair.
