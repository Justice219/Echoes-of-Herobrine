package org.justice2x.herobrine.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.justice2x.herobrine.Herobrine;

import java.util.ArrayList;
import java.util.List;

/**
 * Simple block template used by rituals and lightweight structures (data driven per PRD §Manifestations & Content).
 */
public final class BlockTemplate {

    private final List<BlockEntry> blocks;

    public BlockTemplate(List<BlockEntry> blocks) {
        this.blocks = List.copyOf(blocks);
    }

    public List<BlockEntry> blocks() {
        return blocks;
    }

    public boolean matches(World world, BlockPos origin) {
        for (BlockEntry entry : blocks) {
            BlockPos target = origin.add(entry.offset());
            if (!world.getBlockState(target).isOf(entry.state().getBlock())) {
                return false;
            }
        }
        return true;
    }

    public boolean canPlace(ServerWorld world, BlockPos origin) {
        for (BlockEntry entry : blocks) {
            if (!entry.place()) {
                continue;
            }
            BlockPos target = origin.add(entry.offset());
            if (Herobrine.claimService().isProtected(world, target, null)) {
                Herobrine.telemetry().recordClaimBlock("structure");
                return false;
            }
            BlockState existing = world.getBlockState(target);
            if (!entry.replaceExisting() && !existing.isAir()) {
                return false;
            }
        }
        return true;
    }

    public void place(ServerWorld world, BlockPos origin) {
        if (!canPlace(world, origin)) {
            return;
        }
        for (BlockEntry entry : blocks) {
            if (!entry.place()) {
                continue;
            }
            BlockPos target = origin.add(entry.offset());
            world.setBlockState(target, entry.state(), Block.NOTIFY_ALL);
        }
    }

    public static BlockTemplate fromJson(JsonObject json) {
        JsonArray array = json.getAsJsonArray("blocks");
        List<BlockEntry> entries = new ArrayList<>();
        array.forEach(element -> {
            JsonObject obj = element.getAsJsonObject();
            int dx = obj.get("dx").getAsInt();
            int dy = obj.get("dy").getAsInt();
            int dz = obj.get("dz").getAsInt();
            Identifier blockId = Identifier.tryParse(obj.get("block").getAsString());
            if (blockId == null) {
                throw new IllegalArgumentException("Invalid block id: " + obj.get("block").getAsString());
            }
            Block block = Registries.BLOCK.get(blockId);
            boolean place = !obj.has("place") || obj.get("place").getAsBoolean();
            boolean replace = obj.has("replace_existing") && obj.get("replace_existing").getAsBoolean();
            entries.add(new BlockEntry(new BlockPos(dx, dy, dz), block.getDefaultState(), place, replace));
        });
        return new BlockTemplate(entries);
    }

    public record BlockEntry(BlockPos offset, BlockState state, boolean place, boolean replaceExisting) {
    }
}
