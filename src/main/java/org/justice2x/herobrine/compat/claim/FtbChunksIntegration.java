package org.justice2x.herobrine.compat.claim;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.justice2x.herobrine.Herobrine;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.UUID;

/**
 * Reflection-based adapter for FTB Chunks so we avoid modifying claimed chunks server-side.
 */
final class FtbChunksIntegration implements ClaimIntegration {

    private final Object apiInstance;
    private final Method managerGetter;
    private final Method getChunkMethod;
    private final ChunkDimPosFactory chunkDimPosFactory;

    private FtbChunksIntegration(Object apiInstance, Method managerGetter, Method getChunkMethod, ChunkDimPosFactory chunkDimPosFactory) {
        this.apiInstance = apiInstance;
        this.managerGetter = managerGetter;
        this.getChunkMethod = getChunkMethod;
        this.chunkDimPosFactory = chunkDimPosFactory;
    }

    static ClaimIntegration create() throws ReflectiveOperationException {
        Class<?> apiClass = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
        Object apiInstance = resolveApiInstance(apiClass);
        if (apiInstance == null) {
            throw new IllegalStateException("FTBChunksAPI.api() unavailable");
        }
        Method managerGetter = findMethod(apiClass, "getManager");
        Object manager = managerGetter.invoke(apiInstance);
        Class<?> managerClass = manager.getClass();
        Class<?> chunkDimPosClass = locateChunkDimPosClass();
        Method getChunkMethod = findMethod(managerClass, "getChunk", chunkDimPosClass);
        ChunkDimPosFactory chunkDimPosFactory = locateChunkDimFactory(chunkDimPosClass);
        Herobrine.LOGGER.info("[Echoes] FTB Chunks adapter wired via {}.", chunkDimPosClass.getName());
        return new FtbChunksIntegration(apiInstance, managerGetter, getChunkMethod, chunkDimPosFactory);
    }

    @Override
    public String id() {
        return "ftbchunks";
    }

    @Override
    public boolean isProtected(ServerWorld world, BlockPos pos, UUID actor) {
        if (actor != null) {
            return false;
        }
        try {
            Object manager = managerGetter.invoke(apiInstance);
            if (manager == null) {
                return false;
            }
            Object chunkDimPos = chunkDimPosFactory.create(world, pos);
            Object claimedChunk = getChunkMethod.invoke(manager, chunkDimPos);
            return claimedChunk != null;
        } catch (ReflectiveOperationException ex) {
            Herobrine.LOGGER.warn("[Echoes] FTB Chunks adapter error: {}", ex.getMessage());
            return false;
        }
    }

    private static Object resolveApiInstance(Class<?> apiClass) throws ReflectiveOperationException {
        for (Method method : apiClass.getDeclaredMethods()) {
            if (!Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0) {
                continue;
            }
            String name = method.getName().toLowerCase(Locale.ROOT);
            if (name.equals("api") || name.equals("getinstance")) {
                method.setAccessible(true);
                Object instance = method.invoke(null);
                if (instance != null) {
                    return instance;
                }
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> target, String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        if (parameterTypes.length > 0) {
            Method method = target.getMethod(name, parameterTypes);
            method.setAccessible(true);
            return method;
        }
        Method method = target.getMethod(name);
        method.setAccessible(true);
        return method;
    }

    private static Class<?> locateChunkDimPosClass() throws ClassNotFoundException {
        try {
            return Class.forName("dev.ftb.mods.ftbchunks.api.ChunkDimPos");
        } catch (ClassNotFoundException ex) {
            return Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
        }
    }

    private static ChunkDimPosFactory locateChunkDimFactory(Class<?> chunkDimPosClass) throws ReflectiveOperationException {
        for (Method method : chunkDimPosClass.getDeclaredMethods()) {
            if (!Modifier.isStatic(method.getModifiers())) {
                continue;
            }
            if (method.getParameterCount() == 2 && net.minecraft.server.world.ServerWorld.class.isAssignableFrom(method.getParameterTypes()[0])
                    && BlockPos.class.isAssignableFrom(method.getParameterTypes()[1])) {
                method.setAccessible(true);
                return (world, pos) -> method.invoke(null, world, pos);
            }
            if (method.getParameterCount() == 2 && net.minecraft.server.world.ServerWorld.class.isAssignableFrom(method.getParameterTypes()[0])
                    && ChunkPos.class.isAssignableFrom(method.getParameterTypes()[1])) {
                method.setAccessible(true);
                return (world, pos) -> method.invoke(null, world, new ChunkPos(pos));
            }
        }
        for (Constructor<?> constructor : chunkDimPosClass.getDeclaredConstructors()) {
            Class<?>[] params = constructor.getParameterTypes();
            if (params.length == 3 && params[0].getName().contains("RegistryKey") && params[1] == int.class && params[2] == int.class) {
                constructor.setAccessible(true);
                return (world, pos) -> {
                    ChunkPos chunkPos = new ChunkPos(pos);
                    return constructor.newInstance(world.getRegistryKey(), chunkPos.x, chunkPos.z);
                };
            }
        }
        throw new IllegalStateException("Unable to locate ChunkDimPos factory");
    }

    @FunctionalInterface
    private interface ChunkDimPosFactory {
        Object create(ServerWorld world, BlockPos pos) throws ReflectiveOperationException;
    }
}
