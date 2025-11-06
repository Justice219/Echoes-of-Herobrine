package org.justice2x.herobrine.suspicion;

import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;

/**
 * Identifies a chunk within a specific dimension so suspicion values can be tracked per-location.
 */
public record WorldAnchor(RegistryKey<World> dimension, long chunkX, long chunkZ) {

    public static WorldAnchor of(ServerWorld world, ChunkPos pos) {
        return new WorldAnchor(world.getRegistryKey(), pos.x, pos.z);
    }

    public static WorldAnchor of(ServerWorld world, BlockPos pos) {
        return of(world, world.getChunk(pos).getPos());
    }

    @Override
    public String toString() {
        return dimension.getValue() + ":" + chunkX + "," + chunkZ;
    }
}
