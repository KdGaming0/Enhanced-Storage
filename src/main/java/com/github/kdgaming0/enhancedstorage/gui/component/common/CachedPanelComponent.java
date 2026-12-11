package com.github.kdgaming0.enhancedstorage.gui.component.common;

import com.daqem.uilib.api.component.IComponent;
import com.daqem.uilib.gui.component.sprite.SpriteComponent;
import com.github.kdgaming0.enhancedstorage.gui.component.page.TooltipItemComponent;
import com.github.kdgaming0.enhancedstorage.gui.layer.LayerItems;
import com.github.kdgaming0.enhancedstorage.gui.layer.LayerRefresh;
import com.github.kdgaming0.enhancedstorage.gui.layer.PageLayerCache;
import com.github.kdgaming0.enhancedstorage.gui.layout.HoverBlock;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * A panel sprite whose contents only change when they are rebuilt, drawn once into a {@link PageLayerCache} layer
 * and reused while {@code enabled} holds. Hovering must not change how it or its children look: the only hover
 * feedback it gives is the tooltips of its direct {@link TooltipItemComponent} children. Nothing may draw outside
 * the panel, since the layer is clipped to it. Animated items are left out of the layer and drawn every frame on top
 * of it (see {@link LayerItems}).
 */
public class CachedPanelComponent extends SpriteComponent {

    private final BooleanSupplier enabled;
    private final LayerRefresh layerRefresh = new LayerRefresh();
    // The animated items left out of the current layer.
    private LayerItems layerItems = LayerItems.NONE;
    private HoverBlock hoverBlock = HoverBlock.NONE;

    // Last-drawn key fields (compared in place to avoid per-frame List.copyOf / Matrix3x2f / record allocations).
    private boolean hasDrawn;
    private int lastGeneration;
    private int lastX;
    private int lastY;
    private int lastWidth;
    private int lastHeight;
    private final Matrix3x2f lastPose = new Matrix3x2f();
    private final List<IComponent> lastChildren = new ArrayList<>();

    public CachedPanelComponent(int x, int y, int width, int height, Identifier spriteLocation, BooleanSupplier enabled) {
        super(x, y, width, height, spriteLocation);
        this.enabled = enabled;
    }

    public void setHoverBlock(HoverBlock hoverBlock) {
        this.hoverBlock = hoverBlock;
    }

    private boolean matchesLastKey(int generation, List<IComponent> children, int x, int y, int w, int h, Matrix3x2f pose) {
        if (!hasDrawn || generation != lastGeneration || x != lastX || y != lastY
                || w != lastWidth || h != lastHeight || !lastPose.equals(pose)
                || children.size() != lastChildren.size()) {
            return false;
        }
        for (int i = 0; i < children.size(); i++) {
            if (children.get(i) != lastChildren.get(i)) return false;
        }
        return true;
    }

    private void recordKey(int generation, List<IComponent> children, int x, int y, int w, int h, Matrix3x2f pose) {
        hasDrawn = true;
        lastGeneration = generation;
        lastX = x;
        lastY = y;
        lastWidth = w;
        lastHeight = h;
        lastPose.set(pose);
        lastChildren.clear();
        lastChildren.addAll(children);
    }

    @Override
    public void extractRenderStateBase(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick,
                                       int parentWidth, int parentHeight) {
        if (!enabled.getAsBoolean()) {
            super.extractRenderStateBase(graphics, mouseX, mouseY, partialTick, parentWidth, parentHeight);
            return;
        }

        int x = getTotalX();
        int y = getTotalY();
        int w = getWidth();
        int h = getHeight();
        PageLayerCache pages = PageLayerCache.PAGES;
        int generation = pages.sync(graphics);
        List<IComponent> children = getComponents();
        Matrix3x2f pose = graphics.pose();
        if (!matchesLastKey(generation, children, x, y, w, h, pose) || layerRefresh.isDue()) {
            GuiGraphicsExtractor layer = pages.beginLayer(graphics, x, y, w, h);
            layer.nextStratum();
            int noMouse = PageLayerCache.OFFSCREEN_MOUSE;
            layerItems = LayerItems.collect(null,
                    () -> super.extractRenderStateBase(layer, noMouse, noMouse, partialTick, parentWidth, parentHeight));
            recordKey(generation, children, x, y, w, h, pose);
            layerRefresh.markDrawn(pages.endLayer(layer));
        }

        pages.blit(graphics, x, y, x + w, y + h);
        layerItems.extract(graphics, x, y, x + w, y + h, null);
        if (!hoverBlock.blocks(mouseX, mouseY) && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h) {
            for (IComponent component : children) {
                if (component instanceof TooltipItemComponent item) item.extractTooltip(graphics, mouseX, mouseY);
            }
        }
    }
}
