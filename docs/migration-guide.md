# Migration Guide — From *From the Fog* to Echoes

Echoes ships a compatibility bridge so existing survival worlds can reuse rituals, lore, and persona weighting from *From the Fog*. Follow this checklist before pointing production servers at Echoes.

## 1. Prepare
1. Back up your world save and `/config/fromthefog/*.json` files.
2. Ensure the Echoes datapacks + `config/echoes-of-herobrine.json` are committed to source control so you can diff changes.

## 2. Preview Migration
Run:

```
/echoes migrate preview
```

This command parses legacy config files, prints a diff, and reports unsupported keys (referencing PRD §Integration & Extensibility). No files are modified during preview.

## 3. Apply Migration
When satisfied with the preview:

```
/echoes migrate apply
```

The converter will:
- Map suspicion multipliers and persona weights into Echoes’ config.
- Copy lore entries into the new journal registry.
- Leave a structured report in the server log summarizing successes/warnings.

## 4. Validate
1. Use `/echoes status` and `/echoes feed` to confirm definitions loaded.
2. Run `/echoes test apparition_demo` to prove imported manifestations still fire.
3. Open `/echoes settings` as a player to ensure personal intensity controls persist (these live in `world/echoes/player-settings.json`).

## 5. Rollback Plan
If anything looks off:
- Restore the backed-up configs and rerun `/echoes migrate preview` to inspect mismatches.
- Because the migration command only edits Echoes config files, you can safely re-run it after tweaking the legacy inputs.
