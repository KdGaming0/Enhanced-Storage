package com.github.kdgaming0.enhancedstorage.storage.data;

import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.storage.io.ProfileScopedStore;
import net.minecraft.nbt.CompoundTag;

import java.util.Collections;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import static com.github.kdgaming0.enhancedstorage.EnhancedStorage.LOGGER;

/**
 * Per-page custom RGB colors chosen in edit mode. When set, a custom color overrides any automatic backpack color.
 */
public final class PageColors extends ProfileScopedStore {

    public static final int NO_COLOR = BackpackColor.NO_COLOR;

    private static final PageColors INSTANCE = new PageColors();

    private final Map<StorageKey, Integer> colors = new ConcurrentHashMap<>();
    private final AtomicInteger version = new AtomicInteger();

    private PageColors() {
        super("storage_colors.dat", 1);
    }

    public static PageColors getInstance() {
        return INSTANCE;
    }

    public int changeVersion() {
        return version.get();
    }

    public OptionalInt get(StorageKey key) {
        Integer value = colors.get(key);
        return value != null ? OptionalInt.of(value) : OptionalInt.empty();
    }

    /**
     * Primitive, zero-allocation version of {@link #effectiveColor(StorageKey)} for render hot paths.
     * Returns {@link #NO_COLOR} when the page has no color.
     */
    public int effectiveColorOrNone(StorageKey key) {
        if (!colors.isEmpty()) {
            Integer custom = colors.get(key);
            if (custom != null) return custom;
        }
        return EnhancedStorageConfig.followBackpackColor ? BackpackColor.forPageOrNone(key) : NO_COLOR;
    }

    public OptionalInt effectiveColor(StorageKey key) {
        int rgb = effectiveColorOrNone(key);
        return rgb != NO_COLOR ? OptionalInt.of(rgb) : OptionalInt.empty();
    }

    public void set(StorageKey key, int rgb) {
        int masked = rgb & 0xFFFFFF;
        Integer previous = colors.put(key, masked);
        if (previous == null || previous != masked) {
            version.incrementAndGet();
            markDirty();
        }
    }

    public void clear(StorageKey key) {
        if (colors.remove(key) != null) {
            version.incrementAndGet();
            markDirty();
        }
    }

    public void clearIf(Predicate<StorageKey> filter) {
        if (colors.keySet().removeIf(filter)) {
            version.incrementAndGet();
            markDirty();
        }
    }

    public Map<StorageKey, Integer> all() {
        return Collections.unmodifiableMap(colors);
    }

    @Override
    protected void writeTo(CompoundTag root) {
        colors.forEach((key, rgb) -> root.putInt(key.id(), rgb));
    }

    @Override
    protected void readFrom(CompoundTag root, int fileVersion) {
        for (String id : root.keySet()) {
            StorageKey.fromId(id).ifPresent(key ->
                    root.getInt(id).ifPresent(rgb -> colors.put(key, rgb & 0xFFFFFF)));
        }
        version.incrementAndGet();
        LOGGER.info("Loaded storage colors: {} entries (file version {})", colors.size(), fileVersion);
    }

    @Override
    protected void clearMemory() {
        colors.clear();
        version.incrementAndGet();
    }
}
