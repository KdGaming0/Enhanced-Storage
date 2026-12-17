package com.github.kdgaming0.enhancedstorage.gui.component.page;

import com.daqem.uilib.api.component.IComponent;
import com.daqem.uilib.api.widget.IWidget;
import com.daqem.uilib.gui.component.sprite.SpriteComponent;
import com.daqem.uilib.gui.component.text.TextComponent;
import com.daqem.uilib.gui.widget.EditBoxWidget;
import com.github.kdgaming0.enhancedstorage.compat.SkyblockerCompat;
import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.gui.OverlayStyle;
import com.github.kdgaming0.enhancedstorage.gui.OverlayStyle.Sprite;
import com.github.kdgaming0.enhancedstorage.gui.StorageOverlayLayout;
import com.github.kdgaming0.enhancedstorage.gui.StorageOverlayState;
import com.github.kdgaming0.enhancedstorage.gui.component.common.NameEditBox;
import com.github.kdgaming0.enhancedstorage.gui.layout.LiveCell;
import com.github.kdgaming0.enhancedstorage.gui.layout.PartialHoverCell;
import com.github.kdgaming0.enhancedstorage.gui.layout.Rect;
import com.github.kdgaming0.enhancedstorage.storage.data.LayoutEntry;
import com.github.kdgaming0.enhancedstorage.storage.data.PageCache;
import com.github.kdgaming0.enhancedstorage.storage.data.PageColors;
import com.github.kdgaming0.enhancedstorage.storage.data.PageNames;
import com.github.kdgaming0.enhancedstorage.storage.data.StorageKey;
import com.github.kdgaming0.enhancedstorage.util.ItemSearch;
import com.github.kdgaming0.enhancedstorage.util.TextUtils;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;


/**
 * A clickable storage page card.
 */
public class PageCardComponent extends GridCellComponent implements LiveCell, PartialHoverCell {

    private static final int TITLE_GAP = 2;
    private static final int COMPACT_TITLE_Y = 1;
    private static final int EMPTY_LABEL_GAP = 6;
    private static final String FULL_TEXT = "Full";
    private static final String VALUE_BUTTON_TEXT = "$";
    private final StorageKey key;
    private final StorageOverlayState state;
    private final int titleLocalX;
    private final int titleLocalY;
    private final int titleLocalWidth;
    private final int titleLocalHeight;
    private final int slotGridX;
    private final int slotGridY;
    private final int slotsAcross;
    private final int slotSize;
    private final boolean cached;
    private final boolean live;
    private final Mode mode;
    private final List<ItemStack> items;
    private final List<StorageSlotComponent> slots = new ArrayList<>();
    private final List<Rect> slotGridRects = new ArrayList<>(2);
    private final TextComponent pageTitle;
    private final @Nullable PageCardButtonWidget button;
    private @Nullable EditBoxWidget titleEditor;
    private @Nullable TextComponent emptyLabel;
    private @Nullable TextComponent pageInfoLabel;
    private @Nullable Component shownLabel;
    // The $ button (Skyblocker page value), in card-local coordinates; null when the card has none.
    private final @Nullable Rect valueButton;
    private PageCache.@Nullable CachedPage countedPage;
    private int countedEmpty;
    private boolean textStyleTracked;
    private int lastAdaptedTint;
    private boolean lastWasTinted;
    private int resolvedColor = PageColors.NO_COLOR;

    public PageCardComponent(int x, int y, int width, int height,
                             StorageKey key,
                             StorageOverlayState state,
                             List<ItemStack> items, int slotCount,
                             boolean cached, boolean live, boolean clickable,
                             int cardBorder, EnhancedStorageConfig.PageTitleStyle titleStyle,
                             int slotsAcross, int slotSize, boolean itemTooltips,
                             Consumer<StorageKey> onClick) {
        this(x, y, width, height, key, state, items, slotCount, cached, live, clickable, cardBorder, titleStyle,
                slotsAcross, slotSize, itemTooltips, onClick, Mode.NORMAL);
    }

