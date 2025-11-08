package org.justice2x.herobrine.structure;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.justice2x.herobrine.util.BlockTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public record EchoStructureDefinition(
        Identifier id,
        BlockTemplate template,
        double minSuspicion,
        double weight,
        int cooldownTicks,
        int range,
        Set<WorldDimension> dimensions,
        List<TagKey<net.minecraft.world.biome.Biome>> biomeTags,
        List<String> effects,
        int effectRadius
) {

    public boolean supports(ServerWorld world, BlockPos pos, double suspicion) {
        if (suspicion < minSuspicion) {
            return false;
        }
        if (!dimensions.isEmpty() && !dimensions.contains(WorldDimension.from(world))) {
            return false;
        }
        if (biomeTags.isEmpty()) {
            return true;
        }
        var biome = world.getBiome(pos);
        for (TagKey<net.minecraft.world.biome.Biome> tag : biomeTags) {
            if (biome.isIn(tag)) {
                return true;
            }
        }
        return false;
    }

    public BlockPos findSurface(ServerWorld world, BlockPos base) {
        return world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, base);
    }

    public static EchoStructureDefinition fromJson(Identifier id, JsonObject json) {
        BlockTemplate template = BlockTemplate.fromJson(json.getAsJsonObject("template"));
        double minSuspicion = json.has("min_suspicion") ? json.get("min_suspicion").getAsDouble() : 5.0;
        double weight = json.has("weight") ? json.get("weight").getAsDouble() : 0.5;
        int cooldown = json.has("cooldown_ticks") ? json.get("cooldown_ticks").getAsInt() : 20 * 600;
        int range = json.has("range") ? json.get("range").getAsInt() : 12;
        Set<WorldDimension> dimensions = parseDimensions(json.has("dimensions") ? json.getAsJsonArray("dimensions") : null);
        List<TagKey<net.minecraft.world.biome.Biome>> biomeTags = parseBiomeTags(json.has("biome_tags") ? json.getAsJsonArray("biome_tags") : null);
        List<String> effects = parseEffects(json.has("effects") ? json.getAsJsonArray("effects") : null);
        int effectRadius = json.has("effect_radius") ? json.get("effect_radius").getAsInt() : Math.max(6, range);
        return new EchoStructureDefinition(id, template, minSuspicion, weight, cooldown, range, dimensions, biomeTags, effects, effectRadius);
    }

    private static Set<WorldDimension> parseDimensions(JsonArray array) {
        Set<WorldDimension> values = EnumSet.noneOf(WorldDimension.class);
        if (array == null) {
            return values;
        }
        array.forEach(element -> values.add(WorldDimension.valueOf(element.getAsString().toUpperCase(Locale.ROOT))));
        return values;
    }

    private static List<TagKey<net.minecraft.world.biome.Biome>> parseBiomeTags(JsonArray array) {
        List<TagKey<net.minecraft.world.biome.Biome>> tags = new ArrayList<>();
        if (array == null) {
            return tags;
        }
        array.forEach(element -> {
            Identifier id = Identifier.tryParse(element.getAsString());
            if (id != null) {
                tags.add(TagKey.of(RegistryKeys.BIOME, id));
            }
        });
        return tags;
    }

    private static List<String> parseEffects(JsonArray array) {
        List<String> effects = new ArrayList<>();
        if (array == null) {
            return effects;
        }
        array.forEach(element -> effects.add(element.getAsString().toLowerCase(Locale.ROOT)));
        return effects;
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
    }
}
