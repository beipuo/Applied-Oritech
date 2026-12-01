package com.java.beipuo.applied_oritech.blockentity;

import java.util.EnumSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.helpers.patternprovider.PatternProviderLogic;

import com.java.beipuo.applied_oritech.AOConfig;
import com.java.beipuo.applied_oritech.AOContent;
import com.java.beipuo.applied_oritech.blockentity.behavior.PatternBehaviorHost;
import com.java.beipuo.applied_oritech.blockentity.behavior.PatternPushBehavior;
import com.java.beipuo.applied_oritech.machine.OritechMachineLink;

/**
 * ME Pattern Provider Upgrade: makes the attached Oritech machine a crafting target for the ME
 * network, driven by a genuine {@link PatternProviderLogic} so patterns, blocking mode, priority
 * and the Pattern Access Terminal all behave exactly as they do on AE2's own block.
 *
 * <p><b>Pushing ingredients.</b> AE2 resolves its push target one block away and prefers the
 * {@code ME_STORAGE} capability over a plain item handler. We register that capability on Oritech
 * machines for the sides an upgrade occupies (see {@code AOCapabilities}), mapped onto recipe
 * input slots only, so ingredients can no longer land in a result slot.
 *
 * <p><b>Getting results back.</b> Oritech machines never push their outputs, so the upgrade sweeps
 * result slots into the network itself (see {@link PatternPushBehavior}), behind a per-block toggle.
 */
public class MEPatternProviderAddonBlockEntity extends MEAddonBlockEntity
        implements PatternBehaviorHost, net.minecraft.world.Nameable {

    private final PatternProviderLogic logic;
    private final PatternPushBehavior behavior;

    public MEPatternProviderAddonBlockEntity(BlockPos pos, BlockState state) {
        this(AOContent.ME_PATTERN_PROVIDER_UPGRADE_ENTITY.get(), pos, state, 9);
    }

    protected MEPatternProviderAddonBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state);
        this.logic = new PatternProviderLogic(getMainNode(), this, slots);
        this.behavior = new PatternPushBehavior(this, IActionSource.ofMachine(this));
        // Must follow the logic construction — see MEAddonBlockEntity#applyGroupFlags.
        applyGroupFlags();
        getMainNode().setIdlePowerUsage(AOConfig.upgradeIdlePower());
    }

    // ---- PatternProviderLogicHost ----------------------------------------------------------

    @Override
    public PatternProviderLogic getLogic() {
        return logic;
    }

    @Override
    public BlockEntity getBlockEntity() {
        return this;
    }

    /**
     * The sides AE2 may push ingredients towards: whichever of our six neighbours belongs to the
     * attached machine. Returns a fresh mutable set on every call because
     * {@code PatternProviderLogic#getActiveSides} removes entries from it.
     */
    @Override
    public EnumSet<Direction> getTargets() {
        if (!isNetworkOnline()) return EnumSet.noneOf(Direction.class);
        var machine = getMachine();
        var sides = OritechMachineLink.sidesFacingMachine(level, worldPosition,
                machine == null ? null : machine.getPosForAddon());
        var dock = getDock();
        if (dock != null) {
            for (var side : Direction.values()) {
                if (worldPosition.relative(side).equals(dock.getBlockPos())) sides.add(side);
            }
        }
        return sides;
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(getBlockState().getBlock());
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return new ItemStack(getBlockState().getBlock());
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        logic.onMainNodeStateChanged();
    }

    // ---- the output sweep ------------------------------------------------------------------

    @Override
    public boolean isAutoReturn() {
        return behavior.isAutoReturn();
    }

    @Override
    public boolean toggleAutoReturn() {
        var enabled = behavior.toggleAutoReturn();
        alertGridTicker();
        return enabled;
    }

    /** One-time pattern decode; must happen even before the upgrade reaches the dock's grid. */
    @Override
    protected void onServerTick() {
        behavior.ensurePatternsInitialised();
    }

    @Override
    protected appeng.api.networking.ticking.TickRateModulation onGridTick() {
        return behavior.tick();
    }

    // ---- naming ----------------------------------------------------------------------------

    public net.minecraft.network.chat.Component getName() {
        var customName = behavior.getCustomName();
        if (customName != null) return customName;
        var machine = getMachine();
        if (machine instanceof net.minecraft.world.Nameable nameable) return nameable.getName();
        if (machine != null && level != null) {
            return level.getBlockState(machine.getPosForAddon()).getBlock().getName();
        }
        return getBlockState().getBlock().getName();
    }

    @org.jetbrains.annotations.Nullable
    public net.minecraft.network.chat.Component getCustomName() {
        return behavior.getCustomName();
    }

    public void setCustomName(@org.jetbrains.annotations.Nullable net.minecraft.network.chat.Component name) {
        behavior.setCustomName(name);
    }

    @Override
    public appeng.api.implementations.blockentities.PatternContainerGroup getTerminalGroup() {
        var machine = getMachine();
        var icon = behavior.getCustomName() == null && machine != null && level != null
                ? AEItemKey.of(level.getBlockState(machine.getPosForAddon()).getBlock()) : getTerminalIcon();
        return new appeng.api.implementations.blockentities.PatternContainerGroup(icon, getName(), List.of());
    }

    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return behavior.getUpdateTag(registries);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        behavior.handleUpdateTag(tag, registries);
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    // ---- persistence ----------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        super.saveAdditional(nbt, registries);
        behavior.save(nbt, registries);
    }


    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        super.loadAdditional(nbt, registries);
        behavior.load(nbt, registries);
    }

    /** Encoded patterns and anything left in the return inventory must not be destroyed. */
    @Override
    public void addAdditionalDrops(List<ItemStack> drops) {
        behavior.addDrops(drops);
    }

    @Override
    public void clearLogicContent() {
        behavior.clearContent();
    }
}
