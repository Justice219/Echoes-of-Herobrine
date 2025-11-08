package org.justice2x.herobrine.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.justice2x.herobrine.client.TestMenuClientState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * GUI for browsing `/echoes test` scenarios and triggering them directly.
 */
public class EchoesTestScreen extends Screen {

    private static final int COLOR_WHITE = 0xFFFFFFFF;

    private final Screen parent;
    private List<String> scenarios;
    private String filter = "";
    private TextFieldWidget filterBox;
    private final List<ButtonWidget> scenarioButtons = new ArrayList<>();

    public EchoesTestScreen(Screen parent, List<String> scenarioIds) {
        super(Text.translatable("screen.echoes.test.title"));
        this.parent = parent;
        this.scenarios = new ArrayList<>(scenarioIds);
    }

    public void refresh(List<String> scenarioIds) {
        this.scenarios = new ArrayList<>(scenarioIds);
        init();
    }

    @Override
    protected void init() {
        clearChildren();
        scenarioButtons.clear();

        filterBox = new TextFieldWidget(textRenderer, this.width / 2 - 150, 40, 300, 20, Text.translatable("screen.echoes.test.filter"));
        filterBox.setChangedListener(value -> {
            filter = value.toLowerCase(Locale.ROOT);
            initButtons();
        });
        filterBox.setText(filter);
        addSelectableChild(filterBox);

        initButtons();

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), button -> close())
                .dimensions(this.width / 2 - 75, this.height - 30, 150, 20)
                .build());
    }

    private void initButtons() {
        scenarioButtons.forEach(this::remove);
        scenarioButtons.clear();

        List<String> filtered = scenarios.stream()
                .filter(id -> id.toLowerCase(Locale.ROOT).contains(filter))
                .collect(Collectors.toList());

        int startY = 70;
        int maxVisible = Math.min(filtered.size(), 10);
        for (int i = 0; i < maxVisible; i++) {
            String id = filtered.get(i);
            ButtonWidget button = ButtonWidget.builder(Text.literal(id), value -> {
                        TestMenuClientState.runScenario(id);
                        MinecraftClient.getInstance().player.sendMessage(Text.translatable("screen.echoes.test.running", id), false);
                    })
                    .dimensions(this.width / 2 - 150, startY + i * 22, 300, 20)
                    .build();
            scenarioButtons.add(button);
            addDrawableChild(button);
        }

        if (filtered.size() > maxVisible) {
            addDrawableChild(new net.minecraft.client.gui.widget.TextWidget(this.width / 2 - 150,
                    startY + maxVisible * 22, 300, 20,
                    Text.translatable("screen.echoes.test.more", filtered.size() - maxVisible)
                            .formatted(Formatting.GRAY), textRenderer));
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, this.title, this.width / 2, 20, COLOR_WHITE);
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }
}
