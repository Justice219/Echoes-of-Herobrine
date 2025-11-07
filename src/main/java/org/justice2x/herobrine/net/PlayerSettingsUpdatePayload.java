package org.justice2x.herobrine.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

public record PlayerSettingsUpdatePayload(double personalIntensity, boolean muteAudio) implements CustomPayload {

    public static final CustomPayload.Id<PlayerSettingsUpdatePayload> ID =
            new CustomPayload.Id<>(Identifier.of(Herobrine.MOD_ID, "player_settings_update"));
    public static final PacketCodec<RegistryByteBuf, PlayerSettingsUpdatePayload> CODEC =
            PacketCodec.of(PlayerSettingsUpdatePayload::write, PlayerSettingsUpdatePayload::read);

    private void write(RegistryByteBuf buf) {
        buf.writeDouble(personalIntensity);
        buf.writeBoolean(muteAudio);
    }

    private static PlayerSettingsUpdatePayload read(RegistryByteBuf buf) {
        double personal = buf.readDouble();
        boolean mute = buf.readBoolean();
        return new PlayerSettingsUpdatePayload(personal, mute);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
