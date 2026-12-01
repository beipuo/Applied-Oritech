package com.java.beipuo.applied_oritech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.api.networking.IGridNodeService;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.me.ManagedGridNode;

import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicker;
import com.java.beipuo.applied_oritech.blockentity.grid.AOTickableNode;

/**
 * Lets our composite ticker absorb the {@link IGridTickable} that AE2 logic objects register, instead
 * of one overwriting the other (see {@link AOGridTicker}). Nodes without an installed ticker are
 * untouched.
 */
@Mixin(value = ManagedGridNode.class, remap = false)
public abstract class ManagedGridNodeMixin implements AOTickableNode {
    @Unique private AOGridTicker appliedOritech$ticker;

    @Override
    public void appliedOritech$installTicker(AOGridTicker ticker) {
        appliedOritech$ticker = ticker;
        ((IManagedGridNode) (Object) this).addService(IGridTickable.class, ticker);
    }

    @Inject(
            method =
                    "addService(Ljava/lang/Class;Lappeng/api/networking/IGridNodeService;)Lappeng/me/ManagedGridNode;",
            at = @At("HEAD"),
            cancellable = true)
    private void appliedOritech$absorbTicker(
            Class<?> serviceClass,
            IGridNodeService service,
            CallbackInfoReturnable<ManagedGridNode> cir) {
        var ticker = appliedOritech$ticker;
        if (ticker != null && serviceClass == IGridTickable.class && service != ticker) {
            ticker.setDelegate((IGridTickable) service);
            cir.setReturnValue((ManagedGridNode) (Object) this);
        }
    }
}
