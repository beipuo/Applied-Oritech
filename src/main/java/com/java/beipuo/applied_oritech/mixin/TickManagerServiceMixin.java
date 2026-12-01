package com.java.beipuo.applied_oritech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.me.service.TickManagerService;

import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicker;

/**
 * {@code InterfaceLogic} puts its node to sleep directly once its stocking plan is empty. On our
 * nodes that would also stop our machine polling, so the request is refused while our part of the
 * composite ticker wants to stay awake. The logic's own ticker still reports SLEEP, which the
 * composite combines with ours.
 */
@Mixin(value = TickManagerService.class, remap = false)
public abstract class TickManagerServiceMixin {
    @Inject(method = "sleepDevice", at = @At("HEAD"), cancellable = true)
    private void appliedOritech$keepAwake(IGridNode node, CallbackInfoReturnable<Boolean> cir) {
        if (node != null
                && node.getService(IGridTickable.class) instanceof AOGridTicker ticker
                && !ticker.canSleep()) {
            cir.setReturnValue(false);
        }
    }
}
