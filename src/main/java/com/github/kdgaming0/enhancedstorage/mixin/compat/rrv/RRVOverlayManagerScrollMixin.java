package com.github.kdgaming0.enhancedstorage.mixin.compat.rrv;

import cc.cassian.rrv.common.overlay.OverlayManager;
import com.github.kdgaming0.enhancedstorage.screen.StorageContainerScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * RRV hooks {@code ScreenMouseEvents.allowMouseScroll} before our screen's {@code mouseScrolled} and tests its
 * overlays' unclipped bounds, so a side panel or item list tucked behind the Storage Overlay would swallow scroll
 * input meant for our panels. Yield the scroll whenever the cursor is over our overlay.
 */
@Mixin(value = OverlayManager.class, remap = false)
public abstract class RRVOverlayManagerScrollMixin {

    @Inject(method = "scrollMouse", at = @At("HEAD"), cancellable = true)
    private void enhancedstorage$yieldScrollToOverlay(double mouseX, double mouseY, double scrolledX, double scrolledY,
                                                      CallbackInfoReturnable<Boolean> cir) {
        if (Minecraft.getInstance().screen instanceof StorageContainerScreen screen
                && screen.isInsideOverlay(mouseX, mouseY)) {
            cir.setReturnValue(false);
        }
    }
}