    /**
     * @param mode {@link Mode#CENTERED} for the open page shown in the middle of the screen (pass {@code live}),
     *             {@link Mode#PLACEHOLDER} for the spot it left in the list (pass neither {@code live} nor {@code cached})
     */
    public PageCardComponent(int x, int y, int width, int height,
                             StorageKey key,
                             StorageOverlayState state,
                             List<ItemStack> items, int slotCount,
                             boolean cached, boolean live, boolean clickable,
                             int cardBorder, EnhancedStorageConfig.PageTitleStyle titleStyle,
                             int slotsAcross, int slotSize, boolean itemTooltips,
                             Consumer<StorageKey> onClick, Mode mode) {
        super(x, y, width, height);
        this.mode = mode;
        this.slotsAcross = slotsAcross;
        this.slotSize = slotSize;
        this.slotGridX = cardBorder;
        this.slotGridY = slotGridTop(titleStyle, cardBorder, Minecraft.getInstance().font.lineHeight);
        this.key = key;
        this.state = state;
        this.cached = cached;
        this.live = live;
        this.items = items;

        if (mode == Mode.PLACEHOLDER) {
            this.addComponent(new SpriteComponent(0, 0, width, height, Sprite.PAGE_SPACER.id()));
            this.button = null;
        } else if (live) {
            // Live card background is drawn directly in extractRenderStateBase so color updates reflect live.
            this.button = null;
        } else {
            Identifier idle = Sprite.PAGE_CARD_IDLE.id();
            Identifier active = Sprite.PAGE_CARD_ACTIVE.id();
            WidgetSprites idleSprites = new WidgetSprites(idle, idle, idle);
            WidgetSprites activeSprites = new WidgetSprites(active, active, active);

            PageCardButtonWidget background = new PageCardButtonWidget(
                    0, 0, width, height,
                    Component.empty(),
                    () -> state.isOpen(key) ? activeSprites : idleSprites,
                    () -> resolvedColor,
                    () -> state.isOpen(key),
                    btn -> onClick.accept(key)
            );
            // Makes pages not clickable when in edit mode.
            background.active = clickable;
            this.addWidget(background);
            this.button = background;
        }

        // Show the custom name if the user set one, otherwise the default.
        String displayName = TextUtils.colorCodes(PageNames.getInstance().displayName(key));

        boolean showTitle = titleStyle != EnhancedStorageConfig.PageTitleStyle.HIDDEN;
        int titleX = 3;
        int titleY = titleStyle == EnhancedStorageConfig.PageTitleStyle.COMPACT ? COMPACT_TITLE_Y : 3;
        var font = Minecraft.getInstance().font;
        // Not in Edit Mode, where a title click renames the page.
        if (showTitle && cached && clickable && SkyblockerCompat.pageValueEnabled()) {
            int buttonWidth = font.width(VALUE_BUTTON_TEXT);
            this.valueButton = new Rect(width - titleX - buttonWidth, titleY, buttonWidth, font.lineHeight);
        } else {
            this.valueButton = null;
        }
        int titleRight = valueButton != null ? valueButton.x() - EMPTY_LABEL_GAP : width - titleX;
        // Truncate long titles to fit the card width.
        String shownTitle = showTitle ? truncate(font, displayName, titleRight - titleX) : "";
        this.pageTitle = new TextComponent(titleX, titleY, Component.literal(shownTitle), OverlayStyle.titleColor());
        pageTitle.setDrawShadow(OverlayStyle.titleShadow());

        int textWidth = font.width(shownTitle);
        this.titleLocalX = titleX;
        this.titleLocalY = titleY;
        this.titleLocalWidth = Math.min(textWidth, titleRight - titleX);
        this.titleLocalHeight = showTitle ? font.lineHeight : 0;

        if (cached) {
            int fullRows = slotCount / slotsAcross;
            int remainder = slotCount % slotsAcross;

            if (fullRows > 0) addSlotGrid(slotGridX, slotGridY, slotsAcross * slotSize, fullRows * slotSize);
            if (remainder > 0) addSlotGrid(slotGridX, slotGridY + fullRows * slotSize, remainder * slotSize, slotSize);

            for (int slotIndex = 0; slotIndex < slotCount; slotIndex++) {
                int slotRow = slotIndex / slotsAcross;
                int slotCol = slotIndex % slotsAcross;
                ItemStack stack = slotIndex < items.size() ? items.get(slotIndex) : null;

                StorageSlotComponent slotComponent = new StorageSlotComponent(
                        slotGridX + slotCol * slotSize,
                        slotGridY + slotRow * slotSize,
                        slotSize, slotSize,
                        live ? null : Sprite.SLOT_HIGHLIGHT_BACK.id(),
                        live ? null : Sprite.SLOT_HIGHLIGHT_FRONT.id(),
                        stack, itemTooltips);
                this.slots.add(slotComponent);
                this.addComponent(slotComponent);
            }

            if ((EnhancedStorageConfig.showEmptySlotCount || valueButton != null) && showTitle) {
                this.emptyLabel = new TextComponent(titleRight, titleY, Component.empty(), OverlayStyle.secondaryTextColor());
                emptyLabel.setDrawShadow(OverlayStyle.titleShadow());
                this.addComponent(emptyLabel);
            }
        } else if (mode != Mode.PLACEHOLDER) {
            Component label = Component.literal(clickable ? "Click To Open" : "Not Cached");
            int textX = (width - font.width(label)) / 2;
            int textY = (height - font.lineHeight) / 2;
            TextComponent pageInfo = new TextComponent(textX, textY, label, OverlayStyle.titleColor());
            pageInfo.setDrawShadow(OverlayStyle.titleShadow());
            this.pageInfoLabel = pageInfo;
            this.addComponent(pageInfo);
        }

        if (showTitle) this.addComponent(pageTitle);
    }

