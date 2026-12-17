package com.github.kdgaming0.enhancedstorage.gui.component.page;

import com.daqem.uilib.gui.widget.ButtonWidget;
import com.github.kdgaming0.enhancedstorage.gui.OverlayStyle;
import com.github.kdgaming0.enhancedstorage.gui.OverlayStyle.Sprite;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.NonNull;

import com.github.kdgaming0.enhancedstorage.storage.data.PageColors;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * ButtonWidget with themed sprites resolved at draw time and a theme-aware label shadow.
 */
public class PageCardButtonWidget extends ButtonWidget {

    private final Supplier<WidgetSprites> spriteSupplier;
    private final IntSupplier tintSupplier;
    private final BooleanSupplier activeBorderSupplier;

    public PageCardButtonWidget(int x, int y, int width, int height,
                                Component message,
                                Supplier<WidgetSprites> spriteSupplier,
                                OnPress onPress) {
        this(x, y, width, height, message, spriteSupplier, () -> PageColors.NO_COLOR, () -> false, onPress);
    }

    public PageCardButtonWidget(int x, int y, int width, int height,
                                Component message,
                                Supplier<WidgetSprites> spriteSupplier,
                                IntSupplier tintSupplier,
                                BooleanSupplier activeBorderSupplier,
                                OnPress onPress) {
        super(x, y, width, height, message, onPress);
        this.spriteSupplier = spriteSupplier;
        this.tintSupplier = tintSupplier;
        this.activeBorderSupplier = activeBorderSupplier;
    }

    /**
     * A button in the page card style with a plain text label, as used in popups and the Edit Mode panel.
     */
    public static PageCardButtonWidget labelled(int x, int y, int width, int height, String text, int color,
                                                OnPress onPress) {
        Identifier idle = Sprite.PAGE_CARD_IDLE.id();
        WidgetSprites sprites = new WidgetSprites(idle, idle, Sprite.PAGE_CARD_ACTIVE.id());
        int rgb = color & 0xFFFFFF;
        return new PageCardButtonWidget(x, y, width, height, Component.literal(text).withStyle(s -> s.withColor(rgb)),
                () -> sprites, onPress);
    }

    public void setLabelColor(int color) {
        int rgb = color & 0xFFFFFF;
        setMessage(getMessage().copy().withStyle(s -> s.withColor(rgb)));
    }

    //~ if >=26.4 'guiGraphics, int mouseX, int mouseY, float partialTick)' -> 'guiGraphics)' {
    @Override
    protected void extractContents(@NonNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    //~}
        int tint = tintSupplier.getAsInt();
        if (tint != PageColors.NO_COLOR) {
            int color = OverlayStyle.pageCardTint(tint, false);
            int argb = ARGB.color(Math.round(ARGB.alpha(color) * this.alpha), color);
            guiGraphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    Sprite.PAGE_CARD_TINTABLE.id(),
                    this.getX(), this.getY(),
                    this.getWidth(), this.getHeight(),
                    argb
            );
            if (activeBorderSupplier.getAsBoolean()) {
                guiGraphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        Sprite.PAGE_CARD_ACTIVE_BORDER.id(),
                        this.getX(), this.getY(),
                        this.getWidth(), this.getHeight(),
                        ARGB.white(this.alpha)
                );
            }
        } else {
            WidgetSprites sprites = spriteSupplier.get();
            guiGraphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    sprites.get(this.active, this.isHoveredOrFocused()),
                    this.getX(), this.getY(),
                    this.getWidth(), this.getHeight(),
                    ARGB.white(this.alpha)
            );
        }

        // Drawn manually instead of extractDefaultLabel so the shadow can follow the theme.
        Font font = Minecraft.getInstance().font;
        Component message = this.getMessage();
        int textX = this.getX() + (this.getWidth() - font.width(message)) / 2;
        int textY = this.getY() + (this.getHeight() - font.lineHeight) / 2 + 1;
        guiGraphics.text(font, message, textX, textY, ARGB.white(this.alpha), OverlayStyle.titleShadow());
    }
}
