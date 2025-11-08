package org.justice2x.herobrine.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.client.ConfigMenuClientState;
import org.justice2x.herobrine.net.ConfigMenuSyncPayload;
import org.justice2x.herobrine.net.ConfigUpdatePayload;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Operator-only screen for adjusting server-wide Echoes settings.
 */
public class EchoesAdminConfigScreen extends Screen {

    private static final int MODULES_PER_PAGE = 8;
    private static final int COLOR_WHITE = 0xFFFFFFFF;
    private static final int COLOR_MUTED = 0xFFA0A0A0;
    private static final double TIMELINE_MIN_DAYS = 4.0;
    private static final double TIMELINE_MAX_DAYS = 28.0;

    private final Screen parent;
    private ConfigMenuSyncPayload data;
    private double pendingIntensity;
    private double pendingTimelineDays;
    private int page = 0;
    private final List<ButtonWidget> moduleButtons = new ArrayList<>();
    private ButtonWidget applyIntensity;
    private ButtonWidget applyTimeline;
    private IntensitySlider slider;
    private TimelineSlider timelineSlider;
    private CyclingButtonWidget<Boolean> shrineToggle;
    private ButtonWidget nextButton;
    private ButtonWidget prevButton;

    public EchoesAdminConfigScreen(Screen parent, ConfigMenuSyncPayload payload) {
        super(Text.translatable("screen.echoes.admin_config.title"));
        this.parent = parent;
        this.data = payload;
        this.pendingIntensity = payload.globalIntensity();
        this.pendingTimelineDays = clampTimeline(payload.corruptionTimelineDays());
    }

    public void refresh(ConfigMenuSyncPayload payload) {
        this.data = payload;
        this.pendingIntensity = payload.globalIntensity();
        this.pendingTimelineDays = clampTimeline(payload.corruptionTimelineDays());
        this.page = Math.min(page, Math.max(0, (payload.modules().size() - 1) / MODULES_PER_PAGE));
        init();
    }

