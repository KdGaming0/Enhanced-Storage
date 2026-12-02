package com.github.kdgaming0.enhancedstorage.screen;

import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.gui.layer.LayerItems;
import com.github.kdgaming0.enhancedstorage.gui.layer.PageLayerCache;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/**
 * Decides when the cached drawing of the live slots ({@link PageLayerCache#SLOTS}) must be redrawn.
 * <p>
 * Every live slot runs vanilla's item drawing plus every other mod's slot hooks (slot text, rarity backgrounds,
 * decorations), which together cost more per frame than the rest of the overlay. Cached, they run only when the
 * {@link Key} changes (a server update, a local click, the carried item, search, highlight, slot positions) and
 * otherwise at most once per {@link #refreshMillis()}, so anything a mod draws on its own (a cooldown, a blinking
 * highlight) and glint still move, and nothing the key misses stays stale for longer than that.
 */
final class LiveSlotLayer {

    // Used when animated items are drawn live (Smooth): other mods' overlays still refresh 30 times a second.
    private static final long DEFAULT_REFRESH_MS = 1000 / 30;

    private @Nullable Key drawnFrom;
    private long drawnAt;
    private boolean animated;
    private boolean postponed;

    /**
     * Everything the slots' drawing depends on that can change without a slot packet. ItemStacks compare by identity:
     * a different carried stack means a different picture, and in-place count changes are in {@code carriedCount}.
     */
    record Key(int generation, int x0, int y0, int x1, int y1, Matrix3x2f pose, int stateId, int positions,
               int localChanges, ItemStack carried, int carriedCount, boolean searching, String query,
               ItemStack copyTarget) {
    }

    private static long refreshMillis() {
        long interval = EnhancedStorageConfig.animatedItemRefreshRate.intervalMillis;
        return interval > 0 ? interval : DEFAULT_REFRESH_MS;
    }

    boolean needsRedraw(Key key, GuiGraphicsExtractor main) {
        if (!key.equals(drawnFrom)) return true;
        // Smooth glint: a slot with glint must redraw every frame to keep it moving.
        if (animated && LayerItems.drawnLive()) return true;
        if (Util.getMillis() - drawnAt < refreshMillis()) return false;
        // A periodic refresh waits one frame rather than share it with an animated page redraw.
        if (!postponed && LayerItems.redrewThisFrame(main)) {
            postponed = true;
            return false;
        }
        return true;
    }

    void drawn(Key key, boolean animated) {
        this.drawnFrom = key;
        this.drawnAt = Util.getMillis();
        this.animated = animated;
        this.postponed = false;
    }
}
