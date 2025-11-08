package org.justice2x.herobrine.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

public record ConfigUpdatePayload(Action action, double intensity, boolean boolValue, String moduleId)
        implements CustomPayload {

    public static final Id<ConfigUpdatePayload> ID = new Id<>(Identifier.of(Herobrine.MOD_ID, "config_update"));
    public static final PacketCodec<RegistryByteBuf, ConfigUpdatePayload> CODEC = PacketCodec.of(ConfigUpdatePayload::write, ConfigUpdatePayload::read);

    public enum Action {
        INTENSITY,
        TIMELINE,
        SHRINE,
        MODULE
    }

    private void write(RegistryByteBuf buf) {
        buf.writeEnumConstant(action);
        buf.writeDouble(intensity);
        buf.writeBoolean(boolValue);
        buf.writeBoolean(moduleId != null);
        if (moduleId != null) {
            buf.writeString(moduleId);
        }
    }

    private static ConfigUpdatePayload read(RegistryByteBuf buf) {
        Action action = buf.readEnumConstant(Action.class);
        double intensity = buf.readDouble();
        boolean boolValue = buf.readBoolean();
        String moduleId = buf.readBoolean() ? buf.readString() : null;
        return new ConfigUpdatePayload(action, intensity, boolValue, moduleId);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    public static ConfigUpdatePayload intensity(double value) {
        return new ConfigUpdatePayload(Action.INTENSITY, value, false, null);
    }

    public static ConfigUpdatePayload timeline(double days) {
        return new ConfigUpdatePayload(Action.TIMELINE, days, false, null);
    }

    public static ConfigUpdatePayload shrine(boolean enabled) {
        return new ConfigUpdatePayload(Action.SHRINE, 0.0, enabled, null);
    }

    public static ConfigUpdatePayload module(String id, boolean enabled) {
        return new ConfigUpdatePayload(Action.MODULE, 0.0, enabled, id);
    }

}
