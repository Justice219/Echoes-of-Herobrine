package org.justice2x.herobrine.lore;

import com.google.gson.JsonObject;
import net.minecraft.util.Identifier;

/**
 * Represents a codex entry for the in-game journal.
 */
public record LoreEntry(
        Identifier id,
        String title,
        String body,
        String source,
        boolean autoUnlock
) {

    public static LoreEntry fromJson(Identifier id, JsonObject json) {
        String title = json.get("title").getAsString();
        String body = json.get("body").getAsString();
        String source = json.has("source") ? json.get("source").getAsString() : "Echoes Archive";
        boolean autoUnlock = !json.has("auto_unlock") || json.get("auto_unlock").getAsBoolean();
        return new LoreEntry(id, title, body, source, autoUnlock);
    }
}
