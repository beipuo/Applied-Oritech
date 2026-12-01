package com.java.beipuo.applied_oritech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.java.beipuo.applied_oritech.blockentity.MEAddonBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(targets = "rearth.oritech.block.behavior.MachineAddonSplicerBehavior$AddonOperation")
public abstract class MachineAddonSplicerOperationMixin {
    @WrapOperation(
            method = "execute",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean appliedOritech$dropMEAddon(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            int flags,
            Operation<Boolean> original) {
        var addon = level.getBlockEntity(pos);
        if (addon instanceof MEAddonBlockEntity) {
            Block.dropResources(level.getBlockState(pos), level, pos, addon);
        }
        return original.call(level, pos, state, flags);
    }
}
