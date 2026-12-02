package com.github.kdgaming0.enhancedstorage.screen;

import com.daqem.uilib.gui.component.sprite.SpriteComponent;
import com.github.kdgaming0.enhancedstorage.gui.StorageOverlayLayout;
import com.github.kdgaming0.enhancedstorage.gui.component.page.PageCardComponent;
import com.github.kdgaming0.enhancedstorage.gui.component.page.StorageSlotComponent;
import com.github.kdgaming0.enhancedstorage.gui.layout.IndexGrid;
import com.github.kdgaming0.enhancedstorage.gui.layout.Rect;
import com.github.kdgaming0.enhancedstorage.storage.capture.MenuLayout;
import com.github.kdgaming0.enhancedstorage.storage.data.StorageKey;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import static com.github.kdgaming0.enhancedstorage.gui.StorageOverlayLayout.SLOT_SIZE;
import static com.github.kdgaming0.enhancedstorage.gui.component.page.StorageSlotComponent.ITEM_INSET;

/**
 * Moves the real container and inventory slots onto the overlay and records, per page slot,
 * the part that is visible inside the page viewport.
 *
 * <p>Slot coordinates are relative to (leftPos, topPos), because vanilla translates by that before
 * drawing slots. Clip rects are in screen space, because hover checks compare them to raw mouse
 * coordinates.</p>
 */
final class LiveSlotPlacer {

    // Hidden container slots (navigation rows, unused index rows) are moved here.
    private static final int PARKED = -9999;
    private static final int ITEM_SIZE = 16;

    private final ChestMenu menu;
    private final StorageOverlayLayout layout;
    private final boolean indexPage;
    // Runs every frame and on every hover check: lookups don't box, and while the layout is unchanged nothing is
    // allocated (the rects and the map are rebuilt only when a slot's position or clip changes).
    private final Long2ObjectOpenHashMap<Rect> clipRects = new Long2ObjectOpenHashMap<>();
    private @Nullable Rect[] slotClips = new Rect[0];
    private long[] slotKeys = new long[0];
    private boolean clipsChanged;
    private int positionVersion;
    // The container's slots are hidden while another page is opening (the menu is about to be replaced).
    private boolean containerHidden;

    private @Nullable Rect viewport;

    LiveSlotPlacer(ChestMenu menu, StorageOverlayLayout layout, StorageKey openKey) {
        this.menu = menu;
        this.layout = layout;
        this.indexPage = openKey.type() == StorageKey.Type.STORAGE_INDEX;
    }

    static boolean isParked(Slot slot) {
        return slot.y == PARKED;
    }

    private void park(Slot slot) {
        move(slot, PARKED, PARKED);
    }

    // Counts slot moves, so the cached slot drawing (LiveSlotLayer) knows when to redraw.
    private void move(Slot slot, int x, int y) {
        if (slot.x == x && slot.y == y) return;
        slot.x = x;
        slot.y = y;
        positionVersion++;
    }

    /**
     * Changes whenever a slot moved (or was parked) in a {@link #sync}.
     */
    int positionVersion() {
        return positionVersion;
    }

    private static long key(int x, int y) {
        return ((long) x << 32) | (y & 0xFFFFFFFFL);
    }

    /**
     * Visible part of the slot at these relative coordinates, or null if it isn't clipped.
     */
    @Nullable
    Rect clipAt(int slotX, int slotY) {
        return clipRects.get(key(slotX, slotY));
    }

    /**
     * Screen-space area the open page's slots are clipped to (the page grid, or the centered page) from the last sync,
     * or null on the storage index page.
     */
    @Nullable
    Rect viewport() {
        return viewport;
    }

    void sync(int offX, int offY) {
        viewport = null;
        clipsChanged = false;
        boolean hasClips = false;
        if (containerHidden) {
            parkContainerSlots();
        } else if (indexPage) {
            placeIndexSlots(offX, offY);
        } else {
            hasClips = placePageSlots(offX, offY);
        }
        if (!hasClips) {
            if (!clipRects.isEmpty()) clipRects.clear();
            if (slotClips.length != 0) {
                slotClips = new Rect[0];
                slotKeys = new long[0];
            }
        } else if (clipsChanged) {
            clipRects.clear();
            for (int i = 0; i < slotClips.length; i++) {
                if (slotClips[i] != null) clipRects.put(slotKeys[i], slotClips[i]);
            }
        }
        placePlayerSlots(offX, offY);
    }

