package com.github.kdgaming0.enhancedstorage.mixin;

import com.github.kdgaming0.enhancedstorage.gui.layout.Rect;
import com.github.kdgaming0.enhancedstorage.screen.IHighlightClipProvider;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenHighlightClipMixin {

    //? if <26.4 {
    @Shadow
    protected Slot hoveredSlot;

    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @WrapOperation(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractSlotHighlightBack(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"
            )
    )
    private void enhancedstorage$clipHighlightBack(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics,
                                                   Operation<Void> original) {
        Rect clip = enhancedstorage$highlightClip();
        if (clip == null) {
            original.call(screen, graphics);
            return;
        }
        graphics.enableScissor(clip.x() - leftPos, clip.y() - topPos, clip.right() - leftPos, clip.bottom() - topPos);
        try {
            original.call(screen, graphics);
        } finally {
            graphics.disableScissor();
        }
    }

    @WrapOperation(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractSlotHighlightFront(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"
            )
    )
    private void enhancedstorage$clipHighlightFront(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics,
                                                    Operation<Void> original) {
        Rect clip = enhancedstorage$highlightClip();
        if (clip == null) {
            original.call(screen, graphics);
            return;
        }
        graphics.enableScissor(clip.x() - leftPos, clip.y() - topPos, clip.right() - leftPos, clip.bottom() - topPos);
        try {
            original.call(screen, graphics);
        } finally {
            graphics.disableScissor();
        }
    }

    @Unique
    private @Nullable Rect enhancedstorage$highlightClip() {
        if (hoveredSlot == null || !(((Object) this) instanceof IHighlightClipProvider provider)) return null;
        return provider.enhancedstorage$getHighlightClip(hoveredSlot);
    }
    //?}
}
