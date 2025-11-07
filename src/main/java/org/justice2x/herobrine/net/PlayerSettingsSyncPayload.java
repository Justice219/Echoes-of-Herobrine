package org.justice2x.herobrine.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

public record PlayerSettingsSyncPayload(double globalIntensity,
                                        double personalIntensity,
                                        boolean muteAudio,
                                        boolean openScreen) implements CustomPayload {

    public static final CustomPayload.Id<PlayerSettingsSyncPayload> ID =
            new CustomPayload.Id<>(Identifier.of(Herobrine.MOD_ID, "player_settings_sync"));
    public static final PacketCodec<RegistryByteBuf, PlayerSettingsSyncPayload> CODEC =
            PacketCodec.of(PlayerSettingsSyncPayload::write, PlayerSettingsSyncPayload::read);

    private void write(RegistryByteBuf buf) {
        buf.writeDouble(globalIntensity);
        buf.writeDouble(personalIntensity);
        buf.writeBoolean(muteAudio);
        buf.writeBoolean(openScreen);
    }

    private static PlayerSettingsSyncPayload read(RegistryByteBuf buf) {
        double global = buf.readDouble();
        double personal = buf.readDouble();
        boolean mute = buf.readBoolean();
        boolean screen = buf.readBoolean();
        return new PlayerSettingsSyncPayload(global, personal, mute, screen);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
