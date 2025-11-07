package org.justice2x.herobrine.encounter;

import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import org.justice2x.herobrine.entity.HerobrineApparitionEntity;
import org.justice2x.herobrine.entity.HerobrineEntities;

/**
 * Manages apparition entity spawning for manifestation modules that carry the {@code apparition} tag.
 */
public final class ApparitionSummoner {

    private ApparitionSummoner() {
    }

    public static void spawn(EncounterDefinition definition, EncounterContext context) {
        if (!definition.tuning().tags().contains("apparition") || context.server() == null) {
            return;
        }
        ServerWorld world = context.hasPlayer()
                ? (ServerWorld) context.player().getEntityWorld()
                : context.server().getOverworld();

        HerobrineApparitionEntity apparition = HerobrineEntities.HEROBRINE_APPARITION.create(world, SpawnReason.EVENT);
        if (apparition == null) {
            return;
        }
        ServerPlayerEntity targetPlayer = context.player();
        apparition.configure(targetPlayer, context.persona(), definition.id(), definition.tuning().durationTicks());
        Vec3d spawnPos = targetPlayer != null
                ? new Vec3d(targetPlayer.getX() - 1.5, targetPlayer.getBodyY(0.65), targetPlayer.getZ() - 1.5)
                : context.source().getPosition();
        Vec2f rotation = context.source().getRotation();
        float yaw = targetPlayer != null ? targetPlayer.getYaw() : rotation.x;
        float pitch = targetPlayer != null ? targetPlayer.getPitch() : rotation.y;
        apparition.refreshPositionAndAngles(spawnPos.x, spawnPos.y, spawnPos.z, yaw, pitch);
        world.spawnEntity(apparition);
        if (targetPlayer != null) {
            sendWhisper(targetPlayer, definition);
        }
    }

    private static void sendWhisper(ServerPlayerEntity player, EncounterDefinition definition) {
        Text line = Text.literal(switch (definition.persona()) {
            case HUNTER -> "He watches from the treeline...";
            case TRICKSTER -> "Did you think the ritual was yours to control?";
            case OMEN -> "Legends cling to you now.";
            default -> "The air fractures as his gaze lands on you.";
        }).formatted(Formatting.DARK_RED);
        player.sendMessage(Text.literal("[Herobrine] ").formatted(Formatting.GRAY).append(line), false);
        player.playSound(SoundEvents.ENTITY_ENDERMAN_STARE, 0.4f, 0.5f);
    }
}
