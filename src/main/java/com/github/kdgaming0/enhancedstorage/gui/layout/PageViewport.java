package com.github.kdgaming0.enhancedstorage.gui.layout;

import com.daqem.uilib.api.component.IComponent;
import com.daqem.uilib.api.widget.IWidget;
import com.daqem.uilib.gui.component.EmptyComponent;
import com.daqem.uilib.gui.widget.ScrollContainerWidget;
import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.gui.layer.LayerItems;
import com.github.kdgaming0.enhancedstorage.gui.layer.LayerRefresh;
import com.github.kdgaming0.enhancedstorage.gui.layer.PageLayerCache;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.*;

/**
 * Scrollable viewport holding the page-card rows. Rows are stacked by {@link #positionRows()}
 * instead of by the container so their positions are valid before the first frame is drawn.
 * <p>
 * With the page layer enabled, cells are drawn once into a {@link PageLayerCache} layer and reused. Only
 * {@link LiveCell}s that ask for it (the open page, a title being renamed) are left out and extracted every frame.
 * The cell under the mouse is extracted every frame too, into a gap left in the layer's blit, so hovering never
 * redraws the layer; a cell must therefore not draw outside its own bounds. For a {@link PartialHoverCell} the gap
 * is only the part that hovering changes, such as one slot of a page card. Animated items are left out of the layer
 * and drawn every frame on top of it (see {@link LayerItems}).
 */
public class PageViewport extends ScrollContainerWidget {

    private final DoubleConsumer scrollListener;
    private final LayerRefresh layerRefresh = new LayerRefresh();
    private @Nullable Consumer<GuiGraphicsExtractor> backgroundPainter;
    private @Nullable BooleanSupplier layerEnabled;
    private Supplier<?> layerInputs = () -> null;
    // The animated items left out of the current layer.
    private LayerItems layerItems = LayerItems.NONE;
    private HoverBlock hoverBlock = HoverBlock.NONE;

    private static final double GLIDE_TIME_CONSTANT_NANOS = 25_000_000;
    private static final long MAX_GLIDE_STEP_NANOS = 50_000_000;
    private double glideTarget = Double.NaN;
    private long glideLastNanos;
    private long lastExtractNanos;

    public PageViewport(int width, int height, int rowSpacing, DoubleConsumer scrollListener) {
        super(width, height, rowSpacing);
        this.scrollListener = scrollListener;
    }

    /**
     * The part of the hovered cell that hovering changes: the whole cell, or a {@link PartialHoverCell}'s area.
     */
    private static @Nullable Rect hoverGap(GuiGraphicsExtractor guiGraphics, IComponent hovered, int mouseX, int mouseY) {
        if (hovered instanceof PartialHoverCell partial) {
            partial.requestHoverCursor(guiGraphics);
            return partial.hoverArea(mouseX, mouseY);
        }
        return new Rect(hovered.getTotalX(), hovered.getTotalY(), hovered.getWidth(), hovered.getHeight());
    }

    private static boolean isLive(IComponent cell) {
        return cell instanceof LiveCell liveCell && liveCell.drawsLive();
    }

    private static boolean contains(IComponent cell, int mouseX, int mouseY) {
        int x = cell.getTotalX();
        int y = cell.getTotalY();
        return mouseX >= x && mouseX < x + cell.getWidth() && mouseY >= y && mouseY < y + cell.getHeight();
    }

    /**
     * Paints behind the rows, inside the viewport's scissor, after the rows are positioned for this frame.
     */
    public void setBackgroundPainter(@Nullable Consumer<GuiGraphicsExtractor> painter) {
        this.backgroundPainter = painter;
    }

    /**
     * Draws unchanging cells from a cached layer while {@code enabled} holds. {@code inputs} returns the outside
     * state the cells read while drawing (compared with {@link java.util.Objects#equals}); the layer is redrawn when it changes.
     */
    public void setPageLayer(BooleanSupplier enabled, Supplier<?> inputs) {
        this.layerEnabled = enabled;
        this.layerInputs = inputs;
    }

    /**
     * Area drawn over the viewport later in the frame, where its cells and scrollbar must not react to the mouse.
     */
    public void setHoverBlock(HoverBlock hoverBlock) {
        this.hoverBlock = hoverBlock;
    }

