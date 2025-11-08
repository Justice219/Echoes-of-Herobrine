package org.justice2x.herobrine.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;
import net.minecraft.world.PersistentStateType;

/**
 * Persists whether the canonical shrine ritual already succeeded in this save.
 */
public final class SummoningState extends PersistentState {

    private static final String KEY = "echoes_summoning";
    private static final Codec<SummoningState> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.BOOL.fieldOf("summoned").orElse(false).forGetter(SummoningState::isSummoned),
                    Codec.LONG.fieldOf("summon_tick").orElse(-1L).forGetter(SummoningState::summonTick)
            ).apply(instance, SummoningState::new)
    );
    private static final PersistentStateType<SummoningState> TYPE =
            new PersistentStateType<>(KEY, unused -> new SummoningState(), unused -> CODEC, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

    private boolean summoned;
    private long summonTick = -1L;

    public SummoningState() {
    }

    private SummoningState(boolean summoned, long summonTick) {
        this.summoned = summoned;
        this.summonTick = summonTick;
    }

    public static SummoningState get(ServerWorld world) {
        ServerWorld overworld = world.getServer().getOverworld();
        PersistentStateManager manager = overworld.getPersistentStateManager();
        return manager.getOrCreate(TYPE);
    }

    public boolean isSummoned() {
        return summoned;
    }

    public long summonTick() {
        return summonTick;
    }

    public void markSummoned(long tick) {
        if (!summoned || summonTick != tick) {
            summoned = true;
            summonTick = tick;
            markDirty();
        }
    }

    public void reset() {
        if (summoned || summonTick != -1L) {
            summoned = false;
            summonTick = -1L;
            markDirty();
        }
    }
}
