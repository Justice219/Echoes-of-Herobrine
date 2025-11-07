# Telemetry & Opt-In Analytics

Echoes never phones home by default. Server owners can selectively enable the hooks below to gather balancing data or power creator overlays.

## 1. Performance Dumps
- Command: `/echoes perf dump`
- Includes encounter count, avg/max execution time, suspicion deltas/minute, and claim-block refusals.
- Use it before/after content additions to prove TPS impact stays <1 ms.

## 2. Gradle Budget Gate
- Run `./gradlew perfBudget` in CI to profile builds and enforce the configured budget (`echoesPerfBudgetMs` in `gradle.properties` – default 1000 ms).
- Fails the build if Gradle’s profile report exceeds the threshold.

## 3. Webhook Events
1. Add HTTPS endpoints to `config/echoes-of-herobrine.json` → `webhookEndpoints`.
2. Events published:
   - `manifestation.completed` – module id, persona, sandbox flag, actor, dimension.
   - `shrine.triggered` – ritual id, player, coordinates.
3. Payload structure + sample Node consumer live in `docs/webhooks.md`.

## 4. Audit Trail
- Admin commands (`/echoes status|config|setstate`, etc.) append JSON lines to `world/echoes/audit.log`.
- Mirror this file if you need tamper-proof moderation trails for streamed events.

## 5. Privacy Guidelines
- Only enable webhooks on trusted HTTPS targets (5 s timeout, failures logged but never crash the server).
- Mask player names before forwarding payloads to public dashboards if your jurisdiction requires it.
