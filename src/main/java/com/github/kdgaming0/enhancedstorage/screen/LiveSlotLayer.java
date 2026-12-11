package com.github.kdgaming0.enhancedstorage.screen;

import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.gui.layer.LayerItems;
import com.github.kdgaming0.enhancedstorage.gui.layer.PageLayerCache;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Decides when the cached drawing of the live slots ({@link PageLayerCache#SLOTS}) must be redrawn.
 * <p>
 * Every live slot runs vanilla's item drawing plus every other mod's slot hooks (slot text, rarity backgrounds,
 * decorations), which together cost more per frame than the rest of the overlay. Cached, they run only when the
 * key fields change (a server update, a local click, the carried item, search, highlight, slot positions) and
 * otherwise at most once per {@link #refreshMillis()}, so anything a mod draws on its own (a cooldown, a blinking
 * highlight) and glint still move, and nothing the key misses stays stale for longer than that.
 */
final class LiveSlotLayer {

    // Used when animated items are drawn live (Smooth): other mods' overlays still refresh 30 times a second.
    private static final long DEFAULT_REFRESH_MS = 1000 / 30;

    private boolean hasDrawn;
    private int generation;
    private int x0, y0, x1, y1;
    private final Matrix3x2f pose = new Matrix3x2f();
    private int stateId;
    private int positions;
    private int localChanges;
    private @Nullable ItemStack carried;
    private int carriedCount;
    private boolean searching;
    private @Nullable String query;
    private @Nullable Object copyTargetIdentity;

    private long drawnAt;
    private boolean animated;
    private boolean postponed;

    private static long refreshMillis() {
        long interval = EnhancedStorageConfig.animatedItemRefreshRate.intervalMillis;
        return interval > 0 ? interval : DEFAULT_REFRESH_MS;
    }

    boolean needsRedraw(int generation, int x0, int y0, int x1, int y1, Matrix3x2f pose,
                        int stateId, int positions, int localChanges,
                        ItemStack carried, int carriedCount, boolean searching, String query,
                        Object copyTargetIdentity, GuiGraphicsExtractor main) {
        if (!matches(generation, x0, y0, x1, y1, pose, stateId, positions, localChanges,
                carried, carriedCount, searching, query, copyTargetIdentity)) {
            return true;
        }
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

    private boolean matches(int generation, int x0, int y0, int x1, int y1, Matrix3x2f pose,
                            int stateId, int positions, int localChanges,
                            ItemStack carried, int carriedCount, boolean searching, String query,
                            Object copyTargetIdentity) {
        return hasDrawn
                && this.generation == generation
                && this.x0 == x0 && this.y0 == y0 && this.x1 == x1 && this.y1 == y1
                && this.stateId == stateId
                && this.positions == positions
                && this.localChanges == localChanges
                && this.carried == carried
                && this.carriedCount == carriedCount
                && this.searching == searching
                && Objects.equals(this.query, query)
                && Objects.equals(this.copyTargetIdentity, copyTargetIdentity)
                && this.pose.equals(pose);
    }

    void drawn(int generation, int x0, int y0, int x1, int y1, Matrix3x2f pose,
               int stateId, int positions, int localChanges,
               ItemStack carried, int carriedCount, boolean searching, String query,
               Object copyTargetIdentity, boolean animated) {
        this.hasDrawn = true;
        this.generation = generation;
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        this.pose.set(pose);
        this.stateId = stateId;
        this.positions = positions;
        this.localChanges = localChanges;
        this.carried = carried;
        this.carriedCount = carriedCount;
        this.searching = searching;
        this.query = query;
        this.copyTargetIdentity = copyTargetIdentity;
        this.drawnAt = Util.getMillis();
        this.animated = animated;
        this.postponed = false;
    }
}
