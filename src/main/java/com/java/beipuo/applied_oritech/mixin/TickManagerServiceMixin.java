package com.java.beipuo.applied_oritech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.me.service.TickManagerService;

import com.java.beipuo.applied_oritech.blockentity.grid.CompositeGridTickable;

/**
 * {@code InterfaceLogic} calls {@code sleepDevice} on its node when its own stocking work is done.
 * On a node with a {@link CompositeGridTickable} that would also stop our polling of the Oritech
 * machine (auto return, pushing the buffer), which nothing would wake again. Our ticker never
 * sleeps, so explicit sleep requests are ignored for such nodes; the tick manager still slows the
 * node down to its maximum rate when both tickers report idle.
 */
@Mixin(value = TickManagerService.class, remap = false)
public abstract class TickManagerServiceMixin {
    @Inject(method = "sleepDevice", at = @At("HEAD"), cancellable = true)
    private void appliedOritech$keepCompositeAwake(
            IGridNode node, CallbackInfoReturnable<Boolean> cir) {
        if (node.getService(IGridTickable.class) instanceof CompositeGridTickable)
            cir.setReturnValue(false);
    }
}
