package org.justice2x.herobrine.ritual;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.api.EchoesEvents;
import org.justice2x.herobrine.encounter.EncounterContext;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Handles ritual detection, reagent validation, and manifestation triggers.
 */
public final class RitualManager {

    private final Map<Identifier, RitualDefinition> definitions = new HashMap<>();
    private final Map<Identifier, Long> cooldowns = new HashMap<>();
    private final Set<Item> activationItems = new HashSet<>();

    public void reload(Map<Identifier, RitualDefinition> defs) {
        definitions.clear();
        definitions.putAll(defs);
        cooldowns.keySet().retainAll(defs.keySet());
        activationItems.clear();
        defs.values().forEach(def -> activationItems.add(def.activationItem()));
        Herobrine.LOGGER.info("[Echoes] Loaded {} ritual definition(s).", defs.size());
    }

    public Map<Identifier, RitualDefinition> definitions() {
        return Collections.unmodifiableMap(definitions);
    }

    public boolean isActivationItem(ItemStack stack) {
        return activationItems.contains(stack.getItem());
    }

    public ActionResult attempt(ServerPlayerEntity player, Hand hand, BlockPos anchor) {
        ServerCommandSource commandSource = player.getCommandSource();
        ServerWorld world = commandSource.getWorld();
        if (world.isClient()) {
            return ActionResult.PASS;
        }
        if (Herobrine.claimService().isProtected(world, anchor, player.getUuid())) {
            player.sendMessage(Text.literal("[Echoes] This ritual site is protected by a claim.").formatted(Formatting.RED), false);
            Herobrine.telemetry().recordClaimBlock("ritual");
            return ActionResult.FAIL;
        }
        long time = world.getTime();
        ItemStack stack = player.getStackInHand(hand);
        Optional<RitualDefinition> match = definitions.values().stream()
                .filter(def -> def.matchesActivation(stack))
                .filter(def -> def.supportsDimension(world))
                .filter(def -> def.matches(world, anchor))
                .findFirst();
        if (match.isEmpty()) {
            return ActionResult.PASS;
        }
        RitualDefinition definition = match.get();
        if (!isOffCooldown(definition, time)) {
            player.sendMessage(Text.literal("[Echoes] The ritual energy hasn’t reset yet.").formatted(Formatting.YELLOW), false);
            return ActionResult.FAIL;
        }
        if (!hasReagents(player, definition)) {
            applySuspicion(player, -definition.suspicionPenalty(), time, "ritual:failure:" + definition.id());
            player.sendMessage(Text.literal(definition.failureMessage()).formatted(Formatting.RED), false);
            return ActionResult.FAIL;
        }
        consumeReagents(player, definition);
        cooldowns.put(definition.id(), time);
        damageActivationItem(player, hand);
        applySuspicion(player, definition.suspicionReward(), time, "ritual:success:" + definition.id());
        dropRewards(player, world, anchor, definition);
        Herobrine.markSummoned(world);
        EchoesEvents.SHRINE_TRIGGERED.invoker().onShrine(
                new EchoesEvents.ShrineSignal(definition.id(), player, world, anchor)
        );
        if (definition.journalEntry() != null) {
            Herobrine.loreRegistry().unlock(player, definition.journalEntry(), false);
        }
        triggerModule(definition, player, commandSource.getServer(), commandSource);
        if (definition.announceSuccess()) {
            player.sendMessage(Text.literal(definition.successMessage()).formatted(Formatting.GOLD), false);
        }
        return ActionResult.SUCCESS;
    }

    private boolean isOffCooldown(RitualDefinition definition, long gameTime) {
        return cooldowns.getOrDefault(definition.id(), Long.MIN_VALUE) + definition.cooldownTicks() <= gameTime;
    }

    private static boolean hasReagents(ServerPlayerEntity player, RitualDefinition definition) {
        return definition.reagents().stream().allMatch(reagent -> countItem(player, reagent.item()) >= reagent.count());
    }

    private static void consumeReagents(ServerPlayerEntity player, RitualDefinition definition) {
        definition.reagents().forEach(reagent -> {
            int remaining = reagent.count();
            for (int slot = 0; slot < player.getInventory().size() && remaining > 0; slot++) {
                ItemStack stack = player.getInventory().getStack(slot);
                if (!stack.isOf(reagent.item())) {
                    continue;
                }
                int consume = Math.min(remaining, stack.getCount());
                stack.decrement(consume);
                remaining -= consume;
            }
        });
    }

    private static int countItem(ServerPlayerEntity player, Item item) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (stack.isOf(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void damageActivationItem(ServerPlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (stack.isDamageable()) {
            stack.damage(1, player, hand);
        }
    }

    private static void dropRewards(ServerPlayerEntity player, ServerWorld world, BlockPos anchor, RitualDefinition definition) {
        definition.rewards().forEach(reward -> {
            ItemStack stack = reward.item().getDefaultStack();
            stack.setCount(reward.count());
            net.minecraft.util.ItemScatterer.spawn(world, anchor.getX() + 0.5, anchor.getY() + 1.0, anchor.getZ() + 0.5, stack);
        });
    }

    private static void triggerModule(RitualDefinition definition, ServerPlayerEntity player, MinecraftServer server, ServerCommandSource source) {
        var director = Herobrine.encounterDirector();
        boolean sandbox = director.isSandbox(player.getUuid());
        boolean silent = !definition.broadcastTrigger();
        EncounterContext context = new EncounterContext(
                server,
                player,
                source,
                director.resolvePersona(player.getUuid()),
                sandbox,
                silent
        );
        director.trigger(definition.moduleId(), context);
    }

    private static void applySuspicion(ServerPlayerEntity player, double delta, long gameTime, String reason) {
        Herobrine.suspicionTracker().adjustPlayer(player.getUuid(), delta, gameTime, reason);
    }
}
