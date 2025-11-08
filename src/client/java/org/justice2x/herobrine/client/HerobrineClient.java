package org.justice2x.herobrine.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import org.justice2x.herobrine.client.ConfigMenuClientState;
import org.justice2x.herobrine.client.LoreClientState.LoreEntryClient;
import org.justice2x.herobrine.client.PlayerSettingsClientState;
import org.justice2x.herobrine.client.TestMenuClientState;
import org.justice2x.herobrine.client.render.HerobrineApparitionRenderer;
import org.justice2x.herobrine.entity.HerobrineEntities;
import org.justice2x.herobrine.net.ConfigMenuSyncPayload;
import org.justice2x.herobrine.net.DebugHudPayload;
import org.justice2x.herobrine.net.LoreSyncPayload;
import org.justice2x.herobrine.net.PlayerSettingsSyncPayload;
import org.justice2x.herobrine.net.TestMenuSyncPayload;

import java.util.ArrayList;
import java.util.List;

public class HerobrineClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(LoreSyncPayload.ID, (payload, context) -> {
            List<LoreEntryClient> entries = new ArrayList<>();
            for (LoreSyncPayload.Entry entry : payload.entries()) {
                entries.add(new LoreEntryClient(entry.id(), entry.title(), entry.body(), entry.source()));
            }
            LoreClientState.update(entries);
            LoreClientState.openJournal();
        });
        ClientPlayNetworking.registerGlobalReceiver(PlayerSettingsSyncPayload.ID,
                (payload, context) -> PlayerSettingsClientState.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(ConfigMenuSyncPayload.ID,
                (payload, context) -> ConfigMenuClientState.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(TestMenuSyncPayload.ID,
                (payload, context) -> TestMenuClientState.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(DebugHudPayload.ID,
                (payload, context) -> context.client().execute(() -> DebugHudClientState.handle(payload)));
        HudRenderCallback.EVENT.register(new DebugHudClientState());
        EntityRendererRegistry.register(HerobrineEntities.HEROBRINE_APPARITION, HerobrineApparitionRenderer::new);
        EntityRendererRegistry.register(HerobrineEntities.POSSESSED_SHEEP, net.minecraft.client.render.entity.SheepEntityRenderer::new);
        EntityRendererRegistry.register(HerobrineEntities.POSSESSED_COW, net.minecraft.client.render.entity.CowEntityRenderer::new);
        EntityRendererRegistry.register(HerobrineEntities.POSSESSED_PIG, net.minecraft.client.render.entity.PigEntityRenderer::new);
    }
}