    void setContainerHidden(boolean hidden) {
        this.containerHidden = hidden;
    }

    private void setClip(int i, int x, int y, int width, int height, long key) {
        Rect old = slotClips[i];
        if (old != null && slotKeys[i] == key && old.x() == x && old.y() == y && old.width() == width
                && old.height() == height) {
            return;
        }
        slotClips[i] = new Rect(x, y, width, height);
        slotKeys[i] = key;
        clipsChanged = true;
    }

    private void parkContainerSlots() {
        int containerSlots = MenuLayout.containerSlots(menu);
        for (int i = 0; i < containerSlots; i++) {
            park(menu.slots.get(i));
        }
    }

    // True if the page slots were placed with clip rects.
    private boolean placePageSlots(int offX, int offY) {
        // The page grid, or the centered page when the open page is shown in the middle of the screen.
        Rect view = layout.getOpenPageClip();
        if (view == null) return false;
        this.viewport = view;

        PageCardComponent openCard = layout.getOpenCard();
        if (openCard == null) {
            parkContainerSlots();
            return false;
        }

        int slotSize = openCard.slotSize();
        int inset = StorageSlotComponent.itemInset(slotSize);
        int originX = openCard.slotGridScreenX() + inset;
        int originY = openCard.slotGridScreenY() + inset;
        int pageWidth = openCard.slotsAcross();

        int containerSlots = MenuLayout.containerSlots(menu);
        if (slotClips.length != containerSlots) {
            slotClips = new Rect[containerSlots];
            slotKeys = new long[containerSlots];
            clipsChanged = true;
        }
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = menu.slots.get(i);

            // The top row holds the server's navigation buttons.
            if (i < MenuLayout.HEADER_SLOTS) {
                park(slot);
                continue;
            }

            int visible = i - MenuLayout.HEADER_SLOTS;
            int absX = originX + (visible % pageWidth) * slotSize;
            int absY = originY + (visible / pageWidth) * slotSize;
            move(slot, absX - offX, absY - offY);

            int left = Math.max(absX, view.x());
            int top = Math.max(absY, view.y());
            int right = Math.min(absX + ITEM_SIZE, view.right());
            int bottom = Math.min(absY + ITEM_SIZE, view.bottom());
            setClip(i, left, top, Math.max(0, right - left), Math.max(0, bottom - top), key(slot.x, slot.y));
        }
        return true;
    }

    private void placeIndexSlots(int offX, int offY) {
        SpriteComponent overview = layout.getOverviewPanel();

        if (overview == null) {
            // With the Storage Overview card disabled there is nowhere to show the index slots.
            parkContainerSlots();
            return;
        }

        int panelX = overview.getTotalX();
        int panelY = overview.getTotalY() + layout.getPanelContentTop();
        int containerSlots = MenuLayout.containerSlots(menu);
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = menu.slots.get(i);

            int visRow = MenuLayout.indexIconRow(i / MenuLayout.SLOTS_PER_ROW);
            if (visRow < 0) {
                park(slot);
                continue;
            }

            move(slot, panelX + IndexGrid.cellX(i % MenuLayout.SLOTS_PER_ROW) + ITEM_INSET - offX,
                    panelY + IndexGrid.rowY(visRow) + ITEM_INSET - offY);
        }
    }

    private void placePlayerSlots(int offX, int offY) {
        SpriteComponent inventory = layout.getPlayerInventoryPanel();
        int base = MenuLayout.containerSlots(menu);
        if (inventory == null) {
            // Inventory hidden until a page is open.
            for (int i = 0; i < MenuLayout.PLAYER_SLOTS; i++) park(menu.slots.get(base + i));
            return;
        }

        // Offsets follow the vanilla inventory texture: 3 main rows, then a gap, then the hotbar.
        int invX = inventory.getTotalX() + 8;
        int mainY = inventory.getTotalY() + layout.getPlayerInventoryContentTop() + 15;
        int hotbarY = mainY + 3 * SLOT_SIZE + 4;

        for (int i = 0; i < MenuLayout.PLAYER_SLOTS; i++) {
            Slot slot = menu.slots.get(base + i);
            int y = i < 27 ? mainY + (i / 9) * SLOT_SIZE : hotbarY;
            move(slot, invX + (i % 9) * SLOT_SIZE - offX, y - offY);
        }
    }
}