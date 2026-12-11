package com.github.kdgaming0.enhancedstorage.gui.highlight;

import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.storage.data.PageCache;
import com.github.kdgaming0.enhancedstorage.storage.data.PageLayout;
import com.github.kdgaming0.enhancedstorage.storage.data.StorageKey;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ItemTotals {

    private static ItemStack countedTarget = ItemStack.EMPTY;
    private static @Nullable Object countedTargetIdentity;
    private static @Nullable StorageKey countedLiveKey;
    private static PageLayout.@Nullable Context countedContext;
    private static int countedLiveVersion = Integer.MIN_VALUE;
    private static int cachedCount;
    private static int liveCount;
    private static int total;
    private static @Nullable Screen totalScreen;
    private static boolean shownInTooltip;

    private ItemTotals() {
    }

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (total <= 0 || stack != CopyHighlight.target() || Minecraft.getInstance().screen != totalScreen) return;
            lines.add(Component.literal("Total: " + total + "×").withStyle(ChatFormatting.GRAY));
            shownInTooltip = true;
        });
    }

    public static void update(PageLayout.Context context, @Nullable StorageKey liveKey, Iterable<ItemStack> liveStacks) {
        shownInTooltip = false;
        ItemStack target = CopyHighlight.target();
        if (!EnhancedStorageConfig.showItemTotals || target.isEmpty()) {
            clear();
            return;
        }
        Object targetId = CopyHighlight.targetIdentity();
        if (!Objects.equals(targetId, countedTargetIdentity) || context != countedContext || !Objects.equals(liveKey, countedLiveKey)) {
            countedTarget = target;
            countedTargetIdentity = targetId;
            countedContext = context;
            countedLiveKey = liveKey;
            cachedCount = countCached(target, context, liveKey);
        }
        int count = cachedCount;
        for (ItemStack stack : liveStacks) {
            if (!stack.isEmpty() && CopyHighlight.sameItem(target, stack)) count += stack.getCount();
        }
        total = count;
        totalScreen = Minecraft.getInstance().screen;
    }

    /**
     * Zero-allocation live-slot update for {@code StorageContainerScreen}: skips scanning live slots when
     * neither the hovered item identity nor the container menu state has changed.
     */
    public static void updateSlots(PageLayout.Context context, @Nullable StorageKey liveKey,
                                   List<Slot> slots, int containerSlots, boolean countContainer, int liveVersion) {
        shownInTooltip = false;
        ItemStack target = CopyHighlight.target();
        if (!EnhancedStorageConfig.showItemTotals || target.isEmpty()) {
            clear();
            return;
        }
        Object targetId = CopyHighlight.targetIdentity();
        boolean targetChanged = !Objects.equals(targetId, countedTargetIdentity)
                || context != countedContext
                || !Objects.equals(liveKey, countedLiveKey);
        if (targetChanged) {
            countedTarget = target;
            countedTargetIdentity = targetId;
            countedContext = context;
            countedLiveKey = liveKey;
            cachedCount = countCached(target, context, liveKey);
            countedLiveVersion = Integer.MIN_VALUE;
        }
        if (targetChanged || liveVersion != countedLiveVersion) {
            countedLiveVersion = liveVersion;
            int live = 0;
            int start = countContainer ? 0 : containerSlots;
            for (int i = start; i < slots.size(); i++) {
                ItemStack stack = slots.get(i).getItem();
                if (!stack.isEmpty() && CopyHighlight.sameItem(target, stack)) live += stack.getCount();
            }
            liveCount = live;
        }
        total = cachedCount + liveCount;
        totalScreen = Minecraft.getInstance().screen;
    }

    public static void clear() {
        total = 0;
        cachedCount = 0;
        liveCount = 0;
        countedTarget = ItemStack.EMPTY;
        countedTargetIdentity = null;
        countedLiveVersion = Integer.MIN_VALUE;
        totalScreen = null;
    }

    public static void extractBox(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        if (total <= 0 || shownInTooltip) return;
        graphics.setTooltipForNextFrame(font, Component.literal(total + "×"), mouseX, mouseY);
    }

    private static int countCached(ItemStack target, PageLayout.Context context, @Nullable StorageKey liveKey) {
        int count = 0;
        for (Map.Entry<StorageKey, PageCache.CachedPage> entry : PageCache.getInstance().all().entrySet()) {
            StorageKey key = entry.getKey();
            if (!context.holds(key) || key.equals(liveKey)) continue;
            List<ItemStack> items = entry.getValue().items();
            for (ItemStack stack : items) {
                if (!stack.isEmpty() && CopyHighlight.sameItem(target, stack)) count += stack.getCount();
            }
        }
        return count;
    }
}
