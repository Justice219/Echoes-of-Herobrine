package org.justice2x.herobrine.client.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.justice2x.herobrine.client.LoreClientState;

import java.util.List;

public class LoreJournalScreen extends Screen {

    private static final int COLOR_WHITE = 0xFFFFFFFF;
    private static final int COLOR_MUTED = 0xFFAAAAAA;
    private static final int COLOR_GOLD = 0xFFFFD700;

    private final List<LoreClientState.LoreEntryClient> entries;
    private LoreClientState.LoreEntryClient selected;
    private final int listWidth;
    private final int entryHeight = 20;

    public LoreJournalScreen(List<LoreClientState.LoreEntryClient> entries) {
        super(Text.translatable("screen.echoes.journal.title"));
        this.entries = entries;
        this.selected = entries.isEmpty() ? null : entries.get(0);
        this.listWidth = 160;
    }

    @Override
    protected void init() {
        int y = 40;
        for (LoreClientState.LoreEntryClient entry : entries) {
            addDrawableChild(ButtonWidget.builder(Text.literal(entry.title()), button -> selected = entry)
                    .dimensions(20, y, listWidth, 18)
                    .build());
            y += entryHeight;
        }
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> close())
                .dimensions(this.width - 90, this.height - 30, 80, 20)
                .build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        renderDetail(context);
    }

    private void renderDetail(DrawContext context) {
        int panelX = listWidth + 40;
        int panelWidth = this.width - panelX - 20;
        int panelY = 40;
        context.drawText(textRenderer, this.title, panelX, panelY - 20, COLOR_WHITE, true);
        if (selected == null) {
            context.drawText(textRenderer, Text.translatable("screen.echoes.journal.empty"), panelX, panelY, COLOR_MUTED, false);
            return;
        }
        context.drawText(textRenderer, Text.literal(selected.title()), panelX, panelY, COLOR_GOLD, true);
        context.drawText(textRenderer, Text.translatable("screen.echoes.journal.source", selected.source()), panelX, panelY + 12, COLOR_MUTED, false);
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(selected.body()), panelWidth);
        int textY = panelY + 30;
        for (OrderedText line : lines) {
            context.drawText(textRenderer, line, panelX, textY, COLOR_WHITE, false);
            textY += 10;
        }
    }
}
