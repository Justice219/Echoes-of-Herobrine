package org.justice2x.herobrine.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

public record DebugHudPayload(
        boolean visible,
        double playerSuspicion,
        double playerAverage,
        double playerMax,
        double chunkAverage,
        double chunkMax,
        double globalIntensity,
        String phase,
        boolean paused,
        int moduleCount,
        double lastDelta,
        String lastReason
) implements CustomPayload {

    public static final CustomPayload.Id<DebugHudPayload> ID =
            new CustomPayload.Id<>(Identifier.of(Herobrine.MOD_ID, "debug_hud"));
    public static final PacketCodec<RegistryByteBuf, DebugHudPayload> CODEC =
            PacketCodec.of(DebugHudPayload::write, DebugHudPayload::read);

    private static DebugHudPayload read(RegistryByteBuf buf) {
        boolean visible = buf.readBoolean();
        double playerSuspicion = buf.readDouble();
        double playerAverage = buf.readDouble();
        double playerMax = buf.readDouble();
        double chunkAverage = buf.readDouble();
        double chunkMax = buf.readDouble();
        double intensity = buf.readDouble();
        String phase = buf.readString();
        boolean paused = buf.readBoolean();
        int modules = buf.readVarInt();
        double lastDelta = buf.readDouble();
        String lastReason = buf.readString();
        return new DebugHudPayload(visible, playerSuspicion, playerAverage, playerMax, chunkAverage, chunkMax,
                intensity, phase, paused, modules, lastDelta, lastReason);
    }

    private void write(RegistryByteBuf buf) {
        buf.writeBoolean(visible);
        buf.writeDouble(playerSuspicion);
        buf.writeDouble(playerAverage);
        buf.writeDouble(playerMax);
        buf.writeDouble(chunkAverage);
        buf.writeDouble(chunkMax);
        buf.writeDouble(globalIntensity);
        buf.writeString(phase);
        buf.writeBoolean(paused);
        buf.writeVarInt(moduleCount);
        buf.writeDouble(lastDelta);
        buf.writeString(lastReason);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
