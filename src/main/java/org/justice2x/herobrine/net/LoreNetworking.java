package org.justice2x.herobrine.net;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import org.justice2x.herobrine.lore.LoreEntry;

import java.util.Collection;

public final class LoreNetworking {

    private LoreNetworking() {
    }

    public static void sendJournal(ServerPlayerEntity player, Collection<LoreEntry> entries) {
        ServerPlayNetworking.send(player, LoreSyncPayload.fromLoreEntries(entries));
    }
}
