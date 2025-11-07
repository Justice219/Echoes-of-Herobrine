package org.justice2x.herobrine.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.lore.LoreEntry;

import java.util.ArrayList;
import java.util.List;

import org.justice2x.herobrine.lore.LoreEntry;

import java.util.Collection;
import java.util.ArrayList;
import java.util.List;

public record LoreSyncPayload(List<Entry> entries) implements CustomPayload {

    public static final Id<LoreSyncPayload> ID = new Id<>(Identifier.of(Herobrine.MOD_ID, "lore_sync"));
    public static final PacketCodec<RegistryByteBuf, LoreSyncPayload> CODEC = PacketCodec.of(LoreSyncPayload::write, LoreSyncPayload::read);

    public static LoreSyncPayload fromLoreEntries(Collection<LoreEntry> loreEntries) {
        return new LoreSyncPayload(loreEntries.stream()
                .map(entry -> new Entry(entry.id(), entry.title(), entry.body(), entry.source()))
                .toList());
    }

    private void write(RegistryByteBuf buf) {
        buf.writeVarInt(entries.size());
        for (Entry entry : entries) {
            buf.writeIdentifier(entry.id());
            buf.writeString(entry.title());
            buf.writeString(entry.body());
            buf.writeString(entry.source());
        }
    }

    private static LoreSyncPayload read(RegistryByteBuf buf) {
        int count = buf.readVarInt();
        List<Entry> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Identifier id = buf.readIdentifier();
            String title = buf.readString();
            String body = buf.readString();
            String source = buf.readString();
            list.add(new Entry(id, title, body, source));
        }
        return new LoreSyncPayload(list);
    }

    @Override
    public Id<LoreSyncPayload> getId() {
        return ID;
    }

    public record Entry(Identifier id, String title, String body, String source) {
    }
}
