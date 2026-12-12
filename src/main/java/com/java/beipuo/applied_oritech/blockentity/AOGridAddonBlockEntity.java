package com.java.beipuo.applied_oritech.blockentity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.util.AECableType;
import appeng.me.helpers.IGridConnectedBlockEntity;

import rearth.oritech.block.blocks.addons.MachineAddonBlock;
import rearth.oritech.block.entity.addons.AddonBlockEntity;
import rearth.oritech.util.MachineAddonController;

import com.java.beipuo.applied_oritech.blockentity.grid.AOGridNodeHelper;
import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicker;
import com.java.beipuo.applied_oritech.machine.AddonConsumption;
import com.java.beipuo.applied_oritech.machine.MachinePushSource;
import com.java.beipuo.applied_oritech.machine.OritechMachineLink;

/**
 * Base for every block in this mod: an Oritech machine addon that also owns an AE2 grid node.
 *
 * <p>Oritech's {@link AddonBlockEntity} and AE2's {@code AENetworkedBlockEntity} are both
 * concrete classes, so nothing can inherit from both. We extend the Oritech side — that is what
 * makes a machine's addon scan claim the block and hand us a controller position — and
 * re-implement the node lifecycle that AE2's base class would otherwise provide, by implementing
 * {@link IGridConnectedBlockEntity}.
 *
 * <p>Node configuration is deliberately left to each subclass's constructor rather than an
 * overridable hook called from here: AE2's logic classes call {@code setFlags} themselves from
 * their own constructors, so the flags have to be applied after the subclass fields exist.
 */
public abstract class AOGridAddonBlockEntity extends AddonBlockEntity
        implements IGridConnectedBlockEntity, MachinePushSource {

    private final AOGridNodeHelper<AOGridAddonBlockEntity> grid;
    private final IManagedGridNode mainNode;

    protected AOGridAddonBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.grid =
                new AOGridNodeHelper<>(this, this::onGridChanged)
                        .tickable(this::onGridTick)
                        .onReady(this::onNodeReady);
        this.mainNode = grid.node();
    }

    /**
     * Periodic work, scheduled by AE2's tick manager (see {@link AOGridTicker}). Runs whenever the
     * node exists: an unconnected node still sits on its own one-node grid, which AE2 ticks too.
     */
    protected TickRateModulation onGridTick(IGridNode node, int ticksSinceLastCall) {
        return TickRateModulation.IDLE;
    }

    /** Called once, right after the grid node has been created. */
    protected void onNodeReady() {}

    /** Schedules {@link #onGridTick} for the next game tick. */
    protected final void alertGridTicker() {
        AOGridTicker.alert(getMainNode());
    }

    /** Called when the grid this node belongs to changes. */
    protected void onGridChanged() {}

    @Override
    public final IManagedGridNode getMainNode() {
        return mainNode;
    }

    @Override
    public void saveChanges() {
        setChanged();
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.SMART;
    }

    /**
     * AE2's default {@code getGridNode(Direction)}, for subclasses that override it: Java only
     * allows the {@code Interface.super} call from the class that names the interface.
     */
    @Nullable
    protected final IGridNode defaultGridNode(Direction dir) {
        return IGridConnectedBlockEntity.super.getGridNode(dir);
    }

    // ---- node lifecycle --------------------------------------------------------------------

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        // AE2 requires create() to run in a ticking chunk, never during load. This mirrors
        // what AEBaseBlockEntity does via scheduleInit()/onReady().
        grid.onClearRemoved();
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

    // ---- Oritech machine attachment -------------------------------------------------------
    /** Oritech calls this when a machine claims this addon. */
    @Override
    public void setControllerPos(BlockPos pos) {
        super.setControllerPos(pos);
        alertGridTicker();
    }

    /** Oritech flips {@code ADDON_USED} when a machine claims or releases its addons. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        var old = getBlockState();
        super.setBlockState(state);
        if (level != null
                && !level.isClientSide()
                && !isRemoved()
                && old.hasProperty(MachineAddonBlock.ADDON_USED)
                && state.hasProperty(MachineAddonBlock.ADDON_USED)
                && old.getValue(MachineAddonBlock.ADDON_USED)
                        != state.getValue(MachineAddonBlock.ADDON_USED)) {
            alertGridTicker();
        }
    }

    /**
     * Whether a machine's addon scan has claimed this block. Until then {@link #getControllerPos()}
     * points at a stale or zero offset and must not be trusted.
     */
    public boolean isAttachedToMachine() {
        return getBlockState().getValue(MachineAddonBlock.ADDON_USED);
    }

    /** The Oritech machine controlling this addon, or null when unattached. */
    @Nullable
    public MachineAddonController getMachine() {
        if (isRemoved()
                || !getBlockState().getValue(MachineAddonBlock.ADDON_USED)
                || level == null
                || !level.hasChunkAt(getControllerPos())) return null;
        return level.getBlockEntity(getControllerPos()) instanceof MachineAddonController machine
                        && machine.getConnectedAddons().contains(worldPosition)
                ? machine
                : null;
    }

    /** A resolved input/output slot view of the attached machine, or null when unavailable. */
    @Nullable
    public OritechMachineLink getMachineLink() {
        var machine = getMachine();
        return machine == null ? null : OritechMachineLink.resolve(level, machine.getPosForAddon());
    }

    /**
     * Spends Oritech RF from the attached machine's buffer.
     *
     * <p>Uses the internal energy setter because external extraction is capped by
     * {@code maxExtract}, which is zero on machines that never push energy out.
     *
     * @return true when the full cost was paid; false leaves the buffer untouched.
     */
    public boolean spendMachineEnergy(long cost) {
        if (cost <= 0) return true;

        var machine = getMachine();
        if (machine == null) return false;

        var storage = machine.getStorageForAddon();
        if (storage == null || storage.energy < cost) return false;

        storage.set(storage.energy - cost);
        if (machine instanceof BlockEntity entity) {
            entity.setChanged();
        }
        return true;
    }

    @Override
    @Nullable
    public BlockPos controllerPos() {
        return isAttachedToMachine() ? getControllerPos() : null;
    }

    /** Whether this block's own grid node is online; subclasses may apply stricter checks. */
    @Override
    public boolean isNetworkOnline() {
        return getMainNode().isOnline();
    }

    @Override
    public boolean hasMachineEnergy(long cost) {
        var machine = getMachine();
        if (machine == null) return false;
        var storage = machine.getStorageForAddon();
        return cost <= 0 || storage != null && storage.energy >= cost;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            var machine = getMachine();
            if (machine != null
                    && !(machine instanceof AddonConsumption consumption
                            && consumption.appliedOritech$isConsumingAddons())) {
                machine.initAddons(pos);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }
}
