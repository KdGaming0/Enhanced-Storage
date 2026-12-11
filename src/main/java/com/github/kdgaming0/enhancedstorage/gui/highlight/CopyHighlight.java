package com.github.kdgaming0.enhancedstorage.gui.highlight;

import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

import static com.github.kdgaming0.enhancedstorage.EnhancedStorage.MOD_ID;

/**
 * Highlights every stack of the hovered item, including the hovered one, across cached pages, the live page and the inventory.
 */
public final class CopyHighlight {

    private static final int ITEM_SIZE = 16;
    private static final HighlightColor COLOR = new HighlightColor(0x33CCFF);
    private static final Identity NONE = new Identity("", null);
    private static final Map<ItemStack, Identity> IDENTITIES = new WeakHashMap<>();
    // Shared by every Enhanced Storage key; a category can only be registered once.
    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
    private static KeyMapping key;
    private static KeyMapping searchKey;
    private static ItemStack hovered = ItemStack.EMPTY;
    private static ItemStack target = ItemStack.EMPTY;
    private static boolean locked;
    private static boolean tooltipsHidden;

    private CopyHighlight() {
    }

    public static void register() {
        key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.enhanced_storage.highlight_copies",
                InputConstants.Type.KEYSYM, InputConstants.KEY_LALT, CATEGORY));
        searchKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.enhanced_storage.search_hovered",
                InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), CATEGORY));
    }

    public static void setTarget(ItemStack hovered) {
        CopyHighlight.hovered = hovered;
        boolean holdKey = EnhancedStorageConfig.highlightCopies == EnhancedStorageConfig.HighlightCopiesMode.HOLD_KEY;
        boolean active = switch (EnhancedStorageConfig.highlightCopies) {
            case OFF -> false;
            case ALWAYS -> true;
            case HOLD_KEY -> isKeyHeld();
        };
        tooltipsHidden = holdKey && active;
        if (!active) {
            target = ItemStack.EMPTY;
            locked = false;
            return;
        }
        if (locked) return;
        target = hovered;
        locked = holdKey && EnhancedStorageConfig.hidePagesWithoutCopies && !hovered.isEmpty();
    }

    public static ItemStack filterTarget() {
        return locked ? target : ItemStack.EMPTY;
    }

    public static boolean hidesTooltips() {
        return tooltipsHidden;
    }

    public static ItemStack target() {
        return target;
    }

    public static ItemStack hovered() {
        return hovered;
    }

    /**
     * Value-based identity of the current copy-highlight target, so layers don't redraw when hovering
     * between two different stacks of the same item.
     */
    public static Object targetIdentity() {
        return target.isEmpty() ? NONE : identity(target);
    }

    public static void clear() {
        hovered = ItemStack.EMPTY;
        target = ItemStack.EMPTY;
        locked = false;
        tooltipsHidden = false;
    }

    /**
     * True while there is an item whose copies are highlighted; check it before reading a stack just to test it.
     */
    public static boolean hasTarget() {
        return !target.isEmpty();
    }

    public static boolean isCopy(ItemStack stack) {
        return !target.isEmpty() && !stack.isEmpty() && sameItem(target, stack);
    }

    public static void draw(GuiGraphicsExtractor graphics, int itemX, int itemY) {
        graphics.fill(itemX, itemY, itemX + ITEM_SIZE, itemY + ITEM_SIZE,
                COLOR.get(EnhancedStorageConfig.copyHighlightColor, EnhancedStorageConfig.copyHighlightOpacity));
    }

    public static boolean sameItem(ItemStack a, ItemStack b) {
        Identity identityA = identity(a);
        Identity identityB = identity(b);
        if (identityA != NONE || identityB != NONE) return identityA.equals(identityB);
        return ItemStack.isSameItemSameComponents(a, b);
    }

    private static boolean isKeyHeld() {
        InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(key);
        return bound.getType() == InputConstants.Type.KEYSYM
                && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), bound.getValue());
    }

    public static boolean isSearchKey(KeyEvent event) {
        InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(searchKey);
        return bound.getType() == InputConstants.Type.KEYSYM && bound.getValue() == event.key();
    }

    private static Identity identity(ItemStack stack) {
        return IDENTITIES.computeIfAbsent(stack, s -> {
            CustomData data = s.get(DataComponents.CUSTOM_DATA);
            if (data == null) return NONE;
            CompoundTag tag = data.copyTag();
            String id = tag.getString("id").orElse("");
            return id.isEmpty() ? NONE : new Identity(id, variant(id, tag));
        });
    }

    private static @Nullable Object variant(String id, CompoundTag tag) {
        return switch (id) {
            case "PET" -> tag.getString("petInfo").map(CopyHighlight::petVariant).orElse(null);
            case "ENCHANTED_BOOK" -> tag.getCompound("enchantments").orElse(null);
            case "RUNE" -> tag.getCompound("runes").orElse(null);
            default -> null;
        };
    }

    private static String petVariant(String petInfo) {
        try {
            JsonObject json = JsonParser.parseString(petInfo).getAsJsonObject();
            return json.get("type").getAsString() + ":" + json.get("tier").getAsString();
        } catch (RuntimeException e) {
            return petInfo;
        }
    }

    private record Identity(String id, @Nullable Object variant) {
    }
}