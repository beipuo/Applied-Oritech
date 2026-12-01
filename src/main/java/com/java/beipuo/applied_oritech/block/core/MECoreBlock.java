package com.java.beipuo.applied_oritech.block.core;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import appeng.items.tools.NetworkToolItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

import com.java.beipuo.applied_oritech.blockentity.core.MECoreBlockEntity;

import rearth.oritech.block.blocks.processing.MachineCoreBlock;

/**
 * An Oritech machine core with the quality of {@code machine_core_3} that also hosts an ME block entity.
 * Oritech accepts any {@link MachineCoreBlock} as a core, so no mixin is needed for multiblock formation.
 *
 * <p>While formed ({@link #USED}) the grid node connects on all six faces; see {@link #connectableSides}.
 */
public class MECoreBlock extends MachineCoreBlock {
    private final Supplier<? extends BlockEntityType<?>> blockEntityType;

    public MECoreBlock(Properties properties, Supplier<? extends BlockEntityType<?>> blockEntityType) {
        super(properties, 5.0F);
        this.blockEntityType = blockEntityType;
        registerDefaultState(defaultBlockState().setValue(ONLINE, false));
    }

    /** Whether the formed core has a powered, channelled grid node; drives the online badge. */
    public static final BooleanProperty ONLINE = BooleanProperty.create("online");

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ONLINE);
    }

    /** Online iff formed, attached to a controller and the grid node is online. */
    public static boolean computeOnline(boolean formed, boolean hasController, boolean nodeOnline) {
        return formed && hasController && nodeOnline;
    }

    /** Faces where the grid node connects: all six while formed ({@code used}), none otherwise. */
    public static Set<Direction> connectableSides(boolean used) {
        return used ? EnumSet.allOf(Direction.class) : EnumSet.noneOf(Direction.class);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide()) return;
        boolean changed = !oldState.is(this) || state.getValue(USED) != oldState.getValue(USED);
        if (changed && level.getBlockEntity(pos) instanceof MECoreBlockEntity be) {
            be.onFormedChanged();
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MECoreBlockEntity be) {
            be.dropLogicContents(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // ---- interaction ------------------------------------------------------------------------

    /** Where a right click on the core goes. */
    public enum UseRoute {
        /** Formed: open the core's AE2 menu, whichever face was clicked. */
        OPEN_ME,
        /** Not formed: plain parent behavior. */
        PARENT
    }

    public static UseRoute route(boolean used) {
        return used ? UseRoute.OPEN_ME : UseRoute.PARENT;
    }

    private static UseRoute route(BlockState state) {
        return route(state.getValue(USED));
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (route(state) != UseRoute.OPEN_ME) return super.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MECoreBlockEntity be) {
            be.openMEMenu(player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        // While formed, let the AE2 network tool act on any face; other items go to super (Oritech
        // forwarding, e.g. fluid containers). Renaming is handled by a RightClickBlock event.
        if (state.getValue(USED) && stack.getItem() instanceof NetworkToolItem) {
            return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    // ---- rendering --------------------------------------------------------------------------
    /**
     * Always a model. Oritech returns INVISIBLE while USED; we override so the badge layer stays visible.
     */
    @Override
    public net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.MODEL;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof MECoreBlockEntity core) core.serverTick();
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return blockEntityType.get().create(pos, state);
    }
}
