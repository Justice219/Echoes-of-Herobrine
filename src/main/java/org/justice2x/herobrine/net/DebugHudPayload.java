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
        String phaseDescription,
        boolean paused,
        int moduleCount,
        double lastDelta,
        String lastReason,
        boolean summoned,
        String corruptionStage,
        long daysSinceSummon,
        long dayTimeTicks,
        double aggressionThreshold,
        long aggressionNextCheckTicks,
        double aggressionPressure,
        int eventsToday,
        int dayLimit,
        boolean corruptionDestructive,
        double stageBaseline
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
        String phaseDescription = buf.readString();
        boolean paused = buf.readBoolean();
        int modules = buf.readVarInt();
        double lastDelta = buf.readDouble();
        String lastReason = buf.readString();
        boolean summoned = buf.readBoolean();
        String stage = buf.readString();
        long daysSinceSummon = buf.readLong();
        long dayTimeTicks = buf.readLong();
        double threshold = buf.readDouble();
        long nextCheck = buf.readLong();
        double pressure = buf.readDouble();
        int events = buf.readVarInt();
        int limit = buf.readVarInt();
        boolean destructive = buf.readBoolean();
        double stageBaseline = buf.readDouble();
        return new DebugHudPayload(visible, playerSuspicion, playerAverage, playerMax, chunkAverage, chunkMax,
                intensity, phase, phaseDescription, paused, modules, lastDelta, lastReason, summoned, stage, daysSinceSummon,
                dayTimeTicks, threshold, nextCheck,
                pressure, events, limit, destructive, stageBaseline);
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
        buf.writeString(phaseDescription);
        buf.writeBoolean(paused);
        buf.writeVarInt(moduleCount);
        buf.writeDouble(lastDelta);
        buf.writeString(lastReason);
        buf.writeBoolean(summoned);
        buf.writeString(corruptionStage);
        buf.writeLong(daysSinceSummon);
        buf.writeLong(dayTimeTicks);
        buf.writeDouble(aggressionThreshold);
        buf.writeLong(aggressionNextCheckTicks);
        buf.writeDouble(aggressionPressure);
        buf.writeVarInt(eventsToday);
        buf.writeVarInt(dayLimit);
        buf.writeBoolean(corruptionDestructive);
        buf.writeDouble(stageBaseline);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
