package com.java.beipuo.applied_oritech.blockentity;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.inventories.ISegmentedInventory;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.util.AECableType;
import appeng.helpers.InterfaceLogic;

import com.java.beipuo.applied_oritech.AOConfig;
import com.java.beipuo.applied_oritech.AOContent;
import com.java.beipuo.applied_oritech.blockentity.behavior.InterfaceBehavior;
import com.java.beipuo.applied_oritech.blockentity.behavior.InterfaceBehaviorHost;

/**
 * ME Interface Upgrade: keeps a configured set of resources stocked in the attached Oritech machine's
 * input slots or fluid tank, and can request crafts from the network to refill them.
 *
 * <p>Backed by a real {@link InterfaceLogic}, so the configuration UI, fuzzy/crafting upgrade
 * cards, priority and crafting requests all work as on AE2's own interface.
 *
 * <p>One behaviour is inverted relative to AE2. A stock ME Interface is passive: it stocks resources
 * into an internal buffer and publishes that buffer as an {@code ME_STORAGE} capability for an
 * adjacent machine to pull from (see AE2's {@code InitCapabilityProviders}). Oritech machines never
 * pull from their neighbours, so a passive interface would sit there full while the machine starved.
 * This upgrade therefore pushes its stocked buffer into the machine itself (see {@link InterfaceBehavior}).
 */
public class MEInterfaceAddonBlockEntity extends MEAddonBlockEntity
        implements InterfaceBehaviorHost, ISegmentedInventory {

    private final InterfaceLogic logic;
    private final InterfaceBehavior behavior;

    public MEInterfaceAddonBlockEntity(BlockPos pos, BlockState state) {
        this(AOContent.ME_INTERFACE_UPGRADE_ENTITY.get(), pos, state, 9);
    }

    protected MEInterfaceAddonBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state);
        this.logic = new InterfaceLogic(getMainNode(), this, state.getBlock().asItem(), slots);
        this.behavior = new InterfaceBehavior(this, getMainNode(), IActionSource.ofMachine(this));
        // Must follow the logic construction — see MEAddonBlockEntity#applyGroupFlags.
        applyGroupFlags();
        getMainNode().setIdlePowerUsage(AOConfig.upgradeIdlePower());
    }

    // ---- InterfaceLogicHost ----------------------------------------------------------------

    @Override
    public InterfaceLogic getInterfaceLogic() {
        return logic;
    }

    @Override
    public BlockEntity getBlockEntity() {
        return this;
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return new ItemStack(getBlockState().getBlock());
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return logic.getCableConnectionType(dir);
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        if (getMainNode().hasGridBooted()) {
            logic.notifyNeighbors();
        }
    }

    @Override
    protected void onGridChanged() {
        logic.gridChanged();
    }

    /** Lets AE2's interface menu find the upgrade card slots. */
    @Nullable
    @Override
    public InternalInventory getSubInventory(ResourceLocation id) {
        return id.equals(UPGRADES) ? logic.getUpgrades() : null;
    }

    // ---- stocking the machine --------------------------------------------------------------

    @Override
    protected TickRateModulation onGridTick() {
        return behavior.tick();
    }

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

    /** Stocked items and installed upgrade cards must survive breaking the block. */
    @Override
    public void addAdditionalDrops(List<ItemStack> drops) {
        behavior.addDrops(drops);
    }

    @Override
    public void clearLogicContent() {
        behavior.clearContent();
    }
}
