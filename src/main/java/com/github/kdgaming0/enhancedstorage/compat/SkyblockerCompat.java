package com.github.kdgaming0.enhancedstorage.compat;

import com.github.kdgaming0.enhancedstorage.EnhancedStorage;
import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.storage.data.PageCache;
import com.github.kdgaming0.enhancedstorage.storage.data.StorageKey;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.text.NumberFormat;
import java.util.*;

/**
 * Page values for the $ button next to page titles, priced by Skyblocker.
 * <p>
 * Skyblocker's own Chest Value only runs on the vanilla chest screen, so it never appears on ours, and it can only
 * value the chest that is open. This adds up a page's saved items the same way Skyblocker values a plain chest
 * ({@code ChestValue.getChestValue}, type OTHER): each item with a SkyBlock id counts its networth for its stack
 * size, and the total is "incomplete" when any of them has no price. The items are what the page held when it was
 * last seen; the prices are Skyblocker's current ones.
 * <p>
 * Skyblocker is a compile-only dependency, so every reference to its classes stays behind {@link #LOADED}.
 * {@code NetworthCalculator} returns a type from a library nested in Skyblocker's jar, so that call is reflective. Any
 * failure logs once and hides the button for the rest of the session.
 */
public final class SkyblockerCompat {

    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("skyblocker");
    // Skyblocker refreshes its price data every few minutes; re-add a shown page now and then to follow it.
    private static final long REPRICE_MS = 60_000;
    // An incomplete total may only mean Skyblocker hadn't loaded its prices yet (e.g. right after joining).
    private static final long REPRICE_INCOMPLETE_MS = 5_000;
    // Used only if Skyblocker's own number formats can't be read.
    private static final NumberFormat SHORT_FALLBACK = Util.make(
            NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT), f -> f.setMaximumFractionDigits(1));
    private static final NumberFormat INTEGER_FALLBACK = NumberFormat.getIntegerInstance(Locale.US);

    private static boolean failed;
    private static @Nullable MethodHandle getItemNetworth;
    private static @Nullable MethodHandle networthPrice;
    private static final Map<StorageKey, Priced> values = new HashMap<>();

    /**
     * Worth of one page, in coins. Incomplete when some item had no price.
     */
    public record PageValue(long coins, boolean incomplete) {
    }

    private static final class Priced {
        final PageCache.CachedPage page;
        final PageValue value;
        final long at;
        @Nullable ChatFormatting cachedColor;
        @Nullable Component cachedShortText;

        Priced(PageCache.CachedPage page, PageValue value, long at) {
            this.page = page;
            this.value = value;
            this.at = at;
        }
    }

    private SkyblockerCompat() {
    }

    public static void clearCache() {
        values.clear();
    }

    /**
     * Whether pages get a $ button: Skyblocker is installed, the setting is on and nothing has failed.
     */
    public static boolean pageValueEnabled() {
        return LOADED && !failed && EnhancedStorageConfig.showPageValueButton;
    }

    /**
     * Value of the page's saved items, or empty when the page isn't saved or pricing failed. Re-added only when the
     * page's contents change or the last total is a minute old (a few seconds while it's incomplete), so it's cheap
     * to call every frame.
     */
    public static Optional<PageValue> pageValue(StorageKey key) {
        Priced priced = priced(key);
        return priced == null ? Optional.empty() : Optional.of(priced.value);
    }

    /**
     * Cached short form for the page title row, avoiding per-frame {@code NumberFormat} and {@code Component}
     * allocations on live/hovered cards.
     */
    public static Component shortTextFor(StorageKey key) {
        Priced priced = priced(key);
        if (priced == null) return Component.empty();
        ChatFormatting col = color(priced.value);
        if (priced.cachedShortText == null || priced.cachedColor != col) {
            priced.cachedColor = col;
            priced.cachedShortText = formatShort(priced.value, col);
        }
        return priced.cachedShortText;
    }

    private static @Nullable Priced priced(StorageKey key) {
        if (!pageValueEnabled()) return null;
        Optional<PageCache.CachedPage> page = PageCache.getInstance().get(key);
        if (page.isEmpty()) return null;

        long now = Util.getMillis();
        Priced priced = values.get(key);
        long maxAge = priced != null && priced.value.incomplete() ? REPRICE_INCOMPLETE_MS : REPRICE_MS;
        if (priced == null || priced.page != page.get() || now - priced.at > maxAge) {
            PageValue value = price(page.get().items());
            if (value == null) return null;
            priced = new Priced(page.get(), value, now);
            values.put(key, priced);
        }
        return priced;
    }

    /**
     * Short form for the page title row, like {@code 12.3M}, in Skyblocker's Chest Value colours.
     */
    public static Component shortText(PageValue value) {
        return formatShort(value, color(value));
    }

    private static Component formatShort(PageValue value, ChatFormatting col) {
        String text;
        try {
            text = de.hysky.skyblocker.utils.Formatters.SHORT_FLOAT_NUMBERS.format(value.coins());
        } catch (LinkageError | RuntimeException e) {
            text = SHORT_FALLBACK.format(value.coins());
        }
        return Component.literal(text).withStyle(col);
    }

    /**
     * Full form for the tooltip, like Skyblocker shows it: {@code 12,345,678 Coins}.
     */
    public static Component fullText(PageValue value) {
        String text;
        try {
            text = de.hysky.skyblocker.utils.Formatters.INTEGER_NUMBERS.format(value.coins());
        } catch (LinkageError | RuntimeException e) {
            text = INTEGER_FALLBACK.format(value.coins());
        }
        return Component.literal(text + " Coins").withStyle(color(value));
    }

    private static ChatFormatting color(PageValue value) {
        try {
            var config = de.hysky.skyblocker.config.SkyblockerConfigManager.get().uiAndVisuals.chestValue;
            ChatFormatting color = value.incomplete() ? config.incompleteColor : config.color;
            return color != null ? color : ChatFormatting.GOLD;
        } catch (LinkageError | RuntimeException e) {
            return ChatFormatting.GOLD;
        }
    }

    private static @Nullable PageValue price(List<ItemStack> items) {
        if (!resolve()) return null;
        try {
            double total = 0;
            boolean incomplete = false;
            for (ItemStack stack : items) {
                if (stack == null || stack.isEmpty()) continue;
                String apiId = ((de.hysky.skyblocker.injected.SkyblockerStack) (Object) stack).getSkyblockApiId();
                if (apiId == null || apiId.isEmpty()) continue;
                if (de.hysky.skyblocker.utils.ItemUtils.getItemPrice(apiId).isEmpty()) incomplete = true;
                Object result = getItemNetworth.invokeExact(stack, stack.getCount());
                total += (double) networthPrice.invokeExact(result);
            }
            return new PageValue((long) total, incomplete);
        } catch (Throwable e) {
            fail("pricing a page failed", e);
            return null;
        }
    }

    private static boolean resolve() {
        if (failed) return false;
        if (getItemNetworth != null) return true;
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            Class<?> calculator = Class.forName("de.hysky.skyblocker.utils.networth.NetworthCalculator");
            Method networth = calculator.getMethod("getItemNetworth", ItemStack.class, int.class);
            Method priceMethod = networth.getReturnType().getMethod("price");
            networthPrice = lookup.unreflect(priceMethod).asType(MethodType.methodType(double.class, Object.class));
            getItemNetworth = lookup.unreflect(networth).asType(MethodType.methodType(Object.class, ItemStack.class, int.class));
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            fail("Skyblocker's networth calculator wasn't found", e);
            return false;
        }
    }

    private static void fail(String what, Throwable t) {
        if (failed) return;
        failed = true;
        values.clear();
        EnhancedStorage.LOGGER.warn("Skyblocker page value: {}; hiding the page value button. "
                + "This usually means a Skyblocker update changed its internals.", what, t);
    }
}
