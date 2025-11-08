package org.justice2x.herobrine.lore;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.justice2x.herobrine.Herobrine;

import net.minecraft.block.entity.ChestBlockEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles villager diary drops that expand lore over time.
 */
public final class LoreDropService {

    private record DiaryEntry(Identifier id, long minDays) {
    }

    private static final List<DiaryEntry> DIARIES = List.of(
            new DiaryEntry(Identifier.of(Herobrine.MOD_ID, "echoes/lore/villager_diary_omen"), 0),
            new DiaryEntry(Identifier.of(Herobrine.MOD_ID, "echoes/lore/villager_diary_escalation"), 5),
            new DiaryEntry(Identifier.of(Herobrine.MOD_ID, "echoes/lore/villager_diary_corruption"), 12)
    );

    private final Map<UUID, Set<Identifier>> delivered = new ConcurrentHashMap<>();

    public ActionResult tryOfferDiary(ServerPlayerEntity player, ServerWorld world) {
        if (!Herobrine.isSummoned()) {
            return ActionResult.PASS;
        }
        long days = Herobrine.daysSinceSummon(world);
        if (days < 0) {
            return ActionResult.PASS;
        }
        DiaryEntry diary = nextDiary(player.getUuid(), days);
        if (diary == null) {
            return ActionResult.PASS;
        }
        var entry = Herobrine.loreRegistry().entry(diary.id());
        if (entry.isEmpty()) {
            return ActionResult.PASS;
        }
        ItemStack book = buildDiary(entry.get());
        player.giveItemStack(book);
        delivered.computeIfAbsent(player.getUuid(), uuid -> ConcurrentHashMap.newKeySet()).add(diary.id());
        Herobrine.loreRegistry().unlock(player, diary.id(), false);
        world.playSound(null, player.getBlockPos(), SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.7f, 0.9f);
        return ActionResult.SUCCESS;
    }

    public ActionResult trySeedChest(ServerPlayerEntity player, ServerWorld world, ChestBlockEntity chest) {
        if (!Herobrine.isSummoned()) {
            return ActionResult.PASS;
        }
        long days = Herobrine.daysSinceSummon(world);
        if (days < 0) {
            return ActionResult.PASS;
        }
        DiaryEntry diary = nextDiary(player.getUuid(), days);
        if (diary == null) {
            return ActionResult.PASS;
        }
        var entry = Herobrine.loreRegistry().entry(diary.id());
        if (entry.isEmpty()) {
            return ActionResult.PASS;
        }
        Inventory inventory = chest;
        int slot = firstEmptySlot(inventory);
        if (slot < 0) {
            return ActionResult.PASS;
        }
        ItemStack book = buildDiary(entry.get());
        inventory.setStack(slot, book);
        delivered.computeIfAbsent(player.getUuid(), uuid -> ConcurrentHashMap.newKeySet()).add(diary.id());
        Herobrine.loreRegistry().unlock(player, diary.id(), false);
        chest.markDirty();
        world.playSound(null, chest.getPos(), SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.BLOCKS, 0.6f, 0.9f);
        return ActionResult.SUCCESS;
    }

    private DiaryEntry nextDiary(UUID playerId, long days) {
        Set<Identifier> seen = delivered.computeIfAbsent(playerId, uuid -> ConcurrentHashMap.newKeySet());
        for (DiaryEntry entry : DIARIES) {
            if (days >= entry.minDays && !seen.contains(entry.id())) {
                return entry;
            }
        }
        return null;
    }

    private ItemStack buildDiary(LoreEntry entry) {
        ItemStack stack = Items.WRITABLE_BOOK.getDefaultStack();
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(entry.title()).formatted(net.minecraft.util.Formatting.GOLD));
        LoreComponent lore = LoreComponent.DEFAULT.with(Text.literal(entry.source()).formatted(net.minecraft.util.Formatting.DARK_RED));
        for (String paragraph : paginate(entry.body())) {
            lore = lore.with(Text.literal(paragraph).formatted(net.minecraft.util.Formatting.GRAY));
        }
        stack.set(DataComponentTypes.LORE, lore);
        return stack;
    }

    private List<String> paginate(String body) {
        List<String> result = new ArrayList<>();
        Arrays.stream(body.split("\\n\\n")).forEach(paragraph -> {
            String remaining = paragraph.trim();
            while (!remaining.isEmpty()) {
                int split = Math.min(220, remaining.length());
                result.add(remaining.substring(0, split));
                remaining = remaining.substring(split).trim();
            }
        });
        if (result.isEmpty()) {
            result.add(body);
        }
        return result;
    }

    private int firstEmptySlot(Inventory inventory) {
        for (int i = 0; i < inventory.size(); i++) {
            if (inventory.getStack(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

}
