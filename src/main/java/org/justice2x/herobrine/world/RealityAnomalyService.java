package org.justice2x.herobrine.world;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.MathHelper;
import org.justice2x.herobrine.Herobrine;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Handles low-frequency world glitches such as save-name swaps and inventory theft.
 */
public final class RealityAnomalyService {

    private static final List<String> WORLD_NAME_GLITCHES = List.of(
            "LeaveMeAlone",
            "GreenEyes",
            "NOESCAPE",
            "413",
            "DoNotTurn",
            "???",
            "HerOBrine",
            "OneMoreNight",
            "Underground",
            "ISeeYou"
    );

    private final Random random = new Random();
    private long nextRenameTick = 0L;
    private long nextInventoryTick = 0L;

    public void tick(MinecraftServer server) {
        if (!Herobrine.isSummoned()) {
            return;
        }
        ServerWorld world = server.getOverworld();
        long time = world.getTime();
        if (time >= nextRenameTick) {
            if (renameWorld(server)) {
                nextRenameTick = time + randomRange(6000, 14000);
            } else {
                nextRenameTick = time + 2000;
            }
        }
        if (time >= nextInventoryTick) {
            if (stealInventoryItem(server)) {
                nextInventoryTick = time + randomRange(1600, 4600);
            } else {
                nextInventoryTick = time + 400;
            }
        }
    }

    private boolean renameWorld(MinecraftServer server) {
        Path root = server.getSavePath(WorldSavePath.ROOT);
        Path levelDat = root.resolve("level.dat");
        if (!Files.exists(levelDat)) {
            return false;
        }
        String newName = WORLD_NAME_GLITCHES.get(random.nextInt(WORLD_NAME_GLITCHES.size()));
        try {
            Path backup = root.resolve("level.dat_old");
            Files.copy(levelDat, backup, StandardCopyOption.REPLACE_EXISTING);
            NbtCompound data;
            try (InputStream in = Files.newInputStream(levelDat)) {
                data = NbtIo.readCompressed(in, NbtSizeTracker.ofUnlimitedBytes());
            }
            if (data == null) {
                return false;
            }
            NbtCompound worldData = data.getCompound("Data").orElse(null);
            if (worldData == null) {
                return false;
            }
            worldData.putString("LevelName", newName);
            Path temp = root.resolve("level.dat.tmp");
            try (OutputStream out = Files.newOutputStream(temp)) {
                NbtIo.writeCompressed(data, out);
            }
            Files.move(temp, levelDat, StandardCopyOption.REPLACE_EXISTING);
            server.getPlayerManager().broadcast(
                    Text.literal("[Echoes] The world remembers a different name: " + newName)
                            .formatted(Formatting.DARK_PURPLE),
                    false
            );
            return true;
        } catch (IOException e) {
            Herobrine.LOGGER.warn("[Echoes] Failed to rename save: {}", e.getMessage());
            return false;
        }
    }

    private boolean stealInventoryItem(MinecraftServer server) {
        List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList().stream()
                .filter(player -> !player.isSpectator())
                .collect(Collectors.toCollection(ArrayList::new));
        if (players.isEmpty()) {
            return false;
        }
        ServerPlayerEntity target = players.get(random.nextInt(players.size()));
        List<Integer> filled = new ArrayList<>();
        for (int slot = 0; slot < 36; slot++) {
            if (!target.getInventory().getStack(slot).isEmpty()) {
                filled.add(slot);
            }
        }
        if (filled.isEmpty()) {
            return false;
        }
        int slot = filled.get(random.nextInt(filled.size()));
        ItemStack stack = target.getInventory().getStack(slot);
        int remove = MathHelper.clamp(random.nextInt(3) + 1, 1, stack.getCount());
        ItemStack stolen = stack.split(remove);
        if (stack.isEmpty()) {
            target.getInventory().setStack(slot, ItemStack.EMPTY);
        }
        target.playerScreenHandler.sendContentUpdates();
        target.sendMessage(
                Text.literal("[Echoes] " + formatItemName(stolen) + " vanished from your pack.")
                        .formatted(Formatting.DARK_RED),
                false
        );
        Herobrine.LOGGER.debug("[Echoes] Stole {}x {} from {}.", stolen.getCount(), stolen.getName().getString(), target.getName().getString());
        return true;
    }

    private String formatItemName(ItemStack stack) {
        return stack.getCount() > 1
                ? stack.getCount() + "× " + stack.getName().getString()
                : stack.getName().getString();
    }

    private long randomRange(int min, int max) {
        return min + random.nextInt(Math.max(1, max - min + 1));
    }
}