    @Override
    public boolean isMouseOver(double x, double y) {
        // Only claim the scrollbar in automatic (getChildAt) dispatch. Everything else falls through so container slot logic can run.
        return this.visible && this.isOverScrollbar(x, y);
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {
        if (hoverBlock.blocks((int) event.x(), (int) event.y())) return false;
        if (updateScrolling(event)) return true;
        if (event.x() < getX() || event.x() >= getX() + getWidth()
                || event.y() < getY() || event.y() >= getY() + getHeight()) {
            return false;
        }
        for (GuiEventListener child : children()) {
            if (child.mouseClicked(event, doubleClick)) {
                setFocused(child);
                return true;
            }
        }
        return false;
    }

    /**
     * Jumps straight to {@code amount}, ending any glide: the scrollbar, auto-scroll and restored positions.
     */
    @Override
    public void setScrollAmount(double amount) {
        glideTarget = Double.NaN;
        applyScroll(amount);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!EnhancedStorageConfig.smoothScrolling) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (!this.visible) return false;
        boolean gliding = isGliding();
        double from = gliding ? glideTarget : scrollAmount();
        if (!gliding) {
            // Start as if the glide began a frame ago, so the frame drawn right after the wheel event already moves.
            long now = System.nanoTime();
            glideLastNanos = now - lastExtractNanos < MAX_GLIDE_STEP_NANOS ? lastExtractNanos : now;
        }
        glideTarget = Math.clamp(from - scrollY * scrollRate(), 0, maxScrollAmount());
        // The saved position is where the glide ends, so a page switch mid-glide doesn't stop short.
        scrollListener.accept(glideTarget);
        return true;
    }

    private boolean isGliding() {
        return !Double.isNaN(glideTarget);
    }

    /**
     * Moves a smooth scroll on by the time since the last call. Runs at the start of each draw; a screen that places
     * things from the rows' positions first (the live slots) calls it before that, so they move in the same frame.
     */
    public void advanceGlide() {
        long now = System.nanoTime();
        long sinceLast = now - glideLastNanos;
        lastExtractNanos = now;
        if (!isGliding()) return;
        glideLastNanos = now;
        // The content can shrink mid-glide (a reflow).
        double target = Math.clamp(glideTarget, 0, maxScrollAmount());
        double current = scrollAmount();
        double step = 1 - Math.exp(-Math.min(sinceLast, MAX_GLIDE_STEP_NANOS) / GLIDE_TIME_CONSTANT_NANOS);
        double next = current + (target - current) * step;
        if (Math.abs(target - next) < 0.5) {
            glideTarget = Double.NaN;
            applyScroll(target);
        } else {
            glideTarget = target;
            applyScroll(next);
        }
    }

    private void applyScroll(double amount) {
        super.setScrollAmount(amount);
        scrollListener.accept(isGliding() ? glideTarget : scrollAmount());
        positionRows();
    }

    @Override
    protected double scrollRate() {
        return EnhancedStorageConfig.overlayScrollSpeed;
    }

    @Override
    protected int contentHeight() {
        List<IComponent> rows = getComponents();
        if (rows.isEmpty()) return 0;
        int height = getContentSpacing() * (rows.size() - 1);
        for (IComponent row : rows) height += row.getHeight();
        return height;
    }

    //? if <26.4 {
    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    //?} else {
    /*@Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics) {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        float partialTick = guiGraphics.partialTicks();
    *///?}
        if (hoverBlock.blocks(mouseX, mouseY)) {
            mouseX = PageLayerCache.OFFSCREEN_MOUSE;
            mouseY = PageLayerCache.OFFSCREEN_MOUSE;
        }
        guiGraphics.enableScissor(this.getX(), this.getY(),
                this.getX() + this.getWidth(), this.getY() + this.getHeight());

        advanceGlide();
        positionRows();
        if (layerEnabled != null && layerEnabled.getAsBoolean()) {
            extractLayered(guiGraphics, mouseX, mouseY, partialTick);
        } else {
            extractDirect(guiGraphics, mouseX, mouseY, partialTick);
        }

