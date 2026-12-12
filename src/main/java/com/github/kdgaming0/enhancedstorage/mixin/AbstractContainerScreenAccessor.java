package com.github.kdgaming0.enhancedstorage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

//? if >=26.4 {
/*import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
*///?}

@Mixin(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Mutable
    @Accessor("imageWidth")
    void enhancedstorage$setImageWidth(int value);

    @Mutable
    @Accessor("imageHeight")
    void enhancedstorage$setImageHeight(int value);

    //? if >=26.4 {
    /*@Accessor("slotGroups")
    List<SlotGroup> enhancedstorage$getSlotGroups();

    @Accessor("isQuickCrafting")
    boolean enhancedstorage$isQuickCrafting();

    @Invoker("updateQuickCrafting")
    void enhancedstorage$updateQuickCrafting(SlotWidget slot);
    *///?}
}
