package com.github.kdgaming0.enhancedstorage.storage.data;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;

public enum BackpackColor {

    WHITE(0xF9FFFE),
    LIGHT_GREY(0x9D9D97),
    GREY(0x474F52),
    BLACK(0x1D1D21),
    BROWN(0x835432),
    RED(0xB02E26),
    ORANGE(0xF9801D),
    YELLOW(0xFED83D),
    LIME(0x80C71F),
    GREEN(0x5E7C16),
    CYAN(0x169C9C),
    LIGHT_BLUE(0x3AB3DA),
    BLUE(0x3C44AA),
    PURPLE(0x8932B8),
    MAGENTA(0xC74EBD),
    PINK(0xF38BAA);

    public static final int NO_COLOR = -1;

    private static final String CUSTOM_DATA_KEY = "backpack_color";
    // In StorageKey.INDEX's cached 27-slot icon list, slots 0..8 are Ender Chests 1..9 and 9..26 are Backpacks 1..18.
    private static final int BACKPACK_SLOT_OFFSET = 9;
    private static final int MAX_BACKPACKS = 18;

    private static PageCache.@Nullable CachedPage cachedIndexPage;
    private static final int[] cachedColors = new int[MAX_BACKPACKS];

    static {
        Arrays.fill(cachedColors, NO_COLOR);
    }

    private final int rgb;

    BackpackColor(int rgb) {
        this.rgb = rgb;
    }

    public int rgb() {
        return rgb;
    }

    public static Optional<BackpackColor> fromName(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        String normalized = name.trim().toUpperCase(Locale.ROOT);
        if (normalized.equals("DEFAULT")) return Optional.empty();
        if (normalized.equals("GRAY")) return Optional.of(GREY);
        if (normalized.equals("LIGHT_GRAY")) return Optional.of(LIGHT_GREY);
        try {
            return Optional.of(BackpackColor.valueOf(normalized));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public static Optional<BackpackColor> fromStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return Optional.empty();
        return data.copyTag().getString(CUSTOM_DATA_KEY).flatMap(BackpackColor::fromName);
    }

    /**
     * Returns the dyed backpack RGB color for {@code key} from the cached storage index, or {@link #NO_COLOR}.
     * Parsed colors are cached per {@link PageCache.CachedPage} instance so render-path lookups do zero NBT copies
     * and zero allocations.
     */
    public static int forPageOrNone(StorageKey key) {
        if (key.type() != StorageKey.Type.BACKPACK) return NO_COLOR;
        int slot = key.page() - 1;
        if (slot < 0 || slot >= MAX_BACKPACKS) return NO_COLOR;

        PageCache.CachedPage indexPage = PageCache.getInstance().getOrNull(StorageKey.INDEX);
        if (indexPage != cachedIndexPage) {
            rebuildCache(indexPage);
        }
        return cachedColors[slot];
    }

    public static OptionalInt forPage(StorageKey key) {
        int rgb = forPageOrNone(key);
        return rgb != NO_COLOR ? OptionalInt.of(rgb) : OptionalInt.empty();
    }

    private static void rebuildCache(PageCache.@Nullable CachedPage indexPage) {
        cachedIndexPage = indexPage;
        Arrays.fill(cachedColors, NO_COLOR);
        if (indexPage == null) return;
        List<ItemStack> items = indexPage.items();
        int limit = Math.min(MAX_BACKPACKS, items.size() - BACKPACK_SLOT_OFFSET);
        for (int i = 0; i < limit; i++) {
            Optional<BackpackColor> color = fromStack(items.get(BACKPACK_SLOT_OFFSET + i));
            if (color.isPresent()) cachedColors[i] = color.get().rgb;
        }
    }

    static void clearCache() {
        cachedIndexPage = null;
        Arrays.fill(cachedColors, NO_COLOR);
    }
}
