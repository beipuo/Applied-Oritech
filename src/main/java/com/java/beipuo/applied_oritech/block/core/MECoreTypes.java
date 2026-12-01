package com.java.beipuo.applied_oritech.block.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;

import rearth.oritech.init.BlockEntitiesContent;

import com.java.beipuo.applied_oritech.mixin.BlockEntityTypeFieldAccessor;

/**
 * Lets ME core block entities extend Oritech's {@code MachineCoreEntity}, whose constructor hard-codes
 * {@code oritech:machine_core}.
 *
 * <p>The super constructor validates the block state against {@code getType()}, so our core blocks
 * are added to {@code MACHINE_CORE}'s valid blocks. Afterwards the subclass swaps the {@code type}
 * field to its own registered type. A {@code getType()} override alone is not enough: in 26.1.2
 * {@code BlockEntity#typeHolder()} reads the field directly.
 */
public final class MECoreTypes {

    /** Core blocks to add to Oritech's MACHINE_CORE type. Populated during registration. */
    public static final List<Supplier<? extends Block>> CORE_BLOCKS = new ArrayList<>();

    private MECoreTypes() {}

    public static void onAddBlocks(BlockEntityTypeAddBlocksEvent event) {
        if (CORE_BLOCKS.isEmpty()) return;
        event.modify(
                BlockEntitiesContent.MACHINE_CORE_ENTITY,
                CORE_BLOCKS.stream().map(Supplier::get).toArray(Block[]::new));
    }

    /** Call from the subclass constructor right after {@code super(pos, state)}. */
    public static void retype(BlockEntity entity, BlockEntityType<?> type) {
        ((BlockEntityTypeFieldAccessor) entity).applied_oritech$setType(type);
    }
}
