package org.justice2x.herobrine.lore;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.net.LoreNetworking;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Stores lore entries and unlocked state per player.
 */
public final class LoreRegistry {

    private final Map<Identifier, LoreEntry> entries = new HashMap<>();
    private final Map<UUID, Set<Identifier>> unlocked = new HashMap<>();
    private final Set<Identifier> globalUnlocks = new HashSet<>();

    public void reload(Map<Identifier, LoreEntry> newEntries) {
        entries.clear();
        entries.putAll(newEntries);
        Herobrine.LOGGER.info("[Echoes] Loaded {} lore entry(ies).", newEntries.size());
    }

    public Map<Identifier, LoreEntry> entries() {
        return Collections.unmodifiableMap(entries);
    }

    public Optional<LoreEntry> entry(Identifier id) {
        return Optional.ofNullable(entries.get(id));
    }

    public void unlock(ServerPlayerEntity player, Identifier entryId) {
        unlock(player, entryId, false);
    }

    public void unlock(ServerPlayerEntity player, Identifier entryId, boolean notify) {
        LoreEntry entry = entries.get(entryId);
        if (entry == null) {
            return;
        }
        unlocked.computeIfAbsent(player.getUuid(), key -> new HashSet<>()).add(entryId);
        if (notify) {
            player.sendMessage(Text.literal("[Echoes] Lore unlocked: " + entry.title()).formatted(net.minecraft.util.Formatting.AQUA), false);
        }
    }

    public Set<LoreEntry> entriesFor(ServerPlayerEntity player) {
        Set<Identifier> unlockedIds = unlocked.computeIfAbsent(player.getUuid(), uuid -> defaultUnlocked());
        Set<LoreEntry> visible = new HashSet<>();
        unlockedIds.stream()
                .map(entries::get)
                .filter(entry -> entry != null)
                .forEach(visible::add);
        return visible;
    }

    public void sendJournal(ServerPlayerEntity player) {
        unlockAutoEntries(player);
        LoreNetworking.sendJournal(player, entriesFor(player));
    }

    public void unlockAutoEntries(ServerPlayerEntity player) {
        Set<Identifier> state = unlocked.computeIfAbsent(player.getUuid(), uuid -> new HashSet<>());
        entries.values().stream()
                .filter(LoreEntry::autoUnlock)
                .map(LoreEntry::id)
                .forEach(state::add);
        state.addAll(globalUnlocks);
    }

    public void unlockGlobal(Identifier entryId) {
        if (!entries.containsKey(entryId)) {
            return;
        }
        globalUnlocks.add(entryId);
        unlocked.values().forEach(set -> set.add(entryId));
    }

    private Set<Identifier> defaultUnlocked() {
        Set<Identifier> defaults = new HashSet<>();
        entries.values().stream()
                .filter(LoreEntry::autoUnlock)
                .map(LoreEntry::id)
                .forEach(defaults::add);
        defaults.addAll(globalUnlocks);
        return defaults;
    }
}
