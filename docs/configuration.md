# Echoes Configuration & Controls

Echoes exposes two layers of tuning:

1. **Server overrides** – Operators adjust global intensity, shrine toggles, and module availability via config files or `/echoes config ...` commands.
2. **Per-player accessibility** – Every player can open an in-game slider to dial personal scare intensity or mute manifestation audio without reducing server difficulty.

## Server Defaults (`config/echoes-of-herobrine.json`)

| Field | Description |
| --- | --- |
| `globalIntensity` | Multiplies every suspicion delta and manifestation weight. Recommended range `0.75–1.5`. |
| `shrineEnabled` | Enables the canonical netherrack-on-gold ritual. Disable for lore-friendly pacifist servers. |
| `moduleToggles` | Map of `<namespace:path>` -> `true/false` overrides for individual manifestation JSON modules. |
| `webhookEndpoints` | Optional HTTPS endpoints that receive manifestation/shrine JSON payloads (see `docs/webhooks.md`). |

Reload with `/echoes config reload` or edit values live using the operator config screen (`/echoes config menu`).

## Global Intensity Overrides
- `/echoes config intensity <value>` clamps to `0.1 – 3.0` and immediately broadcasts the new multiplier to all players.
- `/echoes perf dump` + `./gradlew perfBudget` help validate the new target stays under the 1 ms/tick budget.

## Module Management
Use `/echoes config module <id> enable|disable` to hot-toggle datapack encounters. The config menu lists every module plus the exact command for reenabling it.

## Shrine & Ritual Controls
- `/echoes config shrine enable|disable` flips ritual availability without touching datapacks.
- Claim protections and performance telemetry respect the toggle automatically.

## Player Accessibility Menu
- Every player can run `/echoes settings` to open the new accessibility screen.
- Slider range: `0.25× – 1.5×` personal intensity (multiplies with the server’s global intensity).
- Toggle: *Mute manifestation audio* (skips sound cues per-player, while still sending chat whispers).
- Changes sync instantly to the server, persist between sessions, and emit a confirmation message so stream moderators can audit adjustments.

## Audit & Persistence
- Admin actions (`/echoes status|pause|setstate|config ...`) write to `world/echoes/audit.log`.
- Player accessibility preferences live in `world/echoes/player-settings.json`; copy this file when migrating worlds to preserve personal dials.
