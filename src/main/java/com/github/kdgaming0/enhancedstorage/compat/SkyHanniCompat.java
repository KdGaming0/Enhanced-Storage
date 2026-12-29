package com.github.kdgaming0.enhancedstorage.compat;

import com.github.kdgaming0.enhancedstorage.EnhancedStorage;
import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.gui.layout.Rect;
import com.github.kdgaming0.enhancedstorage.screen.StorageContainerScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime bridge for the SkyHanni compat mixins (mixin/compat/SkyHanni*Mixin).
 * <p>
 * SkyHanni gates its chest features (Chest Value etc.) on the open screen being
 * the vanilla ContainerScreen. StorageContainerScreen extends uilib's container
 * screen instead, so those checks fail even though the ChestMenu underneath is
 * untouched. The mixins OR our screen into those checks and hand SkyHanni the
 * real container slots.
 * <p>
 * Every entry point is wrapped so a SkyHanni-side change degrades to a single
 * logged warning instead of a crash.
 */
public final class SkyHanniCompat {

    private static final Set<String> reportedFailures = ConcurrentHashMap.newKeySet();

    private static final String CHEST_VALUE = "at.hannibal2.skyhanni.features.inventory.ChestValue";
    private static final String RENDERABLE = "at.hannibal2.skyhanni.utils.renderables.Renderable";
    private static final String DUNGEON_API = "at.hannibal2.skyhanni.features.dungeon.DungeonApi";
    private static final String ESTIMATED_ITEM_VALUE = "at.hannibal2.skyhanni.features.misc.items.EstimatedItemValue";
    /**
     * Gap between the panel and the screen edge, and between the panel and the pages.
     */
    private static final int CHEST_VALUE_MARGIN = 4;
    /**
     * Space between the panel's edge and the list inside it.
     */
    private static final int CHEST_VALUE_PADDING = 5;
    /**
     * How long after SkyHanni last drew its list it still counts as showing.
     */
    private static final long CHEST_VALUE_SHOWN_MS = 500;
    private static final String CHEST_VALUE_EMPTY_TEXT = "Nothing to value on this page.";
    private static final boolean SKYHANNI_LOADED = FabricLoader.getInstance().isModLoaded("skyhanni");

    // Chest Value list placement: set while SkyHanni's ChestValue draws (see SkyHanniChestValuePositionMixin), and
    // where the storage screen wants it (screen coordinates; set by each layout).
    private static boolean drawingChestValue;
    private static int chestValueMinX;
    private static int chestValueRight;
    private static int chestValueY;
    private static int chestValueScreenHeight;
    // Whether the list has been measured during the current draw, and whether that worked. SkyHanni reads X and Y
    // (each maybe more than once) per draw; both go by the one measurement so they always agree.
    private static boolean chestValueMeasured;
    private static boolean chestValueMeasuredOk;
    // When SkyHanni last drew the list on our screen, the widest it has been since the storage menu opened, and its
    // current height (screen pixels, at SkyHanni's scale).
    private static long chestValueDrawnAt;
    private static int chestValueWidth;
    private static int chestValueHeight;
    private static int cachedEmptyTextWidth = -1;
    private static @Nullable List<?> lastMeasuredDisplay;
    private static int lastMeasuredSize = -1;
    private static long lastMeasuredAt;
    private static @Nullable AbstractContainerMenu cachedSlotsMenu;
    private static @Nullable List<Slot> cachedContainerSlots;
    private static boolean chestValueResolved;
    private static boolean chestValueFailed;
    private static @Nullable MethodHandle chestValueDisplay;
    private static @Nullable Object chestValueInstance;
    private static @Nullable MethodHandle chestValueConfig;
    private static @Nullable MethodHandle renderableWidth;
    private static @Nullable MethodHandle renderableHeight;
    private static @Nullable MethodHandle chestValueIsEnabled;
    private static @Nullable MethodHandle configPosition;
    private static @Nullable MethodHandle positionScale;
    // SkyHanni's other reasons to hide the list. Optional: when one can't be found, that check is skipped.
    private static @Nullable MethodHandle configEnableInDungeons;
    private static @Nullable Object dungeonApi;
    private static @Nullable MethodHandle inDungeon;
    private static @Nullable MethodHandle configShowDuringEiv;
    private static @Nullable Object estimatedItemValue;
    private static @Nullable MethodHandle eivShowing;

    private SkyHanniCompat() {
    }

    /**
     * true when the currently open screen is our storage screen.
     */
    public static boolean isStorageScreenOpen() {
        try {
            return Minecraft.getInstance().screen instanceof StorageContainerScreen;
        } catch (Throwable t) {
            reportFailure("isStorageScreenOpen", t);
            return false;
        }
    }

