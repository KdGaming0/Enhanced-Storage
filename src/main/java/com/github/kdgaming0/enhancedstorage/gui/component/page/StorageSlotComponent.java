package com.github.kdgaming0.enhancedstorage.gui.component.page;

import com.daqem.uilib.gui.component.AbstractComponent;
import com.github.kdgaming0.enhancedstorage.gui.highlight.CopyHighlight;
import com.github.kdgaming0.enhancedstorage.gui.highlight.SearchHighlight;
import com.github.kdgaming0.enhancedstorage.gui.layer.LayerItems;
import com.github.kdgaming0.enhancedstorage.gui.layout.Rect;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

public class StorageSlotComponent extends AbstractComponent {

    public static final int ITEM_INSET = 1;
    private static final int ITEM_SIZE = 16;
    private static final int HIGHLIGHT_SIZE = ITEM_SIZE + ITEM_INSET * 2;
    private final @Nullable Identifier highlightBackTexture;
    private final @Nullable Identifier highlightFrontTexture;
    private final @Nullable TooltipItemComponent item;
    private final ItemStack stack;
    private final int itemInset;
    private final int highlightOffset;
    private SearchState searchState = SearchState.NONE;

    public StorageSlotComponent(int x, int y, int width, int height,
                                @Nullable Identifier highlightBackTexture,
                                @Nullable Identifier highlightFrontTexture,
                                @Nullable ItemStack stack, boolean tooltip) {
        super(x, y, width, height);
        this.stack = stack == null ? ItemStack.EMPTY : stack;
        this.itemInset = itemInset(width);
        this.highlightOffset = itemInset - ITEM_INSET;
        this.highlightBackTexture = highlightBackTexture;
        this.highlightFrontTexture = highlightFrontTexture;

        if (stack != null && !stack.isEmpty()) {
            this.item = new TooltipItemComponent(itemInset, itemInset, stack, true);
            this.item.setTooltipEnabled(tooltip);
            this.item.setGlintHideable(true);
            this.addComponent(this.item);
        } else {
            this.item = null;
        }
    }

    public static int itemInset(int slotSize) {
        return (slotSize - ITEM_SIZE) / 2;
    }

    public void setSearchState(SearchState searchState) {
        this.searchState = searchState;
    }

    public @Nullable TooltipItemComponent getItem() {
        return item;
    }

    public ItemStack getStack() {
        return stack;
    }

    public boolean contains(double x, double y) {
        return x >= getTotalX() && x < getTotalX() + getWidth() && y >= getTotalY() && y < getTotalY() + getHeight();
    }

    public Rect hoverBounds() {
        return new Rect(getTotalX() + highlightOffset, getTotalY() + highlightOffset, HIGHLIGHT_SIZE, HIGHLIGHT_SIZE);
    }

    protected boolean isHovered(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        return mouseX >= getTotalX() && mouseX < getTotalX() + getWidth()
                && mouseY >= getTotalY() && mouseY < getTotalY() + getHeight()
                && guiGraphics.containsPointInScissor(mouseX, mouseY);
    }

    private static boolean intersectsScissor(ScreenRectangle scissor, Matrix3x2f pose, int x, int y, int w, int h) {
        // Fast axis-aligned check matching ScreenRectangle.transformAxisAligned(pose) without allocating.
        float x0 = pose.m00() * x + pose.m10() * y + pose.m20();
        float y0 = pose.m01() * x + pose.m11() * y + pose.m21();
        float x1 = pose.m00() * (x + w) + pose.m10() * (y + h) + pose.m20();
        float y1 = pose.m01() * (x + w) + pose.m11() * (y + h) + pose.m21();
        int left = (int) Math.floor(Math.min(x0, x1));
        int right = (int) Math.ceil(Math.max(x0, x1));
        int top = (int) Math.floor(Math.min(y0, y1));
        int bottom = (int) Math.ceil(Math.max(y0, y1));
        return right > scissor.left() && left < scissor.right()
                && bottom > scissor.top() && top < scissor.bottom();
    }

    // Controls the rendering order: back highlight -> item -> front highlight.
    // (The slot background itself is drawn by the card as one tiled sprite.)
    @Override
    public void extractRenderStateBase(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick, int parentWidth, int parentHeight) {
        int totalX = getTotalX();
        int totalY = getTotalY();
        ScreenRectangle scissor = guiGraphics.scissorStack.peek();
        if (scissor != null && !intersectsScissor(scissor, guiGraphics.pose(), totalX, totalY, getWidth(), getHeight())) {
            return;
        }

        boolean hovered = isHovered(guiGraphics, mouseX, mouseY);

        int itemX = totalX + itemInset;
        int itemY = totalY + itemInset;

        if (searchState == SearchState.MATCH) {
            SearchHighlight.drawMatch(guiGraphics, itemX, itemY);
        }
        if (CopyHighlight.isCopy(stack)) {
            CopyHighlight.draw(guiGraphics, itemX, itemY);
        }
        if (hovered && highlightBackTexture != null) {
            guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, highlightBackTexture,
                    totalX + highlightOffset, totalY + highlightOffset, HIGHLIGHT_SIZE, HIGHLIGHT_SIZE);
        }

        // An animated item kept out of a cached layer takes what is drawn over it along (see LayerItems).
        if (item != null && LayerItems.defer(item, this::extractDeferred)) return;

        if (item != null) {
            item.extractItem(guiGraphics);
            item.extractTooltip(guiGraphics, mouseX, mouseY);
        }

        if (hovered && highlightFrontTexture != null) {
            guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, highlightFrontTexture,
                    totalX + highlightOffset, totalY + highlightOffset, HIGHLIGHT_SIZE, HIGHLIGHT_SIZE);
        }

        if (searchState == SearchState.NO_MATCH) {
            SearchHighlight.drawNoMatch(guiGraphics, itemX, itemY);
        }
    }

    // The part of extractRenderStateBase from the item up, for a deferred item. It is never hovered there.
    private void extractDeferred(GuiGraphicsExtractor guiGraphics) {
        if (item != null) item.extractItem(guiGraphics);
        if (searchState == SearchState.NO_MATCH) {
            SearchHighlight.drawNoMatch(guiGraphics, getTotalX() + itemInset, getTotalY() + itemInset);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick, int parentWidth, int parentHeight) {
    }

    public enum SearchState {NONE, MATCH, NO_MATCH}
}
