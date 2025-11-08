package org.justice2x.herobrine.ritual;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.justice2x.herobrine.util.BlockTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Describes a ritual craft defined via datapack JSON.
 */
public record RitualDefinition(
        Identifier id,
        Identifier moduleId,
        BlockTemplate template,
        Item activationItem,
        List<RitualReagent> reagents,
        List<RitualReward> rewards,
        Identifier journalEntry,
        Set<WorldDimension> dimensions,
        double suspicionReward,
        double suspicionPenalty,
        int cooldownTicks,
        String successMessage,
        String failureMessage,
        boolean announceSuccess,
        boolean broadcastTrigger
) {

    public boolean supportsDimension(ServerWorld world) {
        if (dimensions.isEmpty()) {
            return true;
        }
        return dimensions.contains(WorldDimension.from(world));
    }

    public boolean matches(ServerWorld world, BlockPos anchor) {
        return template.matches(world, anchor);
    }

    public boolean matchesActivation(ItemStack stack) {
        return stack.isOf(activationItem);
    }

    public static RitualDefinition fromJson(Identifier id, JsonObject json) {
        Identifier moduleId = Identifier.tryParse(json.get("module").getAsString());
        if (moduleId == null) {
            throw new IllegalArgumentException("Ritual " + id + " missing module id.");
        }
        Identifier activationId = Identifier.tryParse(json.get("activation_item").getAsString());
        if (activationId == null) {
            throw new IllegalArgumentException("Ritual " + id + " has invalid activation item.");
        }
        Item activation = Registries.ITEM.get(activationId);
        BlockTemplate template = BlockTemplate.fromJson(json.getAsJsonObject("template"));
        List<RitualReagent> reagents = parseReagents(json.getAsJsonArray("reagents"));
        List<RitualReward> rewards = parseRewards(json.getAsJsonArray("rewards"));
        Identifier journalEntry = json.has("journal_entry") ? Identifier.tryParse(json.get("journal_entry").getAsString()) : null;
        Set<WorldDimension> dimensions = parseDimensions(json.has("dimensions") ? json.getAsJsonArray("dimensions") : null);
        double suspicionReward = json.has("suspicion_reward") ? json.get("suspicion_reward").getAsDouble() : 10.0;
        double suspicionPenalty = json.has("suspicion_penalty") ? json.get("suspicion_penalty").getAsDouble() : 5.0;
        int cooldownTicks = json.has("cooldown_ticks") ? json.get("cooldown_ticks").getAsInt() : 20 * 60;
        String successMessage = json.has("success_message") ? json.get("success_message").getAsString() : "The ritual is accepted.";
        String failureMessage = json.has("failure_message") ? json.get("failure_message").getAsString() : "The ritual fizzles and fails.";
        boolean announceSuccess = !json.has("announce_success") || json.get("announce_success").getAsBoolean();
        boolean broadcastTrigger = !json.has("broadcast_trigger") || json.get("broadcast_trigger").getAsBoolean();
        return new RitualDefinition(id, moduleId, template, activation, reagents, rewards, journalEntry, dimensions,
                suspicionReward, suspicionPenalty, cooldownTicks, successMessage, failureMessage, announceSuccess, broadcastTrigger);
    }

    private static List<RitualReagent> parseReagents(JsonArray array) {
        List<RitualReagent> reagents = new ArrayList<>();
        if (array == null) {
            return reagents;
        }
        array.forEach(element -> {
            JsonObject obj = element.getAsJsonObject();
            Identifier itemId = Identifier.tryParse(obj.get("item").getAsString());
            if (itemId == null) {
                throw new IllegalArgumentException("Invalid reagent item: " + obj);
            }
            Item item = Registries.ITEM.get(itemId);
            int count = obj.has("count") ? obj.get("count").getAsInt() : 1;
            reagents.add(new RitualReagent(item, Math.max(1, count)));
        });
        return reagents;
    }

    private static List<RitualReward> parseRewards(JsonArray array) {
        List<RitualReward> rewards = new ArrayList<>();
        if (array == null) {
            return rewards;
        }
        array.forEach(element -> {
            JsonObject obj = element.getAsJsonObject();
            Identifier itemId = Identifier.tryParse(obj.get("item").getAsString());
            if (itemId == null) {
                throw new IllegalArgumentException("Invalid reward item: " + obj);
            }
            Item item = Registries.ITEM.get(itemId);
            int count = obj.has("count") ? obj.get("count").getAsInt() : 1;
            rewards.add(new RitualReward(item, Math.max(1, count)));
        });
        return rewards;
    }

    private static Set<WorldDimension> parseDimensions(JsonArray array) {
        Set<WorldDimension> dimensions = EnumSet.noneOf(WorldDimension.class);
        if (array == null) {
            return dimensions;
        }
        array.forEach(element -> dimensions.add(WorldDimension.fromString(element.getAsString())));
        return dimensions;
    }

    public enum WorldDimension {
        OVERWORLD,
        NETHER,
        END;

        public static WorldDimension from(ServerWorld world) {
            if (world.getRegistryKey() == World.NETHER) {
                return NETHER;
            }
            if (world.getRegistryKey() == World.END) {
                return END;
            }
            return OVERWORLD;
        }

        public static WorldDimension fromString(String raw) {
            return WorldDimension.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        }
    }

    public record RitualReagent(Item item, int count) {
    }

    public record RitualReward(Item item, int count) {
    }
}