    @Override
    protected void init() {
        clearChildren();
        moduleButtons.clear();
        int panelMargin = 16;
        int panelWidth = Math.min(360, this.width - panelMargin * 2);
        int panelLeft = (this.width - panelWidth) / 2;
        int panelRight = panelLeft + panelWidth;
        int centerX = this.width / 2;
        int startY = Math.max(20, this.height / 6);

        addDrawableChild(new TextWidget(panelLeft, startY - 30, panelWidth, 20,
                Text.translatable("screen.echoes.admin_config.subtitle").formatted(Formatting.GRAY), this.textRenderer));

        int sliderWidth = Math.max(180, panelWidth - 90);
        slider = new IntensitySlider(panelLeft, startY, sliderWidth, 20, pendingIntensity);
        addDrawableChild(slider);

        applyIntensity = ButtonWidget.builder(Text.translatable("screen.echoes.admin_config.apply_intensity"), button -> {
                    ConfigMenuClientState.send(ConfigUpdatePayload.intensity(pendingIntensity));
                    button.active = false;
                })
                .dimensions(panelRight - 70, startY, 70, 20)
                .build();
        applyIntensity.active = false;
        addDrawableChild(applyIntensity);

        int timelineY = startY + 28;
        timelineSlider = new TimelineSlider(panelLeft, timelineY, sliderWidth, 20, pendingTimelineDays);
        addDrawableChild(timelineSlider);

        applyTimeline = ButtonWidget.builder(Text.translatable("screen.echoes.admin_config.apply_timeline"), button -> {
                    ConfigMenuClientState.send(ConfigUpdatePayload.timeline(pendingTimelineDays));
                    button.active = false;
                })
                .dimensions(panelRight - 70, timelineY, 70, 20)
                .build();
        applyTimeline.active = false;
        addDrawableChild(applyTimeline);

        int toggleY = timelineY + 34;
        shrineToggle = addToggle(panelLeft, panelWidth, toggleY, Text.translatable("screen.echoes.admin_config.shrine"),
                data.shrineEnabled(), (value) -> ConfigMenuClientState.send(ConfigUpdatePayload.shrine(value)));
        toggleY += 24;

        int modulesStartY = toggleY + 30;
        addDrawableChild(new TextWidget(panelLeft, modulesStartY - 20, panelWidth, 20,
                Text.translatable("screen.echoes.admin_config.modules", data.modules().size()).formatted(Formatting.AQUA), this.textRenderer));

        int from = page * MODULES_PER_PAGE;
        int to = Math.min(data.modules().size(), from + MODULES_PER_PAGE);
        int visible = Math.max(1, to - from);
        for (int i = from; i < to; i++) {
            ConfigMenuSyncPayload.ModuleEntry entry = data.modules().get(i);
            int rowY = modulesStartY + (i - from) * 24;

            Text labelText = moduleLabel(entry);
            addDrawableChild(new TextWidget(panelLeft, rowY + 6, panelWidth - 110, 10, labelText, textRenderer));

            ButtonWidget toggle = ButtonWidget.builder(statusText(entry.enabled()), value -> {
                        boolean next = !entry.enabled();
                        ConfigMenuClientState.send(ConfigUpdatePayload.module(entry.id(), next));
                    })
                    .dimensions(panelRight - 100, rowY, 100, 20)
                    .build();
            moduleButtons.add(toggle);
            addDrawableChild(toggle);
        }

        int navY = modulesStartY + visible * 24 + 4;
        prevButton = ButtonWidget.builder(Text.literal("<"), button -> {
                    if (page > 0) {
                        page--;
                        init();
                    }
                })
                .dimensions(panelLeft, navY, 40, 20)
                .build();
        nextButton = ButtonWidget.builder(Text.literal(">"), button -> {
                    if ((page + 1) * MODULES_PER_PAGE < data.modules().size()) {
                        page++;
                        init();
                    }
                })
                .dimensions(panelRight - 40, navY, 40, 20)
                .build();
        addDrawableChild(prevButton);
        addDrawableChild(nextButton);

        int buttonsY = navY + 26;
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), button -> close())
                .dimensions(panelLeft, buttonsY, panelWidth / 2 - 8, 20)
                .build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cancel"), button -> close())
                .dimensions(panelLeft + panelWidth / 2 + 8, buttonsY, panelWidth / 2 - 8, 20)
                .build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, this.title, this.width / 2, 15, COLOR_WHITE);
        drawCenteredText(context, Text.translatable("screen.echoes.admin_config.page", page + 1,
                Math.max(1, (int) Math.ceil(data.modules().size() / (double) MODULES_PER_PAGE))), modulesStartY() + MODULES_PER_PAGE * 24 + 8);
    }

    private void drawCenteredText(DrawContext context, Text text, int y) {
        int x = this.width / 2 - textRenderer.getWidth(text) / 2;
        context.drawText(textRenderer, text, x, y, COLOR_MUTED, false);
    }

    private int modulesStartY() {
        return this.height / 6 + 70;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    private Text moduleLabel(ConfigMenuSyncPayload.ModuleEntry entry) {
        String shortId = entry.id().substring(entry.id().lastIndexOf('/') + 1);
        net.minecraft.text.MutableText label = Text.literal(entry.displayName())
                .append(Text.literal(" [" + shortId + "]").formatted(Formatting.DARK_GRAY));
        return label.formatted(entry.enabled() ? Formatting.GREEN : Formatting.RED);
    }

    private Text statusText(boolean enabled) {
        return enabled ? Text.translatable("options.on") : Text.translatable("options.off");
    }

    private CyclingButtonWidget<Boolean> addToggle(int x, int width, int y, Text label, boolean current, java.util.function.Consumer<Boolean> onChange) {
        CyclingButtonWidget<Boolean> toggle = CyclingButtonWidget.<Boolean>builder(value -> value
                        ? Text.translatable("options.on")
                        : Text.translatable("options.off"))
                .values(Boolean.FALSE, Boolean.TRUE)
                .initially(current)
                .build(x, y, width, 20, label,
                        (button, value) -> onChange.accept(value));
        addDrawableChild(toggle);
        return toggle;
    }

    private class IntensitySlider extends SliderWidget {

        protected IntensitySlider(int x, int y, int width, int height, double current) {
            super(x, y, width, height, Text.empty(), normalizeValue(current));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.translatable("screen.echoes.admin_config.intensity", String.format(java.util.Locale.US, "%.2f", value())));
        }

        @Override
        protected void applyValue() {
            pendingIntensity = value();
            applyIntensity.active = true;
        }

        private double value() {
            double min = org.justice2x.herobrine.player.PlayerSettingsService.MIN_INTENSITY;
            double max = org.justice2x.herobrine.player.PlayerSettingsService.MAX_INTENSITY;
            return min + this.value * (max - min);
        }

        private static double normalizeValue(double current) {
            double min = org.justice2x.herobrine.player.PlayerSettingsService.MIN_INTENSITY;
            double max = org.justice2x.herobrine.player.PlayerSettingsService.MAX_INTENSITY;
            double clamped = Math.max(min, Math.min(max, current));
            return (clamped - min) / (max - min);
        }
    }

    private class TimelineSlider extends SliderWidget {

        protected TimelineSlider(int x, int y, int width, int height, double days) {
            super(x, y, width, height, Text.empty(), normalizeTimeline(days));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            double days = denormalizeTimeline(value);
            double speed = 14.0 / days;
            setMessage(Text.translatable("screen.echoes.admin_config.timeline",
                    String.format(java.util.Locale.US, "%.1f", days),
                    String.format(java.util.Locale.US, "%.2f", speed)));
        }

        @Override
        protected void applyValue() {
            pendingTimelineDays = denormalizeTimeline(value);
            applyTimeline.active = true;
        }
    }

    private static double normalizeTimeline(double days) {
        double clamped = clampTimeline(days);
        return (clamped - TIMELINE_MIN_DAYS) / (TIMELINE_MAX_DAYS - TIMELINE_MIN_DAYS);
    }

    private static double denormalizeTimeline(double value) {
        double clamped = Math.max(0.0, Math.min(1.0, value));
        return TIMELINE_MIN_DAYS + clamped * (TIMELINE_MAX_DAYS - TIMELINE_MIN_DAYS);
    }

    private static double clampTimeline(double days) {
        return Math.max(TIMELINE_MIN_DAYS, Math.min(TIMELINE_MAX_DAYS, days));
    }
}