        guiGraphics.disableScissor();
        //~ if >=26.4 'guiGraphics, mouseX, mouseY)' -> 'guiGraphics)'
        this.extractScrollbar(guiGraphics, mouseX, mouseY);
    }

    private void extractDirect(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (backgroundPainter != null) backgroundPainter.accept(guiGraphics);
        // Vanilla layers each new element by searching every earlier element in the current stratum, which is
        // quadratic in the element count. Starting a fresh stratum keeps the rows out of the search for whatever
        // was drawn before them (and page cards start their own). Later strata draw on top, matching draw order.
        guiGraphics.nextStratum();
        for (IComponent row : getComponents()) {
            if (isRowVisible(row)) {
                row.extractRenderStateBase(guiGraphics, mouseX, mouseY, partialTick, this.getWidth(), this.getHeight());
            }
        }
        guiGraphics.nextStratum();
    }

    private void extractLayered(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        collectLiveCells(liveBuf);
        PageLayerCache pages = PageLayerCache.PAGES;
        int generation = pages.sync(guiGraphics);
        int scrollInt = (int) scrollAmount();
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        List<IComponent> rows = getComponents();
        Matrix3x2f pose = guiGraphics.pose();
        Object inputs = layerInputs.get();
        if (!matchesLastKey(generation, rows, scrollInt, x, y, w, h, pose, liveBuf, inputs) || layerRefresh.isDue()) {
            GuiGraphicsExtractor layer = pages.beginLayer(guiGraphics, x, y, w, h);
            if (backgroundPainter != null) backgroundPainter.accept(layer);
            layer.nextStratum();
            int noMouse = PageLayerCache.OFFSCREEN_MOUSE;
            layerItems = LayerItems.collect(null,
                    () -> extractCells(layer, noMouse, noMouse, partialTick, cell -> !liveBuf.contains(cell), true));
            recordKey(generation, rows, scrollInt, x, y, w, h, pose, liveBuf, inputs);
            layerRefresh.markDrawn(pages.endLayer(layer));
        }

        guiGraphics.nextStratum();
        IComponent hovered = hoveredCell(mouseX, mouseY, liveBuf);
        Rect gap = hovered == null ? null : hoverGap(guiGraphics, hovered, mouseX, mouseY);
        int right = x + w;
        int bottom = y + h;
        pages.blitAround(guiGraphics, x, y, right, bottom, gap);
        if (gap != null) extractHovered(guiGraphics, hovered, gap, mouseX, mouseY, partialTick);
        layerItems.extract(guiGraphics, x, y, right, bottom, gap);
        if (!liveBuf.isEmpty()) {
            extractCells(guiGraphics, mouseX, mouseY, partialTick, liveBuf::contains, false);
        }
        guiGraphics.nextStratum();
    }

    /**
     * Draws the background and the hovered cell itself live in the gap, clipped to it. The layers leave the gap out
     * (their copy is drawn without hover), so translucent cells aren't drawn twice. Animated items aren't either: see
     * {@link LayerItems#extract}.
     */
    private void extractHovered(GuiGraphicsExtractor guiGraphics, IComponent hovered, Rect area, int mouseX, int mouseY,
                                float partialTick) {
        int left = getX();
        int top = getY();
        int right = left + getWidth();
        int bottom = top + getHeight();
        guiGraphics.enableScissor(Math.clamp(area.x(), left, right), Math.clamp(area.y(), top, bottom),
                Math.clamp(area.right(), left, right), Math.clamp(area.bottom(), top, bottom));
        if (backgroundPainter != null) backgroundPainter.accept(guiGraphics);
        guiGraphics.nextStratum();
        if (LayerItems.drawnLive()) {
            // Result unused: items only partly in the gap are drawn by layerItems.extract, which skips the rest.
            LayerItems.collect(area, () -> hovered.extractRenderStateBase(guiGraphics, mouseX, mouseY, partialTick, getWidth(), getHeight()));
        } else {
            hovered.extractRenderStateBase(guiGraphics, mouseX, mouseY, partialTick, getWidth(), getHeight());
        }
        guiGraphics.disableScissor();
    }

    private boolean isRowVisible(IComponent row) {
        int rowY = row.getY();
        return rowY + row.getHeight() > 0 && rowY < this.getHeight();
    }

    /**
     * Cells drawn every frame instead of from the layer: {@link LiveCell}s that ask to be.
     */
    private void collectLiveCells(List<IComponent> out) {
        out.clear();
        for (IComponent row : getComponents()) {
            if (!isRowVisible(row)) continue;
            if (row instanceof EmptyComponent container) {
                for (IComponent cell : container.getComponents()) {
                    if (isLive(cell)) out.add(cell);
                }
            } else if (isLive(row)) {
                out.add(row);
            }
        }
    }

    /**
     * The visible cell under the mouse, unless it is drawn live anyway.
     */
    private @Nullable IComponent hoveredCell(int mouseX, int mouseY, List<IComponent> live) {
        // A clipped-off part of a cell can't be hovered: hover and tooltip checks require the point inside the scissor.
        if (mouseX < getX() || mouseX >= getX() + getWidth() || mouseY < getY() || mouseY >= getY() + getHeight()) {
            return null;
        }
        for (IComponent row : getComponents()) {
            if (!isRowVisible(row)) continue;
            if (row instanceof EmptyComponent container) {
                for (IComponent cell : container.getComponents()) {
                    if (contains(cell, mouseX, mouseY)) return live.contains(cell) ? null : cell;
                }
            } else if (contains(row, mouseX, mouseY)) {
                return live.contains(row) ? null : row;
            }
        }
        return null;
    }

    private boolean matchesLastKey(int generation, List<IComponent> rows, int scrollInt, int x, int y, int w, int h,
                                   Matrix3x2f pose, List<IComponent> live, @Nullable Object inputs) {
        if (!hasDrawn || generation != lastGeneration || scrollInt != lastScroll
                || x != lastX || y != lastY || w != lastWidth || h != lastHeight
                || !java.util.Objects.equals(inputs, lastInputs)
                || rows.size() != lastRows.size()
                || live.size() != lastLive.size()
                || !lastPose.equals(pose)) {
            return false;
        }
        for (int i = 0; i < live.size(); i++) {
            if (live.get(i) != lastLive.get(i)) return false;
        }
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i) != lastRows.get(i)) return false;
        }
        return true;
    }

    private void recordKey(int generation, List<IComponent> rows, int scrollInt, int x, int y, int w, int h,
                           Matrix3x2f pose, List<IComponent> live, @Nullable Object inputs) {
        hasDrawn = true;
        lastGeneration = generation;
        lastScroll = scrollInt;
        lastX = x;
        lastY = y;
        lastWidth = w;
        lastHeight = h;
        lastPose.set(pose);
        lastInputs = inputs;
        lastRows.clear();
        lastRows.addAll(rows);
        lastLive.clear();
        lastLive.addAll(live);
    }

    // Last-drawn key fields (compared in place to avoid per-frame List.copyOf / Matrix3x2f / record allocations).
    private boolean hasDrawn;
    private int lastGeneration;
    private int lastScroll;
    private int lastX;
    private int lastY;
    private int lastWidth;
    private int lastHeight;
    private final Matrix3x2f lastPose = new Matrix3x2f();
    private @Nullable Object lastInputs;
    private final List<IComponent> lastRows = new ArrayList<>();
    private final List<IComponent> liveBuf = new ArrayList<>(2);
    private final List<IComponent> lastLive = new ArrayList<>(2);

    /**
     * Extracts the visible rows' cells accepted by {@code include}, in draw order. {@code withRows} also draws the
     * grouping rows themselves. Mirrors UI Lib's {@code AbstractComponent.extractRenderStateBase} for grouping rows.
     */
    private void extractCells(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick,
                              Predicate<IComponent> include, boolean withRows) {
        for (IComponent row : getComponents()) {
            if (!isRowVisible(row)) continue;
            if (row instanceof EmptyComponent container) {
                for (IComponent cell : container.getComponents()) {
                    if (cell.isRenderBeforeParent() && include.test(cell)) {
                        cell.extractRenderStateBase(graphics, mouseX, mouseY, partialTick, container.getWidth(), container.getHeight());
                    }
                }
                if (withRows) {
                    container.extractRenderState(graphics, mouseX, mouseY, partialTick, this.getWidth(), this.getHeight());
                }
                for (IComponent cell : container.getComponents()) {
                    if (!cell.isRenderBeforeParent() && include.test(cell)) {
                        cell.extractRenderStateBase(graphics, mouseX, mouseY, partialTick, container.getWidth(), container.getHeight());
                    }
                }
                if (withRows) {
                    for (IWidget widget : container.getWidgets()) {
                        //~ if >=26.4 'graphics, mouseX, mouseY, partialTick)' -> 'graphics)'
                        widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
                    }
                }
            } else if (include.test(row)) {
                row.extractRenderStateBase(graphics, mouseX, mouseY, partialTick, this.getWidth(), this.getHeight());
            }
        }
    }

    /**
     * Stacks the rows vertically at the current scroll offset. Runs eagerly (on reflow and scroll), not
     * only while rendering, because the live page's container slots are placed from the open card's
     * position before the first frame is drawn. Rows left at y=0 until then flash its items in row one.
     */
    public void positionRows() {
        List<IComponent> rows = getComponents();
        int currentY = -(int) scrollAmount();
        for (int i = 0; i < rows.size(); i++) {
            IComponent row = rows.get(i);
            // UI Lib propagates setY through the row's entire component tree, so skip it when unchanged.
            if (row.getY() != currentY) {
                row.setY(currentY);
            }
            currentY += row.getHeight();
            if (i < rows.size() - 1) {
                currentY += getContentSpacing();
            }
        }
    }

    // Everything the layer shows. The pose is part of it because the layer's pixels sit where the pose put them when it was drawn.
    private record LayerKey(int generation, List<IComponent> rows, int scroll, int x, int y, int width, int height,
                            Matrix3x2f pose, List<IComponent> liveCells, @Nullable Object inputs) {
    }
}
