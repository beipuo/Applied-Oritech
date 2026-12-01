package com.java.beipuo.applied_oritech.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import rearth.oritech.block.entity.interaction.ShrinkerBlockEntity;

import com.java.beipuo.applied_oritech.blockentity.MEAddonBlockEntity;
import com.java.beipuo.applied_oritech.machine.AddonConsumption;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(ShrinkerBlockEntity.class)
public abstract class ShrinkerBlockEntityMixin implements AddonConsumption {
    @Unique private boolean appliedOritech$consumingAddons;

    @Override
    public boolean appliedOritech$isConsumingAddons() {
        return appliedOritech$consumingAddons;
    }

    @WrapOperation(
            method = "doShrink",
            at = @At(value = "INVOKE", target = "Ljava/util/List;reversed()Ljava/util/List;"))
    private List<BlockPos> appliedOritech$snapshotAddons(
            List<BlockPos> addons, Operation<List<BlockPos>> original) {
        return original.call(List.copyOf(addons));
    }

    @WrapOperation(
            method = "doShrink",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean appliedOritech$consumeAddon(
            Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        var wasConsuming = appliedOritech$consumingAddons;
        appliedOritech$consumingAddons = true;
        try {
            var addon = level.getBlockEntity(pos);
            if (addon instanceof MEAddonBlockEntity) {
                Block.dropResources(level.getBlockState(pos), level, pos, addon);
            }
            return original.call(level, pos, state, flags);
        } finally {
            appliedOritech$consumingAddons = wasConsuming;
        }
    }
}
