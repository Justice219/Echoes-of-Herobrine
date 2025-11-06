package org.justice2x.herobrine;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.justice2x.herobrine.command.EchoesCommand;
import org.justice2x.herobrine.suspicion.SuspicionTracker;

public class Herobrine implements ModInitializer {

    public static final String MOD_ID = "herobrine";
    private static final SuspicionTracker SUSPICION_TRACKER = new SuspicionTracker();

    @Override
    public void onInitialize() {
        EchoesCommand.bootstrap();

        ServerTickEvents.START_SERVER_TICK.register(server -> {
            long time = server.getOverworld().getTime();
            SUSPICION_TRACKER.tick(time);
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SUSPICION_TRACKER.purge());
    }

    public static SuspicionTracker suspicionTracker() {
        return SUSPICION_TRACKER;
    }
}
