package org.justice2x.herobrine.compat.claim;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.justice2x.herobrine.Herobrine;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Central registry for claim integrations (FTB Chunks, Lands, WorldGuard, custom bridges).
 */
public final class ClaimIntegrationService {

    private static final String ENTRYPOINT = "echoes_claim_integration";

    private final List<ClaimIntegration> integrations = new CopyOnWriteArrayList<>();

    public ClaimIntegrationService() {
        discover();
    }

    public void discover() {
        integrations.clear();
        FabricLoader loader = FabricLoader.getInstance();
        registerIfPresent(loader, "ftbchunks", FtbChunksIntegration::create);
        registerIfPresent(loader, "lands", LandsIntegration::create);
        registerIfPresent(loader, "worldguard", WorldGuardIntegration::create);
        loader.getEntrypointContainers(ENTRYPOINT, ClaimIntegrationEntrypoint.class)
                .forEach(container -> {
                    try {
                        ClaimIntegration integration = container.getEntrypoint().create();
                        if (integration != null) {
                            integrations.add(integration);
                            Herobrine.LOGGER.info("[Echoes] Registered external claim adapter '{}'.", integration.id());
                        }
                    } catch (Exception ex) {
                        Herobrine.LOGGER.error("[Echoes] Failed loading claim adapter from {}: {}", container.getProvider().getMetadata().getId(), ex.getMessage());
                    }
                });
        if (integrations.isEmpty()) {
            Herobrine.LOGGER.info("[Echoes] No claim adapters active; Echoes will fall back to vanilla safeguards.");
        }
    }

    public boolean isProtected(ServerWorld world, BlockPos pos, UUID actor) {
        for (ClaimIntegration integration : integrations) {
            try {
                if (integration.isProtected(world, pos, actor)) {
                    return true;
                }
            } catch (Throwable ex) {
                Herobrine.LOGGER.warn("[Echoes] Claim adapter '{}' threw '{}'; disabling adapter for safety.", integration.id(), ex.getMessage());
                integrations.remove(integration);
            }
        }
        return false;
    }

    public List<String> activeAdapters() {
        return integrations.stream().map(ClaimIntegration::id).toList();
    }

    private void registerIfPresent(FabricLoader loader, String modId, ThrowingSupplier supplier) {
        if (!loader.isModLoaded(modId)) {
            return;
        }
        try {
            ClaimIntegration integration = supplier.get();
            if (integration != null) {
                integrations.add(integration);
                Herobrine.LOGGER.info("[Echoes] Enabled '{}' claim adapter.", integration.id());
            }
        } catch (Exception ex) {
            Herobrine.LOGGER.warn("[Echoes] {} detected but adapter failed: {}", modId, ex.getMessage());
        }
    }

    @FunctionalInterface
    private interface ThrowingSupplier {
        ClaimIntegration get() throws Exception;
    }
}
