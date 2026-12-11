package com.github.kdgaming0.enhancedstorage.screen;

import com.github.kdgaming0.enhancedstorage.util.ItemSearch;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * Search results for live container slots. A slot is only re-evaluated when its stack or the
 * query changes, since slots are checked every frame.
 */
final class LiveSlotSearch {

    private @Nullable Entry[] entries = new Entry[96];
    private String query = "";
    private String normalizedQuery = "";

    boolean matches(int slotIndex, ItemStack stack, String currentQuery) {
        if (!currentQuery.equals(query)) {
            Arrays.fill(entries, null);
            query = currentQuery;
            normalizedQuery = currentQuery.isBlank() ? "" : ItemSearch.normalizeQuery(currentQuery);
        }
        if (normalizedQuery.isEmpty()) return false;

        if (slotIndex < 0) return ItemSearch.matchesNormalized(stack, normalizedQuery);
        if (slotIndex >= entries.length) {
            entries = Arrays.copyOf(entries, Math.max(slotIndex + 16, entries.length * 2));
        }

        Entry entry = entries[slotIndex];
        if (entry == null || !ItemStack.matches(entry.stack(), stack)) {
            entry = new Entry(stack.copy(), ItemSearch.matchesNormalized(stack, normalizedQuery));
            entries[slotIndex] = entry;
        }
        return entry.match();
    }

    private record Entry(ItemStack stack, boolean match) {
    }
}