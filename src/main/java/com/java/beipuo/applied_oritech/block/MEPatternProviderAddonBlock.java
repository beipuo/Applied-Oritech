package com.java.beipuo.applied_oritech.block;

import java.util.List;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import appeng.menu.locator.MenuLocators;

import com.java.beipuo.applied_oritech.blockentity.MEAddonBlockEntity;
import com.java.beipuo.applied_oritech.blockentity.MEPatternProviderAddonBlockEntity;

public class MEPatternProviderAddonBlock extends MEAddonBlock {

    public MEPatternProviderAddonBlock(Properties settings) {
        super(settings);
    }

    @Override
    public @NotNull Class<? extends BlockEntity> getBlockEntityType() {
        return MEPatternProviderAddonBlockEntity.class;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MEPatternProviderAddonBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(
            Level level,
            BlockPos pos,
            BlockState state,
            @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()
                && level.getBlockEntity(pos)
                        instanceof MEPatternProviderAddonBlockEntity provider) {
            provider.setCustomName(stack.get(DataComponents.CUSTOM_NAME));
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        var drops = super.getDrops(state, builder);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY)
                        instanceof MEPatternProviderAddonBlockEntity provider
                && provider.hasCustomName()) {
            for (var stack : drops) {
                if (stack.is(asItem())) {
                    stack.set(DataComponents.CUSTOM_NAME, provider.getCustomName());
                }
            }
        }
        return drops;
    }

    @Override
    public void neighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block block,
            @Nullable Orientation orientation,
            boolean isMoving) {
        super.neighborChanged(state, level, pos, block, orientation, isMoving);
        if (!level.isClientSide()
                && level.getBlockEntity(pos)
                        instanceof MEPatternProviderAddonBlockEntity provider) {
            provider.getLogic().updateRedstoneState();
        }
    }

    @Override
    protected InteractionResult onUpgradeUsed(MEAddonBlockEntity upgrade, Player player) {
        if (!(upgrade instanceof MEPatternProviderAddonBlockEntity provider)) {
            return InteractionResult.PASS;
        }

        provider.openMenu(player, MenuLocators.forBlockEntity(provider));
        return InteractionResult.CONSUME;
    }
}