    /**
     * Container (non-player-inventory) slots of the open storage screen,
     * mirroring what SkyHanni's InventoryUtils.getItemsInOpenChestWithNull()
     * returns for a vanilla chest screen. Returns null when the storage screen
     * is not open (or on failure) so the caller keeps SkyHanni's original
     * behavior.
     */
    public static List<Slot> containerSlotsOfOpenStorageScreen() {
        try {
            Screen screen = Minecraft.getInstance().screen;
            if (!(screen instanceof StorageContainerScreen storageScreen)) {
                return null;
            }
            AbstractContainerMenu menu = storageScreen.getMenu();
            if (menu == cachedSlotsMenu && cachedContainerSlots != null) {
                return cachedContainerSlots;
            }
            List<Slot> all = menu.slots;
            List<Slot> slots = new ArrayList<>(Math.max(16, all.size() - 36));
            for (int i = 0; i < all.size(); i++) {
                Slot slot = all.get(i);
                if (!(slot.container instanceof Inventory)) {
                    slots.add(slot);
                }
            }
            cachedSlotsMenu = menu;
            cachedContainerSlots = slots;
            return slots;
        } catch (Throwable t) {
            reportFailure("containerSlotsOfOpenStorageScreen", t);
            return null;
        }
    }

    /**
     * Whether SkyHanni's Chest Value list goes beside the pages (our setting) rather than at SkyHanni's position.
     */
    private static boolean chestValueBesidePages() {
        return EnhancedStorageConfig.skyHanniChestValuePosition == EnhancedStorageConfig.SkyHanniChestValuePosition.BESIDE_PAGES;
    }

    /**
     * Whether SkyHanni's Chest Value may show on the storage screen at all (our setting isn't Hidden).
     */
    public static boolean chestValueAllowed() {
        return EnhancedStorageConfig.skyHanniChestValuePosition != EnhancedStorageConfig.SkyHanniChestValuePosition.HIDDEN;
    }

    /**
     * Whether the storage screen gets a Chest Value panel: SkyHanni is installed and would show Chest Value here (it's
     * turned on, we're in SkyBlock, and not in a dungeon unless it's allowed there), our setting is Beside Pages, and
     * nothing has failed.
     */
    private static boolean chestValuePanelEnabled() {
        if (!SKYHANNI_LOADED || chestValueFailed || !chestValueBesidePages() || !resolveChestValue()) return false;
        try {
            if (!(boolean) chestValueIsEnabled.invokeExact(chestValueInstance)) return false;
            return !hiddenInDungeon();
        } catch (Throwable e) {
            chestValueFailed = true;
            reportFailure("readChestValueEnabled", e);
            return false;
        }
    }

    private static boolean hiddenInDungeon() {
        if (inDungeon == null || configEnableInDungeons == null) return false;
        try {
            if (!(boolean) inDungeon.invokeExact(dungeonApi)) return false;
            return !(boolean) configEnableInDungeons.invokeExact(chestValueConfig.invokeExact(chestValueInstance));
        } catch (Throwable e) {
            inDungeon = null;
            reportFailure("readChestValueDungeon", e);
            return false;
        }
    }

    // Whether SkyHanni is hiding the list for now because an Estimated Item Value tooltip shows.
    private static boolean hiddenByEstimatedItemValue() {
        if (eivShowing == null || configShowDuringEiv == null) return false;
        try {
            if (!(boolean) eivShowing.invokeExact(estimatedItemValue)) return false;
            return !(boolean) configShowDuringEiv.invokeExact(chestValueConfig.invokeExact(chestValueInstance));
        } catch (Throwable e) {
            eivShowing = null;
            reportFailure("readChestValueEstimatedItemValue", e);
            return false;
        }
    }

    /**
     * Where the panel goes, from the storage screen's layout: its right side at {@code right} (the overlay's left edge
     * less the gap between overlay panels), never further left than {@code leftEdge} (the screen edge or another
     * mod's column), and level with the top of the pages, moved up if it would go past the bottom of the screen.
     */
    public static void placeChestValue(int leftEdge, int right, int top, int screenHeight) {
        chestValueMinX = leftEdge + CHEST_VALUE_MARGIN;
        chestValueRight = right;
        chestValueY = top;
        chestValueScreenHeight = screenHeight;
        cachedEmptyTextWidth = Minecraft.getInstance().font.width(CHEST_VALUE_EMPTY_TEXT);
    }

    /**
     * Forgets how wide the list has been, so the next storage screen sizes the panel afresh. Called when the storage
     * menu really closes, not on a page switch, so the pages don't move while switching.
     */
    public static void onStorageScreenClosed() {
        chestValueWidth = 0;
        lastMeasuredDisplay = null;
        lastMeasuredSize = -1;
        cachedSlotsMenu = null;
        cachedContainerSlots = null;
    }