    public static int slotGridTop(EnhancedStorageConfig.PageTitleStyle style, int cardBorder, int lineHeight) {
        return switch (style) {
            case NORMAL -> lineHeight + 2 + TITLE_GAP;
            case COMPACT -> COMPACT_TITLE_Y + lineHeight - 1;
            case HIDDEN -> cardBorder;
        };
    }

    private static String truncate(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text;
        String ellipsis = "...";
        int end = text.length();
        while (end > 0 && font.width(text.substring(0, end) + ellipsis) > maxWidth) end--;
        if (end > 0 && text.charAt(end - 1) == '§') end--;
        return text.substring(0, end) + ellipsis;
    }

    private static String emptyText(int empty) {
        return empty == 0 ? FULL_TEXT : empty + " empty";
    }

    private void addSlotGrid(int x, int y, int width, int height) {
        slotGridRects.add(new Rect(x, y, width, height));
    }

    @Override
    public LayoutEntry entry() {
        return new LayoutEntry.Page(key);
    }

    public int slotGridScreenX() {
        return getTotalX() + slotGridX;
    }

    public int slotGridScreenY() {
        return getTotalY() + slotGridY;
    }

    public StorageKey getKey() {
        return key;
    }

    public boolean isCached() {
        return cached;
    }

    public boolean isLive() {
        return live;
    }

    public boolean isPlaceholder() {
        return mode == Mode.PLACEHOLDER;
    }

    @Override
    public boolean drawsLive() {
        return live || titleEditor != null;
    }

    @Override
    public @Nullable Rect hoverArea(int mouseX, int mouseY) {
        int slotIdx = slotIndexAt(mouseX, mouseY);
        if (slotIdx >= 0) return slots.get(slotIdx).hoverBounds();
        if (isOverValueButton(mouseX, mouseY)) return valueButtonBounds();
        return null;
    }

    /**
     * Screen bounds of the $ button, or null when this card has none (or pricing has failed since it was built).
     */
    public @Nullable Rect valueButtonBounds() {
        if (valueButton == null || !SkyblockerCompat.pageValueEnabled()) return null;
        return new Rect(getTotalX() + valueButton.x(), getTotalY() + valueButton.y(),
                valueButton.width(), valueButton.height());
    }

