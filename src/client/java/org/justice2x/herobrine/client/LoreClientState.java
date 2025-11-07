package org.justice2x.herobrine.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.client.gui.LoreJournalScreen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LoreClientState {

    private static List<LoreEntryClient> entries = new ArrayList<>();

    private LoreClientState() {
    }

    public static void update(List<LoreEntryClient> incoming) {
        entries = List.copyOf(incoming);
    }

    public static List<LoreEntryClient> entries() {
        return Collections.unmodifiableList(entries);
    }

    public static void openJournal() {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> client.setScreen(new LoreJournalScreen(entries)));
    }

    public record LoreEntryClient(Identifier id, String title, String body, String source) {
    }
}