    private static int chestValuePanelWidth() {
        int message = cachedEmptyTextWidth >= 0
                ? cachedEmptyTextWidth
                : (cachedEmptyTextWidth = Minecraft.getInstance().font.width(CHEST_VALUE_EMPTY_TEXT));
        return Math.max(chestValueWidth, message) + 2 * CHEST_VALUE_PADDING;
    }

    private static int chestValuePanelX(int panelWidth) {
        return Math.max(chestValueMinX, chestValueRight - panelWidth);
    }

    private static int chestValuePanelX() {
        return chestValuePanelX(chestValuePanelWidth());
    }

    private static int chestValuePanelHeight() {
        int content = chestValueListShowing() ? chestValueHeight : Minecraft.getInstance().font.lineHeight;
        return content + 2 * CHEST_VALUE_PADDING;
    }

    private static int chestValuePanelY(int panelHeight) {
        int lowest = chestValueScreenHeight - CHEST_VALUE_MARGIN - panelHeight;
        return Math.max(CHEST_VALUE_MARGIN, Math.min(chestValueY, lowest));
    }

    private static int chestValuePanelY() {
        return chestValuePanelY(chestValuePanelHeight());
    }

    // Whether SkyHanni drew its list recently. It skips frames now and then (an Estimated Item Value tooltip hides it),
    // so a short gap doesn't count as gone.
    private static boolean chestValueListShowing() {
        return Util.getMillis() - chestValueDrawnAt <= CHEST_VALUE_SHOWN_MS;
    }

    /**
     * Room the panel needs from the left edge it's placed against (its width plus a margin on both sides), or 0 when
     * there is no panel. The panel stays while the list comes and goes, and only ever grows, so the pages don't move
     * when switching pages.
     */
    public static int chestValueExtent() {
        if (!chestValuePanelEnabled()) return 0;
        return CHEST_VALUE_MARGIN + chestValuePanelWidth() + CHEST_VALUE_MARGIN;
    }

    /**
     * Screen bounds of the panel, or null when the storage screen has none.
     */
    public static @Nullable Rect chestValuePanel() {
        if (!isStorageScreenOpen() || !chestValuePanelEnabled()) return null;
        // Keep the list's space while an item tooltip hides it, rather than flashing the empty note.
        if (chestValueListShowing() && hiddenByEstimatedItemValue()) chestValueDrawnAt = Util.getMillis();
        int width = chestValuePanelWidth();
        int height = chestValuePanelHeight();
        return new Rect(chestValuePanelX(width), chestValuePanelY(height), width, height);
    }

    /**
     * The note shown in the panel when SkyHanni has no list for this page, or null while the list shows.
     */
    public static @Nullable String chestValueEmptyText() {
        return chestValueListShowing() ? null : CHEST_VALUE_EMPTY_TEXT;
    }

    public static int chestValuePadding() {
        return CHEST_VALUE_PADDING;
    }

    /**
     * Brackets SkyHanni's ChestValue.onChestGuiRender, which only gets to the position lookups below when it has a list
     * to draw.
     */
    public static void beginChestValueDraw() {
        if (chestValueBesidePages() && isStorageScreenOpen()) {
            drawingChestValue = true;
            chestValueMeasured = false;
        }
    }

    public static void endChestValueDraw() {
        drawingChestValue = false;
    }

    /**
     * Our X for the list while ChestValue draws on the storage screen with the setting on, else null so SkyHanni uses
     * its own. SkyHanni reads it for both where it draws and where the mouse is, so hovering and clicking follow.
     */
    public static @Nullable Integer chestValueAbsX() {
        if (!drawingChestValue || !measureChestValueOnce()) return null;
        return chestValuePanelX() + CHEST_VALUE_PADDING;
    }

    public static @Nullable Integer chestValueAbsY() {
        if (!drawingChestValue || !measureChestValueOnce()) return null;
        return chestValuePanelY() + CHEST_VALUE_PADDING;
    }

    private static boolean measureChestValueOnce() {
        if (!chestValueMeasured) {
            chestValueMeasured = true;
            chestValueMeasuredOk = noteChestValueDrawn();
        }
        return chestValueMeasuredOk;
    }