    public boolean isOverValueButton(double screenX, double screenY) {
        if (valueButton == null || !SkyblockerCompat.pageValueEnabled()) return false;
        int bx = getTotalX() + valueButton.x();
        int by = getTotalY() + valueButton.y();
        return screenX >= bx && screenX < bx + valueButton.width()
                && screenY >= by && screenY < by + valueButton.height();
    }

    @Override
    public void requestHoverCursor(GuiGraphicsExtractor graphics) {
        if (button != null)
            graphics.requestCursor(button.isActive() ? CursorTypes.POINTING_HAND : CursorTypes.NOT_ALLOWED);
    }

    public int slotsAcross() {
        return slotsAcross;
    }

    public int slotSize() {
        return slotSize;
    }

    public int slotIndexAt(double x, double y) {
        if (slots.isEmpty()) return -1;
        double dx = x - slotGridScreenX();
        double dy = y - slotGridScreenY();
        if (dx < 0 || dy < 0) return -1;
        int col = (int) (dx / slotSize);
        if (col >= slotsAcross) return -1;
        int row = (int) (dy / slotSize);
        int idx = row * slotsAcross + col;
        return idx < slots.size() ? idx : -1;
    }

    public ItemStack stackAt(double x, double y) {
        int idx = slotIndexAt(x, y);
        return idx >= 0 ? slots.get(idx).getStack() : ItemStack.EMPTY;
    }

    // Apply the slot tint when searching
    public void applySearch(String query) {
        if (live || slots.isEmpty()) return;
        if (query.isBlank()) {
            applySearchNormalized("");
            return;
        }
        applySearchNormalized(ItemSearch.normalizeQuery(query));
    }

