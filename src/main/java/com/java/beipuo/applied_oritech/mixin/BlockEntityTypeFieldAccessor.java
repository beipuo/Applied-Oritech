package com.java.beipuo.applied_oritech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Allows ME core entities to replace the type hard-coded by Oritech's MachineCoreEntity. */
@Mixin(BlockEntity.class)
public interface BlockEntityTypeFieldAccessor {

    @Mutable
    @Accessor("type")
    void applied_oritech$setType(BlockEntityType<?> type);
}
