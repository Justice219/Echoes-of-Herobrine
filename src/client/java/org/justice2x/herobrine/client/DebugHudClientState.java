package org.justice2x.herobrine.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.net.DebugHudPayload;

import java.util.ArrayList;
import java.util.List;

public final class DebugHudClientState implements HudRenderCallback {

    private static volatile DebugHudPayload current;

    public static void handle(DebugHudPayload payload) {
        current = payload.visible() ? payload : null;
    }

    @Override
    public void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || current == null) {
            return;
        }
        List<Text> lines = new ArrayList<>();
        lines.add(Text.literal("Echoes Debug").formatted(Formatting.AQUA));
        lines.add(line("Suspicion", current.playerSuspicion()));
        lines.add(line("Players avg/max", current.playerAverage(), current.playerMax()));
        lines.add(line("Chunks avg/max", current.chunkAverage(), current.chunkMax()));
        lines.add(Text.literal("Phase: " + current.phase() + (current.paused() ? " (paused)" : "")).formatted(Formatting.GRAY));
        lines.add(Text.literal("Modules: " + current.moduleCount() + "  Intensity: " + format(current.globalIntensity())).formatted(Formatting.DARK_GRAY));
        lines.add(Text.literal("Last Δ " + format(current.lastDelta()) + " (" + current.lastReason() + ")").formatted(Formatting.DARK_RED));

        int x = 6;
        int y = 6;
        var renderer = client.textRenderer;
        int width = lines.stream().mapToInt(renderer::getWidth).max().orElse(0) + 8;
        int height = lines.size() * (renderer.fontHeight + 2) + 4;
        context.fill(x - 4, y - 4, x - 4 + width, y - 4 + height, 0x88000000);
        for (Text line : lines) {
            context.drawText(renderer, line, x, y, 0xFFFFFF, false);
            y += renderer.fontHeight + 2;
        }
    }

    private static Text line(String label, double value) {
        return Text.literal(label + ": " + format(value)).formatted(Formatting.GRAY);
    }

    private static Text line(String label, double a, double b) {
        return Text.literal(label + ": " + format(a) + " / " + format(b)).formatted(Formatting.GRAY);
    }

    private static String format(double value) {
        return String.format(java.util.Locale.US, "%.2f", value);
    }
}
