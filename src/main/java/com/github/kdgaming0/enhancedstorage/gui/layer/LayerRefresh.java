package com.github.kdgaming0.enhancedstorage.gui.layer;

import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Decides when one owner's {@link PageLayerCache} layer must be redrawn. The owner describes everything its layer
 * shows as a key (compared with {@code equals}); any difference means the layer is out of date.
 */
public final class LayerRefresh {

    // Redraws the layer now and then even when nothing it tracks changed, so anything missed can't stay stale.
    private static final long SAFETY_REFRESH_MS = 1000;
    private static int nextStagger;

    // Stagger owners by 180 ms so the page grid, nav list and overview don't all redraw on the same frame at 1 Hz.
    private final long safetyRefreshMs = SAFETY_REFRESH_MS + (nextStagger++ & 3) * 180L;
    private @Nullable Object drawnFrom;
    private long drawnAt;
    private boolean animated;

    /**
     * True when the layer no longer matches {@code key}, or is due for a safety redraw.
     */
    public boolean needsRedraw(Object key) {
        return !key.equals(drawnFrom) || isDue();
    }

    /**
     * Zero-allocation check for owners that compare their own key fields directly.
     */
    public boolean isDue() {
        long age = Util.getMillis() - drawnAt;
        // Animated items are drawn live on top of the layer (LayerItems). Should one still end up inside it, keep it
        // moving at the glint rate rather than freezing it until the safety refresh.
        return age >= safetyRefreshMs
                || (animated && age >= EnhancedStorageConfig.animatedItemRefreshRate.intervalMillis);
    }

    /**
     * Records a redraw from {@code key}; {@code animated} is what {@link PageLayerCache#endLayer} returned.
     */
    public void drawn(Object key, boolean animated) {
        this.drawnFrom = key;
        markDrawn(animated);
    }

    public void markDrawn(boolean animated) {
        this.drawnAt = Util.getMillis();
        this.animated = animated;
    }
}
