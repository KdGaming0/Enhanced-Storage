package com.github.kdgaming0.enhancedstorage.gui.component.common;

import com.daqem.uilib.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

/**
 * The overlay's search box. In a screen corner it floats over the pages: the screen's normal widget pass skips it,
 * since the live slots are drawn after that pass and would cover it, and the screen draws it after the slots through
 * {@link #drawFloating}. It stays one of the screen's widgets either way, so it keeps getting keys and focus.
 */
public final class SearchBoxWidget extends EditBoxWidget {

    private boolean floating;
    private boolean drawingFloating;

    public SearchBoxWidget(Font font, int x, int y, int width, int height, Component message) {
        super(font, x, y, width, height, message);
    }

    public boolean isFloating() {
        return floating;
    }

    public void setFloating(boolean floating) {
        this.floating = floating;
    }

    /**
     * Draws the floating box; call after the slots.
     */
    public void drawFloating(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawingFloating = true;
        try {
            //? if <26.4 {
            extractRenderState(graphics, mouseX, mouseY, partialTick);
            //?} else {
            /*extractRenderState(graphics);
            *///?}
        } finally {
            drawingFloating = false;
        }
    }

    //? if <26.4 {
    @Override
    public void extractWidgetRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (floating && !drawingFloating) return;
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
    }
    //?} else {
    /*@Override
    public void extractWidgetRenderState(@NonNull GuiGraphicsExtractor graphics) {
        if (floating && !drawingFloating) return;
        super.extractWidgetRenderState(graphics);
    }
    *///?}
}
