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
        lines.add(Text.literal("Director: " + current.phase() + (current.paused() ? " (paused)" : ""))
                .formatted(Formatting.AQUA));
        lines.add(Text.literal("→ " + current.phaseDescription()).formatted(Formatting.DARK_AQUA));
        lines.add(corruptionLine(current));
        lines.add(Text.literal("Stage floor: " + format(current.stageBaseline()) + " | Summoned: " + yesNo(current.summoned()))
                .formatted(Formatting.GRAY));
        lines.add(Text.literal("Aggression pressure: " + format(current.aggressionPressure()) +
                " events " + current.eventsToday() + "/" + current.dayLimit()).formatted(Formatting.DARK_PURPLE));
        lines.add(Text.literal("Threshold " + format(current.aggressionThreshold()) +
                " | next " + formatSeconds(current.aggressionNextCheckTicks())).formatted(Formatting.DARK_PURPLE));
        lines.add(Text.literal("Modules: " + current.moduleCount() + "  Intensity: " + format(current.globalIntensity()) +
                " destructive=" + current.corruptionDestructive()).formatted(Formatting.DARK_GRAY));
        lines.add(Text.literal("Last Δ " + format(current.lastDelta()) + " (" + current.lastReason() + ")").formatted(Formatting.DARK_RED));

        int x = 6;
        int y = 6;
        var renderer = client.textRenderer;
        int width = lines.stream().mapToInt(renderer::getWidth).max().orElse(0) + 8;
        int height = lines.size() * (renderer.fontHeight + 2) + 4;
        context.fill(x - 4, y - 4, x - 4 + width, y - 4 + height, 0x88000000);
        for (Text line : lines) {
            context.drawText(renderer, line, x, y, 0xFFFFFFFF, false);
            y += renderer.fontHeight + 2;
        }
    }

    private static Text line(String label, double value) {
        return Text.literal(label + ": " + format(value)).formatted(Formatting.GRAY);
    }

    private static Text line(String label, double a, double b) {
        return Text.literal(label + ": " + format(a) + " / " + format(b)).formatted(Formatting.GRAY);
    }

    private static Text corruptionLine(DebugHudPayload payload) {
        if (!payload.summoned()) {
            return Text.literal("Corruption: Dormant").formatted(Formatting.GRAY);
        }
        long days = payload.daysSinceSummon();
        String suffix = days >= 0 ? " · Day " + days : "";
        String clock = " (" + clock(payload.dayTimeTicks()) + ")";
        return Text.literal("Corruption: " + payload.corruptionStage() + suffix + clock).formatted(Formatting.RED);
    }

    private static String format(double value) {
        return String.format(java.util.Locale.US, "%.2f", value);
    }

    private static String yesNo(boolean value) {
        return value ? "yes" : "no";
    }

    private static String clock(long dayTime) {
        int hour = (int) ((dayTime / 1000L + 6) % 24);
        int minute = (int) ((dayTime % 1000L) * 60 / 1000);
        return String.format(java.util.Locale.US, "%02d:%02d", hour, minute);
    }

    private static String formatSeconds(long ticks) {
        double seconds = ticks / 20.0;
        return String.format(java.util.Locale.US, "%.1fs", seconds);
    }
}
