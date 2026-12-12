package com.github.kdgaming0.enhancedstorage.screen;

import com.daqem.uilib.api.screen.IScreenAccessor;
import com.daqem.uilib.gui.AbstractContainerScreen;
import com.github.kdgaming0.enhancedstorage.EnhancedStorage;
import com.github.kdgaming0.enhancedstorage.compat.RRVCompat;
import com.github.kdgaming0.enhancedstorage.compat.SkyHanniCompat;
import com.github.kdgaming0.enhancedstorage.compat.SkyOceanCompat;
import com.github.kdgaming0.enhancedstorage.compat.SkyblockItemListCompat;
import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.config.LayoutSpacing;
import com.github.kdgaming0.enhancedstorage.gui.*;
import com.github.kdgaming0.enhancedstorage.gui.OverlayStyle.Sprite;
import com.github.kdgaming0.enhancedstorage.gui.highlight.CopyHighlight;
import com.github.kdgaming0.enhancedstorage.gui.highlight.ItemTotals;
import com.github.kdgaming0.enhancedstorage.gui.highlight.SearchHighlight;
import com.github.kdgaming0.enhancedstorage.gui.layout.IndexGrid;
import com.github.kdgaming0.enhancedstorage.gui.layer.PageLayerCache;
import com.github.kdgaming0.enhancedstorage.gui.layout.Rect;
import com.github.kdgaming0.enhancedstorage.mixin.AbstractContainerScreenAccessor;
import com.github.kdgaming0.enhancedstorage.storage.capture.ContainerContentTracker;
import com.github.kdgaming0.enhancedstorage.storage.capture.MenuLayout;
import com.github.kdgaming0.enhancedstorage.storage.capture.StorageCaptureHandler;
import com.github.kdgaming0.enhancedstorage.storage.data.PageCache;
import com.github.kdgaming0.enhancedstorage.storage.data.StorageKey;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
//? if >=26.4 {
/*import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
*///?}
import org.joml.Matrix3x2f;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public class StorageContainerScreen extends AbstractContainerScreen<ChestMenu> implements IHighlightClipProvider {

    private static final long DEFERRED_CLOSE_MS = 2000;
    private static final int SLOT_ITEM_SIZE = 16;
    private static final int SLOTS_PER_STRATUM = 9;
    // How long a clicked page is shown from its saved copy before giving up on the server opening it.
    private static final long PENDING_OPEN_MS = 1500;
    private final StorageKey openKey;
    private final StorageOverlayState state = StorageOverlayState.session();
    private final OverlayActions actions = OverlayActions.create(this, state, this::onPageCardClicked, this::enterEditMode, this::rebuildWidgets);
    private final StorageOverlayLayout layout = new StorageOverlayLayout();
    private final LiveSlotPlacer slotPlacer;
    private final LiveSlotSearch liveSearch = new LiveSlotSearch();
    private final List<SunkRrvRenderable> sunkRrvWidgets = new ArrayList<>();
    private boolean refocusRrvSearchBar;
    private int backgroundMouseX;
    private int backgroundMouseY;
    private float backgroundPartialTick;
    private boolean rrvDrawnInBackground;
    private boolean bottomTabSelectedThisFrame;
    private boolean autoScrolledToOpenCard = false;
    private long deferredCloseAt = 0;
    private int slotsInStratum;
    private final LiveSlotLayer slotLayer = new LiveSlotLayer();
    // Bumped by our own clicks, which change slots locally before (or without) a server update.
    private int localSlotChanges;
    // A clicked page shown as open from its saved copy until the server opens it (a new screen), or null.
    private @Nullable StorageKey pendingKey;
    private long pendingUntil;
    // SkyOcean's craft helper panel: which side it's on, how much of that side the overlay keeps free for it, and the
    // recipe it was built for. Set on the first layout, then kept current by containerTick.
    private boolean craftHelperTracked;
    private SkyOceanCompat.Side craftHelperSide = SkyOceanCompat.Side.NONE;
    private int craftHelperReserve;
    private @Nullable Object craftHelperRecipe;
    // Room kept on the left for SkyHanni's Chest Value list while it shows (see SkyHanniCompat), right of SkyOcean's
    // panel when that is on the left too. Starts from the last screen's so switching pages doesn't jump.
    private int chestValueReserve = SkyHanniCompat.chestValueExtent();
    // Room kept at the [left, right] edge for SkyBlock Item List's panels (see SkyblockItemListCompat).
    private int[] itemListReserve = {0, 0};
    private boolean repositioning;

    public StorageContainerScreen(ChestMenu menu, Inventory inventory, Component title, StorageKey openKey) {
        super(menu, inventory, title);
        this.openKey = openKey;
        this.state.setOpenKey(openKey);
        this.slotPlacer = new LiveSlotPlacer(menu, layout, openKey);
    }

    public StorageKey storageKey() {
        return openKey;
    }

    private static boolean isRrvWidget(Object o) {
        if (o instanceof SunkRrvRenderable) {
            return true; // treat wrappers as RRV widgets so we can re-process them
        }
        return o.getClass().getName().startsWith("cc.cassian.rrv");
    }

    /**
     * Switches the window to the overlay's own GUI scale before anything lays out. {@code width} and
     * {@code height} were assigned by our caller before the scale changed, so they have to be re-read.
     * While Better Screens scales this screen it sets the scale and size itself, so both are left alone.
     * <p>
     * Every rebuild funnels through here, so resizes, fullscreen toggles and live config edits need no
     * code of their own — including window resizes, where vanilla resets the scale to the player's
     * setting on the way in and {@link OverlayScale#sync} puts ours back.
     */
    @Override
    protected void init() {
        OverlayScale.syncScreen(this);

        super.init();

        if (openKey.type() == StorageKey.Type.RIFT) {
            StorageCaptureHandler.discoverRiftPages(this.getTitle());
        }

        if (!craftHelperTracked) {
            craftHelperTracked = true;
            craftHelperSide = SkyOceanCompat.panelSide();
            craftHelperReserve = craftHelperSide == SkyOceanCompat.Side.NONE ? 0 : SkyOceanCompat.expectedExtent();
            craftHelperRecipe = SkyOceanCompat.recipe();
        }
        // Whatever panel SkyOcean adds after this layout is the one measured next tick.
        SkyOceanCompat.forgetPanel();
        itemListReserve = SkyblockItemListCompat.reservedSides();
        int sidePanelsLeft = itemListReserve[0]
                + (craftHelperSide == SkyOceanCompat.Side.LEFT ? craftHelperReserve : 0);
        layout.setReservedSides(sidePanelsLeft + chestValueReserve,
                itemListReserve[1] + (craftHelperSide == SkyOceanCompat.Side.RIGHT ? craftHelperReserve : 0));
        if (pendingKey != null) {
            int savedSlots = PageCache.getInstance().get(pendingKey).map(page -> page.items().size()).orElse(0);
            layout.setOpenFromCache(true);
            layout.build(this, this.font, this.width, this.height, state, pendingKey,
                    (savedSlots + MenuLayout.HEADER_SLOTS) / MenuLayout.SLOTS_PER_ROW, actions);
            layout.setOpenFromCache(false);
        } else {
            layout.build(this, this.font, this.width, this.height, state, openKey, this.menu.getRowCount(), actions);
        }
        SkyHanniCompat.placeChestValue(sidePanelsLeft, layout.getOverlayLeft() - LayoutSpacing.panelGap(),
                layout.getMainBackgroundY(), this.height);

        // Repeated for every layout until the first frame: Better Screens resizes the screen once more before it.
        if (!autoScrolledToOpenCard) {
            layout.scrollLiveCardIntoView();
        }

        int storageLeft = layout.getMainBackgroundX();
        // Includes the search bar above the pages, when there is one.
        int boxTop = layout.getOverlayTop();
        int storageRight = storageLeft + layout.getMainBackgroundWidth();
        int boxBottom = layout.getOverlayBottom();
        // The panels in the inventory's spot and the overview; either may be missing (empty spot, Rift, overview off).
        for (Rect part : new Rect[]{layout.getNavigationBounds(), layout.getButtonColumnBounds(),
                layout.getTopBarButtonsBounds(), layout.getInventoryBounds(), layout.getOverviewBounds()}) {
            if (part == null) continue;
            storageLeft = Math.min(storageLeft, part.x());
            storageRight = Math.max(storageRight, part.right());
            boxBottom = Math.max(boxBottom, part.bottom());
        }

        int boxLeft = storageLeft;
        int boxRight = storageRight;
        Rect centered = layout.getCenteredBounds();
        if (centered != null) {
            boxLeft = Math.min(boxLeft, centered.x());
            boxRight = Math.max(boxRight, centered.right());
            boxTop = Math.min(boxTop, centered.y());
            boxBottom = Math.max(boxBottom, centered.bottom());
        }

        var accessor = (AbstractContainerScreenAccessor) this;
        accessor.enhancedstorage$setImageWidth(boxRight - boxLeft);
        accessor.enhancedstorage$setImageHeight(boxBottom - boxTop);

        // Set the bounds of the overlay so other mods get the correct size to anchor around
        this.leftPos = boxLeft;
        this.topPos = boxTop;

        syncSlots();

        // Not while a clicked page is still opening: that would end the page switch early, so the server closing this
        // menu would count as closing storage (scroll and search reset, the screen closing for a frame).
        if (pendingKey == null) state.onStorageScreenOpened();
    }

    /**
     * uilib's {@link com.daqem.uilib.gui.AbstractContainerScreen#children()} returns an immutable
     * {@code List.copyOf(...)}. REI's post-init handler calls {@code children().removeIf(...)} to strip the
     * recipe-book widget, which throws {@link UnsupportedOperationException} on an immutable list and crashes
     * the client. Returning a mutable copy lets external mutators (REI) operate on a throwaway list without
     * affecting our real widget state. super.children() already allocates a fresh list each call, so wrapping
     * it adds no meaningful overhead.
     */
    @Override
    public @NonNull List<? extends GuiEventListener> children() {
        return new ArrayList<>(super.children());
    }

    /**
     * {@code Minecraft.setScreen} calls this on the outgoing screen before initialising the incoming
     * one, so putting the player's scale back here means whatever comes next — the config screen, the
     * next storage page, the in-game HUD — lays out at the right size from its first frame.
     */
    @Override
    public void removed() {
        super.removed();
        if (!state.isNavigating()) SkyHanniCompat.onStorageScreenClosed();
        state.onStorageScreenClosed();
        OverlayScale.restoreGameScale(Minecraft.getInstance());
    }

    //~ if >=26.4 'guiGraphics, int mouseX, int mouseY)' -> 'guiGraphics)' {
    @Override
    protected void extractLabels(@NonNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
    //~}
    }

    /**
     * Calculates what counts as "inside" and only return true if the click is outside the overlay visual parts.
     */
    //~ if >=26.4 'double mx, double my, int xo, int yo)' -> 'double mx, double my)' {
    @Override
    protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
    //~}
        return !isInsideOverlay(mx, my);
    }

    //? if <26.4 {
    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    //?} else {
    /*@Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
    *///?}
        autoScrolledToOpenCard = true;
        CopyHighlight.setTarget(hoveredStack(mouseX, mouseY));
        ItemTotals.updateSlots(layout.context(), openKey, this.menu.slots, MenuLayout.containerSlots(this.menu),
                openKey.type() != StorageKey.Type.STORAGE_INDEX, this.menu.getStateId() * 31 + localSlotChanges);
        layout.updateCopyFilter();
        //? if <26.4 {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        //?} else {
        /*super.extractRenderState(graphics);
        *///?}
        if (this.menu.getCarried().isEmpty()) ItemTotals.extractBox(graphics, this.font, mouseX, mouseY);
        layout.setQuickNavBottomTabSelected(bottomTabSelectedThisFrame);
        if (refocusRrvSearchBar) {
            refocusRrvSearchBar = false;
            RRVCompat.focusSearchBar(this);
        }
    }

    private ItemStack hoveredStack(int mouseX, int mouseY) {
        for (Slot slot : this.menu.slots) {
            if (!LiveSlotPlacer.isParked(slot) && this.isHovering(slot.x, slot.y, SLOT_ITEM_SIZE, SLOT_ITEM_SIZE, mouseX, mouseY)
                    && slot.hasItem()) {
                return slot.getItem();
            }
        }
        return layout.hoveredCachedStack(mouseX, mouseY);
    }

    //? if <26.4 {
    @Override
    public void extractContents(@NonNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float a) {
    //?} else {
    /*@Override
    public void extractContents(@NonNull GuiGraphicsExtractor guiGraphics) {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        float a = guiGraphics.partialTicks();
    *///?}
        // Before the slots are placed from the rows, so the open page's live slots move with a smooth scroll.
        layout.advanceScrollGlides();
        syncSlots();
        //? if <26.4 {
        super.extractContents(guiGraphics, mouseX, mouseY, a);
        //?} else {
        /*super.extractContents(guiGraphics);
        *///?}
        // After the slots, in a stratum of its own: items draw over anything earlier in theirs.
        if (layout.hasFloating()) {
            guiGraphics.nextStratum();
            layout.extractFloating(guiGraphics, mouseX, mouseY, a);
        }
        // A live slot holding an item shows its own tooltip, even if the cached copy still has it empty.
        Slot hovered = hoveredSlot();
        if (this.menu.getCarried().isEmpty() && (hovered == null || !hovered.hasItem())) {
            layout.extractOverlayTooltip(guiGraphics, mouseX, mouseY);
        }
        RRVCompat.renderHighlightAbove(this, guiGraphics, mouseX, mouseY, a);
    }

    //? if <26.4 {
    @Override
    public void extractBackground(@NonNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
    //?} else {
    /*@Override
    public void extractBackground(@NonNull GuiGraphicsExtractor guiGraphics) {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        float partialTick = guiGraphics.partialTicks();
    *///?}
        if (RRVCompat.isLoaded()) {
            sinkForeignRrvWidgets();
        }
        bottomTabSelectedThisFrame = false;
        backgroundMouseX = mouseX;
        backgroundMouseY = mouseY;
        backgroundPartialTick = partialTick;
        rrvDrawnInBackground = false;
        //? if <26.4 {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        //?} else {
        /*super.extractBackground(guiGraphics);
        *///?}
        // Rendering RRV's overlay early, in the background stratum, so everything this screen draws appears on top of it and not the other way around.
        if (RRVCompat.isLoaded() && !rrvDrawnInBackground) {
            drawRrvBelow(guiGraphics, mouseX, mouseY, partialTick);
        }
        // SkyHanni's Chest Value list draws right after the background pass, so its panel goes here, under it.
        Rect chestValue = SkyHanniCompat.chestValuePanel();
        if (chestValue != null) {
            guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, Sprite.PAGE_CARD_IDLE.id(),
                    chestValue.x(), chestValue.y(), chestValue.width(), chestValue.height());
            String empty = SkyHanniCompat.chestValueEmptyText();
            if (empty != null) {
                int padding = SkyHanniCompat.chestValuePadding();
                guiGraphics.text(this.font, empty, chestValue.x() + padding, chestValue.y() + padding,
                        OverlayStyle.secondaryTextColor(), OverlayStyle.titleShadow());
            }
        }
    }

    /**
     * Draws RRV right after the background dim rather than after the whole background pass, because Skyblocker draws
     * its unselected Quick Nav tabs straight after this dim: RRV's side panel would otherwise cover tabs that reach it.
     */
    @Override
    public void extractTransparentBackground(@NonNull GuiGraphicsExtractor guiGraphics) {
        super.extractTransparentBackground(guiGraphics);
        if (RRVCompat.isLoaded()) drawRrvBelow(guiGraphics, backgroundMouseX, backgroundMouseY, backgroundPartialTick);
    }

    /**
     * Makes the Item list buttons from RRV render behind the menu instead of on top / block the mouse hovered from reaching the button.
     * They stay in the renderables list (RRV adds and removes them there) but are wrapped so the widget pass skips them;
     * drawRrvBelow draws them in the background pass instead, under Skyblocker's Quick Nav tabs.
     */
    private void sinkForeignRrvWidgets() {
        if (!(this instanceof IScreenAccessor accessor)) return;

        List<Renderable> renderables = accessor.uilib$getRenderables();
        List<GuiEventListener> children = accessor.uilib$getChildren();

        // Fast path: if all sunk wrappers are already at the front, still in children, and no new RRV widgets appeared,
        // skip mutating renderables and avoid reallocating SunkRrvRenderable wrappers every frame.
        int sunkCount = sunkRrvWidgets.size();
        if (renderables.size() >= sunkCount) {
            boolean unchanged = true;
            for (int i = 0; i < sunkCount; i++) {
                SunkRrvRenderable w = sunkRrvWidgets.get(i);
                if (renderables.get(i) != w
                        || (w.delegate() instanceof GuiEventListener l && !children.contains(l))) {
                    unchanged = false;
                    break;
                }
            }
            if (unchanged) {
                for (int i = sunkCount; i < renderables.size(); i++) {
                    if (isRrvWidget(renderables.get(i))) {
                        unchanged = false;
                        break;
                    }
                }
                if (unchanged) return;
            }
        }

        sunkRrvWidgets.clear();
        renderables.removeIf(r -> {
            if (!isRrvWidget(r)) return false;

            if (r instanceof SunkRrvRenderable sunk) {
                if (!(sunk.delegate() instanceof GuiEventListener l) || children.contains(l)) {
                    sunkRrvWidgets.add(sunk);
                }
            } else if (!(r instanceof GuiEventListener l) || children.contains(l)) {
                sunkRrvWidgets.add(new SunkRrvRenderable(this, r));
            }
            return true;
        });

        renderables.addAll(0, sunkRrvWidgets);
    }

    private void drawRrvBelow(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        RRVCompat.renderOverlayBelow(guiGraphics, mouseX, mouseY, partialTick);
        for (SunkRrvRenderable widget : sunkRrvWidgets) {
            widget.extractInBackground(guiGraphics, mouseX, mouseY, partialTick);
        }
        rrvDrawnInBackground = true;
    }

    private boolean isInsideOverlay(double mx, double my) {
        return Rect.contains(layout.getPageOverviewBounds(), mx, my)
                || layout.isOverCenteredPage(mx, my)
                || layout.isOverFloating(mx, my)
                || Rect.contains(layout.getInventoryBounds(), mx, my)
                || Rect.contains(layout.getTopBarBounds(), mx, my)
                || Rect.contains(layout.getButtonColumnBounds(), mx, my)
                || Rect.contains(layout.getTopBarButtonsBounds(), mx, my)
                || Rect.contains(layout.getOverviewBounds(), mx, my)
                || Rect.contains(layout.getNavigationBounds(), mx, my)
                // Clicks on SkyHanni's Chest Value list must not count as outside, or a held item gets thrown.
                || Rect.contains(SkyHanniCompat.chestValuePanel(), mx, my);
    }

    /**
     * Called when the server closes this menu. During a page switch the next page's open packet is
     * normally right behind, so hold the overlay up instead of dropping to no screen for a frame.
     * If the next page hasn't opened within {@link #DEFERRED_CLOSE_MS}, containerTick closes it.
     *
     * @return true if the close was deferred and vanilla's handling should be skipped
     */
    public boolean deferCloseForNavigation(int containerId) {
        if (containerId != this.menu.containerId || !state.isNavigating()) return false;
        if (deferredCloseAt == 0) {
            EnhancedStorage.LOGGER.debug("Deferring container close during page switch");
            deferredCloseAt = Util.getMillis() + DEFERRED_CLOSE_MS;
        }
        return true;
    }

    // The server already closed this menu while a deferred close is pending, so clicks would target a dead container.
    //~ if >=26.4 '@Nullable Slot slot' -> '@Nullable SlotWidget slot' {
    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int buttonNum, @NonNull ContainerInput containerInput) {
    //~}
        // Also while another page is opening: this menu is on its way out.
        if (deferredCloseAt != 0 || pendingKey != null) return;
        super.slotClicked(slot, slotId, buttonNum, containerInput);
        localSlotChanges++;
        // Capture the page on the next tick, so its cached copy (hover, empty count, search) includes this change.
        ContainerContentTracker.markLocalChange(this.menu);
    }

    /**
     * Overrides the method RRV adds to every container screen to find the item its recipe and usage keys act on.
     */
    @SuppressWarnings("unused")
    public ItemStack rrv$hoveredStack() {
        return CopyHighlight.hovered();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (deferredCloseAt != 0 && Util.getMillis() >= deferredCloseAt) {
            deferredCloseAt = 0;
            this.minecraft.player.clientSideCloseContainer();
            return;
        }
        if (pendingKey != null && Util.getMillis() >= pendingUntil) endPendingOpen();
        layout.tick();
        if (craftHelperSpaceChanged() | chestValueSpaceChanged() | itemListSpaceChanged()
                | layout.modWidgetSpaceChanged()) rebuildWidgets();
    }

    /**
     * Follows SkyBlock Item List's columns: switching its side, turning it off, changing a width option, or the first
     * favorite added / last one removed. Returns true when the screen has to be laid out again.
     */
    private boolean itemListSpaceChanged() {
        return !Arrays.equals(SkyblockItemListCompat.reservedSides(), itemListReserve);
    }

    /**
     * Follows SkyOcean's craft helper panel: a recipe set or removed while the screen is open, a changed position
     * setting, or the panel growing or shrinking (expanding its tree, finishing ingredients). Returns true when the
     * screen has to be laid out again.
     */
    private boolean craftHelperSpaceChanged() {
        // A recipe set or removed while the screen is open. SkyOcean only rebuilds its panel when a screen initialises,
        // so lay out again (which has it build the panel for the new recipe, or none); the next tick measures it.
        Object recipe = SkyOceanCompat.recipe();
        if (recipe != craftHelperRecipe) {
            craftHelperRecipe = recipe;
            return true;
        }
        SkyOceanCompat.Side side = SkyOceanCompat.panelSide();
        int reserve = side == SkyOceanCompat.Side.NONE ? 0 : SkyOceanCompat.measuredExtent();
        if (side == craftHelperSide && reserve == craftHelperReserve) return false;
        craftHelperSide = side;
        craftHelperReserve = reserve;
        return true;
    }

    /**
     * Follows SkyHanni's Chest Value list appearing, growing or going away. Returns true when the screen has to be laid
     * out again.
     */
    private boolean chestValueSpaceChanged() {
        int reserve = SkyHanniCompat.chestValueExtent();
        if (reserve == chestValueReserve) return false;
        chestValueReserve = reserve;
        return true;
    }

    /**
     * A window resize rebuilds through here and then fires Fabric's after-init event, which has SkyOcean add its
     * panel itself; {@link #rebuildWidgets} must not add a second one.
     */
    @Override
    protected void repositionElements() {
        repositioning = true;
        try {
            super.repositionElements();
        } finally {
            repositioning = false;
        }
    }

    /**
     * A rebuild throws away every widget and clears focus. The search box instance itself survives
     * (the layout reuses it), so put focus back on it afterwards — otherwise a rebuild triggered
     * while the user is typing swallows the keystrokes that follow it.
     */
    @Override
    protected void rebuildWidgets() {
        boolean refocus = SearchAutofocus.isFocused(this, layout.getSearchBox());
        refocusRrvSearchBar |= RRVCompat.isSearchBarFocused(this);

        var itemListPanels = SkyblockItemListCompat.panelsOn(this);

        super.rebuildWidgets();
        // Our own relayouts don't fire Fabric's after-init event, so SkyOcean and SkyBlock Item List wouldn't put
        // their panels back.
        if (!repositioning && craftHelperSide != SkyOceanCompat.Side.NONE) SkyOceanCompat.addPanel(this);
        if (!repositioning) SkyblockItemListCompat.restorePanels(this, itemListPanels);

        var box = layout.getSearchBox();
        if (refocus && box != null) SearchAutofocus.focus(this, box);
    }

    // Opening a page with the arrow keys counts as keyboard input, after which vanilla focuses the first widget: the search box. This prevents that.
    @Override
    protected void setInitialFocus() {
    }

    private void onPageCardClicked(StorageKey key) {
        if (key.equals(openKey) || key.equals(pendingKey)) return;

        String command = switch (key.type()) {
            case ENDER_CHEST, RIFT -> "ec " + key.page();
            case BACKPACK -> "backpack " + key.page();
            case STORAGE_INDEX -> null;
        };
        if (command == null) return;

        OverlayActions.sendCommand(state, command);
        PageOpenSound.onPageOpenRequested(key);
        if (EnhancedStorageConfig.instantPageOpen && PageCache.getInstance().get(key).isPresent()) startPendingOpen(key);
    }

    /**
     * Shows {@code key} as open right away, from its saved copy, while the server opens it (which replaces this screen).
     * This menu's slots are hidden and take no clicks meanwhile. If the server never opens it, {@link #endPendingOpen}
     * goes back to the real open page.
     */
    private void startPendingOpen(StorageKey key) {
        pendingKey = key;
        pendingUntil = Util.getMillis() + PENDING_OPEN_MS;
        state.setOpenKey(key);
        slotPlacer.setContainerHidden(true);
        // Lay out (and scroll) as the new page's own screen will, so nothing moves when it arrives.
        autoScrolledToOpenCard = false;
        rebuildWidgets();
    }

    private void endPendingOpen() {
        pendingKey = null;
        state.setOpenKey(openKey);
        slotPlacer.setContainerHidden(false);
        rebuildWidgets();
    }

    private void enterEditMode() {
        // Prevent opening the edit screen while dragging an item.
        if (!this.menu.getCarried().isEmpty()) return;

        boolean rift = openKey.type() == StorageKey.Type.RIFT;
        // Closing the menu resets the scroll as if storage was closed; keep it so edit mode opens where we were.
        // Edit mode has no copy filter, so use the scroll from before the filter if one is active.
        Double beforeFilter = state.getScrollBeforeCopyFilter();
        double scroll = beforeFilter != null ? beforeFilter : state.getScrollAmount();
        double navigationScroll = state.getNavigationScroll();
        this.minecraft.player.closeContainer();
        state.setScrollAmount(scroll);
        state.setNavigationScroll(navigationScroll);
        Minecraft.getInstance().setScreen(StorageOverlay.forEditMode(rift, true));
    }

    private boolean isOverOverviewPanel(double mx, double my) {
        return Rect.contains(layout.getOverviewBounds(), mx, my);
    }

    private Optional<StorageKey> indexItemAt(double mx, double my) {
        Rect bounds = layout.getOverviewBounds();
        if (bounds == null) return Optional.empty();

        int idx = IndexGrid.cellAt((int) (mx - bounds.x()), (int) (my - bounds.y() - layout.getPanelContentTop()));
        if (idx < 0) return Optional.empty();

        ItemStack stack = PageCache.getInstance().itemAt(StorageKey.INDEX, idx);
        return stack.isEmpty() ? Optional.empty() : StorageKey.fromIndexItem(stack.getHoverName());
    }

    private @Nullable Slot findHoveredContainerSlot(double mx, double my) {
        int containerSlots = MenuLayout.containerSlots(this.menu);
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = this.menu.slots.get(i);
            if (this.isHovering(slot.x, slot.y, SLOT_ITEM_SIZE, SLOT_ITEM_SIZE, mx, my)) {
                return slot;
            }
        }
        return null;
    }

    // Centers Skyblocker Quick Nav row on the inventory or main storage panel instead of the whole screen.
    public int quickNavTabX(int x, int y, boolean toggled) {
        boolean topRow = y < this.topPos;
        if (!topRow && toggled) bottomTabSelectedThisFrame = true;
        int skyblockerCenter = this.leftPos + this.imageWidth / 2;
        return x - skyblockerCenter + layout.quickNavRowCenterX();
    }

    // Call to reset the Storage Overlay if the cache changes while it open
    public void rebuildForProfileChange() {
        autoScrolledToOpenCard = false;
        this.rebuildWidgets();
    }

    public void refreshCards() {
        this.rebuildWidgets();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (layout.scrollPanels(mouseX, mouseY, scrollX, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void syncSlots() {
        slotPlacer.sync(this.leftPos, this.topPos);
        //? if >=26.4 {
        /*for (SlotGroup group : ((AbstractContainerScreenAccessor) this).enhancedstorage$getSlotGroups()) {
            for (SlotWidget widget : group.children()) {
                Slot slot = widget.slot();
                widget.setPosition(this.leftPos + slot.x - 1, this.topPos + slot.y - 1);
            }
        }
        *///?}
    }

    private @Nullable Slot hoveredSlot() {
        //? if <26.4 {
        return this.hoveredSlot;
        //?} else {
        /*SlotWidget widget = this.getHoveredSlot();
        return widget != null ? widget.slot() : null;
        *///?}
    }

    /**
     * Draws the live slots from a cached layer (see {@link LiveSlotLayer}), redrawn only when they change, with the
     * hovered slot drawn live into a gap in it. While dragging an item across slots vanilla's split preview changes
     * every frame, so the slots are drawn directly then.
     */
    //? if <26.4 {
    @Override
    protected void extractSlots(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!EnhancedStorageConfig.cacheLiveSlots || this.isQuickCrafting) {
            extractSlotsDirect(graphics, mouseX, mouseY);
            return;
        }
        Rect area = liveSlotArea();
        if (area == null) return;

        PageLayerCache cache = PageLayerCache.SLOTS;
        ItemStack carried = this.menu.getCarried();
        int generation = cache.sync(graphics);
        Matrix3x2f pose = graphics.pose();
        int stateId = this.menu.getStateId();
        int positions = slotPlacer.positionVersion();
        int carriedCount = carried.getCount();
        boolean searching = state.isSearching();
        String query = state.getSearchQuery();
        Object copyTargetId = CopyHighlight.targetIdentity();
        if (slotLayer.needsRedraw(generation, area.x(), area.y(), area.right(), area.bottom(), pose,
                stateId, positions, localSlotChanges, carried, carriedCount, searching, query, copyTargetId, graphics)) {
            GuiGraphicsExtractor layer = cache.beginLayer(graphics, area.x(), area.y(), area.width(), area.height());
            int noMouse = PageLayerCache.OFFSCREEN_MOUSE;
            extractSlotsDirect(layer, noMouse, noMouse);
            slotLayer.drawn(generation, area.x(), area.y(), area.right(), area.bottom(), pose,
                    stateId, positions, localSlotChanges, carried, carriedCount, searching, query, copyTargetId,
                    cache.endLayer(layer));
        }

        graphics.nextStratum();
        Slot hovered = this.hoveredSlot;
        boolean live = hovered != null && hovered.isActive() && !LiveSlotPlacer.isParked(hovered);
        Rect gap = live ? new Rect(hovered.x - 1, hovered.y - 1, SLOT_ITEM_SIZE + 2, SLOT_ITEM_SIZE + 2) : null;
        cache.blitAround(graphics, area.x(), area.y(), area.right(), area.bottom(), gap);
        if (gap != null) {
            graphics.nextStratum();
            graphics.enableScissor(gap.x(), gap.y(), gap.right(), gap.bottom());
            slotsInStratum = SLOTS_PER_STRATUM;
            extractSlot(graphics, hovered, mouseX, mouseY);
            graphics.disableScissor();
        }
    }

    private void extractSlotsDirect(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        slotsInStratum = SLOTS_PER_STRATUM;
        super.extractSlots(graphics, mouseX, mouseY);
    }

    // What the cached slots cover, relative to (leftPos, topPos) like the slots: all shown slots with room for what is
    // drawn just past an item (its count), kept on the screen. Null if no slot is shown.
    private @Nullable Rect liveSlotArea() {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
        for (Slot slot : this.menu.slots) {
            if (LiveSlotPlacer.isParked(slot) || !slot.isActive()) continue;
            x0 = Math.min(x0, slot.x);
            y0 = Math.min(y0, slot.y);
            x1 = Math.max(x1, slot.x + SLOT_ITEM_SIZE);
            y1 = Math.max(y1, slot.y + SLOT_ITEM_SIZE);
        }
        if (x0 > x1) return null;
        int margin = 2;
        x0 = Math.max(x0 - margin, -this.leftPos);
        y0 = Math.max(y0 - margin, -this.topPos);
        x1 = Math.min(x1 + margin, this.width - this.leftPos);
        y1 = Math.min(y1 + margin, this.height - this.topPos);
        return x1 > x0 && y1 > y0 ? new Rect(x0, y0, x1 - x0, y1 - y0) : null;
    }

    private void nextStratumPerRow(GuiGraphicsExtractor graphics) {
        if (slotsInStratum++ == SLOTS_PER_STRATUM) {
            graphics.nextStratum();
            slotsInStratum = 1;
        }
    }

    @Override
    protected void extractSlot(@NonNull GuiGraphicsExtractor graphics, @NonNull Slot slot, int mouseX, int mouseY) {
        // Slots parked offscreen (nav row, hidden index rows) still cost full item extraction
        // plus every other mod's slot hooks — skip them entirely.
        if (LiveSlotPlacer.isParked(slot)) return;

        Rect viewport = slotPlacer.viewport();
        if (viewport == null || slot.index >= MenuLayout.containerSlots(this.menu)) {
            nextStratumPerRow(graphics);
            if (CopyHighlight.hasTarget() && CopyHighlight.isCopy(slot.getItem()))
                CopyHighlight.draw(graphics, slot.x, slot.y);
            super.extractSlot(graphics, slot, mouseX, mouseY);
            return;
        }

        int slotX = slot.x + this.leftPos;
        int slotY = slot.y + this.topPos;
        if (slotY + 2 * SLOT_ITEM_SIZE <= viewport.y() || slotY - SLOT_ITEM_SIZE >= viewport.bottom()
                || slotX + 2 * SLOT_ITEM_SIZE <= viewport.x() || slotX - SLOT_ITEM_SIZE >= viewport.right()) {
            return;
        }

        nextStratumPerRow(graphics);
        graphics.enableScissor(
                viewport.x() - this.leftPos, viewport.y() - this.topPos,
                viewport.right() - this.leftPos, viewport.bottom() - this.topPos);

        boolean searching = state.isSearching();
        // Read once: other mods hook every slot read.
        ItemStack stack = searching || CopyHighlight.hasTarget() ? slot.getItem() : ItemStack.EMPTY;
        boolean match = searching && liveSearch.matches(slot.index, stack, state.getSearchQuery());

        if (searching && match) {
            SearchHighlight.drawMatch(graphics, slot.x, slot.y);
        }
        if (CopyHighlight.isCopy(stack)) {
            CopyHighlight.draw(graphics, slot.x, slot.y);
        }

        super.extractSlot(graphics, slot, mouseX, mouseY);

        if (searching && !match) {
            SearchHighlight.drawNoMatch(graphics, slot.x, slot.y);
        }

        graphics.disableScissor();
    }
    //?} else {
    /*@Override
    protected void extractSlots(@NonNull GuiGraphicsExtractor graphics) {
        if (!EnhancedStorageConfig.cacheLiveSlots || ((AbstractContainerScreenAccessor) this).enhancedstorage$isQuickCrafting()) {
            extractSlotsDirect(graphics);
            return;
        }
        Rect area = liveSlotArea();
        if (area == null) return;

        PageLayerCache cache = PageLayerCache.SLOTS;
        ItemStack carried = this.menu.getCarried();
        int generation = cache.sync(graphics);
        Matrix3x2f pose = graphics.pose();
        int stateId = this.menu.getStateId();
        int positions = slotPlacer.positionVersion();
        int carriedCount = carried.getCount();
        boolean searching = state.isSearching();
        String query = state.getSearchQuery();
        Object copyTargetId = CopyHighlight.targetIdentity();
        if (slotLayer.needsRedraw(generation, area.x(), area.y(), area.right(), area.bottom(), pose,
                stateId, positions, localSlotChanges, carried, carriedCount, searching, query, copyTargetId, graphics)) {
            GuiGraphicsExtractor layer = cache.beginLayer(graphics, area.x(), area.y(), area.width(), area.height());
            extractSlotsDirect(layer);
            slotLayer.drawn(generation, area.x(), area.y(), area.right(), area.bottom(), pose,
                    stateId, positions, localSlotChanges, carried, carriedCount, searching, query, copyTargetId,
                    cache.endLayer(layer));
        }

        graphics.nextStratum();
        SlotWidget hoveredWidget = this.getHoveredSlot();
        Slot hovered = hoveredWidget != null ? hoveredWidget.slot() : null;
        boolean live = hovered != null && hovered.isActive() && !LiveSlotPlacer.isParked(hovered);
        Rect gap = live ? new Rect(hovered.x + this.leftPos - 1, hovered.y + this.topPos - 1,
                SLOT_ITEM_SIZE + 2, SLOT_ITEM_SIZE + 2) : null;
        cache.blitAround(graphics, area.x(), area.y(), area.right(), area.bottom(), gap);
        if (gap != null) {
            graphics.nextStratum();
            slotsInStratum = SLOTS_PER_STRATUM;
            extractSlotWidget(graphics, hoveredWidget);
        }
    }

    private void extractSlotsDirect(GuiGraphicsExtractor graphics) {
        slotsInStratum = SLOTS_PER_STRATUM;
        var accessor = (AbstractContainerScreenAccessor) this;
        for (SlotGroup group : accessor.enhancedstorage$getSlotGroups()) {
            for (SlotWidget widget : group.children()) {
                Slot slot = widget.slot();
                if (!slot.isActive() || LiveSlotPlacer.isParked(slot)) continue;
                accessor.enhancedstorage$updateQuickCrafting(widget);
                extractSlotWidget(graphics, widget);
            }
        }
    }

    // What the cached slots cover in screen space: all shown slots with room for what is drawn just past an item
    // (its count), kept on the screen. Null if no slot is shown.
    private @Nullable Rect liveSlotArea() {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
        for (Slot slot : this.menu.slots) {
            if (LiveSlotPlacer.isParked(slot) || !slot.isActive()) continue;
            int sx = slot.x + this.leftPos;
            int sy = slot.y + this.topPos;
            x0 = Math.min(x0, sx);
            y0 = Math.min(y0, sy);
            x1 = Math.max(x1, sx + SLOT_ITEM_SIZE);
            y1 = Math.max(y1, sy + SLOT_ITEM_SIZE);
        }
        if (x0 > x1) return null;
        int margin = 2;
        x0 = Math.max(x0 - margin, 0);
        y0 = Math.max(y0 - margin, 0);
        x1 = Math.min(x1 + margin, this.width);
        y1 = Math.min(y1 + margin, this.height);
        return x1 > x0 && y1 > y0 ? new Rect(x0, y0, x1 - x0, y1 - y0) : null;
    }

    private void nextStratumPerRow(GuiGraphicsExtractor graphics) {
        if (slotsInStratum++ == SLOTS_PER_STRATUM) {
            graphics.nextStratum();
            slotsInStratum = 1;
        }
    }

    private void extractSlotWidget(GuiGraphicsExtractor graphics, SlotWidget widget) {
        Slot slot = widget.slot();
        if (LiveSlotPlacer.isParked(slot)) return;

        int slotX = slot.x + this.leftPos;
        int slotY = slot.y + this.topPos;
        Rect viewport = slotPlacer.viewport();
        if (viewport == null || slot.index >= MenuLayout.containerSlots(this.menu)) {
            nextStratumPerRow(graphics);
            if (CopyHighlight.hasTarget() && CopyHighlight.isCopy(slot.getItem()))
                CopyHighlight.draw(graphics, slotX, slotY);
            widget.extractRenderState(graphics);
            return;
        }

        if (slotY + 2 * SLOT_ITEM_SIZE <= viewport.y() || slotY - SLOT_ITEM_SIZE >= viewport.bottom()
                || slotX + 2 * SLOT_ITEM_SIZE <= viewport.x() || slotX - SLOT_ITEM_SIZE >= viewport.right()) {
            return;
        }

        nextStratumPerRow(graphics);
        graphics.enableScissor(viewport.x(), viewport.y(), viewport.right(), viewport.bottom());

        boolean searching = state.isSearching();
        ItemStack stack = searching || CopyHighlight.hasTarget() ? slot.getItem() : ItemStack.EMPTY;
        boolean match = searching && liveSearch.matches(slot.index, stack, state.getSearchQuery());

        if (searching && match) {
            SearchHighlight.drawMatch(graphics, slotX, slotY);
        }
        if (CopyHighlight.isCopy(stack)) {
            CopyHighlight.draw(graphics, slotX, slotY);
        }

        widget.extractRenderState(graphics);

        if (searching && !match) {
            SearchHighlight.drawNoMatch(graphics, slotX, slotY);
        }

        graphics.disableScissor();
    }

    @Override
    protected @Nullable SlotWidget getHoveredSlot() {
        double xm = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
        double ym = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
        if (layout.isOverFloating(xm, ym)) return null;
        SlotWidget widget = super.getHoveredSlot();
        if (widget == null) return null;
        Slot slot = widget.slot();
        if (LiveSlotPlacer.isParked(slot)) return null;
        Rect clip = slotPlacer.clipAt(slot.x, slot.y);
        if (clip != null && !clip.contains(xm, ym)) return null;
        return widget;
    }
    *///?}

    @Override
    protected boolean isHovering(int left, int top, int w, int h, double xm, double ym) {
        // The corner search box and its buttons cover the slots under them.
        if (layout.isOverFloating(xm, ym)) return false;
        Rect clip = slotPlacer.clipAt(left, top);
        if (clip != null) return clip.contains(xm, ym);
        return super.isHovering(left, top, w, h, xm, ym);
    }

    @Override
    public @Nullable Rect enhancedstorage$getHighlightClip(Slot slot) {
        return slotPlacer.clipAt(slot.x, slot.y);
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {
        SearchAutofocus.releaseOnOutsideClick(this, layout.getSearchBox(), event.x(), event.y());
        // The corner search box and its buttons are on top of everything, the centered page included.
        if (layout.isOverFloating(event.x(), event.y())) return clickFloating(event, doubleClick);
        // The page in the middle of the screen covers the overlay: only its own slots and the inventory's take clicks.
        if (layout.isOverCenteredPage(event.x(), event.y())) return dispatchToSlots(event, doubleClick, child -> true);
        if (layout.handleButtonClick(event)) return true;

        boolean coveredByGui = isInsideOverlay(event.x(), event.y());
        if (dispatchToWidgets(event, doubleClick, coveredByGui)) return true;
        if (handleIndexSlotClick(event)) return true;
        if (handleOverviewPanelClick(event)) return true;
        if (returnToStorageOnOutsideClick(event)) return true;
        return dispatchToSlots(event, doubleClick,
                coveredByGui ? StorageContainerScreen::isRrvWidget : child -> false);
    }

    /**
     * A click on the corner search box or its buttons; nothing underneath gets it.
     */
    private boolean clickFloating(MouseButtonEvent event, boolean doubleClick) {
        if (layout.handleButtonClick(event)) return true;
        var box = layout.getSearchBox();
        if (box != null && box.isMouseOver(event.x(), event.y()) && box.mouseClicked(event, doubleClick)) {
            SearchAutofocus.focus(this, box);
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) this.setDragging(true);
        }
        return true;
    }

    private boolean dispatchToWidgets(MouseButtonEvent event, boolean doubleClick, boolean coveredByGui) {
        for (GuiEventListener child : this.children()) {
            if (coveredByGui && isRrvWidget(child)) continue;
            //? if >=26.4 {
            /*if (child instanceof SlotGroup) continue;
            *///?}
            if (child.mouseClicked(event, doubleClick)) {
                this.setFocused(child);
                if (!child.isFocused()) {
                    child.setFocused(true);   // screen ref was stale; force the widget flag
                }
                if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) this.setDragging(true);
                return true;
            }
        }
        return false;
    }

    /**
     * With the open page in the middle of the screen, a left click anywhere else that nothing took goes back to the
     * storage menu. Not while an item is held, so a click outside keeps working as it did.
     */
    private boolean returnToStorageOnOutsideClick(MouseButtonEvent event) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !this.menu.getCarried().isEmpty()
                || Rect.contains(SkyHanniCompat.chestValuePanel(), event.x(), event.y())
                || !layout.clickReturnsToStorage(event.x(), event.y())) {
            return false;
        }
        OverlayActions.sendCommand(state, "storage");
        return true;
    }

    /**
     * On the live index page, left-clicking a page item navigates to that page.
     */
    private boolean handleIndexSlotClick(MouseButtonEvent event) {
        if (openKey.type() != StorageKey.Type.STORAGE_INDEX || event.button() != InputConstants.MOUSE_BUTTON_LEFT)
            return false;

        Slot slot = findHoveredContainerSlot(event.x(), event.y());
        if (slot == null || !slot.hasItem()) return false;

        Optional<StorageKey> key = StorageKey.fromIndexItem(slot.getItem().getHoverName());
        if (key.isEmpty()) return false;

        onPageCardClicked(key.get());
        return true;
    }

    /**
     * Off the index page, left-clicking the cached overview opens the clicked page, or /storage when no item is hit.
     */
    private boolean handleOverviewPanelClick(MouseButtonEvent event) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT
                || openKey.type() == StorageKey.Type.STORAGE_INDEX
                || !this.menu.getCarried().isEmpty()
                || !isOverOverviewPanel(event.x(), event.y())) {
            return false;
        }
        indexItemAt(event.x(), event.y()).ifPresentOrElse(
                this::onPageCardClicked,
                () -> OverlayActions.sendCommand(state, "storage"));
        return true;
    }

    /**
     * Real slot clicks (live page and player inventory). The screen's own mouseClicked runs its child loop
     * again before slot logic, so widgets hidden under what was clicked ({@code hidden}: RRV's under the overlay,
     * every widget under the centered page) are pulled out for the duration of the call.
     */
    private boolean dispatchToSlots(MouseButtonEvent event, boolean doubleClick, Predicate<GuiEventListener> hidden) {
        if (!(this instanceof IScreenAccessor accessor)) {
            return super.mouseClicked(event, doubleClick);
        }

        List<GuiEventListener> children = accessor.uilib$getChildren();
        List<GuiEventListener> pulled = new ArrayList<>();
        children.removeIf(c -> {
            if (hidden.test(c)) {
                pulled.add(c);
                return true;
            }
            return false;
        });
        try {
            return super.mouseClicked(event, doubleClick);
        } finally {
            children.addAll(pulled);
        }
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {

        var box = layout.getSearchBox();
        // Stops E from closing the overlay when searching
        if (SearchAutofocus.isFocused(this, box)) {
            // Enter or Esc leaves the search box; a second Esc closes the screen as usual.
            if (event.isEscape() || event.isConfirmation()) {
                SearchAutofocus.release(this, box);
                return true;
            }
            box.keyPressed(event);
            if (SearchAutofocus.shouldRelease(event, box)) SearchAutofocus.release(this, box);
            return true;
        }
        if (RRVCompat.isSearchBarFocused(this)) return super.keyPressed(event);
        if (CopyHighlight.isSearchKey(event)) {
            layout.searchFor(CopyHighlight.hovered());
            return true;
        }
        if (layout.handleNavigationKey(event)) return true;
        if (box != null && SearchAutofocus.shouldFocus(event, hoveredSlot() != null || !CopyHighlight.hovered().isEmpty())) {
            SearchAutofocus.focus(this, box);
            box.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private record SunkRrvRenderable(StorageContainerScreen screen, Renderable delegate) implements Renderable {
        //~ if >=26.4 'graphics, int mouseX, int mouseY, float a)' -> 'graphics)' {
        @Override
        public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        //~}
        }

        void extractInBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
            //? if <26.4 {
            if (screen.isInsideOverlay(mouseX, mouseY)) {
                delegate.extractRenderState(graphics, -9999, -9999, a);  // Suppress hover when covered by this screen
            } else {
                delegate.extractRenderState(graphics, mouseX, mouseY, a);
            }
            //?} else {
            /*if (screen.isInsideOverlay(mouseX, mouseY)) {
                graphics.extractWithoutMouse(() -> delegate.extractRenderState(graphics));
            } else {
                delegate.extractRenderState(graphics);
            }
            *///?}
        }
    }
}