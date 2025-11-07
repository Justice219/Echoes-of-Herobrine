# Echoes Localization Workflow

Echoes now draws every player-facing string from Minecraft's lang bundles. All UI states (journals, manifestation whispers, accessibility menus) resolve keys under `assets/herobrine/lang/`.

## Editing Strings
1. Update `src/main/resources/assets/herobrine/lang/en_us.json`.
2. Keep keys sorted alphabetically and ensure each value is non-empty.
3. Run `./gradlew lintLang` to validate ordering/formatting.

## Referencing Strings in Code
- Use `Text.translatable("key", args...)` instead of literals.
- When substituting module ids or player names, pass them as format args so translators can reposition text.
- Prefer reusing vanilla keys like `options.on/off` for boolean states to reduce duplication.

## Adding New Languages
1. Copy `en_us.json` to the desired locale (e.g., `de_de.json`) inside the same lang directory.
2. Translate values while preserving format placeholders (`%s`, `%1$s`, etc.).
3. Run `./gradlew lintLang` for each file to ensure structure.

## QA Checklist
- Journal UI titles & prompts translate correctly.
- Manifestation headers/bodies adopt locale formatting.
- Accessibility/settings screens display translated labels and broadcast messages when sliders change.
