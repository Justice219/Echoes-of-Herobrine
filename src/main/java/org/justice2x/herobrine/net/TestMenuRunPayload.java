package org.justice2x.herobrine.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

public record TestMenuRunPayload(String scenarioId) implements CustomPayload {

    public static final Id<TestMenuRunPayload> ID = new Id<>(Identifier.of(Herobrine.MOD_ID, "test_menu_run"));
    public static final PacketCodec<RegistryByteBuf, TestMenuRunPayload> CODEC = PacketCodec.of(TestMenuRunPayload::write, TestMenuRunPayload::read);

    private void write(RegistryByteBuf buf) {
        buf.writeString(scenarioId);
    }

    private static TestMenuRunPayload read(RegistryByteBuf buf) {
        return new TestMenuRunPayload(buf.readString());
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
