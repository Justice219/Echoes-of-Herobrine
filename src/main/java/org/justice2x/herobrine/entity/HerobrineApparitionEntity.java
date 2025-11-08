package org.justice2x.herobrine.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.EncounterDirector;
import org.justice2x.herobrine.encounter.EncounterPersona;

import java.util.UUID;

/**
 * Server-authoritative apparition used for shrine manifestations.
 */
public class HerobrineApparitionEntity extends PathAwareEntity {

    private static final TrackedData<Integer> LIFETIME_TICKS = DataTracker.registerData(HerobrineApparitionEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final int MIN_LIFETIME = 40;
    private static final int MAX_LIFETIME = 20 * 20;

    private UUID summoner;
    private EncounterPersona persona = EncounterDirector.DEFAULT_PERSONA;
    private Identifier sourceModule = Identifier.of(Herobrine.MOD_ID, "unknown");
    private boolean rewardDelivered;
    private boolean rewardEnabled = true;

    public HerobrineApparitionEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
        super(entityType, world);
        this.setPathfindingPenalty(PathNodeType.DANGER_FIRE, 0.0f);
        this.setPathfindingPenalty(PathNodeType.DAMAGE_FIRE, 0.0f);
        this.setNoGravity(true);
        this.setSilent(true);
        this.setInvulnerable(true);
        this.noClip = true;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 1.0)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.0)
                .add(EntityAttributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(LIFETIME_TICKS, 200);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.getGoals().clear();
        this.targetSelector.getGoals().clear();
    }

    public void configure(@Nullable ServerPlayerEntity owner, EncounterPersona persona, Identifier moduleId, int durationTicks) {
        configure(owner, persona, moduleId, durationTicks, true);
    }

    public void configure(@Nullable ServerPlayerEntity owner, EncounterPersona persona, Identifier moduleId, int durationTicks, boolean rewardEnabled) {
        this.summoner = owner != null ? owner.getUuid() : null;
        this.persona = persona != null ? persona : EncounterDirector.DEFAULT_PERSONA;
        this.sourceModule = moduleId;
        this.rewardEnabled = rewardEnabled;
        int clamped = Math.min(MAX_LIFETIME, Math.max(MIN_LIFETIME, durationTicks));
        this.dataTracker.set(LIFETIME_TICKS, clamped);
    }

    @Override
    public void tick() {
        super.tick();
        this.noClip = true;
        if (!this.getEntityWorld().isClient()) {
            if (this.age > this.dataTracker.get(LIFETIME_TICKS)) {
                emitAftermath();
                this.discard();
                return;
            }
            if (summoner != null && this.getEntityWorld() instanceof ServerWorld serverWorld) {
                ServerPlayerEntity player = serverWorld.getServer().getPlayerManager().getPlayer(summoner);
                if (player != null) {
                    var look = player.getRotationVec(1.0f).normalize().multiply(-2.0);
                    this.setPosition(player.getX() + look.x, player.getBodyY(0.65), player.getZ() + look.z);
                    this.lookAtEntity(player, 30.0f, 30.0f);
                }
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.getEntityWorld().isClient()) {
            emitAftermath();
        }
        super.remove(reason);
    }

    private void emitAftermath() {
        if (rewardDelivered || !rewardEnabled || !(this.getEntityWorld() instanceof ServerWorld serverWorld)) {
            return;
        }
        rewardDelivered = true;
        if (summoner != null) {
            ServerPlayerEntity owner = serverWorld.getServer().getPlayerManager().getPlayer(summoner);
            if (owner != null) {
                ItemStack reward = Items.TOTEM_OF_UNDYING.getDefaultStack();
                giveReward(owner, reward);
                Herobrine.loreRegistry().unlock(owner, Identifier.of(Herobrine.MOD_ID, "echoes/lore/shrine_awoken"), false);
                Herobrine.suspicionTracker().adjustPlayer(owner.getUuid(), 6.0, serverWorld.getTime(), "apparition_afterglow");
            }
        }
    }

    private static void giveReward(ServerPlayerEntity owner, ItemStack stack) {
        if (!owner.giveItemStack(stack)) {
            owner.dropItem(stack, false);
        }
    }

    public float getOpacity(float tickDelta) {
        float lifetime = this.dataTracker.get(LIFETIME_TICKS);
        float current = this.age + tickDelta;
        float fadeIn = Math.min(1.0f, current / 20.0f);
        float fadeOut = Math.max(0.0f, 1.0f - (current / Math.max(lifetime, 1.0f)));
        return Math.min(fadeIn, fadeOut);
    }

    public EncounterPersona persona() {
        return persona;
    }

    public Identifier sourceModule() {
        return sourceModule;
    }

    @Override
    public boolean damage(ServerWorld world, net.minecraft.entity.damage.DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void pushAwayFrom(net.minecraft.entity.Entity entity) {
    }

    @Override
    protected void writeCustomData(WriteView view) {
        // Apparitions do not persist between saves.
    }

    @Override
    protected void readCustomData(ReadView view) {
    }
}