    // Records that the list is showing and how big it is, scaled like SkyHanni draws it. False when it can't be
    // measured: then there is no panel, so the list stays at SkyHanni's own position rather than over the pages.
    private static boolean noteChestValueDrawn() {
        if (chestValueFailed) return false;
        try {
            if (!resolveChestValue()) {
                chestValueFailed = true;
                return false;
            }
            List<?> display = (List<?>) chestValueDisplay.invokeExact();
            long now = Util.getMillis();
            if (display == lastMeasuredDisplay && display.size() == lastMeasuredSize && now - lastMeasuredAt < 250) {
                chestValueDrawnAt = now;
                return true;
            }
            int width = 0;
            int height = 0;
            for (int i = 0; i < display.size(); i++) {
                Object renderable = display.get(i);
                width = Math.max(width, (int) renderableWidth.invokeExact(renderable));
                // RenderUtils.renderRenderables steps each line down by its height + 1 for Chest Value.
                height += (int) renderableHeight.invokeExact(renderable) + 1;
            }
            Object position = configPosition.invokeExact(chestValueConfig.invokeExact(chestValueInstance));
            float scale = (float) positionScale.invokeExact(position);
            chestValueWidth = Math.max(chestValueWidth, (int) Math.ceil(width * scale));
            chestValueHeight = (int) Math.ceil(Math.max(0, height - 1) * scale);
            chestValueDrawnAt = now;
            lastMeasuredDisplay = display;
            lastMeasuredSize = display.size();
            lastMeasuredAt = now;
            return true;
        } catch (Throwable e) {
            chestValueFailed = true;
            reportFailure("measureChestValue", e);
            return false;
        }
    }

    private static boolean resolveChestValue() {
        if (chestValueResolved) return chestValueDisplay != null;
        chestValueResolved = true;
        Class<?> configClass;
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            Class<?> chestValue = Class.forName(CHEST_VALUE);
            Field display = chestValue.getDeclaredField("display");
            display.setAccessible(true);
            chestValueInstance = chestValue.getField("INSTANCE").get(null);
            Method configMethod = chestValue.getDeclaredMethod("getConfig");
            configMethod.setAccessible(true);
            configClass = configMethod.getReturnType();
            chestValueConfig = lookup.unreflect(configMethod).asType(MethodType.methodType(Object.class, Object.class));
            Method isEnabled = chestValue.getDeclaredMethod("isEnabled");
            isEnabled.setAccessible(true);
            chestValueIsEnabled = lookup.unreflect(isEnabled).asType(MethodType.methodType(boolean.class, Object.class));
            Method posMethod = configClass.getMethod("getPosition");
            configPosition = lookup.unreflect(posMethod).asType(MethodType.methodType(Object.class, Object.class));
            positionScale = lookup.unreflect(posMethod.getReturnType().getMethod("getEffectiveScale"))
                    .asType(MethodType.methodType(float.class, Object.class));
            Class<?> renderable = Class.forName(RENDERABLE);
            renderableWidth = lookup.unreflect(renderable.getMethod("getWidth"))
                    .asType(MethodType.methodType(int.class, Object.class));
            renderableHeight = lookup.unreflect(renderable.getMethod("getHeight"))
                    .asType(MethodType.methodType(int.class, Object.class));
            chestValueDisplay = lookup.unreflectGetter(display).asType(MethodType.methodType(List.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            reportFailure("resolveChestValue", e);
            return false;
        }
        resolveChestValueGates(configClass);
        return true;
    }

    private static void resolveChestValueGates(Class<?> config) {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        try {
            Class<?> dungeon = Class.forName(DUNGEON_API);
            dungeonApi = dungeon.getField("INSTANCE").get(null);
            configEnableInDungeons = lookup.unreflect(config.getMethod("getEnableInDungeons"))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            inDungeon = lookup.unreflect(dungeon.getMethod("inDungeon"))
                    .asType(MethodType.methodType(boolean.class, Object.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            inDungeon = null;
            reportFailure("resolveChestValueDungeon", e);
        }
        try {
            Class<?> eiv = Class.forName(ESTIMATED_ITEM_VALUE);
            estimatedItemValue = eiv.getField("INSTANCE").get(null);
            configShowDuringEiv = lookup.unreflect(config.getMethod("getShowDuringEstimatedItemValue"))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            eivShowing = lookup.unreflect(eiv.getMethod("isCurrentlyShowing"))
                    .asType(MethodType.methodType(boolean.class, Object.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            eivShowing = null;
            reportFailure("resolveChestValueEstimatedItemValue", e);
        }
    }

    /**
     * Logs a hook failure once per session instead of spamming or crashing. The hook keeps falling back to
     * SkyHanni's own behavior each time it fails.
     */
    public static void reportFailure(String hook, Throwable t) {
        if (reportedFailures.add(hook)) {
            EnhancedStorage.LOGGER.warn(
                    "SkyHanni compat hook '{}' failed; falling back to SkyHanni's own behavior. "
                            + "SkyHanni chest features may not show on Enhanced Storage screens. "
                            + "This usually means a SkyHanni update changed its internals.",
                    hook, t);
        }
    }
}