    public void applySearchNormalized(String normalized) {
        if (live || slots.isEmpty()) return;

        if (normalized.isEmpty()) {
            for (StorageSlotComponent slot : slots) {
                slot.setSearchState(StorageSlotComponent.SearchState.NONE);
            }
            return;
        }

        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = (i < items.size()) ? items.get(i) : null;
            slots.get(i).setSearchState(ItemSearch.matchesNormalized(stack, normalized)
                    ? StorageSlotComponent.SearchState.MATCH
                    : StorageSlotComponent.SearchState.NO_MATCH);
        }
    }

    private boolean labelInputsTracked;
    private boolean lastEditing;
    private boolean lastValueShown;
    private boolean lastShowEmptyCount;
    private boolean lastLabelTinted;
    private int lastLabelTint;
    private PageCache.@Nullable CachedPage lastLabelPage;

    // Re-read every frame: the live page's cache follows the player's clicks, and renaming hides the label.
    // A shown page value takes the empty count's place.
    private void updateEmptyLabel(boolean tinted, int adaptedTint) {
        if (emptyLabel == null) return;
        boolean editing = titleEditor != null;
        boolean valueShown = !editing && valueButton != null && SkyblockerCompat.pageValueEnabled() && state.isValueShown(key);
        boolean showEmpty = EnhancedStorageConfig.showEmptySlotCount;
        PageCache.CachedPage page = PageCache.getInstance().getOrNull(key);

        if (!valueShown && labelInputsTracked && editing == lastEditing && lastValueShown == false
                && showEmpty == lastShowEmptyCount && page == lastLabelPage
                && tinted == lastLabelTinted && (!tinted || adaptedTint == lastLabelTint)) {
            return;
        }
        labelInputsTracked = true;
        lastEditing = editing;
        lastValueShown = valueShown;
        lastShowEmptyCount = showEmpty;
        lastLabelPage = page;
        lastLabelTinted = tinted;
        lastLabelTint = adaptedTint;

        Component label = editing ? Component.empty() : titleLabel(valueShown, showEmpty, page, tinted, adaptedTint);
        if (label.equals(shownLabel)) return;
        shownLabel = label;

        int right = valueButton != null ? valueButton.x() - EMPTY_LABEL_GAP : getWidth() - titleLocalX;
        int labelX = right - Minecraft.getInstance().font.width(label);
        // A long custom title wins; the navigation panel's tooltip still shows the count, the $ tooltip the value.
        boolean fits = titleLocalX + titleLocalWidth + EMPTY_LABEL_GAP <= labelX;
        emptyLabel.setText(fits ? label : Component.empty());
        emptyLabel.setX(labelX);
    }

    private Component titleLabel(boolean valueShown, boolean showEmpty, PageCache.@Nullable CachedPage page,
                                 boolean tinted, int adaptedTint) {
        if (valueShown) {
            return SkyblockerCompat.shortTextFor(key);
        }
        if (!showEmpty || page == null) return Component.empty();
        String text = emptyText(emptySlots(page));
        MutableComponent label = Component.literal(text);
        if (text.equals(FULL_TEXT)) {
            int fullColor = tinted ? OverlayStyle.tintedCardFullColor(adaptedTint) : OverlayStyle.fullTextColor();
            label = label.withColor(fullColor & 0xFFFFFF);
        }
        return label;
    }

    private void updateTextStyle(boolean tinted, int adaptedTint) {
        if (textStyleTracked && tinted == lastWasTinted && (!tinted || adaptedTint == lastAdaptedTint)) return;
        textStyleTracked = true;
        lastWasTinted = tinted;
        lastAdaptedTint = adaptedTint;

        int titleColor = tinted ? OverlayStyle.tintedCardTitleColor(adaptedTint) : OverlayStyle.titleColor();
        int secondaryColor = tinted ? OverlayStyle.tintedCardSecondaryColor(adaptedTint) : OverlayStyle.secondaryTextColor();
        boolean shadow = tinted ? OverlayStyle.tintedCardTextShadow(adaptedTint) : OverlayStyle.titleShadow();

        pageTitle.setColor(titleColor);
        pageTitle.setDrawShadow(shadow);
        if (emptyLabel != null) {
            emptyLabel.setColor(secondaryColor);
            emptyLabel.setDrawShadow(shadow);
        }
        if (pageInfoLabel != null) {
            pageInfoLabel.setColor(titleColor);
            pageInfoLabel.setDrawShadow(shadow);
        }
    }

    // A page snapshot never changes (a capture stores a new one), so count each snapshot's empty slots once.
    private int emptySlots(PageCache.CachedPage page) {
        if (page != countedPage) {
            countedPage = page;
            countedEmpty = page.emptySlots();
        }
        return countedEmpty;
    }

    // Makes the whole title area clickable, not just the text to make short titles easier to click.
    public Rect titleRowBounds() {
        return new Rect(getTotalX(), getTotalY() + titleLocalY, getWidth(), titleLocalHeight);
    }

    public boolean isOverTitleRow(double screenX, double screenY) {
        return titleRowBounds().contains(screenX, screenY);
    }

    /**
     * Replaces the title with a borderless text box in the same spot. The box text is the live title,
     * so the static title is blanked.
     */
    public EditBoxWidget beginTitleEdit(Font font) {
        EditBoxWidget box = NameEditBox.create(font, titleLocalX, titleLocalY, getWidth() - titleLocalX * 2,
                "Page name", key.displayName(), PageNames.getInstance().get(key).orElse(""));

        pageTitle.setText(Component.empty());
        this.titleEditor = box;
        this.addWidget(box);
        return box;
    }

    // Controls the rendering order
    @Override
    public void extractRenderStateBase(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick, int parentWidth, int parentHeight) {
        // Make sure the title editor is positioned correctly as the card moves when the viewport scrolls.
        if (titleEditor != null) {
            titleEditor.uilib$updateParentPosition(getTotalX(), getTotalY());
        }
        int effectiveColor = mode == Mode.PLACEHOLDER
                ? PageColors.NO_COLOR
                : PageColors.getInstance().effectiveColorOrNone(key);
        resolvedColor = effectiveColor;
        boolean tinted = effectiveColor != PageColors.NO_COLOR;
        int adaptedTint = tinted ? OverlayStyle.pageCardTint(effectiveColor, mode == Mode.CENTERED) : 0;

        updateTextStyle(tinted, adaptedTint);
        updateEmptyLabel(tinted, adaptedTint);
        // Own stratum per card, so vanilla's layering search for each slot, item and label only covers this card.
        guiGraphics.nextStratum();

        // Live card background (non-live cards draw theirs through PageCardButtonWidget below).
        if (live && mode != Mode.PLACEHOLDER) {
            if (tinted) {
                Identifier bg = mode == Mode.CENTERED
                        ? Sprite.PAGE_CARD_OPEN_TINTABLE.id()
                        : Sprite.PAGE_CARD_TINTABLE.id();
                guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, bg,
                        getTotalX(), getTotalY(), getWidth(), getHeight(), adaptedTint);
                if (mode != Mode.CENTERED) {
                    guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, Sprite.PAGE_CARD_ACTIVE_BORDER.id(),
                            getTotalX(), getTotalY(), getWidth(), getHeight());
                }
            } else {
                Identifier sprite = mode == Mode.CENTERED ? Sprite.PAGE_CARD_OPEN.id() : Sprite.PAGE_CARD_ACTIVE.id();
                guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite,
                        getTotalX(), getTotalY(), getWidth(), getHeight());
            }
        }

        // Render the background/button widget first
        for (IWidget widget : getWidgets()) {
            //~ if >=26.4 'guiGraphics, mouseX, mouseY, partialTick)' -> 'guiGraphics)'
            widget.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        }

        // Slot grid (drawn after the card background and before slot items/labels)
        if (!slotGridRects.isEmpty()) {
            boolean tintSlots = tinted && EnhancedStorageConfig.pageColorStyle == EnhancedStorageConfig.PageColorStyle.FRAME_AND_SLOTS;
            boolean normalSlots = slotSize == StorageOverlayLayout.SLOT_SIZE;
            Identifier slotSprite;
            if (tintSlots) {
                slotSprite = (normalSlots ? Sprite.STORAGE_SLOT_TINTABLE : Sprite.STORAGE_SLOT_SMALL_TINTABLE).id();
            } else {
                Sprite base = normalSlots ? Sprite.STORAGE_SLOT : Sprite.STORAGE_SLOT_SMALL;
                slotSprite = mode == Mode.CENTERED ? base.opaqueId() : base.id();
            }
            for (Rect rect : slotGridRects) {
                int sx = getTotalX() + rect.x();
                int sy = getTotalY() + rect.y();
                if (tintSlots) {
                    guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, slotSprite,
                            sx, sy, rect.width(), rect.height(), adaptedTint);
                } else {
                    guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, slotSprite,
                            sx, sy, rect.width(), rect.height());
                }
            }
        }

        // Then the slots and their items
        for (IComponent component : getComponents()) {
            component.extractRenderStateBase(guiGraphics, mouseX, mouseY, partialTick, getWidth(), getHeight());
        }

        if (valueButton != null && titleEditor == null && SkyblockerCompat.pageValueEnabled()) {
            int vx = getTotalX() + valueButton.x();
            int vy = getTotalY() + valueButton.y();
            boolean hovered = mouseX >= vx && mouseX < vx + valueButton.width()
                    && mouseY >= vy && mouseY < vy + valueButton.height();
            boolean activeValue = hovered || state.isValueShown(key);
            int color = tinted
                    ? (activeValue ? OverlayStyle.tintedCardTitleColor(adaptedTint) : OverlayStyle.tintedCardSecondaryColor(adaptedTint))
                    : (activeValue ? OverlayStyle.titleColor() : OverlayStyle.secondaryTextColor());
            boolean shadow = tinted ? OverlayStyle.tintedCardTextShadow(adaptedTint) : OverlayStyle.titleShadow();
            guiGraphics.text(Minecraft.getInstance().font, VALUE_BUTTON_TEXT, vx, vy, color, shadow);
        }
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick, int parentWidth, int parentHeight) {
    }

    public enum Mode {
        NORMAL, CENTERED, PLACEHOLDER
    }
}