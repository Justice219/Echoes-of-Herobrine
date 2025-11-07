package org.justice2x.herobrine.compat.claim;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.justice2x.herobrine.Herobrine;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * WorldGuard adapter leveraging the Fabric WorldEdit bridge when present.
 */
final class WorldGuardIntegration implements ClaimIntegration {

    private final Object regionContainer;
    private final Method containerGetMethod;
    private final Method applicableMethod;
    private final Method sizeMethod;
    private final Method adaptWorldMethod;
    private final Method blockVectorFactory;

    private WorldGuardIntegration(Object regionContainer,
                                  Method containerGetMethod,
                                  Method applicableMethod,
                                  Method sizeMethod,
                                  Method adaptWorldMethod,
                                  Method blockVectorFactory) {
        this.regionContainer = regionContainer;
        this.containerGetMethod = containerGetMethod;
        this.applicableMethod = applicableMethod;
        this.sizeMethod = sizeMethod;
        this.adaptWorldMethod = adaptWorldMethod;
        this.blockVectorFactory = blockVectorFactory;
    }

    static ClaimIntegration create() throws ReflectiveOperationException {
        Class<?> worldGuardClass = Class.forName("com.sk89q.worldguard.WorldGuard");
        Object worldGuard = worldGuardClass.getMethod("getInstance").invoke(null);
        Object platform = worldGuardClass.getMethod("getPlatform").invoke(worldGuard);
        Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
        Class<?> worldEditWorldClass = Class.forName("com.sk89q.worldedit.world.World");
        Method containerGet = container.getClass().getMethod("get", worldEditWorldClass);
        Class<?> regionManagerClass = Class.forName("com.sk89q.worldguard.protection.managers.RegionManager");
        Method applicableMethod = regionManagerClass.getMethod("getApplicableRegions", Class.forName("com.sk89q.worldedit.math.BlockVector3"));
        Class<?> applicableSetClass = Class.forName("com.sk89q.worldguard.protection.ApplicableRegionSet");
        Method sizeMethod = applicableSetClass.getMethod("size");
        Class<?> fabricAdapterClass = Class.forName("com.sk89q.worldedit.fabric.FabricAdapter");
        Method adaptMethod = fabricAdapterClass.getMethod("adapt", ServerWorld.class);
        Class<?> blockVectorClass = Class.forName("com.sk89q.worldedit.math.BlockVector3");
        Method blockVectorFactory = blockVectorClass.getMethod("at", int.class, int.class, int.class);
        Herobrine.LOGGER.info("[Echoes] WorldGuard adapter wired via Fabric WorldEdit bridge.");
        return new WorldGuardIntegration(container, containerGet, applicableMethod, sizeMethod, adaptMethod, blockVectorFactory);
    }

    @Override
    public String id() {
        return "worldguard";
    }

    @Override
    public boolean isProtected(ServerWorld world, BlockPos pos, UUID actor) {
        if (actor != null) {
            return false;
        }
        try {
            Object weWorld = adaptWorldMethod.invoke(null, world);
            Object regionManager = containerGetMethod.invoke(regionContainer, weWorld);
            if (regionManager == null) {
                return false;
            }
            Object vector = blockVectorFactory.invoke(null, pos.getX(), pos.getY(), pos.getZ());
            Object regionSet = applicableMethod.invoke(regionManager, vector);
            if (regionSet == null) {
                return false;
            }
            int size = (int) sizeMethod.invoke(regionSet);
            return size > 0;
        } catch (ReflectiveOperationException ex) {
            Herobrine.LOGGER.warn("[Echoes] WorldGuard adapter error: {}", ex.getMessage());
            return false;
        }
    }
}
