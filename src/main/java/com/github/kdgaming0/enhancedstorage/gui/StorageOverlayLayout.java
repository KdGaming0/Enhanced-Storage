package com.github.kdgaming0.enhancedstorage.gui;

import com.daqem.uilib.api.component.IComponent;
import com.daqem.uilib.api.screen.IScreen;
import com.daqem.uilib.gui.component.AbstractComponent;
import com.daqem.uilib.gui.component.EmptyComponent;
import com.daqem.uilib.gui.component.sprite.SpriteComponent;
import com.daqem.uilib.gui.component.text.TextComponent;
import com.daqem.uilib.gui.component.text.TruncatedTextComponent;
import com.github.kdgaming0.enhancedstorage.compat.ModWidgetSpace;
import com.github.kdgaming0.enhancedstorage.compat.SkyblockerCompat;
import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.config.LayoutSpacing;
import com.github.kdgaming0.enhancedstorage.gui.OverlayStyle.Sprite;
import com.github.kdgaming0.enhancedstorage.gui.component.common.CachedPanelComponent;
import com.github.kdgaming0.enhancedstorage.gui.component.common.PaintLayerComponent;
import com.github.kdgaming0.enhancedstorage.gui.component.common.SearchBoxWidget;
import com.github.kdgaming0.enhancedstorage.gui.component.common.ToolbarButtonComponent;
import com.github.kdgaming0.enhancedstorage.gui.component.navigation.NavigationRowComponent;
import com.github.kdgaming0.enhancedstorage.gui.component.navigation.NavigationTitleComponent;
import com.github.kdgaming0.enhancedstorage.gui.component.page.*;
import com.github.kdgaming0.enhancedstorage.gui.component.section.SectionEndComponent;
import com.github.kdgaming0.enhancedstorage.gui.component.section.SectionHeaderComponent;
import com.github.kdgaming0.enhancedstorage.gui.highlight.CopyHighlight;
import com.github.kdgaming0.enhancedstorage.gui.layout.*;
import com.github.kdgaming0.enhancedstorage.storage.capture.MenuLayout;
import com.github.kdgaming0.enhancedstorage.storage.data.*;
import com.github.kdgaming0.enhancedstorage.storage.profile.ProfileSession;
import com.github.kdgaming0.enhancedstorage.util.ItemModels;
import com.github.kdgaming0.enhancedstorage.util.ItemSearch;
import com.github.kdgaming0.enhancedstorage.util.TextUtils;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.stream.Stream;

import static com.github.kdgaming0.enhancedstorage.gui.component.common.ToolbarButtonComponent.hint;
import static com.github.kdgaming0.enhancedstorage.gui.component.common.ToolbarButtonComponent.title;


public class StorageOverlayLayout {

    public static final int SLOT_SIZE = 18;
    public static final int CARD_BORDER = 3;
    public static final int SCROLLBAR_WIDTH = 6;
    public static final int SCROLLBAR_GAP = 4;
    public static final int UNCACHED_CARD_HEIGHT = 50;
    private static final int CARD_BOTTOM = CARD_BORDER + 1;
    private static final int INVENTORY_WIDTH = 176;
    private static final int INVENTORY_HEIGHT = 96;
    private static final int OVERVIEW_WIDTH = 176;
    private static final int OVERVIEW_HEIGHT = 85;
    private static final int[] DIGIT_KEYS = {InputConstants.KEY_1, InputConstants.KEY_2, InputConstants.KEY_3,
            InputConstants.KEY_4, InputConstants.KEY_5, InputConstants.KEY_6, InputConstants.KEY_7, InputConstants.KEY_8,
            InputConstants.KEY_9};
    private static final int PANEL_TOP = 3;
    private static final long WARMUP_BUDGET_MS = 3;
    private static final List<Hint> EDIT_MODE_HINTS = List.of(
            new Hint("Click title", "Rename"),
            new Hint("Drag page", "Move it"),
            new Hint("Drag grip", "Move section"),
            new Hint("Right-click", "More options"),
            new Hint("Hover gap", "Add section"),
            new Hint("Drop on edge", "Stack pages"),
            new Hint("Ctrl+Z / Ctrl+Y", "Undo / Redo"));
    private static final int NOTICE_BUTTON_HEIGHT = 18;
    private static final int NOTICE_BUTTON_GAP = 4;
    private static final int SECTION_LINE_REACH = 3;
    private static final int SECTION_INSET = 4;
    private static final int NAV_INSET = 2;
    private static final int NAV_GROUP_GAP = 4;
    private static final int NAV_MIN_WIDTH = 70;
    private static final int NAV_MAX_WIDTH = 120;
    private static final int NAV_MIN_HEIGHT = 75;
    private static final int BUTTON_SIZE = 24;
    private static final int BUTTON_GAP = 2;
    private static final int BAR_HEIGHT = 18;
    private static final int BAR_BUTTON_HEIGHT = 12;
    private static final int CENTERED_SLOTS_ACROSS = 9;
    private static final int CENTERED_CARD_BORDER = 7;
    private static final int CENTERED_DIM = 0x60000000;
    private static final int CORNER_MARGIN = 4;
    private static final int SEARCH_BOX_WIDTH = 100;
    private static final int SEARCH_BOX_HEIGHT = 12;
    private static final int SEARCH_BOX_X = 70;
    private static final String BAR_TITLE = "Storage";
    private final boolean editMode;
    private final boolean editRiftContext;
    private @Nullable PageLayerInputs cachedPageLayerInputs;
    private final List<GridCellComponent> cells = new ArrayList<>();
    private final List<GridCellComponent> visibleCells = new ArrayList<>();
    private final List<PageCardComponent> visibleCards = new ArrayList<>();
    private final List<SectionFrame> sectionFrames = new ArrayList<>();
    private final List<PlacedRow> rows = new ArrayList<>();
    private final Map<StorageKey, Boolean> pageMatchCache = new HashMap<>();
    private final Set<GridCellComponent> searchMisses = new HashSet<>();
    private int nextStackTag;
    private ItemStack copyFilterTarget = ItemStack.EMPTY;
    private String pageMatchQuery = "";
    private int contentInset;
    private int builtModWidgetMargin;
    private boolean quickNavBottomTabSelected;
    // Screen width kept free at each edge for another mod's side panel (SkyOcean's craft helper). The overlay is laid
    // out in the area [areaLeft, areaLeft + areaWidth): normally the whole screen, shifted just clear of a reserved
    // side, or the screen minus the reserved sides when shifting isn't enough.
    private int reservedLeft;
    private int reservedRight;
    private int areaLeft;
    private int areaWidth;
    private int frameWidth;
    private int liveRowTop = -1;
    private int liveRowBottom = -1;
    // Row-flow inputs captured by build() so applySearch() can re-pack rows without re-running build().
    private Font font;
    private int maxSlotsAcross;
    private @Nullable StorageKey liveKey;
    // The live page is still opening: show its saved copy, as there are no real slots for it yet.
    private boolean openFromCache;
    private int liveRows;
    private int cardWidth;
    private int rowContentWidth;
    private boolean riftContext;
    private int pageOverviewParentX;
    private int pageOverviewParentY;
    private int mainBackgroundX;
    private int mainBackgroundY;
    private int mainBackgroundWidth;
    private int mainBackgroundHeight;
    private PageCardComponent openCard;
    // The panel in the inventory's spot; null when the spot is empty (Hide with the search bar at the top).
    private @Nullable SpriteComponent inventoryPanel;
    private SpriteComponent overviewPanel;
    private PageViewport pageOverview;
    private SearchBoxWidget searchBox;
    private StorageOverlayState state;
    private OverlayActions actions;
    private @Nullable Deque<ItemStack> warmupQueue;
    private @Nullable SectionHeaderComponent draggedSection;
    private int navigationWidth;
    private EnhancedStorageConfig.InventoryPosition inventoryPosition = EnhancedStorageConfig.InventoryPosition.BOTTOM;
    private boolean navigationStacked;
    private int columnX;
    private int panelTop;
    private int navigationParentX;
    private int navigationParentY;
    private @Nullable PageViewport navigationList;
    private @Nullable NavigationTitleComponent navigationTitle;
    private @Nullable Rect navigationBounds;
    private boolean searchDirty;
    private @Nullable Rect toolkitButtonBounds;
    private @Nullable Rect settingsButtonBounds;
    private @Nullable Rect themeButtonBounds;
    private @Nullable Rect editButtonBounds;
    private @Nullable Rect resetButtonBounds;
    private @Nullable Rect shareButtonBounds;
    private @Nullable EditNotice editNotice;
    private @Nullable Rect noticeUndoBounds;
    private @Nullable Rect noticeDismissBounds;
    private @Nullable Rect inventoryBounds;
    private @Nullable Rect overviewBounds;
    private SpotKind spotKind = SpotKind.INVENTORY;
    private int searchBoxY;
    private @Nullable SpriteComponent playerInventoryPanel;
    private int playerInventoryContentTop;
    private boolean centerOpenPage;
    private @Nullable PageCardComponent centeredCard;
    private @Nullable Rect centeredBounds;
    private final HoverBlock coveredHoverBlock = (x, y) -> Rect.contains(centeredBounds, x, y) || isOverFloating(x, y);
    private boolean cornerSearch;
    private @Nullable Rect cornerBarBounds;
    private final List<ToolbarButtonComponent> floatingButtons = new ArrayList<>();
    private final List<Rect> floatingButtonBounds = new ArrayList<>();
    private int screenWidth;
    private int screenHeight;
    private boolean hintsHidden;
    private @Nullable Rect hintsCloseBounds;
    private @Nullable Rect hintsShowBounds;
    private boolean topBar;
    private @Nullable Rect topBarBounds;
    private EnhancedStorageConfig.ButtonPosition buttonPlacement = EnhancedStorageConfig.ButtonPosition.BESIDE_SEARCH_BAR;
    private @Nullable Rect buttonColumnBounds;
    private @Nullable Rect topBarButtonsBounds;
    private int spotX;
    private @Nullable SpriteComponent searchBarPanel;

    public StorageOverlayLayout() {
        this(false, false);
    }

    private StorageOverlayLayout(boolean editMode, boolean editRiftContext) {
        this.editMode = editMode;
        this.editRiftContext = editRiftContext;
    }

    /**
     * Edit mode has no live page to infer the context from, so it is given explicitly.
     */
    public static StorageOverlayLayout forEditMode(boolean rift) {
        return new StorageOverlayLayout(true, rift);
    }

    public static int pageWidth() {
        return EnhancedStorageConfig.pageWidth;
    }

    public static int pageWidth(StorageKey key) {
        return PageWidths.getInstance().get(key)
                .map(width -> Math.clamp(width, PageWidths.MIN_WIDTH, PageWidths.MAX_WIDTH))
                .orElse(pageWidth());
    }

    private static int computeTopMargin() {
        // Skyblocker's Quick Nav tabs sit just above the overlay.
        return ModWidgetSpace.topMargin(LayoutSpacing.topMargin());
    }

    private static List<StorageKey> applyCustomOrder(List<StorageKey> defaultOrder) {
        PageOrder order = PageOrder.getInstance();

        // Split into customs (with a requested position) and the rest (default flow).
        record Custom(StorageKey key, int pos, int defaultIndex) {
        }
        List<Custom> customs = new ArrayList<>();
        List<StorageKey> defaults = new ArrayList<>();

        for (int i = 0; i < defaultOrder.size(); i++) {
            StorageKey key = defaultOrder.get(i);
            Optional<Integer> pos = order.get(key);
            if (pos.isPresent()) customs.add(new Custom(key, pos.get(), i));
            else defaults.add(key);
        }

        // Place lower requested positions first; ties keep default flow order.
        customs.sort(Comparator.comparingInt(Custom::pos).thenComparingInt(Custom::defaultIndex));

        // Build the final list by walking target slots, inserting customs where they ask
        // and filling every other slot from the default-flow queue.
        List<StorageKey> result = new ArrayList<>();
        Deque<StorageKey> defaultQueue = new ArrayDeque<>(defaults);
        int nextCustom = 0;

        for (int slot = 1; !defaultQueue.isEmpty() || nextCustom < customs.size(); slot++) {
            // Any custom whose requested slot is this one (or earlier, if clamped low) goes here.
            if (nextCustom < customs.size() && customs.get(nextCustom).pos() <= slot) {
                result.add(customs.get(nextCustom).key());
                nextCustom++;
            } else if (!defaultQueue.isEmpty()) {
                result.add(defaultQueue.poll());
            } else {
                // Only customs left with positions beyond the current slot (e.g. "30"): append them.
                result.add(customs.get(nextCustom).key());
                nextCustom++;
            }
        }

        return result;
    }

