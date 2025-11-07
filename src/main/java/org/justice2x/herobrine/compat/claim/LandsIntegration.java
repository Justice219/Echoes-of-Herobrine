package org.justice2x.herobrine.compat.claim;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.justice2x.herobrine.Herobrine;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Heuristic Lands adapter (Fabric ports mirror the Bukkit API signatures).
 */
final class LandsIntegration implements ClaimIntegration {

    private final Object apiInstance;
    private final Method claimedCheck;
    private final Method permissionCheck;

    private LandsIntegration(Object apiInstance, Method claimedCheck, Method permissionCheck) {
        this.apiInstance = apiInstance;
        this.claimedCheck = claimedCheck;
        this.permissionCheck = permissionCheck;
    }

    static ClaimIntegration create() throws ReflectiveOperationException {
        Class<?> apiClass = Class.forName("me.angeschossen.lands.api.LandsAPI");
        Method instanceMethod = apiClass.getMethod("getInstance");
        Object apiInstance = instanceMethod.invoke(null);
        if (apiInstance == null) {
            throw new IllegalStateException("LandsAPI#getInstance returned null");
        }
        Method claimedCheck = findMethod(apiClass, false);
        Method permissionCheck = findMethod(apiClass, true);
        if (claimedCheck == null) {
            throw new IllegalStateException("Unable to find claimed-check method on LandsAPI");
        }
        Herobrine.LOGGER.info("[Echoes] Lands adapter active via {}.", claimedCheck.getName());
        return new LandsIntegration(apiInstance, claimedCheck, permissionCheck);
    }

    @Override
    public String id() {
        return "lands";
    }

    @Override
    public boolean isProtected(ServerWorld world, BlockPos pos, UUID actor) {
        String level = world.getRegistryKey().getValue().toString();
        ChunkPos chunkPos = new ChunkPos(pos);
        int chunkX = chunkPos.x;
        int chunkZ = chunkPos.z;
        try {
            if (actor == null) {
                return (boolean) claimedCheck.invoke(apiInstance, level, chunkX, chunkZ);
            }
            if (permissionCheck != null) {
                boolean allowed = (boolean) permissionCheck.invoke(apiInstance, actor, level, chunkX, chunkZ);
                return !allowed;
            }
        } catch (ReflectiveOperationException ex) {
            Herobrine.LOGGER.warn("[Echoes] Lands adapter error: {}", ex.getMessage());
        }
        return false;
    }

    private static Method findMethod(Class<?> apiClass, boolean withActor) {
        for (Method method : apiClass.getMethods()) {
            if (method.getReturnType() != boolean.class) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            if (!withActor && params.length >= 3
                    && params[0] == String.class && params[1] == int.class && params[2] == int.class) {
                method.setAccessible(true);
                return method;
            }
            if (withActor && params.length >= 4
                    && params[0] == UUID.class && params[1] == String.class && params[2] == int.class && params[3] == int.class) {
                method.setAccessible(true);
                return method;
            }
        }
        return null;
    }
}
