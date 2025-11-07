package org.justice2x.herobrine.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

import java.util.ArrayList;
import java.util.List;

public record TestMenuSyncPayload(List<String> scenarioIds, boolean openScreen) implements CustomPayload {

    public static final Id<TestMenuSyncPayload> ID = new Id<>(Identifier.of(Herobrine.MOD_ID, "test_menu_sync"));
    public static final PacketCodec<RegistryByteBuf, TestMenuSyncPayload> CODEC = PacketCodec.of(TestMenuSyncPayload::write, TestMenuSyncPayload::read);

    private void write(RegistryByteBuf buf) {
        buf.writeVarInt(scenarioIds.size());
        for (String id : scenarioIds) {
            buf.writeString(id);
        }
        buf.writeBoolean(openScreen);
    }

    private static TestMenuSyncPayload read(RegistryByteBuf buf) {
        int size = buf.readVarInt();
        List<String> ids = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ids.add(buf.readString());
        }
        boolean open = buf.readBoolean();
        return new TestMenuSyncPayload(ids, open);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