    private static ItemStack buildToolkitIcon() {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.ITEM_MODEL,
                Identifier.fromNamespaceAndPath("hypixel_skyblock",
                        "item/island_relevant/foraging_2/hunting_toolkit"));
        stack.set(DataComponents.CUSTOM_NAME,
                Component.literal("Toolkits").withStyle(s -> s.withItalic(false)));
        return stack;
    }

    private static int widestRow(List<RowFlow.Box> boxes, int limit) {
        int widest = 0;
        int start = 0;
        while (start < boxes.size()) {
            RowFlow.Row row = RowFlow.pack(boxes, start, boxes.size(), limit,
                    LayoutSpacing.cardSpacing(), UNCACHED_CARD_HEIGHT);
            widest = Math.max(widest, row.width());
            start = row.end();
        }
        return widest;
    }

    private static boolean anySectionOpen(List<LayoutEntry> entries) {
        return entries.stream().anyMatch(entry -> entry instanceof LayoutEntry.Section section && !section.collapsed());
    }

    private static List<LayoutEntry> closeSections(List<LayoutEntry> entries) {
        List<LayoutEntry> result = new ArrayList<>();
        boolean inSection = false;
        for (LayoutEntry entry : entries) {
            switch (entry) {
                case LayoutEntry.Section section -> {
                    if (inSection) result.add(new LayoutEntry.SectionEnd());
                    result.add(section);
                    inSection = true;
                }
                case LayoutEntry.SectionEnd end -> {
                    if (inSection) result.add(end);
                    inSection = false;
                }
                default -> result.add(entry);
            }
        }
        if (inSection) result.add(new LayoutEntry.SectionEnd());
        return result;
    }

    static int stackStart(List<GridCellComponent> order, int i) {
        int tag = order.get(i).stackTag();
        if (tag == GridCellComponent.NO_STACK) return i;
        while (i > 0 && order.get(i - 1).stackTag() == tag) i--;
        return i;
    }

    static int stackEnd(List<GridCellComponent> order, int i) {
        int tag = order.get(i).stackTag();
        i++;
        if (tag == GridCellComponent.NO_STACK) return i;
        while (i < order.size() && order.get(i).stackTag() == tag) i++;
        return i;
    }

    private static List<LayoutEntry> entriesOf(List<GridCellComponent> list) {
        List<LayoutEntry> result = new ArrayList<>();
        int i = 0;
        while (i < list.size()) {
            GridCellComponent cell = list.get(i);
            int end = stackEnd(list, i);
            if (cell instanceof PageCardComponent && end - i > 1) {
                List<StorageKey> keys = new ArrayList<>();
                for (int j = i; j < end; j++) {
                    if (list.get(j) instanceof PageCardComponent card) keys.add(card.getKey());
                }
                result.add(LayoutOps.stackOf(keys));
            } else {
                result.add(cell.entry());
            }
            i = end;
        }
        return result;
    }

    private static boolean canSplitBefore(PlacedRow row, @Nullable PlacedRow above, boolean nextToSectionsOnly) {
        if (row.first() instanceof SectionHeaderComponent) return true;
        if (row.section() != null) return false;
        return above == null || above.section() != null || !nextToSectionsOnly;
    }

    private static List<StorageKey> pageKeys(List<LayoutEntry> entries) {
        List<StorageKey> keys = new ArrayList<>();
        for (LayoutEntry entry : entries) keys.addAll(LayoutOps.keysOf(entry));
        return keys;
    }

    private static int freeSlots(StorageKey key) {
        return PageCache.getInstance().get(key).map(PageCache.CachedPage::emptySlots).orElse(0);
    }

    private Rect placeButton(IScreen screen, ToolbarButtonComponent button, int x, int y, int size,
                             int screenWidth, int screenHeight) {
        button.updateParentPosition(0, 0, screenWidth, screenHeight);
        Rect bounds = new Rect(x, y, size, size);
        if (buttonSpot() == ButtonSpot.CORNER) {
            // Drawn over everything with the corner search box, so nothing covers it.
            floatingButtons.add(button);
            floatingButtonBounds.add(bounds);
        } else {
            button.setHoverBlock(coveredHoverBlock);
            screen.addComponent(button);
        }
        return bounds;
    }

    /**
     * Headers and the end marker sit alone on their row, so they also end the row before them.
     */
    private static int nextBoundary(List<List<GridCellComponent>> groups, int from) {
        int i = from;
        while (i < groups.size() && !isBoundary(groups.get(i).getFirst())) i++;
        return i;
    }

    private static boolean endsSectionAt(List<List<GridCellComponent>> groups, int index) {
        while (index < groups.size() && isFillSpacer(groups.get(index).getFirst())) index++;
        return index == groups.size() || isBoundary(groups.get(index).getFirst());
    }

    private static boolean isFillSpacer(GridCellComponent cell) {
        return cell instanceof SpacerCardComponent spacer && spacer.isFill();
    }

    /**
     * Splits cells into flow items: the cards of one stack become one group.
     */
    private static List<List<GridCellComponent>> groupStacks(List<GridCellComponent> cells) {
        List<List<GridCellComponent>> groups = new ArrayList<>();
        int i = 0;
        while (i < cells.size()) {
            int end = stackEnd(cells, i);
            groups.add(new ArrayList<>(cells.subList(i, end)));
            i = end;
        }
        return groups;
    }

    private static RowFlow.Box boxOf(List<GridCellComponent> group, int spacing) {
        GridCellComponent first = group.getFirst();
        if (!(first instanceof PageCardComponent)) {
            return new RowFlow.Box(first.getWidth(), 0, isFillSpacer(first));
        }
        if (group.size() == 1) {
            return new RowFlow.Box(first.getWidth(), first.getHeight());
        }
        List<RowFlow.Box> parts = new ArrayList<>(group.size());
        for (int i = 0; i < group.size(); i++) {
            GridCellComponent cell = group.get(i);
            parts.add(new RowFlow.Box(cell.getWidth(), cell.getHeight()));
        }
        return RowFlow.Box.column(parts, spacing);
    }

    static boolean isBoundary(GridCellComponent cell) {
        return cell instanceof SectionHeaderComponent || cell instanceof SectionEndComponent;
    }

    /**
     * The header of the section holding the cell at {@code index}, or null if it isn't in one.
     */
    static @Nullable SectionHeaderComponent sectionOf(List<GridCellComponent> order, int index) {
        for (int i = index - 1; i >= 0; i--) {
            if (order.get(i) instanceof SectionEndComponent) return null;
            if (order.get(i) instanceof SectionHeaderComponent header) return header;
        }
        return null;
    }

    // While searching, a header with no matching pages under it is only noise.
    private static void hideEmptySections(List<GridCellComponent> list) {
        boolean pageBelow = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            GridCellComponent cell = list.get(i);
            if (cell instanceof SectionHeaderComponent) {
                if (!pageBelow) list.remove(i);
                pageBelow = false;
            } else pageBelow = !(cell instanceof SectionEndComponent);
        }
    }

    private static boolean nameMatchesNormalized(String name, String normalizedQuery) {
        return EnhancedStorageConfig.searchPageAndSectionNames
                && TextUtils.stripString(TextUtils.colorCodes(name)).contains(normalizedQuery);
    }

    private static boolean customNameMatchesNormalized(StorageKey key, String normalizedQuery) {
        return EnhancedStorageConfig.searchPageAndSectionNames
                && PageNames.getInstance().get(key).map(name -> nameMatchesNormalized(name, normalizedQuery)).orElse(false);
    }

    private static int digitKey(int key) {
        for (int i = 0; i < DIGIT_KEYS.length; i++) {
            if (DIGIT_KEYS[i] == key) return i + 1;
        }
        return 0;
    }

    // The arrow key this key navigates as (WASD only when enabled), or -1.
    private static int navigationArrow(int key) {
        return switch (key) {
            case InputConstants.KEY_UP, InputConstants.KEY_DOWN, InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT ->
                    key;
            case InputConstants.KEY_W -> EnhancedStorageConfig.wasdPageNavigation ? InputConstants.KEY_UP : -1;
            case InputConstants.KEY_A -> EnhancedStorageConfig.wasdPageNavigation ? InputConstants.KEY_LEFT : -1;
            case InputConstants.KEY_S -> EnhancedStorageConfig.wasdPageNavigation ? InputConstants.KEY_DOWN : -1;
            case InputConstants.KEY_D -> EnhancedStorageConfig.wasdPageNavigation ? InputConstants.KEY_RIGHT : -1;
            default -> -1;
        };
    }

    private static String emptySlotsDescription(StorageKey key) {
        return PageCache.getInstance().get(key).map(page -> {
            int empty = page.emptySlots();
            return empty == 0 ? "Full: no empty slots" : empty == 1 ? "1 empty slot" : empty + " empty slots";
        }).orElse("Not cached yet: open it once to see it here");
    }

    private static boolean navigationSharesSide(EnhancedStorageConfig.InventoryPosition position) {
        return switch (EnhancedStorageConfig.navigationPanel) {
            case LEFT -> position == EnhancedStorageConfig.InventoryPosition.LEFT;
            case RIGHT -> position == EnhancedStorageConfig.InventoryPosition.RIGHT;
            case DISABLED -> false;
        };
    }

    private static void addCard(List<GridCellComponent> into, Map<StorageKey, GridCellComponent> pages,
                                StorageKey key, int tag) {
        GridCellComponent card = pages.get(key);
        if (card == null) return;
        card.setStackTag(tag);
        into.add(card);
    }

    private static ItemStack pageItemAt(PageCardComponent card, double x, double y) {
        return PageCache.getInstance().itemAt(card.getKey(), card.slotIndexAt(x, y));
    }

    private int computeMainBackgroundHeight(int height, boolean inventoryBelow) {
        return height - computeTopMargin() - topStripHeight() - computeBottomMargin(inventoryBelow);
    }

    // Returns true if the bottom margin for the mod widget space has changed since the last build, which may require a rebuild of the overlay.
    public boolean modWidgetSpaceChanged() {
        return ModWidgetSpace.bottomMargin(LayoutSpacing.bottomMargin(), quickNavBottomTabSelected) != builtModWidgetMargin;
    }

    public void setQuickNavBottomTabSelected(boolean selected) {
        this.quickNavBottomTabSelected = selected;
    }

    /**
     * Screen width to keep free at the left and right edge on the next build, for another mod's side panel.
     */
    public void setReservedSides(int left, int right) {
        this.reservedLeft = Math.max(0, left);
        this.reservedRight = Math.max(0, right);
    }

    private int computeBottomMargin(boolean inventoryBelow) {
        // Reserve room for the inventory panel when it sits directly below the page overview,
        // plus room below it for Quick Nav tabs and RRV's search bar.
        return ModWidgetSpace.bottomMargin(LayoutSpacing.bottomMargin(), quickNavBottomTabSelected)
                + (inventoryBelow ? bottomStripHeight() : 0);
    }

    // Height of the panels below the page grid: the inventory's spot, or the Storage Overview if that is taller.
    private int bottomStripHeight() {
        int spot = switch (spotKind) {
            case BAR -> BAR_HEIGHT;
            case NONE -> 0;
            case INVENTORY, HINTS -> INVENTORY_HEIGHT;
        };
        // The buttons beside the panel in the spot can be taller than it.
        if (buttonSpot() == ButtonSpot.STRIP) spot = Math.max(spot, BUTTON_SIZE + 2);
        return showOverview() ? Math.max(spot, OVERVIEW_HEIGHT) : spot;
    }

    // Height of the strip above the page grid: the top search bar, or the buttons beside it if they are taller.
    private int topStripHeight() {
        if (!topBar) return 0;
        return buttonSpot() == ButtonSpot.TOP_BAR ? Math.max(BAR_HEIGHT, BUTTON_SIZE + 2) : BAR_HEIGHT;
    }

    /**
     * The button column the player chose, or Beside Search Bar when they didn't, when there are no buttons, or when the
     * column is taller than the page grid.
     */
    private EnhancedStorageConfig.ButtonPosition wantedButtonPlacement(int height) {
        EnhancedStorageConfig.ButtonPosition wanted = EnhancedStorageConfig.buttonPosition;
        EnhancedStorageConfig.ButtonPosition beside = EnhancedStorageConfig.ButtonPosition.BESIDE_SEARCH_BAR;
        if (EnhancedStorageConfig.inventoryPosition != EnhancedStorageConfig.InventoryPosition.HIDDEN || wanted == beside) {
            return beside;
        }
        int count = visibleButtons().size();
        if (count == 0) return beside;
        // The strips above and below the grid depend on the placement, so measure the grid as if it were a column.
        this.buttonPlacement = wanted;
        return buttonColumnHeight(count) <= computeMainBackgroundHeight(height, true) ? wanted : beside;
    }

    private static int buttonColumnHeight(int count) {
        return count * BUTTON_SIZE + (count - 1) * BUTTON_GAP;
    }

    private static int buttonColumnWidth() {
        return LayoutSpacing.panelGap() + BUTTON_SIZE;
    }

    private int buttonColumnX() {
        boolean left = buttonPlacement == EnhancedStorageConfig.ButtonPosition.LEFT_COLUMN;
        boolean navLeft = EnhancedStorageConfig.navigationPanel == EnhancedStorageConfig.NavigationPanelSide.LEFT;
        boolean navHere = navigationWidth > 0 && navLeft == left;
        if (left) return (navHere ? navigationX() : mainBackgroundX) - LayoutSpacing.panelGap() - BUTTON_SIZE;
        return (navHere ? navigationX() + navigationWidth : mainBackgroundX + mainBackgroundWidth) + LayoutSpacing.panelGap();
    }

    private int topBarButtonsRight() {
        if (!topBar || buttonSpot() != ButtonSpot.TOP_BAR) return Integer.MIN_VALUE;
        int count = visibleButtons().size();
        if (count == 0) return Integer.MIN_VALUE;
        // As placed by buildTopBar and buildButtons.
        int barRight = mainBackgroundX + (mainBackgroundWidth - INVENTORY_WIDTH) / 2 + INVENTORY_WIDTH;
        return barRight + 2 + count * (BUTTON_SIZE + BUTTON_GAP) - BUTTON_GAP;
    }

    private boolean buttonColumn() {
        return buttonPlacement != EnhancedStorageConfig.ButtonPosition.BESIDE_SEARCH_BAR;
    }

    // Height of the inventory's spot when it sits in the side column.
    private int sideSpotHeight() {
        return switch (spotKind) {
            case BAR -> BAR_HEIGHT;
            case NONE -> 0;
            case INVENTORY, HINTS -> INVENTORY_HEIGHT + PANEL_TOP;
        };
    }

    private ButtonSpot buttonSpot() {
        if (buttonColumn()) return ButtonSpot.COLUMN;
        if (EnhancedStorageConfig.inventoryPosition != EnhancedStorageConfig.InventoryPosition.HIDDEN)
            return ButtonSpot.STRIP;
        if (topBar) return ButtonSpot.TOP_BAR;
        return cornerSearch ? ButtonSpot.CORNER : ButtonSpot.STRIP;
    }

    private static boolean isCorner(EnhancedStorageConfig.SearchBarPosition position) {
        return switch (position) {
            case TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT -> true;
            case BOTTOM, TOP -> false;
        };
    }

    private static boolean isLeftCorner() {
        return EnhancedStorageConfig.searchBarPosition == EnhancedStorageConfig.SearchBarPosition.TOP_LEFT
                || EnhancedStorageConfig.searchBarPosition == EnhancedStorageConfig.SearchBarPosition.BOTTOM_LEFT;
    }

    private static boolean isTopCorner() {
        return EnhancedStorageConfig.searchBarPosition == EnhancedStorageConfig.SearchBarPosition.TOP_LEFT
                || EnhancedStorageConfig.searchBarPosition == EnhancedStorageConfig.SearchBarPosition.TOP_RIGHT;
    }

    private Rect cornerBarRect(int barWidth) {
        int x = isLeftCorner() ? reservedLeft + CORNER_MARGIN : screenWidth - reservedRight - CORNER_MARGIN - barWidth;
        int y = isTopCorner() ? CORNER_MARGIN : screenHeight - CORNER_MARGIN - BAR_HEIGHT;
        return new Rect(x, y, barWidth, BAR_HEIGHT);
    }

    // The corner bar while typing: a third of the free screen width, never less than its normal size.
    private int expandedBarWidth() {
        return Math.max(INVENTORY_WIDTH, (screenWidth - reservedLeft - reservedRight - CORNER_MARGIN * 2) / 3);
    }

    private void fitCornerBox() {
        SearchBoxWidget box = searchBox;
        if (box == null || !box.isFloating()) return;
        int barWidth = box.isFocused() ? expandedBarWidth() : INVENTORY_WIDTH;
        int boxWidth = barWidth - (INVENTORY_WIDTH - SEARCH_BOX_WIDTH);
        if (box.getWidth() != boxWidth) box.setWidth(boxWidth);
        Rect bar = cornerBarRect(barWidth);
        box.uilib$updateParentPosition(bar.x(), bar.y() + (BAR_HEIGHT - SEARCH_BOX_HEIGHT) / 2 - 1);
        this.cornerBarBounds = bar;
    }

    public boolean isOverFloating(double x, double y) {
        if (Rect.contains(cornerBarBounds, x, y)) return true;
        for (Rect bounds : floatingButtonBounds) {
            if (bounds.contains(x, y)) return true;
        }
        return false;
    }

    public boolean hasFloating() {
        return (searchBox != null && searchBox.isFloating()) || !floatingButtons.isEmpty();
    }

    /**
     * Draws the corner search box and its buttons. Call it in a stratum of its own after everything they must cover:
     * the slots on the storage screen, the pages on the screen without a menu.
     */
    public void extractFloating(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        SearchBoxWidget box = searchBox;
        if (box != null && box.isFloating()) {
            fitCornerBox();
            Rect bar = Objects.requireNonNull(cornerBarBounds);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Sprite.PAGE_CARD_IDLE.id(),
                    bar.x(), bar.y(), bar.width(), bar.height());
            graphics.text(font, BAR_TITLE, bar.x() + 7, bar.y() + (BAR_HEIGHT - font.lineHeight) / 2 + 1,
                    OverlayStyle.titleColor(), OverlayStyle.titleShadow());
            box.drawFloating(graphics, mouseX, mouseY, partialTick);
        }
        for (ToolbarButtonComponent button : floatingButtons) {
            button.extractRenderStateBase(graphics, mouseX, mouseY, partialTick, screenWidth, screenHeight);
        }
    }

    private void addPanelTitle(SpriteComponent panel, String text, int color) {
        addPanelText(panel, 7, 3, text, color);
    }

    private void addPanelText(SpriteComponent panel, int x, int y, String text, int color) {
        TextComponent component = new TextComponent(x, y + panelTop, Component.literal(text), color);
        component.updateParentPosition(panel.getTotalX(), panel.getTotalY(), panel.getWidth(), panel.getHeight());
        component.setDrawShadow(OverlayStyle.titleShadow());
        panel.addComponent(component);
    }

    private int slotCount(StorageKey key) {
        if (key.equals(liveKey)) return liveRows * MenuLayout.SLOTS_PER_ROW - MenuLayout.HEADER_SLOTS;
        return PageCache.getInstance().get(key).map(page -> page.items().size()).orElse(0);
    }

    private int slotsAcross(StorageKey key) {
        int chosen = Math.min(pageWidth(key), maxSlotsAcross);
        int count = slotCount(key);
        return count == 0 ? chosen : Math.clamp(count, PageWidths.MIN_WIDTH, chosen);
    }

    private int cardWidthFor(StorageKey key) {
        return CARD_BORDER * 2 + slotsAcross(key) * LayoutSpacing.slotSize();
    }

    private int cardHeightFor(StorageKey key) {
        if (!key.equals(liveKey) && PageCache.getInstance().get(key).isEmpty()) return UNCACHED_CARD_HEIGHT;
        int rows = Math.max(1, Math.ceilDiv(slotCount(key), slotsAcross(key)));
        int bottom = titleStyle() == EnhancedStorageConfig.PageTitleStyle.COMPACT ? CARD_BORDER : CARD_BOTTOM;
        return PageCardComponent.slotGridTop(titleStyle(), CARD_BORDER, font.lineHeight) + rows * LayoutSpacing.slotSize() + bottom;
    }

    private EnhancedStorageConfig.PageTitleStyle titleStyle() {
        // Edit mode keeps a title so pages can still be renamed.
        EnhancedStorageConfig.PageTitleStyle style = LayoutSpacing.pageTitleStyle();
        return editMode && style == EnhancedStorageConfig.PageTitleStyle.HIDDEN
                ? EnhancedStorageConfig.PageTitleStyle.COMPACT
                : style;
    }

    public int getMainBackgroundX() {
        return mainBackgroundX;
    }

    public int getMainBackgroundY() {
        return mainBackgroundY;
    }

    public int getMainBackgroundWidth() {
        return mainBackgroundWidth;
    }

    public @Nullable PageCardComponent getOpenCard() {
        if (centeredCard != null) return centeredCard;
        return openCard != null && visibleCards.contains(openCard) ? openCard : null;
    }

    // Both rows share one centre: Skyblocker puts every tab on the same 7-column grid, so the top tabs line up with the bottom ones.
    public int quickNavRowCenterX() {
        if (inventoryPosition == EnhancedStorageConfig.InventoryPosition.BOTTOM) {
            return spotX + INVENTORY_WIDTH / 2;
        }
        return mainBackgroundX + mainBackgroundWidth / 2;
    }

    public @Nullable Rect getTopBarBounds() {
        return topBarBounds;
    }

    public @Nullable Rect getButtonColumnBounds() {
        return buttonColumnBounds;
    }

    public @Nullable Rect getTopBarButtonsBounds() {
        return topBarButtonsBounds;
    }

    public int getOverlayTop() {
        return mainBackgroundY - topStripHeight();
    }

    public int getOverlayBottom() {
        int bottom = mainBackgroundY + mainBackgroundHeight;
        return inventoryPosition == EnhancedStorageConfig.InventoryPosition.BOTTOM ? bottom + bottomStripHeight() : bottom;
    }

    public SpriteComponent getOverviewPanel() {
        return overviewPanel;
    }

    public PageViewport getPageOverview() {
        return pageOverview;
    }

    public SearchBoxWidget getSearchBox() {
        return searchBox;
    }

    public void searchFor(ItemStack stack) {
        if (searchBox == null || stack.isEmpty()) return;
        String name = ItemSearch.searchTermFor(stack);
        searchBox.setValue(name);
        state.setSearchQuery(name);
        searchDirty = true;
    }

    public int getPanelContentTop() {
        return panelTop;
    }

    public @Nullable Rect getInventoryBounds() {
        return inventoryBounds;
    }

    public @Nullable SpriteComponent getPlayerInventoryPanel() {
        return playerInventoryPanel;
    }

    public int getPlayerInventoryContentTop() {
        return playerInventoryContentTop;
    }

    public @Nullable Rect getCenteredBounds() {
        return centeredBounds;
    }

    public boolean isOverCenteredPage(double x, double y) {
        return Rect.contains(centeredBounds, x, y);
    }

    public @Nullable Rect getOpenPageClip() {
        if (centeredCard != null) return centeredCard.bounds();
        return getPageOverviewBounds();
    }

    /**
     * True when a click here, with a page in the middle of the screen, should go back to the storage menu: anywhere
     * but the centered page and the spot it left in the list. Clicks other parts of the overlay take are handled first.
     */
    public boolean clickReturnsToStorage(double x, double y) {
        if (centeredBounds == null || centeredBounds.contains(x, y)) return false;
        if (!isOverPageOverview(x, y)) return true;
        for (PageCardComponent card : visibleCards) {
            if (card.isPlaceholder() && card.contains(x, y)) return false;
        }
        return true;
    }

    private boolean isOverPageOverview(double x, double y) {
        if (pageOverview == null) return false;
        int left = pageOverview.getX();
        int top = pageOverview.getY();
        return x >= left && x < left + pageOverview.getWidth() && y >= top && y < top + pageOverview.getHeight();
    }

    /**
     * Null when the Storage Overview card is hidden (Rift context or disabled in config).
     */
    public @Nullable Rect getOverviewBounds() {
        return overviewBounds;
    }

    public @Nullable Rect getPageOverviewBounds() {
        if (pageOverview == null) return null;
        return new Rect(pageOverview.getX(), pageOverview.getY(),
                pageOverview.getWidth(), pageOverview.getHeight());
    }

    /**
     * Null when the navigation panel is disabled or there is no room for it.
     */
    public @Nullable Rect getNavigationBounds() {
        return navigationBounds;
    }

    public @Nullable PageViewport getNavigationList() {
        return navigationList;
    }

    /**
     * Builds the full overlay onto the given screen.
     *
     * @param liveKey  the page backed by a real menu right now, or null in browse mode
     * @param liveRows row count of the real menu (ignored when liveKey == null)
     */
    public void build(IScreen screen, Font font, int width, int height, StorageOverlayState state,
                      @Nullable StorageKey liveKey, int liveRows, OverlayActions actions) {
        resetForBuild(font, state, actions, liveKey, liveRows);
        this.centerOpenPage = wantsCenteredPage(height);
        this.screenWidth = width;
        this.screenHeight = height;
        // In Inventory means Top with Hide, which has no inventory panel to hold the search box.
        EnhancedStorageConfig.SearchBarPosition search = EnhancedStorageConfig.searchBarPosition;
        this.topBar = search == EnhancedStorageConfig.SearchBarPosition.TOP
                || (search == EnhancedStorageConfig.SearchBarPosition.BOTTOM
                && EnhancedStorageConfig.inventoryPosition == EnhancedStorageConfig.InventoryPosition.HIDDEN);
        this.cornerSearch = isCorner(EnhancedStorageConfig.searchBarPosition);
        this.spotKind = spotKind();
        // Edit Mode has no search box, so the top bar stays only while it holds the Edit Mode label.
        if (editMode && spotKind != SpotKind.NONE) this.topBar = false;
        List<LayoutEntry> entries = collectEntries(context(), liveKey);
        this.areaLeft = 0;
        this.areaWidth = width;
        computeGeometry(width, height, entries);
        // The buttons beside the top search bar reach past a narrow main panel, possibly off the screen.
        if (reservedLeft > 0 || reservedRight > 0 || topBarButtonsRight() > width - LayoutSpacing.horizontalMargin() / 2) {
            keepClearOfReservedSides(width, height, entries);
        }

        AbstractComponent mainBackground = buildMainPanel(screen);
        buildNavigationPanel(screen, mainBackground, entries);
        buildCells(entries);
        buildPageViewport(mainBackground);

        buildBottomPanels(screen, mainBackground);
        addOverviewIndexItems();
        if (topBar) buildTopBar(screen);
        SpriteComponent spot = inventoryPanel;
        switch (spotKind) {
            case BAR -> addBarContents(screen, Objects.requireNonNull(spot), editMode);
            case HINTS -> {
                Objects.requireNonNull(spot);
                addPanelTitle(spot, "Edit Mode", OverlayStyle.accentColor());
                if (editNotice != null) addEditNotice(screen, spot, editNotice);
                else addEditModeHints(spot);
                if (canHideHints()) {
                    int size = BAR_BUTTON_HEIGHT;
                    this.hintsCloseBounds = addPanelButton(screen, spot, INVENTORY_WIDTH - size - 3, 1, size, size,
                            "x", true);
                }
            }
            case INVENTORY -> addPanelTitle(Objects.requireNonNull(spot), "Inventory", OverlayStyle.titleColor());
            case NONE -> {
            }
        }
        if (overviewPanel != null) {
            boolean overviewActive = liveKey != null && liveKey.type() == StorageKey.Type.STORAGE_INDEX;
            addPanelTitle(overviewPanel, "Storage Overview", overviewActive ? OverlayStyle.accentColor() : OverlayStyle.titleColor());
        }

        ensureWarmupQueue();
        if (!editMode) buildSearchBox(screen);
        buildButtons(screen, width, height);
        if (centerOpenPage) buildCenteredPage(screen, width, height);
    }

    private boolean wantsCenteredPage(int height) {
        if (!EnhancedStorageConfig.openPageInCenter || editMode || liveKey == null
                || liveKey.type() == StorageKey.Type.STORAGE_INDEX) {
            return false;
        }
        return centeredCardHeight() + INVENTORY_HEIGHT <= height;
    }

    private SpotKind spotKind() {
        boolean hide = EnhancedStorageConfig.inventoryPosition == EnhancedStorageConfig.InventoryPosition.HIDDEN;
        SpotKind away = topBar || (cornerSearch && !editMode) ? SpotKind.NONE : SpotKind.BAR;
        if (editMode) return hide && hintsHidden && editNotice == null ? away : SpotKind.HINTS;
        boolean pageOpen = liveKey != null && liveKey.type() != StorageKey.Type.STORAGE_INDEX;
        return centerOpenPage || (hide && !pageOpen) ? away : SpotKind.INVENTORY;
    }

    // The X that closes the Edit Mode hints: only while the inventory is set to Hide, and not over an Undo notice.
    private boolean canHideHints() {
        return EnhancedStorageConfig.inventoryPosition == EnhancedStorageConfig.InventoryPosition.HIDDEN
                && editNotice == null;
    }

    private int centeredCardHeight() {
        int rows = Math.max(1, Math.ceilDiv(slotCount(Objects.requireNonNull(liveKey)), CENTERED_SLOTS_ACROSS));
        int gridTop = PageCardComponent.slotGridTop(EnhancedStorageConfig.PageTitleStyle.NORMAL, CENTERED_CARD_BORDER,
                font.lineHeight);
        return gridTop + rows * SLOT_SIZE + 1;
    }

    private void buildCenteredPage(IScreen screen, int width, int height) {
        StorageKey key = Objects.requireNonNull(liveKey);
        int cardHeight = centeredCardHeight();
        int total = cardHeight + INVENTORY_HEIGHT;
        int x = Math.clamp(mainBackgroundX + mainBackgroundWidth / 2 - INVENTORY_WIDTH / 2, 0,
                Math.max(0, width - INVENTORY_WIDTH));
        int y = total <= mainBackgroundHeight
                ? mainBackgroundY + (mainBackgroundHeight - total) / 2
                : Math.clamp((height - total) / 2, 0, Math.max(0, height - total));

        PaintLayerComponent dim = new PaintLayerComponent(width, height,
                (graphics, mouseX, mouseY) -> graphics.fill(0, 0, width, height, CENTERED_DIM));
        dim.updateParentPosition(0, 0, width, height);
        screen.addComponent(dim);

        PageCardComponent card = new PageCardComponent(x, y, INVENTORY_WIDTH, cardHeight, key, state,
                // Not clickable: clicks on it only reach its slots, so it gets no $ button either.
                openFromCache ? savedItems(key) : List.of(), slotCount(key), true, true, false, CENTERED_CARD_BORDER,
                EnhancedStorageConfig.PageTitleStyle.NORMAL, CENTERED_SLOTS_ACROSS, SLOT_SIZE, cachedItemTooltips(),
                actions.onCardClick(), PageCardComponent.Mode.CENTERED);
        card.updateParentPosition(0, 0, width, height);
        screen.addComponent(card);

        SpriteComponent inventory = new SpriteComponent(x, y + cardHeight, INVENTORY_WIDTH, INVENTORY_HEIGHT,
                Sprite.STORAGE_INVENTORY.opaqueId());
        screen.addComponent(inventory);
        TextComponent title = new TextComponent(7, 3, Component.literal("Inventory"), OverlayStyle.titleColor());
        title.updateParentPosition(inventory.getTotalX(), inventory.getTotalY(), inventory.getWidth(), inventory.getHeight());
        title.setDrawShadow(OverlayStyle.titleShadow());
        inventory.addComponent(title);

        this.centeredCard = card;
        this.openCard = card;
        this.centeredBounds = new Rect(x, y, INVENTORY_WIDTH, total);
        this.playerInventoryPanel = inventory;
        this.playerInventoryContentTop = 0;
    }

    private void resetForBuild(Font font, StorageOverlayState state, OverlayActions actions,
                               @Nullable StorageKey liveKey, int liveRows) {
        this.font = font;
        this.state = state;
        this.actions = actions;
        this.liveKey = liveKey;
        this.liveRows = liveRows;
        this.riftContext = editMode ? editRiftContext : liveKey != null && liveKey.type() == StorageKey.Type.RIFT;
        this.openCard = null;
        this.searchDirty = false;
        this.liveRowTop = -1;
        this.liveRowBottom = -1;
        this.cells.clear();
        this.visibleCells.clear();
        this.visibleCards.clear();
        this.pageMatchCache.clear();
        this.pageMatchQuery = "";
        this.toolkitButtonBounds = null;
        this.settingsButtonBounds = null;
        this.themeButtonBounds = null;
        this.editButtonBounds = null;
        this.resetButtonBounds = null;
        this.shareButtonBounds = null;
        this.noticeUndoBounds = null;
        this.noticeDismissBounds = null;
        this.draggedSection = null;
        this.navigationList = null;
        this.navigationTitle = null;
        this.navigationBounds = null;
        this.centeredCard = null;
        this.centeredBounds = null;
        this.playerInventoryPanel = null;
        this.hintsCloseBounds = null;
        this.hintsShowBounds = null;
        this.topBarBounds = null;
        this.buttonColumnBounds = null;
        this.topBarButtonsBounds = null;
        this.searchBarPanel = null;
        this.cornerBarBounds = null;
        this.floatingButtons.clear();
        this.floatingButtonBounds.clear();
    }

    private void computeGeometry(int width, int height, List<LayoutEntry> entries) {
        // Frames need room around the cards, so every row moves in to keep the columns aligned.
        boolean framed = entries.stream().anyMatch(LayoutEntry.Section.class::isInstance);
        this.contentInset = framed ? SECTION_INSET : 0;
        this.buttonPlacement = wantedButtonPlacement(height);

        int available = width - LayoutSpacing.horizontalMargin() - LayoutSpacing.innerPadding() * 2
                - SCROLLBAR_WIDTH - LayoutSpacing.scrollbarGap() - contentInset * 2;
        int slotSize = LayoutSpacing.slotSize();
        this.maxSlotsAcross = Math.max(PageWidths.MIN_WIDTH, (available - CARD_BORDER * 2) / slotSize);
        this.cardWidth = CARD_BORDER * 2 + Math.min(pageWidth(), maxSlotsAcross) * slotSize;

        // "Pages per row" is measured in default-width pages, so narrow pages pack more per row.
        int pages = EnhancedStorageConfig.maxPagePerRow;
        int budget = pages * cardWidth + (pages - 1) * LayoutSpacing.cardSpacing();
        // 0 = Auto, and Borderless Pages: rows may use the full-screen width
        int limit = pages == 0 || EnhancedStorageConfig.borderlessPages ? available : Math.min(budget, available);
        setRowWidth(width, entries, limit);

        this.navigationWidth = 0;
        this.navigationStacked = false;
        // Hidden lays out like Bottom: the inventory's spot holds a smaller panel until a page is open.
        this.inventoryPosition = EnhancedStorageConfig.inventoryPosition == EnhancedStorageConfig.InventoryPosition.HIDDEN
                ? EnhancedStorageConfig.InventoryPosition.BOTTOM
                : EnhancedStorageConfig.inventoryPosition;
        if (inventoryPosition != EnhancedStorageConfig.InventoryPosition.BOTTOM && !placeSideColumn(width, height, entries)) {
            this.inventoryPosition = EnhancedStorageConfig.InventoryPosition.BOTTOM;
            this.navigationWidth = 0;
            this.navigationStacked = false;
            setRowWidth(width, entries, limit);
        }
        boolean bottom = inventoryPosition == EnhancedStorageConfig.InventoryPosition.BOTTOM;
        boolean navWanted = bottom && EnhancedStorageConfig.navigationPanel != EnhancedStorageConfig.NavigationPanelSide.DISABLED;
        // Only set with Hide, which lays out as Bottom.
        boolean columnWanted = buttonPlacement != EnhancedStorageConfig.ButtonPosition.BESIDE_SEARCH_BAR;
        if (navWanted || columnWanted) {
            int columnLeft = buttonPlacement == EnhancedStorageConfig.ButtonPosition.LEFT_COLUMN ? buttonColumnWidth() : 0;
            int columnRight = buttonPlacement == EnhancedStorageConfig.ButtonPosition.RIGHT_COLUMN ? buttonColumnWidth() : 0;
            boolean fits = fitBeside(width, entries, columnLeft, columnRight, navWanted);
            if (!fits && navWanted) {
                // The navigation panel goes first, then the button column.
                this.navigationWidth = 0;
                setRowWidth(width, entries, limit);
                fits = !columnWanted || fitBeside(width, entries, columnLeft, columnRight, false);
            }
            if (!fits) {
                this.buttonPlacement = EnhancedStorageConfig.ButtonPosition.BESIDE_SEARCH_BAR;
                this.navigationWidth = 0;
                setRowWidth(width, entries, limit);
            }
        }
        this.mainBackgroundY = computeTopMargin() + topStripHeight();
        this.mainBackgroundHeight = computeMainBackgroundHeight(height, bottom);
        this.builtModWidgetMargin = ModWidgetSpace.bottomMargin(LayoutSpacing.bottomMargin(), quickNavBottomTabSelected);
        this.panelTop = bottom ? 0 : PANEL_TOP;
    }

    /**
     * Moves the overlay just far enough to clear the reserved sides, keeping its size; when it doesn't fit beside them
     * that way, lays it out again in the space between them, which narrows the rows.
     */
    private void keepClearOfReservedSides(int width, int height, List<LayoutEntry> entries) {
        int gap = LayoutSpacing.horizontalMargin() / 2;
        int minLeft = reservedLeft + gap;
        int maxRight = width - reservedRight - gap;
        int left = overlayLeft();
        int right = overlayRight();
        if (left >= minLeft && right <= maxRight) return;

        if (right - left <= maxRight - minLeft) {
            // Same geometry, shifted: everything horizontal is placed relative to areaLeft.
            this.areaLeft = left < minLeft ? minLeft - left : maxRight - right;
            computeGeometry(width, height, entries);
            return;
        }
        this.areaLeft = reservedLeft;
        this.areaWidth = width - reservedLeft - reservedRight;
        computeGeometry(areaWidth, height, entries);
    }

    /**
     * Left edge of everything the overlay draws, from the last build's geometry.
     */
    public int getOverlayLeft() {
        return overlayLeft();
    }

    /**
     * Left edge of everything the overlay draws, from the computed geometry (before the panels are built).
     */
    private int overlayLeft() {
        int left = mainBackgroundX;
        if (navigationWidth > 0 && !navigationStacked) left = Math.min(left, navigationX());
        if (buttonColumn()) left = Math.min(left, buttonColumnX());
        if (inventoryPosition != EnhancedStorageConfig.InventoryPosition.BOTTOM) return Math.min(left, columnX);
        int inventoryX = bottomInventoryX();
        return Math.min(left, showOverview() ? inventoryX - OVERVIEW_WIDTH : inventoryX);
    }

    private int overlayRight() {
        int right = mainBackgroundX + mainBackgroundWidth;
        if (navigationWidth > 0 && !navigationStacked) right = Math.max(right, navigationX() + navigationWidth);
        if (buttonColumn()) right = Math.max(right, buttonColumnX() + BUTTON_SIZE);
        right = Math.max(right, topBarButtonsRight());
        int columnLeft = inventoryPosition != EnhancedStorageConfig.InventoryPosition.BOTTOM ? columnX : bottomInventoryX();
        return Math.max(right, columnLeft + INVENTORY_WIDTH);
    }

    private void setRowWidth(int width, List<LayoutEntry> entries, int limit) {
        // Shrinks to the widest row so narrow pages don't leave empty overlay; never below one default page.
        // Borderless Pages keeps the whole width instead: its rows are spread to reach both edges.
        int content = EnhancedStorageConfig.borderlessPages ? limit : packedWidth(entries, limit);
        this.rowContentWidth = Math.max(content, cardWidth);
        this.frameWidth = rowContentWidth + contentInset * 2;
        this.mainBackgroundWidth = frameWidth + LayoutSpacing.innerPadding() * 2 + SCROLLBAR_WIDTH + LayoutSpacing.scrollbarGap();
        this.mainBackgroundX = areaLeft + (width / 2) - (mainBackgroundWidth / 2);
    }

    /**
     * Width of the widest row {@link RowFlow} produces at this limit, so the measured width and the real rows always agree.
     */
    private int packedWidth(List<LayoutEntry> entries, int limit) {
        // Stacked pages sit above each other, so the column uses the normal spacing.
        int spacing = LayoutSpacing.cardSpacing();
        int widest = 0;
        List<RowFlow.Box> segment = new ArrayList<>();
        for (LayoutEntry entry : entries) {
            switch (entry) {
                case LayoutEntry.Page(StorageKey key) -> segment.add(cardBox(key));
                case LayoutEntry.Stack(List<StorageKey> keys) ->
                        segment.add(RowFlow.Box.column(keys.stream().map(this::cardBox).toList(), spacing));
                case LayoutEntry.Spacer spacer -> segment.add(spacerBox(spacer));
                case LayoutEntry.Section _, LayoutEntry.SectionEnd _ -> {
                    widest = Math.max(widest, widestRow(segment, limit));
                    segment.clear();
                }
            }
        }
        return Math.max(widest, widestRow(segment, limit));
    }

    private RowFlow.Box cardBox(StorageKey key) {
        return new RowFlow.Box(cardWidthFor(key), cardHeightFor(key));
    }

    private int spacerWidth(LayoutEntry.Spacer spacer) {
        return spacer.fill() ? 0 : CARD_BORDER * 2 + Math.min(spacer.slots(), maxSlotsAcross) * LayoutSpacing.slotSize();
    }

    private RowFlow.Box spacerBox(LayoutEntry.Spacer spacer) {
        return new RowFlow.Box(spacerWidth(spacer), 0, spacer.fill());
    }

    private boolean placeSideColumn(int width, int height, List<LayoutEntry> entries) {
        int mainHeight = computeMainBackgroundHeight(height, false);
        if (sideStackHeight() > mainHeight) return false;

        boolean sameSide = navigationSharesSide(inventoryPosition);
        // Too short to stack above the inventory, it becomes its own panel between the grid and the column.
        this.navigationStacked = sameSide && mainHeight - sideStackHeight() - LayoutSpacing.columnGap() >= NAV_MIN_HEIGHT;

        int column = LayoutSpacing.panelGap() + INVENTORY_WIDTH;
        boolean left = inventoryPosition == EnhancedStorageConfig.InventoryPosition.LEFT;
        if (!fitBeside(width, entries, left ? column : 0, left ? 0 : column, true)) return false;

        int besideNav = sameSide && !navigationStacked ? navigationWidth + LayoutSpacing.panelGap() : 0;
        this.columnX = left
                ? mainBackgroundX - besideNav - column
                : mainBackgroundX + mainBackgroundWidth + besideNav + LayoutSpacing.panelGap();
        if (navigationStacked) this.navigationWidth = INVENTORY_WIDTH;
        return true;
    }

    /**
     * Narrows the rows until everything beside the main panel fits, sizes a separate navigation panel and places the
     * main panel for the centring mode. {@code fixedLeft} and {@code fixedRight} are the panel column's share of each
     * side; {@code withNav} false leaves the navigation panel out. Returns false when even the narrowest rows leave
     * too little room.
     */
    private boolean fitBeside(int width, List<LayoutEntry> entries, int fixedLeft, int fixedRight, boolean withNav) {
        EnhancedStorageConfig.NavigationPanelSide nav = EnhancedStorageConfig.navigationPanel;
        boolean separateNav = withNav && nav != EnhancedStorageConfig.NavigationPanelSide.DISABLED && !navigationStacked;
        boolean navLeft = nav == EnhancedStorageConfig.NavigationPanelSide.LEFT;
        int navMin = separateNav ? LayoutSpacing.panelGap() + NAV_MIN_WIDTH : 0;
        int left = fixedLeft + (navLeft ? navMin : 0);
        int right = fixedRight + (navLeft ? 0 : navMin);
        boolean whole = centersWholeOverlay();

        int free;
        while (true) {
            free = width - LayoutSpacing.horizontalMargin() - mainBackgroundWidth;
            int missing = whole ? left + right - free : Math.max(left, right) - free / 2;
            if (missing <= 0) break;
            int before = rowContentWidth;
            setRowWidth(width, entries, before - missing * (whole ? 1 : 2));
            if (rowContentWidth >= before) return false;
        }

        if (separateNav) {
            int spare = whole ? free - left - right : free / 2 - (navLeft ? left : right);
            this.navigationWidth = Math.min(NAV_MIN_WIDTH + spare, NAV_MAX_WIDTH);
            if (navLeft) left += navigationWidth - NAV_MIN_WIDTH;
            else right += navigationWidth - NAV_MIN_WIDTH;
        }
        if (whole) this.mainBackgroundX = areaLeft + (width - left - mainBackgroundWidth - right) / 2 + left;
        return true;
    }

    private boolean centersWholeOverlay() {
        return switch (EnhancedStorageConfig.overlayCentering) {
            case WHOLE_OVERLAY -> true;
            case STORAGE_ONLY -> false;
            case WHOLE_WHEN_SIDE -> inventoryPosition != EnhancedStorageConfig.InventoryPosition.BOTTOM;
        };
    }

    private boolean showOverview() {
        return EnhancedStorageConfig.showStorageOverviewCard && !riftContext;
    }

    private int sideStackHeight() {
        int panels = sideSpotHeight();
        if (showOverview()) panels += LayoutSpacing.columnGap() + OVERVIEW_HEIGHT + PANEL_TOP;
        return panels + LayoutSpacing.columnGap() + BUTTON_SIZE;
    }

    private AbstractComponent buildMainPanel(IScreen screen) {
        AbstractComponent mainBackground = EnhancedStorageConfig.borderlessPages
                ? new EmptyComponent(mainBackgroundX, mainBackgroundY, mainBackgroundWidth, mainBackgroundHeight)
                : new SpriteComponent(mainBackgroundX, mainBackgroundY, mainBackgroundWidth, mainBackgroundHeight,
                Sprite.MAIN_PANEL.id());
        screen.addComponent(mainBackground);
        return mainBackground;
    }

    /**
     * X of a navigation panel that sits beside the main panel (not stacked in the inventory column).
     */
    private int navigationX() {
        boolean left = EnhancedStorageConfig.navigationPanel == EnhancedStorageConfig.NavigationPanelSide.LEFT;
        return left ? mainBackgroundX - LayoutSpacing.panelGap() - navigationWidth : mainBackgroundX + mainBackgroundWidth + LayoutSpacing.panelGap();
    }

    private void buildNavigationPanel(IScreen screen, AbstractComponent mainBackground, List<LayoutEntry> entries) {
        if (navigationWidth == 0) return;
        int x = navigationX();
        int height = mainBackground.getHeight();
        if (navigationStacked) {
            x = columnX;
            height -= sideStackHeight() + LayoutSpacing.columnGap();
        }

        SpriteComponent panel = new SpriteComponent(x, mainBackgroundY, navigationWidth, height,
                Sprite.PAGE_CARD_IDLE.id());
        screen.addComponent(panel);
        this.navigationBounds = new Rect(x, mainBackgroundY, navigationWidth, height);

        boolean hasSections = entries.stream().anyMatch(LayoutEntry.Section.class::isInstance);
        String toggle = !hasSections ? null : anySectionOpen(entries) ? "Collapse all" : "Expand all";
        NavigationTitleComponent title = new NavigationTitleComponent(NAV_INSET, NAV_INSET,
                navigationWidth - NAV_INSET * 2, toggle);
        title.updateParentPosition(panel.getTotalX(), panel.getTotalY(), panel.getWidth(), panel.getHeight());
        panel.addComponent(title);
        this.navigationTitle = title;

        int listTop = NAV_INSET * 2 + NavigationTitleComponent.HEIGHT;
        PageViewport list = new PageViewport(navigationWidth - NAV_INSET * 2, height - listTop - NAV_INSET, 0,
                state::setNavigationScroll);
        this.navigationParentX = panel.getTotalX() + NAV_INSET;
        this.navigationParentY = panel.getTotalY() + listTop;
        panel.addWidget(list);
        list.setPageLayer(this::pageLayerEnabled, () -> null);
        list.setHoverBlock(coveredHoverBlock);
        this.navigationList = list;
    }

    private static List<LayoutEntry> collectEntries(PageLayout.Context context, @Nullable StorageKey liveKey) {
        // Every cached page is also a known page.
        List<StorageKey> keys = Stream.concat(Stream.ofNullable(liveKey), PageCache.getInstance().allKnown().stream())
                .filter(context::holds)
                .distinct()
                .sorted(StorageKey.DISPLAY_ORDER)
                .toList();

        // Legacy per-page positions only apply until the player saves an order for this context.
        List<LayoutEntry> entries = PageLayout.getInstance().resolve(context, keys)
                .orElseGet(() -> applyCustomOrder(keys).stream().<LayoutEntry>map(LayoutEntry.Page::new).toList());
        return closeSections(entries);
    }

    public static LayoutSnapshot snapshot(PageLayout.Context context) {
        Map<StorageKey, Integer> widths = new HashMap<>();
        PageWidths.getInstance().all().forEach((key, width) -> {
            if (context.holds(key)) widths.put(key, width);
        });
        Map<StorageKey, String> names = new HashMap<>();
        PageNames.getInstance().all().forEach((key, name) -> {
            if (context.holds(key)) names.put(key, name);
        });
        Map<StorageKey, Integer> colors = new HashMap<>();
        PageColors.getInstance().all().forEach((key, rgb) -> {
            if (context.holds(key)) colors.put(key, rgb);
        });
        return new LayoutSnapshot(collectEntries(context, null), widths, names, colors);
    }

    LayoutSnapshot snapshot() {
        return snapshot(context());
    }

    void applySnapshot(LayoutSnapshot snapshot, boolean arrangement, boolean widths, boolean names, boolean colors) {
        PageLayout.Context context = context();
        if (arrangement) saveOrder(snapshot.entries());
        if (widths) {
            PageWidths store = PageWidths.getInstance();
            store.clearIf(key -> context.holds(key) && !snapshot.widths().containsKey(key));
            snapshot.widths().forEach(store::set);
        }
        if (names) {
            PageNames store = PageNames.getInstance();
            store.clearIf(key -> context.holds(key) && !snapshot.names().containsKey(key));
            snapshot.names().forEach(store::set);
        }
        if (colors) {
            PageColors store = PageColors.getInstance();
            store.clearIf(key -> context.holds(key) && !snapshot.colors().containsKey(key));
            snapshot.colors().forEach(store::set);
        }
    }

    public void saveOrder(List<LayoutEntry> order) {
        PageLayout.getInstance().setOrder(context(), closeSections(LayoutOps.normalize(order)));
        for (StorageKey key : pageKeys(order)) PageOrder.getInstance().clear(key);
        ProfileSession.getInstance().saveAll();
    }

    List<GridCellComponent> getCells() {
        return cells;
    }

    List<GridCellComponent> getVisibleCells() {
        return visibleCells;
    }

    List<LayoutEntry> currentEntries() {
        return entriesOf(cells);
    }

    /**
     * The index in {@link #currentEntries()} that matches a boundary between cells, never inside a stack.
     */
    int entryIndexOfCell(int cellIndex) {
        return entriesBeforeCell(cellIndex).size();
    }

    List<LayoutEntry> entriesBeforeCell(int cellIndex) {
        return entriesOf(cells.subList(0, cellIndex));
    }

    /**
     * Shows another layout without saving it, reusing the existing cells. Stacks are re-tagged from the entries.
     */
    void previewEntries(List<LayoutEntry> entries) {
        Map<StorageKey, GridCellComponent> pages = new HashMap<>();
        Map<LayoutEntry, GridCellComponent> singles = new HashMap<>();
        Deque<GridCellComponent> ends = new ArrayDeque<>();
        for (GridCellComponent cell : cells) {
            if (cell instanceof PageCardComponent card) pages.put(card.getKey(), cell);
            else if (cell instanceof SectionEndComponent) ends.add(cell);
            else singles.put(cell.entry(), cell);
        }
        List<GridCellComponent> next = new ArrayList<>(cells.size());
        for (LayoutEntry entry : entries) {
            switch (entry) {
                case LayoutEntry.Page(StorageKey key) -> addCard(next, pages, key, GridCellComponent.NO_STACK);
                case LayoutEntry.Stack(List<StorageKey> keys) -> {
                    int tag = nextStackTag++;
                    for (StorageKey key : keys) addCard(next, pages, key, tag);
                }
                case LayoutEntry.SectionEnd _ -> {
                    GridCellComponent end = ends.poll();
                    if (end != null) next.add(end);
                }
                default -> {
                    GridCellComponent cell = singles.get(entry);
                    if (cell != null) next.add(cell);
                }
            }
        }
        previewOrder(next);
    }

    /**
     * The page and every page stacked with it, top to bottom.
     */
    List<StorageKey> stackMates(StorageKey key) {
        for (int i = 0; i < cells.size(); i++) {
            if (cells.get(i) instanceof PageCardComponent card && card.getKey().equals(key)) {
                List<StorageKey> keys = new ArrayList<>();
                for (int j = stackStart(cells, i); j < stackEnd(cells, i); j++) {
                    if (cells.get(j) instanceof PageCardComponent mate) keys.add(mate.getKey());
                }
                return keys;
            }
        }
        return List.of(key);
    }

    int nextSpacerId() {
        int max = 0;
        for (GridCellComponent cell : cells) {
            if (cell.entry() instanceof LayoutEntry.Spacer(int id, int _)) max = Math.max(max, id);
        }
        return max + 1;
    }

    int nextSectionId() {
        int max = 0;
        for (GridCellComponent cell : cells) {
            if (cell.entry() instanceof LayoutEntry.Section section) max = Math.max(max, section.id());
        }
        return max + 1;
    }

    boolean isPastLastCell(double x, double y) {
        if (rows.isEmpty() || !Rect.contains(getPageOverviewBounds(), x, y)) return false;
        Rect last = rows.getLast().last().bounds();
        return y >= last.bottom() || (y >= last.y() && x >= last.right());
    }

    @Nullable SectionSlot sectionSlotAt(double x, double y) {
        return editMode ? boundaryAt(x, y, false) : null;
    }

    /**
     * The row boundary under the cursor that isn't inside a section, or null; its index is an insert
     * position in {@link #getCells()}. With {@code nextToSectionsOnly}, boundaries between two ungrouped
     * rows are skipped.
     */
    @Nullable SectionSlot boundaryAt(double x, double y, boolean nextToSectionsOnly) {
        Rect viewport = getPageOverviewBounds();
        if (viewport == null || rows.isEmpty()) return null;
        Rect area = boundaryArea();
        if (!area.contains(x, y) || x >= area.x() + frameWidth) return null;

        int spacing = LayoutSpacing.cardSpacing();
        for (int i = 0; i < rows.size(); i++) {
            PlacedRow row = rows.get(i);
            PlacedRow above = i == 0 ? null : rows.get(i - 1);
            if (!canSplitBefore(row, above, nextToSectionsOnly)) continue;
            if (above != null && !viewport.contains(x, y)) continue;
            int top = row.component().getTotalY();
            int zoneTop = above == null ? area.y() : top - spacing - SECTION_LINE_REACH;
            if (y >= zoneTop && y < top + SECTION_LINE_REACH) {
                return new SectionSlot(cells.indexOf(row.first()), area.x(), top - (spacing + 1) / 2, frameWidth);
            }
        }

        PlacedRow last = rows.getLast();
        int bottom = last.component().getTotalY() + last.component().getHeight();
        if (y >= bottom - SECTION_LINE_REACH) {
            return new SectionSlot(cells.size(), area.x(), bottom + (spacing + 1) / 2 - 1, frameWidth);
        }
        return null;
    }

    Rect boundaryArea() {
        Rect viewport = Objects.requireNonNull(getPageOverviewBounds());
        int padding = LayoutSpacing.innerPadding();
        return new Rect(viewport.x(), viewport.y() - padding, viewport.width(), viewport.height() + padding * 2);
    }

    @Nullable PlacedRow ungroupedRowAt(double x, double y) {
        if (!Rect.contains(getPageOverviewBounds(), x, y)) return null;
        for (PlacedRow row : rows) {
            if (row.section() == null && row.bounds().contains(x, y)) return row;
        }
        return null;
    }

    int spacerSlotAt(double x, double y) {
        if (!Rect.contains(getPageOverviewBounds(), x, y)) return -1;
        for (PlacedRow row : rows) {
            if (row.first() instanceof SectionHeaderComponent || !row.bounds().contains(x, y)) continue;
            GridCellComponent last = null;
            for (GridCellComponent cell : row.cells()) {
                Rect b = cell.bounds();
                if (y >= b.y() && y < b.bottom() && (last == null || b.right() > last.bounds().right())) last = cell;
            }
            if (last == null) return -1;
            boolean besideLast = x >= last.bounds().right();
            int rowRight = row.component().getTotalX() + contentInset + rowContentWidth;
            boolean hasRoom = last.bounds().right() + LayoutSpacing.cardSpacing() + cardWidth <= rowRight;
            return hasRoom && besideLast ? stackEnd(cells, cells.indexOf(last)) : -1;
        }
        return -1;
    }

    void refresh() {
        applySearch(activeQuery());
    }

    public PageLayout.Context context() {
        return PageLayout.Context.of(riftContext);
    }

    public int customCount(ResetPart part) {
        List<LayoutEntry> entries = currentEntries();
        return switch (part) {
            case ORDER -> {
                List<StorageKey> pages = pageKeys(entries);
                List<StorageKey> sorted = pages.stream().sorted(StorageKey.DISPLAY_ORDER).toList();
                int moved = 0;
                for (int i = 0; i < pages.size(); i++) {
                    if (!pages.get(i).equals(sorted.get(i))) moved++;
                }
                yield moved;
            }
            case NAMES -> (int) PageNames.getInstance().all().keySet().stream().filter(context()::holds).count();
            case WIDTHS -> (int) PageWidths.getInstance().all().keySet().stream().filter(context()::holds).count();
            case COLORS -> (int) PageColors.getInstance().all().keySet().stream().filter(context()::holds).count();
            case SECTIONS -> (int) entries.stream().filter(LayoutEntry.Section.class::isInstance).count();
            case SPACERS -> (int) entries.stream().filter(LayoutEntry.Spacer.class::isInstance).count();
            case STACKS -> (int) entries.stream().filter(LayoutEntry.Stack.class::isInstance).count();
        };
    }

    public void resetLayout(Set<ResetPart> parts) {
        List<LayoutEntry> entries = currentEntries();
        if (parts.contains(ResetPart.ORDER) || parts.contains(ResetPart.STACKS))
            entries = LayoutOps.unstackAll(entries);
        if (parts.contains(ResetPart.ORDER)) {
            Iterator<StorageKey> sorted = pageKeys(entries).stream().sorted(StorageKey.DISPLAY_ORDER).iterator();
            entries.replaceAll(entry -> entry instanceof LayoutEntry.Page ? new LayoutEntry.Page(sorted.next()) : entry);
        }
        entries.removeIf(entry -> switch (entry) {
            case LayoutEntry.Section _, LayoutEntry.SectionEnd _ -> parts.contains(ResetPart.SECTIONS);
            case LayoutEntry.Spacer _ -> parts.contains(ResetPart.SPACERS);
            case LayoutEntry.Page _, LayoutEntry.Stack _ -> false;
        });

        if (parts.stream().anyMatch(p -> p != ResetPart.NAMES && p != ResetPart.WIDTHS && p != ResetPart.COLORS)) {
            List<StorageKey> pages = pageKeys(entries);
            boolean onlyDefaultPages = entries.size() == pages.size()
                    && pages.equals(pages.stream().sorted(StorageKey.DISPLAY_ORDER).toList());
            if (onlyDefaultPages) {
                PageLayout.getInstance().clear(context());
                PageOrder.getInstance().clearIf(context()::holds);
            } else {
                saveOrder(entries);
            }
        }
        if (parts.contains(ResetPart.NAMES)) PageNames.getInstance().clearIf(context()::holds);
        if (parts.contains(ResetPart.WIDTHS)) PageWidths.getInstance().clearIf(context()::holds);
        if (parts.contains(ResetPart.COLORS)) PageColors.getInstance().clearIf(context()::holds);
        ProfileSession.getInstance().saveAll();
    }

    /**
     * Builds every cell once for the unfiltered list; search later picks which instances go into rows.
     */
    private void buildCells(List<LayoutEntry> entries) {
        for (int i = 0; i < entries.size(); i++) {
            switch (entries.get(i)) {
                case LayoutEntry.Spacer spacer ->
                        cells.add(new SpacerCardComponent(spacerWidth(spacer), UNCACHED_CARD_HEIGHT, spacer));
                case LayoutEntry.Page(StorageKey key) -> cells.add(buildPageCard(key));
                case LayoutEntry.Stack(List<StorageKey> keys) -> {
                    int tag = nextStackTag++;
                    for (StorageKey key : keys) {
                        PageCardComponent card = buildPageCard(key);
                        card.setStackTag(tag);
                        cells.add(card);
                    }
                }
                case LayoutEntry.Section section -> cells.add(buildSectionHeader(entries, i, section));
                case LayoutEntry.SectionEnd _ -> cells.add(new SectionEndComponent(frameWidth, 0));
            }
        }
    }

    private SectionHeaderComponent buildSectionHeader(List<LayoutEntry> entries, int index,
                                                      LayoutEntry.Section section) {
        int pages = 0;
        int free = 0;
        boolean containsLive = false;
        for (int i = index + 1; i < entries.size()
                && !(entries.get(i) instanceof LayoutEntry.Section || entries.get(i) instanceof LayoutEntry.SectionEnd); i++) {
            for (StorageKey key : LayoutOps.keysOf(entries.get(i))) {
                pages++;
                free += freeSlots(key);
                containsLive |= key.equals(liveKey);
            }
        }
        // The open page's slots are placed on its card, so its section stays open until another page is opened.
        boolean collapsed = section.collapsed() && !containsLive;
        return new SectionHeaderComponent(frameWidth, section, collapsed, editMode, pages, free);
    }

    /**
     * For the next {@link #build}: the live page's slots aren't there yet (it was just clicked and the server hasn't
     * opened it), so its card shows the page's saved items instead.
     */
    public void setOpenFromCache(boolean openFromCache) {
        this.openFromCache = openFromCache;
    }

    private List<ItemStack> savedItems(StorageKey key) {
        return PageCache.getInstance().get(key).map(PageCache.CachedPage::items).orElse(List.of());
    }

    private PageCardComponent buildPageCard(StorageKey key) {
        boolean isLive = key.equals(liveKey);
        if (isLive && centerOpenPage) {
            // The page itself is shown in the middle of the screen; its spot here stays, so nothing moves.
            return new PageCardComponent(0, 0, cardWidthFor(key), cardHeightFor(key), key, state, List.of(),
                    slotCount(key), false, false, false, CARD_BORDER, titleStyle(), slotsAcross(key),
                    LayoutSpacing.slotSize(), false, actions.onCardClick(), PageCardComponent.Mode.PLACEHOLDER);
        }

        boolean cached = PageCache.getInstance().get(key).isPresent();
        List<ItemStack> items = isLive && !openFromCache ? List.of() : savedItems(key);

        int slotCount = slotCount(key);
        int slotsAcross = slotsAcross(key);
        int cardHeight = cardHeightFor(key);

        PageCardComponent pageCard = new PageCardComponent(
                0, 0,
                cardWidthFor(key), cardHeight,
                key, state,
                items, slotCount,
                isLive || cached,
                isLive,
                !editMode,
                CARD_BORDER, titleStyle(), slotsAcross, LayoutSpacing.slotSize(), cachedItemTooltips(),
                actions.onCardClick()
        );
        if (isLive) this.openCard = pageCard;
        return pageCard;
    }

    private boolean cachedItemTooltips() {
        return EnhancedStorageConfig.showItemTooltipsOnCachedItems
                && !(editMode && EnhancedStorageConfig.hideItemTooltipsInEditMode);
    }

    private void buildPageViewport(AbstractComponent mainBackground) {
        int padding = LayoutSpacing.innerPadding();
        PageViewport viewport = new PageViewport(
                mainBackgroundWidth - padding * 2,
                mainBackground.getHeight() - padding * 2,
                LayoutSpacing.cardSpacing(), state::setScrollAmount);

        this.pageOverviewParentX = mainBackground.getTotalX() + padding;
        this.pageOverviewParentY = mainBackground.getTotalY() + padding;
        mainBackground.addWidget(viewport);
        viewport.setBackgroundPainter(this::paintSectionFrames);
        viewport.setHoverBlock(coveredHoverBlock);
        viewport.setPageLayer(this::pageLayerEnabled, this::currentPageLayerInputs);
        this.pageOverview = viewport;

        reflowRows(activeQuery());
        viewport.setScrollAmount(state.getScrollAmount());
    }

    private PageLayerInputs currentPageLayerInputs() {
        StorageKey openKey = state.getOpenKey();
        Object copyTarget = CopyHighlight.targetIdentity();
        int valueVersion = state.valueShownVersion();
        int colorVersion = PageColors.getInstance().changeVersion();
        boolean followBackpack = EnhancedStorageConfig.followBackpackColor;
        EnhancedStorageConfig.PageColorStyle colorStyle = EnhancedStorageConfig.pageColorStyle;
        EnhancedStorageConfig.PageColorTone colorTone = EnhancedStorageConfig.pageColorTone;
        PageCache.CachedPage indexPage = PageCache.getInstance().getOrNull(StorageKey.INDEX);

        PageLayerInputs cached = cachedPageLayerInputs;
        if (cached != null
                && Objects.equals(cached.openKey, openKey)
                && Objects.equals(cached.copyTargetIdentity, copyTarget)
                && cached.valueShownVersion == valueVersion
                && cached.colorVersion == colorVersion
                && cached.followBackpackColor == followBackpack
                && cached.colorStyle == colorStyle
                && cached.colorTone == colorTone
                && cached.indexPage == indexPage) {
            return cached;
        }
        cached = new PageLayerInputs(openKey, copyTarget, valueVersion, colorVersion,
                followBackpack, colorStyle, colorTone, indexPage);
        cachedPageLayerInputs = cached;
        return cached;
    }

    private boolean pageLayerEnabled() {
        return EnhancedStorageConfig.cachePageRendering;
    }

    // A remembered search could hide or dim pages the player is trying to arrange. So we set the search box to empty when entering edit mode and restore it when leaving.
    private String activeQuery() {
        return editMode ? "" : state.getSearchQuery();
    }

    /**
     * X of the inventory panel when it sits below the main panel.
     */
    private int bottomInventoryX() {
        int inventoryX = areaLeft + (areaWidth / 2) - (INVENTORY_WIDTH / 2);
        // When the overview would stick out past the main panel's left edge, shift the pair right just far enough
        // to line it up, so the inventory stays as close to the centre as it can. On a panel too narrow for that,
        // the pair is centred under it instead.
        if (showOverview() && inventoryX - OVERVIEW_WIDTH < mainBackgroundX) {
            int mainCenterX = mainBackgroundX + mainBackgroundWidth / 2;
            inventoryX = Math.min(mainBackgroundX + OVERVIEW_WIDTH, mainCenterX - (INVENTORY_WIDTH + OVERVIEW_WIDTH) / 2 + OVERVIEW_WIDTH);
        }
        return inventoryX;
    }

    private void buildBottomPanels(IScreen screen, AbstractComponent mainBackground) {
        boolean showOverview = showOverview();

        int inventoryX;
        int inventoryY;
        int overviewX;
        int overviewY;
        if (inventoryPosition == EnhancedStorageConfig.InventoryPosition.BOTTOM) {
            inventoryX = bottomInventoryX();
            overviewX = inventoryX - OVERVIEW_WIDTH;
            inventoryY = mainBackgroundY + mainBackground.getHeight();
            overviewY = inventoryY;
        } else {
            inventoryX = columnX;
            inventoryY = mainBackgroundY + mainBackground.getHeight() - sideStackHeight();
            overviewX = inventoryX;
            overviewY = inventoryY + sideSpotHeight() + LayoutSpacing.columnGap();
        }

        boolean withTop = panelTop > 0;
        this.spotX = inventoryX;
        SpriteComponent inventory;
        if (spotKind == SpotKind.NONE) {
            inventory = null;
        } else if (spotKind == SpotKind.BAR) {
            inventory = new SpriteComponent(inventoryX, inventoryY, INVENTORY_WIDTH, BAR_HEIGHT, Sprite.PAGE_CARD_IDLE.id());
            this.searchBoxY = inventoryY + (BAR_HEIGHT - 12) / 2;
        } else {
            Identifier inventorySprite = spotKind == SpotKind.HINTS
                    ? (withTop ? Sprite.STORAGE_INVENTORY_FILLED_TOP.id() : Sprite.STORAGE_INVENTORY_FILLED.id())
                    : (withTop ? Sprite.STORAGE_INVENTORY_TOP.id() : Sprite.STORAGE_INVENTORY.id());
            inventory = new SpriteComponent(inventoryX, inventoryY, INVENTORY_WIDTH, INVENTORY_HEIGHT + panelTop,
                    inventorySprite);
            this.searchBoxY = inventoryY + panelTop + 1;
            if (spotKind == SpotKind.INVENTORY) {
                this.playerInventoryPanel = inventory;
                this.playerInventoryContentTop = panelTop;
            }
        }
        if (inventory != null) screen.addComponent(inventory);
        this.inventoryPanel = inventory;
        // Replaced by the top bar when there is one.
        this.searchBarPanel = inventory;
        this.inventoryBounds = inventory == null ? null
                : new Rect(inventory.getTotalX(), inventory.getTotalY(), inventory.getWidth(), inventory.getHeight());

        SpriteComponent overview = null;
        if (showOverview) {
            CachedPanelComponent panel = new CachedPanelComponent(overviewX, overviewY, OVERVIEW_WIDTH,
                    OVERVIEW_HEIGHT + panelTop,
                    withTop ? Sprite.STORAGE_OVERVIEW_TOP.id() : Sprite.STORAGE_OVERVIEW.id(),
                    this::pageLayerEnabled);
            panel.setHoverBlock(coveredHoverBlock);
            screen.addComponent(panel);
            overview = panel;
        }
        this.overviewPanel = overview;
        this.overviewBounds = overview == null ? null
                : new Rect(overview.getTotalX(), overview.getTotalY(), overview.getWidth(), overview.getHeight());
    }

    private void addOverviewIndexItems() {
        SpriteComponent overview = overviewPanel;
        // On the live index page the real menu slots fill this grid instead.
        if (overview == null || (liveKey != null && liveKey.type() == StorageKey.Type.STORAGE_INDEX)) return;

        List<ItemStack> items = PageCache.getInstance().get(StorageKey.INDEX)
                .map(PageCache.CachedPage::items)
                .orElse(List.of());

        for (int idx = 0; idx < items.size(); idx++) {
            ItemStack stack = items.get(idx);
            if (stack == null || stack.isEmpty()) continue;

            int x = IndexGrid.cellX(idx % IndexGrid.COLUMNS) + StorageSlotComponent.ITEM_INSET;
            int y = IndexGrid.rowY(idx / IndexGrid.COLUMNS) + StorageSlotComponent.ITEM_INSET + panelTop;
            TooltipItemComponent item = new TooltipItemComponent(x, y, ItemModels.withResolvableModel(stack), true);
            item.setTooltipEnabled(cachedItemTooltips());
            item.updateParentPosition(overview.getTotalX(), overview.getTotalY(),
                    overview.getWidth(), overview.getHeight());
            overview.addComponent(item);
        }
    }

    // The inventory panel is empty in edit mode, so we reuse it to show hints about how to use edit mode.
    private void addEditModeHints(SpriteComponent panel) {
        int actionWidth = EDIT_MODE_HINTS.stream().mapToInt(h -> font.width(h.action())).max().orElse(0);
        int resultX = 7 + actionWidth + 8;
        int y = 17;
        for (Hint hint : EDIT_MODE_HINTS) {
            addPanelText(panel, 7, y, hint.action(), OverlayStyle.titleColor());
            addPanelText(panel, resultX, y, hint.result(), OverlayStyle.secondaryTextColor());
            y += font.lineHeight + 2;
        }
    }

    private void addEditNotice(IScreen screen, SpriteComponent panel, EditNotice notice) {
        int x = 7;
        int width = panel.getWidth() - x * 2;
        addPanelText(panel, x, 17, notice.title(), OverlayStyle.titleColor());
        int y = 28;
        for (FormattedText line : font.getSplitter().splitLines(notice.detail(), width, Style.EMPTY).stream().limit(2).toList()) {
            //~ if >=26.4 'line.getString()' -> 'line.getString(FormattedText.DEFAULT_MAX_ITERATION)'
            addPanelText(panel, x, y, line.getString(), OverlayStyle.secondaryTextColor());
            y += font.lineHeight + 2;
        }

        int buttonY = 51;
        int undoWidth = (width - NOTICE_BUTTON_GAP) / 2;
        this.noticeUndoBounds = addPanelButton(screen, panel, x, buttonY, undoWidth, NOTICE_BUTTON_HEIGHT, "Undo", true);
        this.noticeDismissBounds = addPanelButton(screen, panel, x + undoWidth + NOTICE_BUTTON_GAP, buttonY,
                width - undoWidth - NOTICE_BUTTON_GAP, NOTICE_BUTTON_HEIGHT, "Dismiss", true);
        addPanelText(panel, x, buttonY + NOTICE_BUTTON_HEIGHT + 5, "Ctrl+Z also undoes it.", OverlayStyle.secondaryTextColor());
    }

    /**
     * {@code belowTop}: y is measured from the panel's content top (below a side panel's top edge), not its own top.
     */
    private Rect addPanelButton(IScreen screen, SpriteComponent panel, int x, int y, int width, int height, String text,
                                boolean belowTop) {
        int top = y + (belowTop ? panelTop : 0);
        PageCardButtonWidget button = PageCardButtonWidget.labelled(x, top, width, height, text,
                OverlayStyle.titleColor(), b -> {
                });
        button.uilib$updateParentPosition(panel.getTotalX(), panel.getTotalY());
        screen.addWidget(button);
        return new Rect(panel.getTotalX() + x, panel.getTotalY() + top, width, height);
    }

    /**
     * Title of a short bar, and in Edit Mode with the tips closed the button that brings them back.
     */
    private void addBarContents(IScreen screen, SpriteComponent bar, boolean editLabel) {
        addBarTitle(bar, editLabel ? "Edit Mode" : BAR_TITLE,
                editLabel ? OverlayStyle.accentColor() : OverlayStyle.titleColor());
        if (editLabel) {
            int buttonWidth = font.width("Show tips") + 8;
            this.hintsShowBounds = addPanelButton(screen, bar, INVENTORY_WIDTH - buttonWidth - 3,
                    (BAR_HEIGHT - BAR_BUTTON_HEIGHT) / 2, buttonWidth, BAR_BUTTON_HEIGHT, "Show tips", false);
        }
    }

    private void buildTopBar(IScreen screen) {
        int x = mainBackgroundX + (mainBackgroundWidth - INVENTORY_WIDTH) / 2;
        int y = mainBackgroundY - BAR_HEIGHT;
        SpriteComponent bar = new SpriteComponent(x, y, INVENTORY_WIDTH, BAR_HEIGHT, Sprite.PAGE_CARD_IDLE.id());
        screen.addComponent(bar);
        this.topBarBounds = new Rect(x, y, INVENTORY_WIDTH, BAR_HEIGHT);
        this.searchBarPanel = bar;
        this.searchBoxY = y + (BAR_HEIGHT - 12) / 2;
        addBarContents(screen, bar, editMode && spotKind == SpotKind.NONE);
    }

    private void addBarTitle(SpriteComponent panel, String text, int color) {
        TextComponent component = new TextComponent(7, (BAR_HEIGHT - font.lineHeight) / 2 + 1, Component.literal(text), color);
        component.updateParentPosition(panel.getTotalX(), panel.getTotalY(), panel.getWidth(), panel.getHeight());
        component.setDrawShadow(OverlayStyle.titleShadow());
        panel.addComponent(component);
    }

    private void ensureWarmupQueue() {
        if (warmupQueue != null) return;
        warmupQueue = new ArrayDeque<>();
        PageCache.getInstance().all().values().forEach(page -> warmupQueue.addAll(page.items()));
    }

    /**
     * The search box instance survives rebuilds so typed text and focus are kept.
     */
    private void buildSearchBox(IScreen screen) {
        if (this.searchBox == null) {
            SearchBoxWidget box = new SearchBoxWidget(font, SEARCH_BOX_X, 1, SEARCH_BOX_WIDTH, SEARCH_BOX_HEIGHT,
                    Component.literal("Search"));
            box.setValue(state.getSearchQuery());
            box.setResponder(text -> {
                if (text.equals(this.state.getSearchQuery())) return;
                this.state.setSearchQuery(text);
                searchDirty = true;
            });
            this.searchBox = box;
        }
        SearchBoxWidget box = this.searchBox;
        // The box is kept across rebuilds, so its position, size and mode are set every time.
        box.setFloating(cornerSearch);
        box.setX(SEARCH_BOX_X);
        box.setY(1);
        if (cornerSearch) {
            fitCornerBox();
        } else {
            box.setWidth(SEARCH_BOX_WIDTH);
            box.uilib$updateParentPosition(Objects.requireNonNull(searchBarPanel).getTotalX(), searchBoxY - 1);
        }
        screen.addWidget(box);
    }

    /**
     * The buttons this build shows, in order. Reset takes the Toolkit's place in edit mode, so the Exit/Edit button
     * stays in the same place.
     */
    private List<ToolbarButton> visibleButtons() {
        List<ToolbarButton> buttons = new ArrayList<>();
        if (EnhancedStorageConfig.showToolkitButton && !riftContext && !editMode) buttons.add(ToolbarButton.TOOLKIT);
        if (editMode) buttons.add(ToolbarButton.RESET);
        if (EnhancedStorageConfig.showSettingsButton && !riftContext) buttons.add(ToolbarButton.SETTINGS);
        if (EnhancedStorageConfig.showThemeButton && !riftContext) buttons.add(ToolbarButton.THEME);
        // Always shown in edit mode, so the player can exit it.
        if (EnhancedStorageConfig.showEditButton || editMode) buttons.add(ToolbarButton.EDIT);
        if (editMode) buttons.add(ToolbarButton.SHARE);
        return buttons;
    }

    /**
     * Buttons sit in a row to the right of the panel in the inventory's spot (or of the top search bar), at the bottom
     * of the panel column when that is beside the grid, or stacked in their own column beside the pages.
     */
    private void buildButtons(IScreen screen, int width, int height) {
        final int btnSize = BUTTON_SIZE;
        final int step = btnSize + BUTTON_GAP;
        int btnX;
        int btnY;
        int stepX = step;
        int stepY = 0;
        List<ToolbarButton> buttons = visibleButtons();
        switch (buttonSpot()) {
            case COLUMN -> {
                btnX = buttonColumnX();
                btnY = mainBackgroundY;
                stepX = 0;
                stepY = step;
            }
            case TOP_BAR -> {
                btnX = Objects.requireNonNull(topBarBounds).right() + 2;
                btnY = mainBackgroundY - 2 - btnSize;
            }
            case CORNER -> {
                Rect bar = cornerBarRect(INVENTORY_WIDTH);
                int rowWidth = buttons.isEmpty() ? 0 : buttons.size() * step - BUTTON_GAP;
                btnX = isLeftCorner() ? bar.x() : bar.right() - rowWidth;
                btnY = isTopCorner() ? bar.bottom() + 2 : bar.y() - 2 - btnSize;
            }
            case STRIP -> {
                if (inventoryPosition != EnhancedStorageConfig.InventoryPosition.BOTTOM) {
                    btnX = columnX;
                    btnY = mainBackgroundY + mainBackgroundHeight - btnSize;
                } else {
                    btnX = spotX + INVENTORY_WIDTH + 2;
                    btnY = mainBackgroundY + mainBackgroundHeight + 2;
                }
            }
            default -> throw new IllegalStateException();
        }

        if (buttonColumn()) {
            this.buttonColumnBounds = new Rect(btnX, btnY, btnSize, buttonColumnHeight(buttons.size()));
        } else if (buttonSpot() == ButtonSpot.TOP_BAR && !buttons.isEmpty()) {
            this.topBarButtonsBounds = new Rect(btnX, btnY, buttons.size() * step - BUTTON_GAP, btnSize);
        }
        for (ToolbarButton kind : buttons) {
            Rect bounds = switch (kind) {
                case TOOLKIT -> placeButton(screen, ToolbarButtonComponent.item(btnX, btnY, btnSize, buildToolkitIcon(),
                        List.of(title("Open Toolkits"),
                                hint("Left-click: Farming Toolkit"),
                                hint("Right-click: Hunting Toolkit"))), btnX, btnY, btnSize, width, height);
                case RESET ->
                        placeButton(screen, ToolbarButtonComponent.icon(btnX, btnY, btnSize, Sprite.RESET_ICON.id(),
                                        List.of(title("Reset Layout"), hint("Choose what to restore to default"))),
                                btnX, btnY, btnSize, width, height);
                case SETTINGS -> placeButton(screen, ToolbarButtonComponent.icon(btnX, btnY, btnSize,
                        Sprite.SETTINGS_ICON.id(), List.of(title("Settings"))), btnX, btnY, btnSize, width, height);
                case THEME ->
                        placeButton(screen, ToolbarButtonComponent.icon(btnX, btnY, btnSize, Sprite.THEME_ICON.id(),
                                        List.of(title("Theme: " + OverlayStyle.displayName()), hint("Click to cycle"))),
                                btnX, btnY, btnSize, width, height);
                case EDIT -> placeButton(screen, ToolbarButtonComponent.icon(btnX, btnY, btnSize, Sprite.EDIT_ICON.id(),
                        List.of(title(editMode ? "Exit Edit Mode" : "Edit Layout"))), btnX, btnY, btnSize, width, height);
                case SHARE ->
                        placeButton(screen, ToolbarButtonComponent.icon(btnX, btnY, btnSize, Sprite.SHARE_ICON.id(),
                                        List.of(title("Share Layout"), hint("Copy your layout or paste one"))),
                                btnX, btnY, btnSize, width, height);
            };
            switch (kind) {
                case TOOLKIT -> this.toolkitButtonBounds = bounds;
                case RESET -> this.resetButtonBounds = bounds;
                case SETTINGS -> this.settingsButtonBounds = bounds;
                case THEME -> this.themeButtonBounds = bounds;
                case EDIT -> this.editButtonBounds = bounds;
                case SHARE -> this.shareButtonBounds = bounds;
            }
            btnX += stepX;
            btnY += stepY;
        }
    }

    public void setEditNotice(@Nullable EditNotice notice) {
        this.editNotice = notice;
    }

    private void applySearch(String query) {
        if (pageOverview == null) return;

        reflowRows(query);
        // Hiding cards shrinks the content, so an old scroll offset can now point past the end.
        pageOverview.setScrollAmount(pageOverview.scrollAmount());
    }

    /**
     * Re-packs the rows in a new card order without rebuilding the cards.
     */
    void previewOrder(List<GridCellComponent> order) {
        cells.clear();
        cells.addAll(order);
        applySearch(activeQuery());
    }

    public void tick() {
        if (warmupQueue != null && !warmupQueue.isEmpty()) {
            ItemSearch.warmUp(warmupQueue, WARMUP_BUDGET_MS);
        }
        if (searchDirty) {
            searchDirty = false;
            applySearch(state.getSearchQuery());
        }
    }

    public boolean handleButtonClick(MouseButtonEvent event) {
        double x = event.x();
        double y = event.y();
        int button = event.button();
        if (isOverFloating(x, y)) return handleToolbarClick(event);
        if (isOverCenteredPage(x, y)) return false;

        if (handleToolbarClick(event)) return true;
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;

        if (Rect.contains(hintsCloseBounds, x, y) || Rect.contains(hintsShowBounds, x, y)) {
            hintsHidden = Rect.contains(hintsCloseBounds, x, y);
            actions.rebuild().run();
            return true;
        }

        PageCardComponent valueCard = valueButtonAt(x, y);
        if (valueCard != null) {
            state.toggleValueShown(valueCard.getKey());
            return true;
        }

        // Only edit mode builds these, so the live screen never reaches its no-op actions.
        OverlayActions.EditActions edit = actions.edit();
        if (Rect.contains(noticeUndoBounds, x, y)) {
            edit.undo().run();
            return true;
        }
        if (Rect.contains(noticeDismissBounds, x, y)) {
            edit.dismissNotice().run();
            return true;
        }
        if (handleSectionClick(x, y)) return true;
        return handleNavigationClick(x, y);
    }

    private boolean handleToolbarClick(MouseButtonEvent event) {
        double x = event.x();
        double y = event.y();
        int button = event.button();
        if ((button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT) && Rect.contains(toolkitButtonBounds, x, y)) {
            actions.sendCommand().accept(button == InputConstants.MOUSE_BUTTON_LEFT ? "farmingtoolkit" : "huntingtoolkit");
            return true;
        }
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;

        // Only edit mode builds these, so the live screen never reaches its no-op actions.
        if (Rect.contains(resetButtonBounds, x, y)) {
            actions.edit().reset().run();
            return true;
        }
        if (Rect.contains(shareButtonBounds, x, y)) {
            actions.edit().share().accept(event);
            return true;
        }
        if (Rect.contains(settingsButtonBounds, x, y)) {
            actions.openSettings().run();
            return true;
        }
        if (Rect.contains(themeButtonBounds, x, y)) {
            OverlayStyle.cycle();
            actions.rebuild().run();
            return true;
        }
        if (Rect.contains(editButtonBounds, x, y)) {
            actions.toggleEditMode().run();
            return true;
        }
        return false;
    }

    /**
     * Packs the visible cells into rows no wider than {@code rowContentWidth}, replacing whatever the scroll container held
     * before. Cell instances are reused; only the lightweight row wrappers are allocated.
     */
    private void reflowRows(String query) {
        boolean searching = !query.isBlank();
        String normalizedQuery = searching ? ItemSearch.normalizeQuery(query) : "";
        boolean dim = searching && EnhancedStorageConfig.searchMode == EnhancedStorageConfig.SearchMode.DIM;
        boolean copyFilter = !copyFilterTarget.isEmpty();
        searchMisses.clear();
        List<GridCellComponent> shown = new ArrayList<>();
        boolean sectionNameMatches = false;
        // A collapsed section opens while the search finds pages in it, else only its header would show up.
        SectionHeaderComponent matchHeader = null;
        int sectionMatches = 0;
        for (GridCellComponent cell : cells) {
            if (isBoundary(cell)) {
                if (matchHeader != null) matchHeader.setSearchMatches(searching ? sectionMatches : -1);
                matchHeader = cell instanceof SectionHeaderComponent header ? header : null;
                sectionMatches = 0;
            }
            if (cell instanceof SectionHeaderComponent header) {
                sectionNameMatches = searching && nameMatchesNormalized(header.entry().name(), normalizedQuery);
            } else if (cell instanceof SectionEndComponent) {
                sectionNameMatches = false;
            }

            if (cell instanceof PageCardComponent card) {
                // Filtering by a held item hides the page whatever the search says.
                if (copyFilter && !containsCopy(card)) continue;
                boolean itemMatch = searching && pageMatchesNormalized(card.getKey(), query, normalizedQuery);
                boolean nameMatch = sectionNameMatches || (searching && customNameMatchesNormalized(card.getKey(), normalizedQuery));
                if (itemMatch || nameMatch) sectionMatches++;
                boolean keep = !searching || card.isLive() || card.isPlaceholder() || itemMatch || nameMatch;
                if (keep || dim) {
                    // A page found by its name is the result, so the items aren't dimmed.
                    card.applySearchNormalized(itemMatch || !nameMatch ? normalizedQuery : "");
                    shown.add(card);
                    if (!keep) searchMisses.add(card);
                }
            } else if ((!copyFilter && (!searching || dim)) || isBoundary(cell)) {
                shown.add(cell);
            }
        }
        if (matchHeader != null) matchHeader.setSearchMatches(searching ? sectionMatches : -1);
        if (copyFilter || (searching && !dim)) hideEmptySections(shown);
        if (dim) dimEmptySections(shown);
        if (shown.stream().noneMatch(PageCardComponent.class::isInstance)) shown.clear();

        boolean collapseForDrag = draggedSection != null && EnhancedStorageConfig.collapseSectionsWhileDragging;
        visibleCells.clear();
        visibleCards.clear();
        boolean hidden = false;
        for (GridCellComponent cell : shown) {
            if (cell instanceof SectionHeaderComponent header) {
                hidden = (header.isCollapsed() && copyFilterTarget.isEmpty()) || collapseForDrag;
            } else if (cell instanceof SectionEndComponent) {
                hidden = false;
            } else if (hidden) {
                continue;
            }
            visibleCells.add(cell);
            if (cell instanceof PageCardComponent card) visibleCards.add(card);
        }

        pageOverview.clearComponents();
        sectionFrames.clear();
        rows.clear();
        liveRowTop = -1;
        liveRowBottom = -1;

        if (visibleCells.isEmpty()) {
            pageOverview.addComponent(buildEmptyRow(query));
        }

        int spacing = LayoutSpacing.cardSpacing();
        List<List<GridCellComponent>> groups = groupStacks(visibleCells);
        List<RowFlow.Box> boxes = new ArrayList<>(groups.size());
        for (List<GridCellComponent> group : groups) boxes.add(boxOf(group, spacing));

        int contentY = 0;
        int start = 0;
        SectionHeaderComponent section = null;
        // Where the previous row of this group placed its cells, so the group's last row can line up under them.
        int[] aboveXs = null;
        while (start < groups.size()) {
            GridCellComponent first = groups.get(start).getFirst();
            if (first instanceof SectionEndComponent) {
                section = null;
                aboveXs = null;
                start++;
                continue;
            }

            if (isFillSpacer(first)) {
                first.setWidth(0);
                aboveXs = null;
                start++;
                continue;
            }

            RowFlow.Row flow = first instanceof SectionHeaderComponent ? null
                    : RowFlow.pack(boxes, start, nextBoundary(groups, start), rowContentWidth, spacing, UNCACHED_CARD_HEIGHT);
            int end = flow == null ? start + 1 : flow.end();
            boolean endsSection = endsSectionAt(groups, end);
            int[] shifts = flow == null ? new int[0]
                    : spreadShifts(flow, boxes, start, endsSection, isFillSpacer(groups.get(end - 1).getFirst()), aboveXs);
            aboveXs = flow == null ? null : unitXs(flow, shifts);

            int rowHeight;
            if (first instanceof SectionHeaderComponent header) {
                section = header;
                header.setOpen(!endsSection);
                rowHeight = endsSection ? SectionHeaderComponent.CLOSED_HEIGHT : SectionHeaderComponent.OPEN_HEIGHT;
            } else {
                // A section's last row also holds the frame's bottom padding.
                rowHeight = section != null && endsSection ? flow.height() + SECTION_INSET : flow.height();
            }

            List<GridCellComponent> rowCells = new ArrayList<>();
            EmptyComponent row = new EmptyComponent(0, 0, frameWidth, rowHeight);
            for (int g = start; g < end; g++) {
                RowFlow.Spot spot = flow == null ? null : flow.spots().get(g - start);
                int shift = flow == null ? 0 : shifts[g - start];
                int cellY = spot == null ? 0 : spot.y();
                for (GridCellComponent cell : groups.get(g)) {
                    if (spot == null) {
                        cell.setX(0);
                    } else {
                        cell.setX(contentInset + spot.x() + shift);
                        if (cell instanceof SpacerCardComponent spacer) {
                            spacer.setSlotHeight(spot.lineHeight());
                            if (spacer.isFill()) spacer.setWidth(Math.max(0, rowContentWidth - spot.x()));
                        }
                    }
                    // Cells are reused between reflows and stacked ones sit lower, so y is reset every time.
                    // UI Lib propagates setY through the whole subtree, so it's skipped when unchanged.
                    if (cell.getY() != cellY) cell.setY(cellY);
                    cellY += cell.getHeight() + spacing;

                    // Remember the live page's row so it can be scrolled into view.
                    // With the open page in the middle of the screen, its spot in the list stands in for it.
                    if (cell instanceof PageCardComponent card && (card.isLive() || card.isPlaceholder())) {
                        liveRowTop = contentY;
                        liveRowBottom = contentY + rowHeight;
                    }
                    row.addComponent(cell);
                    rowCells.add(cell);
                }
            }
            pageOverview.addComponent(row);
            rows.add(new PlacedRow(row, List.copyOf(rowCells), section));
            if (section != null && endsSection) sectionFrames.add(new SectionFrame(section, row));
            contentY += rowHeight + spacing;
            start = end;
        }

        // Rows were just re-parented, so push the container's position back down the tree.
        pageOverview.uilib$updateParentPosition(pageOverviewParentX, pageOverviewParentY);
        pageOverview.positionRows();
        refreshNavigation(shown);
    }

    /**
     * How far each cell of a row moves right so that, with Borderless Pages, the row reaches both edges: the
     * leftover width is spread evenly over the gaps between the cells side by side, and a stacked sub-area at the end
     * moves as one. A row ended by a fill spacer keeps the normal spacing; the last row of a group lines up under the
     * row above instead ({@link #alignShifts}), like the last line of a justified paragraph keeping to the columns.
     */
    private int[] spreadShifts(RowFlow.Row flow, List<RowFlow.Box> boxes, int start, boolean lastOfGroup,
                               boolean endsWithFill, int @Nullable [] above) {
        int count = flow.spots().size();
        int[] shifts = new int[count];
        if (!EnhancedStorageConfig.borderlessPages || endsWithFill) return shifts;
        if (lastOfGroup) return above == null ? shifts : alignShifts(flow, boxes, start, above);
        int top = flow.topCount();
        int units = top + (count > top ? 1 : 0);
        int extra = rowContentWidth - flow.width();
        if (units < 2 || extra <= 0) return shifts;
        for (int k = 0; k < count; k++) {
            shifts[k] = extra * Math.min(k, top) / (units - 1);
        }
        return shifts;
    }

    /**
     * Shifts that move each cell of a group's last row right to where the cell above it starts. A cell never moves left
     * or onto the one before it, and the row keeps its normal spacing when lining up would push it past the edge.
     * The stacked sub-area at the end of the row moves as one, as in {@link #spreadShifts}.
     */
    private int[] alignShifts(RowFlow.Row flow, List<RowFlow.Box> boxes, int start, int[] above) {
        int count = flow.spots().size();
        int top = flow.topCount();
        int units = top + (count > top ? 1 : 0);
        int[] unitShifts = new int[units];
        int spacing = LayoutSpacing.cardSpacing();
        int right = 0;
        for (int u = 0; u < units; u++) {
            int x = flow.spots().get(u).x();
            int width = u < top ? boxes.get(start + u).width() : flow.width() - x;
            int placed = x;
            if (u < above.length) placed = Math.max(placed, above[u]);
            if (u > 0) placed = Math.max(placed, right + spacing);
            unitShifts[u] = placed - x;
            right = placed + width;
        }
        int[] shifts = new int[count];
        if (right > rowContentWidth) return shifts;
        for (int k = 0; k < count; k++) shifts[k] = unitShifts[Math.min(k, top)];
        return shifts;
    }

    /**
     * Left edges of a row's cells side by side, then of its stacked sub-area, after the shifts.
     */
    private static int[] unitXs(RowFlow.Row flow, int[] shifts) {
        int count = flow.spots().size();
        int top = flow.topCount();
        int[] xs = new int[top + (count > top ? 1 : 0)];
        for (int u = 0; u < xs.length; u++) xs[u] = flow.spots().get(u).x() + shifts[u];
        return xs;
    }

    /**
     * Lists what the grid shows (before collapsing), so search filters the panel too.
     */
    private void refreshNavigation(List<GridCellComponent> shown) {
        if (navigationList == null) return;
        navigationList.clearComponents();
        int width = navigationList.getWidth() - SCROLLBAR_WIDTH - SCROLLBAR_GAP;

        record Item(GridCellComponent cell, boolean grouped) {
        }
        List<Item> items = new ArrayList<>();
        boolean inSection = false;
        for (GridCellComponent cell : shown) {
            if (cell instanceof SectionHeaderComponent) inSection = true;
            else if (cell instanceof SectionEndComponent) inSection = false;
            if (cell instanceof SectionHeaderComponent || cell instanceof PageCardComponent) {
                items.add(new Item(cell, inSection));
            }
        }

        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            Item previous = i > 0 ? items.get(i - 1) : null;
            Item next = i + 1 < items.size() ? items.get(i + 1) : null;

            if (previous != null && (item.cell() instanceof SectionHeaderComponent
                    || (!item.grouped() && previous.grouped()))) {
                navigationList.addComponent(new EmptyComponent(0, 0, width, NAV_GROUP_GAP));
            }

            boolean nextIsChild = next != null && next.grouped() && next.cell() instanceof PageCardComponent;
            boolean dimmed = searchMisses.contains(item.cell());
            if (item.cell() instanceof SectionHeaderComponent header) {
                navigationList.addComponent(NavigationRowComponent.section(width, header, nextIsChild, dimmed));
            } else if (item.cell() instanceof PageCardComponent card) {
                boolean open = card.isLive() || state.isOpen(card.getKey());
                navigationList.addComponent(
                        NavigationRowComponent.page(width, card, item.grouped(), nextIsChild, open, dimmed));
            }
        }

        navigationList.uilib$updateParentPosition(navigationParentX, navigationParentY);
        // The listener keeps the state equal to the current scroll, so this restores it after a rebuild and clamps it after a search.
        navigationList.setScrollAmount(state.getNavigationScroll());
    }

    public void advanceScrollGlides() {
        if (pageOverview != null) pageOverview.advanceGlide();
        if (navigationList != null) navigationList.advanceGlide();
    }

    public boolean scrollPanels(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isOverCenteredPage(mouseX, mouseY) || isOverFloating(mouseX, mouseY)) return true;
        double ownScrollY = EnhancedStorageConfig.invertScrollDirection ? -scrollY : scrollY;
        if (navigationList != null && Rect.contains(navigationBounds, mouseX, mouseY)
                && navigationList.mouseScrolled(mouseX, mouseY, scrollX, ownScrollY)) {
            return true;
        }
        return pageOverview != null && Rect.contains(getPageOverviewBounds(), mouseX, mouseY)
                && pageOverview.mouseScrolled(mouseX, mouseY, scrollX, ownScrollY);
    }

    private @Nullable NavigationRowComponent navigationRowAt(double x, double y) {
        if (navigationList == null) return null;
        int left = navigationList.getX();
        int top = navigationList.getY();
        if (x < left || x >= left + navigationList.getWidth() || y < top || y >= top + navigationList.getHeight()) {
            return null;
        }
        for (IComponent component : navigationList.getComponents()) {
            if (component instanceof NavigationRowComponent row && row.contains(x, y)) return row;
        }
        return null;
    }

    private boolean handleNavigationClick(double x, double y) {
        if (navigationTitle != null && navigationTitle.isOverToggle(x, y)) {
            List<LayoutEntry> entries = currentEntries();
            boolean collapse = anySectionOpen(entries);
            entries.replaceAll(entry -> entry instanceof LayoutEntry.Section s ? s.withCollapsed(collapse) : entry);
            saveOrder(entries);
            actions.rebuild().run();
            return true;
        }

        NavigationRowComponent row = navigationRowAt(x, y);
        if (row == null) return false;
        if (row.isOverTriangle(x, y) && row.target() instanceof SectionHeaderComponent header) {
            LayoutEntry.Section section = header.entry();
            replaceSection(section, section.withCollapsed(!section.collapsed()));
            return true;
        }
        scrollToCell(row.target());
        if (!editMode && row.target() instanceof PageCardComponent card && !state.isOpen(card.getKey())) {
            actions.onCardClick().accept(card.getKey());
        }
        return true;
    }

    private void scrollToCell(GridCellComponent target) {
        GridCellComponent cell = target;
        // A page in a collapsed section has no position, so its header stands in for it.
        if (!visibleCells.contains(cell)) {
            SectionHeaderComponent header = sectionOf(cells, cells.indexOf(target));
            if (header != null) cell = header;
        }
        if (!visibleCells.contains(cell)) return;
        pageOverview.setScrollAmount(pageOverview.scrollAmount() + cell.getTotalY() - pageOverview.getY());
    }

    // Dim mode keeps every header, so one with no matching page under it is dimmed instead of hidden.
    private void dimEmptySections(List<GridCellComponent> list) {
        boolean hitBelow = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            GridCellComponent cell = list.get(i);
            if (cell instanceof SectionHeaderComponent) {
                if (!hitBelow) searchMisses.add(cell);
                hitBelow = false;
            } else if (cell instanceof SectionEndComponent) {
                hitBelow = false;
            } else if (cell instanceof PageCardComponent && !searchMisses.contains(cell)) {
                hitBelow = true;
            }
        }
    }

    private void paintSectionFrames(GuiGraphicsExtractor graphics) {
        for (SectionFrame frame : sectionFrames) {
            Rect r = frame.bounds();
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, OverlayStyle.sectionFrame(),
                    r.x(), r.y(), r.width(), r.height());
        }
    }

    @Nullable SectionFrame sectionFrameAt(double x, double y) {
        if (!Rect.contains(getPageOverviewBounds(), x, y)) return null;
        for (SectionFrame frame : sectionFrames) {
            if (frame.bounds().contains(x, y)) return frame;
        }
        return null;
    }

    void setDraggedSection(@Nullable SectionHeaderComponent header) {
        SectionHeaderComponent anchor = header != null ? header : draggedSection;
        this.draggedSection = header;
        if (pageOverview == null) return;

        int before = anchor != null ? anchor.getTotalY() : 0;
        applySearch(activeQuery());
        // Sections above can collapse or expand, which would move the dragged bar away from the cursor.
        if (anchor != null) {
            pageOverview.setScrollAmount(pageOverview.scrollAmount() + anchor.getTotalY() - before);
        }
    }

    private boolean handleSectionClick(double x, double y) {
        if (!Rect.contains(getPageOverviewBounds(), x, y)) return false;
        for (GridCellComponent cell : visibleCells) {
            if (!(cell instanceof SectionHeaderComponent header)) continue;
            LayoutEntry.Section section = header.entry();
            if (header.isOverArrow(x, y)) {
                StorageKey first = EnhancedStorageConfig.openFirstPageOnExpand && !editMode
                        && header.isCollapsed() && copyFilterTarget.isEmpty() ? firstPageIn(header) : null;
                replaceSection(section, section.withCollapsed(!section.collapsed()));
                if (first != null && !state.isOpen(first) && !state.isNavigating()) {
                    actions.onCardClick().accept(first);
                }
                return true;
            }
            if (header.isOverTrash(x, y)) {
                replaceSection(section, null);
                return true;
            }
        }
        return false;
    }

    private @Nullable StorageKey firstPageIn(SectionHeaderComponent header) {
        List<PageCardComponent> pages = pagesIn(header);
        return pages.isEmpty() ? null : pages.getFirst().getKey();
    }

    /**
     * The section's pages in layout order, also the ones a collapsed section hides.
     */
    private List<PageCardComponent> pagesIn(SectionHeaderComponent header) {
        List<PageCardComponent> pages = new ArrayList<>();
        for (int i = cells.indexOf(header) + 1; i < cells.size() && !isBoundary(cells.get(i)); i++) {
            if (cells.get(i) instanceof PageCardComponent card) pages.add(card);
        }
        return pages;
    }

    private void replaceSection(LayoutEntry.Section section, LayoutEntry.@Nullable Section replacement) {
        List<LayoutEntry> entries = currentEntries();
        int index = entries.indexOf(section);
        if (index < 0) return;
        if (replacement == null) entries.remove(index);
        else entries.set(index, replacement);
        saveOrder(entries);
        actions.rebuild().run();
    }

    public void extractOverlayTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (isOverCenteredPage(mouseX, mouseY) || isOverFloating(mouseX, mouseY)) return;
        PageCardComponent valueCard = valueButtonAt(mouseX, mouseY);
        if (valueCard != null) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
            graphics.setComponentTooltipForNextFrame(font, valueTooltip(valueCard.getKey()), mouseX, mouseY);
            return;
        }
        if (navigationTitle != null && navigationTitle.isOverToggle(mouseX, mouseY)) {
            boolean collapse = anySectionOpen(currentEntries());
            graphics.setComponentTooltipForNextFrame(font, List.of(
                            Component.literal(collapse ? "Collapse all sections" : "Expand all sections"),
                            Component.literal(collapse
                                            ? "Hides the pages inside every section in the grid."
                                            : "Shows the pages inside every section in the grid.")
                                    .withStyle(ChatFormatting.GRAY),
                            Component.literal("This list always shows every page.").withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return;
        }
        NavigationRowComponent navigationRow = navigationRowAt(mouseX, mouseY);
        if (navigationRow != null) {
            if (navigationRow.target() instanceof PageCardComponent card) {
                graphics.setComponentTooltipForNextFrame(font, List.of(
                                Component.literal(navigationRow.name()),
                                Component.literal(emptySlotsDescription(card.getKey())).withStyle(ChatFormatting.GRAY)),
                        mouseX, mouseY);
            } else if (navigationRow.isTruncated()) {
                graphics.setTooltipForNextFrame(font, Component.literal(navigationRow.name()), mouseX, mouseY);
            }
            return;
        }

        if (!isOverPageOverview(mouseX, mouseY)) return;
        if (titleStyle() == EnhancedStorageConfig.PageTitleStyle.HIDDEN) {
            for (PageCardComponent card : visibleCards) {
                if (!card.contains(mouseX, mouseY)) continue;
                if (!pageItemAt(card, mouseX, mouseY).isEmpty()) return;
                String name = PageNames.getInstance().displayName(card.getKey());
                graphics.setComponentTooltipForNextFrame(font, List.of(
                                Component.literal(TextUtils.colorCodes(name)),
                                Component.literal(emptySlotsDescription(card.getKey())).withStyle(ChatFormatting.GRAY)),
                        mouseX, mouseY);
                return;
            }
        }
        for (GridCellComponent cell : visibleCells) {
            if (!(cell instanceof SectionHeaderComponent header) || !header.contains(mouseX, mouseY)) continue;
            if (!header.isCollapsed() || !copyFilterTarget.isEmpty() || header.isOverArrow(mouseX, mouseY)
                    || header.isOverGrip(mouseX, mouseY) || header.isOverTrash(mouseX, mouseY)) return;

            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal(TextUtils.colorCodes(header.entry().name())));
            for (PageCardComponent card : pagesIn(header)) {
                String name = PageNames.getInstance().displayName(card.getKey());
                lines.add(Component.literal(TextUtils.colorCodes(name)).withStyle(ChatFormatting.GRAY));
            }
            if (lines.size() > 1) graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
    }

    private @Nullable PageCardComponent valueButtonAt(double x, double y) {
        if (!isOverPageOverview(x, y)) return null;
        for (PageCardComponent card : visibleCards) {
            if (card.isOverValueButton(x, y)) return card;
        }
        return null;
    }

    private List<Component> valueTooltip(StorageKey key) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("Page Value"));
        boolean shown = state.isValueShown(key);
        if (shown) {
            SkyblockerCompat.pageValue(key).ifPresent(value -> {
                lines.add(SkyblockerCompat.fullText(value));
                if (value.incomplete()) {
                    lines.add(Component.literal("Some items have no price, so the real value may be higher.")
                            .withStyle(ChatFormatting.GRAY));
                }
            });
        }
        lines.add(Component.literal(shown ? "Click to hide the value." : "Click to show what this page is worth.")
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Prices from Skyblocker.").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    public ItemStack hoveredCachedStack(double x, double y) {
        if (isOverCenteredPage(x, y) || isOverFloating(x, y)) return ItemStack.EMPTY;
        if (!isOverPageOverview(x, y)) return ItemStack.EMPTY;
        for (PageCardComponent card : visibleCards) {
            if (card.contains(x, y)) return card.stackAt(x, y);
        }
        return ItemStack.EMPTY;
    }

    /**
     * Arrow keys (and WASD, if enabled) open the neighbouring page as shown; Shift+1–9 opens that page in layout order.
     * Returns true when the key is a navigation key, even if there was nothing to open.
     */
    public boolean handleNavigationKey(KeyEvent event) {
        if (editMode) return false;
        int mods = event.modifiers()
                & (InputConstants.MOD_SHIFT | InputConstants.MOD_CONTROL | InputConstants.MOD_ALT | InputConstants.MOD_SUPER);
        int key = event.key();
        StorageKey target;
        if (mods == InputConstants.MOD_SHIFT && digitKey(key) > 0) {
            // Consumed even without a page, so vanilla doesn't also swap the hovered slot with the hotbar.
            target = pageByNumber(digitKey(key));
        } else if ((mods & ~InputConstants.MOD_ALT) == 0 && navigationArrow(key) != -1) {
            // Alt is allowed, so arrows also step through pages filtered by a held item.
            target = pageInDirection(navigationArrow(key));
        } else {
            return false;
        }
        // One page switch at a time; a held key would otherwise send a command per repeat.
        if (target != null && !state.isNavigating()) actions.onCardClick().accept(target);
        return true;
    }

    private @Nullable StorageKey pageByNumber(int number) {
        int count = 0;
        for (GridCellComponent cell : cells) {
            if (cell instanceof PageCardComponent card && ++count == number) return card.getKey();
        }
        return null;
    }

    private @Nullable StorageKey pageInDirection(int key) {
        if (visibleCards.isEmpty()) return null;
        PageCardComponent current = currentCard();
        if (current == null) return visibleCards.getFirst().getKey();
        int index = visibleCards.indexOf(current);
        return switch (key) {
            case InputConstants.KEY_LEFT -> index > 0 ? visibleCards.get(index - 1).getKey() : null;
            case InputConstants.KEY_RIGHT ->
                    index < visibleCards.size() - 1 ? visibleCards.get(index + 1).getKey() : null;
            default -> verticalNeighbour(current, key == InputConstants.KEY_UP);
        };
    }

    private @Nullable PageCardComponent currentCard() {
        for (PageCardComponent card : visibleCards) {
            if (card.isLive() || state.isOpen(card.getKey())) return card;
        }
        return null;
    }

    // Rows can hold fewer cards or sit in other sections, so take the nearest row, then the closest centre in it.
    private @Nullable StorageKey verticalNeighbour(PageCardComponent current, boolean up) {
        int currentY = current.getTotalY();
        int centerX = current.getTotalX() + current.getWidth() / 2;
        PageCardComponent best = null;
        int bestRowDistance = Integer.MAX_VALUE;
        int bestXDistance = Integer.MAX_VALUE;
        for (PageCardComponent card : visibleCards) {
            int rowDistance = up ? currentY - card.getTotalY() : card.getTotalY() - currentY;
            if (rowDistance <= 0) continue;
            int xDistance = Math.abs(card.getTotalX() + card.getWidth() / 2 - centerX);
            if (rowDistance < bestRowDistance || (rowDistance == bestRowDistance && xDistance < bestXDistance)) {
                best = card;
                bestRowDistance = rowDistance;
                bestXDistance = xDistance;
            }
        }
        return best == null ? null : best.getKey();
    }

    public void updateCopyFilter() {
        ItemStack next = editMode ? ItemStack.EMPTY : CopyHighlight.filterTarget();
        if (next == copyFilterTarget || pageOverview == null) return;

        if (!next.isEmpty() && state.getScrollBeforeCopyFilter() == null) {
            state.setScrollBeforeCopyFilter(pageOverview.scrollAmount());
        }
        copyFilterTarget = next;
        applySearch(activeQuery());

        if (!next.isEmpty()) {
            pageOverview.setScrollAmount(0);
            return;
        }
        Double saved = state.getScrollBeforeCopyFilter();
        state.setScrollBeforeCopyFilter(null);
        if (saved != null) pageOverview.setScrollAmount(saved);
        scrollLiveCardIntoView();
    }

    private boolean containsCopy(PageCardComponent card) {
        return card.isLive() || PageCache.getInstance().get(card.getKey())
                .map(page -> page.items().stream().anyMatch(stack -> !stack.isEmpty()
                        && CopyHighlight.sameItem(copyFilterTarget, stack)))
                .orElse(false);
    }

    private EmptyComponent buildEmptyRow(String query) {
        Component message = query.isBlank()
                ? Component.literal(riftContext
                ? "No rift storage cached yet. Open a Rift Storage page first."
                : "No storage pages cached yet. Open an Ender Chest or Backpack first.")
                : Component.literal("No storage pages contain \"" + query + "\".");

        int rowHeight = font.lineHeight + 10;
        int textWidth = Math.min(font.width(message), rowContentWidth);
        int textX = (rowContentWidth - textWidth) / 2;
        int textY = (rowHeight - font.lineHeight) / 2 + 20;

        TruncatedTextComponent emptyText = new TruncatedTextComponent(
                textX, textY, rowContentWidth - textX, message, OverlayStyle.bareTitleColor());
        emptyText.setDrawShadow(OverlayStyle.bareTextShadow());

        EmptyComponent emptyRow = new EmptyComponent(0, 0, rowContentWidth, rowHeight);
        emptyRow.addComponent(emptyText);
        return emptyRow;
    }

    private boolean pageMatchesNormalized(StorageKey key, String query, String normalizedQuery) {
        if (!query.equals(pageMatchQuery)) {
            if (normalizedQuery.startsWith(TextUtils.stripString(pageMatchQuery))) {
                pageMatchCache.entrySet().removeIf(Map.Entry::getValue);
            } else {
                pageMatchCache.clear();
            }
            pageMatchQuery = query;
        }

        Boolean known = pageMatchCache.get(key);
        if (known != null) return known;

        boolean result = false;
        PageCache.CachedPage page = PageCache.getInstance().get(key).orElse(null);
        if (page != null) {
            List<ItemStack> items = page.items();
            for (int i = 0; i < items.size(); i++) {
                if (ItemSearch.matchesNormalized(items.get(i), normalizedQuery)) {
                    result = true;
                    break;
                }
            }
        }
        pageMatchCache.put(key, result);
        return result;
    }

    // Scroll the live page into view if is not already in view
    public void scrollLiveCardIntoView() {
        if (pageOverview == null || liveRowTop < 0) return;
        if (EnhancedStorageConfig.autoScrollToOpenPage == EnhancedStorageConfig.AutoScrollMode.OFF) return;

        double scroll = pageOverview.scrollAmount();
        int viewHeight = pageOverview.getHeight();
        int rowHeight = liveRowBottom - liveRowTop;

        boolean fullyVisible = liveRowTop >= scroll && liveRowBottom <= scroll + viewHeight;
        boolean fullyHidden = liveRowBottom <= scroll || liveRowTop >= scroll + viewHeight;

        if (fullyVisible) return;
        if (EnhancedStorageConfig.autoScrollToOpenPage == EnhancedStorageConfig.AutoScrollMode.IF_FULLY_HIDDEN && !fullyHidden) {
            return;
        }

        if (liveRowTop < scroll || rowHeight >= viewHeight) {
            pageOverview.setScrollAmount(liveRowTop);
        } else if (liveRowBottom > scroll + viewHeight) {
            // Below the viewport — scroll the minimum amount so its bottom lands on the edge.
            pageOverview.setScrollAmount(liveRowBottom - viewHeight);
        }
        // else: already fully visible do nothing
    }

    public enum ResetPart {
        ORDER("Page order"),
        NAMES("Page names"),
        WIDTHS("Page widths"),
        COLORS("Page colors"),
        SECTIONS("Sections"),
        SPACERS("Spacers"),
        STACKS("Stacked pages");

        private final String label;

        ResetPart(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private enum SpotKind {
        INVENTORY, HINTS, BAR, NONE
    }

    private enum ButtonSpot {
        STRIP, TOP_BAR, CORNER, COLUMN
    }

    private enum ToolbarButton {
        TOOLKIT, RESET, SETTINGS, THEME, EDIT, SHARE
    }

    private record Hint(String action, String result) {
    }

    public record EditNotice(String title, String detail) {
    }

    private record PageLayerInputs(@Nullable StorageKey openKey, Object copyTargetIdentity, int valueShownVersion,
                                   int colorVersion, boolean followBackpackColor,
                                   EnhancedStorageConfig.PageColorStyle colorStyle,
                                   EnhancedStorageConfig.PageColorTone colorTone,
                                   PageCache.@Nullable CachedPage indexPage) {
    }

    record SectionSlot(int index, int x, int lineY, int width) {
    }

    record PlacedRow(EmptyComponent component, List<GridCellComponent> cells,
                     @Nullable SectionHeaderComponent section) {
        GridCellComponent first() {
            return cells.getFirst();
        }

        GridCellComponent last() {
            return cells.getLast();
        }

        Rect bounds() {
            return new Rect(component.getTotalX(), component.getTotalY(), component.getWidth(), component.getHeight());
        }
    }

    record SectionFrame(SectionHeaderComponent header, EmptyComponent lastRow) {
        Rect bounds() {
            int top = header.getTotalY();
            int bottom = lastRow.getTotalY() + lastRow.getHeight();
            return new Rect(header.getTotalX(), top, header.getWidth(), bottom - top);
        }
    }
}
