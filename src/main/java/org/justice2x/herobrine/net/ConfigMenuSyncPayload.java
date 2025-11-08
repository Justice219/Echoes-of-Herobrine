package org.justice2x.herobrine.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

import java.util.ArrayList;
import java.util.List;

public record ConfigMenuSyncPayload(double globalIntensity,
                                    double corruptionTimelineDays,
                                    boolean shrineEnabled,
                                    List<ModuleEntry> modules,
                                    boolean openScreen) implements CustomPayload {

    public static final Id<ConfigMenuSyncPayload> ID = new Id<>(Identifier.of(Herobrine.MOD_ID, "config_menu_sync"));
    public static final PacketCodec<RegistryByteBuf, ConfigMenuSyncPayload> CODEC = PacketCodec.of(ConfigMenuSyncPayload::write, ConfigMenuSyncPayload::read);

    private void write(RegistryByteBuf buf) {
        buf.writeDouble(globalIntensity);
        buf.writeDouble(corruptionTimelineDays);
        buf.writeBoolean(shrineEnabled);
        buf.writeVarInt(modules.size());
        for (ModuleEntry entry : modules) {
            buf.writeString(entry.id());
            buf.writeString(entry.displayName());
            buf.writeBoolean(entry.enabled());
        }
        buf.writeBoolean(openScreen);
    }

    private static ConfigMenuSyncPayload read(RegistryByteBuf buf) {
        double intensity = buf.readDouble();
        double timelineDays = buf.readDouble();
        boolean shrine = buf.readBoolean();
        int size = buf.readVarInt();
        List<ModuleEntry> modules = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            modules.add(new ModuleEntry(buf.readString(), buf.readString(), buf.readBoolean()));
        }
        boolean open = buf.readBoolean();
        return new ConfigMenuSyncPayload(intensity, timelineDays, shrine, modules, open);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    public record ModuleEntry(String id, String displayName, boolean enabled) {
    }
}
