package com.java.beipuo.applied_oritech.blockentity.core;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.util.AECableType;
import appeng.me.helpers.IGridConnectedBlockEntity;

import rearth.oritech.block.blocks.processing.MachineCoreBlock;
import rearth.oritech.block.entity.MachineCoreEntity;
import rearth.oritech.util.MachineAddonController;

import com.java.beipuo.applied_oritech.block.core.MECoreBlock;
import com.java.beipuo.applied_oritech.block.core.MECoreTypes;
import com.java.beipuo.applied_oritech.blockentity.grid.AOGridNodeHelper;
import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicker;
import com.java.beipuo.applied_oritech.machine.MachinePushSource;
import com.java.beipuo.applied_oritech.machine.OritechMachineLink;

/**
 * Base block entity for ME machine cores: an Oritech machine core that also owns an AE2 grid node.
 *
 * <p>The node is exposed on all six faces while the core is part of a formed
 * multiblock ({@link MachineCoreBlock#USED}). The type is swapped after {@code super} so the save ID
 * is {@code applied_oritech:*} instead of {@code oritech:machine_core}.
 */
public abstract class MECoreBlockEntity extends MachineCoreEntity
        implements IInWorldGridNodeHost, IGridConnectedBlockEntity, MachinePushSource {

    protected final AOGridNodeHelper<MECoreBlockEntity> grid;

    protected MECoreBlockEntity(BlockEntityType<?> ownType, BlockPos pos, BlockState state) {
        super(pos, state);
        MECoreTypes.retype(this, ownType);
        this.grid =
                new AOGridNodeHelper<>(
                                this,
                                new ItemStack(state.getBlock()),
                                EnumSet.of(GridFlags.REQUIRE_CHANNEL),
                                this::onGridChanged)
                        .inWorld(true)
                        .tickable(this::onGridTick)
                        .onReady(this::onNodeReady);
        grid.setExposedSides(exposedSides());
    }

    /** Called when the grid this node belongs to changes. */
    protected void onGridChanged() {}

    /**
     * Opens this core's AE2 menu (server side). Subclasses route through their logic host's
     * {@code openMenu}, so ExtendedAE variants override that to open their own menus.
     */
    public abstract void openMEMenu(Player player);

    /** Called after the main grid node is created. */
    protected void onNodeReady() {}

    protected final void alertGridTicker() {
        AOGridTicker.alert(getMainNode());
    }

    /** Refresh the visual state on the grid tick, outside block-state and node callbacks. */
    protected TickRateModulation onGridTick(IGridNode node, int ticksSinceLastCall) {
        updateOnlineState();
        return TickRateModulation.IDLE;
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        alertGridTicker();
    }

    @Override
    public void setControllerPos(BlockPos pos) {
        super.setControllerPos(pos);
        alertGridTicker();
    }

    private void updateOnlineState() {
        if (level == null || level.isClientSide() || isRemoved()) return;
        var node = getMainNode().getNode();
        // Same visual-status check as MEDockBlockEntity: power and channels, no boot flicker.
        var online = computeOnline(isFormed(), machine() != null, node != null && node.isOnline());
        var state = getBlockState();
        if (state.hasProperty(MECoreBlock.ONLINE) && state.getValue(MECoreBlock.ONLINE) != online) {
            level.setBlock(
                    worldPosition,
                    state.setValue(MECoreBlock.ONLINE, online),
                    Block.UPDATE_CLIENTS);
        }
    }

    /** Delegates to {@link MECoreBlock#computeOnline}. */
    public static boolean computeOnline(boolean formed, boolean hasController, boolean nodeOnline) {
        return MECoreBlock.computeOnline(formed, hasController, nodeOnline);
    }

    /** AE2-held contents (patterns, stock, upgrade cards) that must drop when the core is broken. */
    protected void addAdditionalDrops(List<ItemStack> drops) {}

    /** Empties the AE2-held contents after they were dropped. */
    protected void clearLogicContent() {}

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            var drops = new ArrayList<ItemStack>();
            addAdditionalDrops(drops);
            for (var drop : drops) {
                Containers.dropItemStack(
                        level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
            }
            clearLogicContent();
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ---- formed state / exposed faces ------------------------------------------------------

    public boolean isFormed() {
        var state = getBlockState();
        return state.hasProperty(MachineCoreBlock.USED) && state.getValue(MachineCoreBlock.USED);
    }

    /** Faces that carry the grid node: all six while formed, none otherwise. */
    public Set<Direction> exposedSides() {
        return MECoreBlock.connectableSides(isFormed());
    }

    private static boolean used(BlockState state) {
        return state.hasProperty(MachineCoreBlock.USED) && state.getValue(MachineCoreBlock.USED);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        var old = getBlockState();
        super.setBlockState(state);
        // Only USED changes affect connectivity; other property changes (e.g. ONLINE) are ignored.
        if (level != null && !level.isClientSide() && !isRemoved() && used(old) != used(state)) {
            onFormedChanged();
        }
    }

    /** Recomputes exposed faces and machine caches after the formed state or neighbors changed. */
    public void onFormedChanged() {
        resetCaches();
        grid.setExposedSides(exposedSides());
        setChanged();
        alertGridTicker();
    }

    // ---- AE2 node ---------------------------------------------------------------------------

    @Override
    public IManagedGridNode getMainNode() {
        return grid.node();
    }

    @Override
    public void saveChanges() {
        setChanged();
    }

    @Override
    @Nullable
    public IGridNode getGridNode(Direction dir) {
        return exposedSides().contains(dir) ? getMainNode().getNode() : null;
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return exposedSides().contains(dir) ? AECableType.SMART : AECableType.NONE;
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        grid.onClearRemoved();
        grid.setExposedSides(exposedSides());
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        grid.onRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        grid.onRemoved();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        grid.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        grid.load(input);
    }

    // ---- MachinePushSource ------------------------------------------------------------------

    @Override
    @Nullable
    public BlockPos controllerPos() {
        return isFormed() ? getControllerPos() : null;
    }

    @Nullable
    private MachineAddonController machine() {
        var pos = controllerPos();
        if (isRemoved() || pos == null || level == null || !level.hasChunkAt(pos)) return null;
        return level.getBlockEntity(pos) instanceof MachineAddonController m ? m : null;
    }

    @Override
    @Nullable
    public OritechMachineLink getMachineLink() {
        var pos = controllerPos();
        return pos == null ? null : OritechMachineLink.resolve(level, pos);
    }

    @Override
    public boolean spendMachineEnergy(long cost) {
        if (cost <= 0) return true;
        var machine = machine();
        if (machine == null) return false;
        var storage = machine.getStorageForAddon();
        if (storage == null || storage.energy < cost) return false;
        storage.set(storage.energy - cost);
        if (machine instanceof BlockEntity entity) entity.setChanged();
        return true;
    }

    @Override
    public boolean hasMachineEnergy(long cost) {
        var machine = machine();
        if (machine == null) return false;
        var storage = machine.getStorageForAddon();
        return cost <= 0 || storage != null && storage.energy >= cost;
    }

    @Override
    public boolean isNetworkOnline() {
        return getMainNode().isOnline();
    }

    @Override
    public Level getLevel() {
        return level;
    }
}
