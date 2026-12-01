package com.java.beipuo.applied_oritech.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.helpers.patternprovider.PatternProviderTarget;

import com.java.beipuo.applied_oritech.blockentity.behavior.DirectPatternTargetHost;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/** Lets {@link DirectPatternTargetHost}s push into a target that is not an adjacent block. */
@Mixin(value = PatternProviderLogic.class, remap = false)
public abstract class PatternProviderLogicMixin {
    @Shadow @Final private PatternProviderLogicHost host;

    @Inject(method = "findAdapter", at = @At("HEAD"), cancellable = true)
    private void appliedOritech$directTarget(
            Direction side, CallbackInfoReturnable<PatternProviderTarget> cir) {
        if (host instanceof DirectPatternTargetHost direct)
            cir.setReturnValue(direct.directPatternTarget());
    }

    /** A neighbouring molecular assembler must not steal pushes meant for the machine. */
    @WrapOperation(
            method = "pushPattern",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/api/implementations/blockentities/ICraftingMachine;of(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Lappeng/api/implementations/blockentities/ICraftingMachine;"))
    private ICraftingMachine appliedOritech$skipAdjacentMachine(
            Level level, BlockPos pos, Direction side, Operation<ICraftingMachine> original) {
        if (host instanceof DirectPatternTargetHost) return null;
        return original.call(level, pos, side);
    }
}
