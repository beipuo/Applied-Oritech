package com.java.beipuo.applied_oritech.blockentity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.util.AECableType;
import appeng.me.helpers.IGridConnectedBlockEntity;

import rearth.oritech.block.blocks.addons.MachineAddonBlock;
import rearth.oritech.block.entity.addons.AddonBlockEntity;
import rearth.oritech.util.MachineAddonController;

import com.java.beipuo.applied_oritech.blockentity.grid.AOGridNodeHelper;
import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicker;
import com.java.beipuo.applied_oritech.blockentity.grid.AOGridTicking;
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
        this.grid = new AOGridNodeHelper<>(this, this::onGridChanged);
        this.mainNode = grid.node();
        // Merged with an AE2 logic ticker added later on the same node; see AOGridTicker.
        mainNode.addService(IGridTickable.class, new AOGridTicker(this::onGridTick));
    }

    /** Called when the grid this node belongs to changes. */
    protected void onGridChanged() {
    }

    /**
     * Periodic work scheduled by AE2's tick manager (rate {@value AOGridTicker#MIN_RATE} to
     * {@value AOGridTicker#MAX_RATE} ticks, or slower when combined with a logic ticker). Runs
     * whenever the node exists, also on a single-node grid that is not powered.
     */
    protected TickRateModulation onGridTick() {
        return TickRateModulation.IDLE;
    }

    /** Wakes this block's grid ticker so pending work runs now. */
    protected final void alertGridTicker() {
        AOGridTicking.alert(mainNode);
    }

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
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        super.saveAdditional(nbt, registries);
        mainNode.saveToNBT(nbt);
    }

    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        super.loadAdditional(nbt, registries);
        mainNode.loadFromNBT(nbt);
    }

    // ---- Oritech machine attachment -------------------------------------------------------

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
        if (isRemoved() || !getBlockState().getValue(MachineAddonBlock.ADDON_USED) || level == null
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
     * <p>Deliberately writes {@code amount} directly instead of calling
     * {@code DynamicEnergyStorage#extract}: that method is capped by {@code maxExtract}, which is
     * zero on machines that never push energy out, so extract() would always return 0. Oritech's
     * own machines pay for recipes the same way (see {@code MachineBlockEntity#tick}).
     *
     * @return true when the full cost was paid; false leaves the buffer untouched.
     */
    public boolean spendMachineEnergy(long cost) {
        if (cost <= 0) return true;

        var machine = getMachine();
        if (machine == null) return false;

        var storage = machine.getStorageForAddon();
        if (storage == null || storage.amount < cost) return false;

        storage.amount -= cost;
        if (machine instanceof net.minecraft.world.level.block.entity.BlockEntity entity) {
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
        return cost <= 0 || storage != null && storage.amount >= cost;
    }
}
