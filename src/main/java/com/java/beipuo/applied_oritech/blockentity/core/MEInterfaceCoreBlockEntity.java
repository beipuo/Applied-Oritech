package com.java.beipuo.applied_oritech.blockentity.core;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import appeng.api.inventories.ISegmentedInventory;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.helpers.InterfaceLogic;
import appeng.menu.locator.MenuLocators;

import com.java.beipuo.applied_oritech.AOConfig;
import com.java.beipuo.applied_oritech.AOContent;
import com.java.beipuo.applied_oritech.blockentity.behavior.InterfaceBehavior;
import com.java.beipuo.applied_oritech.blockentity.behavior.InterfaceBehaviorHost;

/**
 * ME Interface Core: a machine core that is also an AE2 interface, actively stocking the machine it
 * belongs to and optionally returning its outputs (see {@link InterfaceBehavior}).
 *
 * <p>Unlike the addon, the core supports a custom name (key {@code CustomName}), kept here so the
 * addon's saved data and behaviour are unchanged.
 */
public class MEInterfaceCoreBlockEntity extends MECoreBlockEntity
        implements InterfaceBehaviorHost, ISegmentedInventory, Nameable {

    private static final String CUSTOM_NAME = "CustomName";

    private final InterfaceLogic logic;
    private final InterfaceBehavior behavior;
    @Nullable private Component customName;

    public MEInterfaceCoreBlockEntity(BlockPos pos, BlockState state) {
        this(AOContent.ME_INTERFACE_CORE_ENTITY.get(), pos, state, 9);
    }

    protected MEInterfaceCoreBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state);
        this.logic = new InterfaceLogic(getMainNode(), this, state.getBlock().asItem(), slots);
        this.behavior = new InterfaceBehavior(this, getMainNode(), IActionSource.ofMachine(this));
        getMainNode().setIdlePowerUsage(AOConfig.upgradeIdlePower());
    }

    // ---- InterfaceLogicHost ----------------------------------------------------------------

    @Override
    public void openMEMenu(Player player) {
        openMenu(player, MenuLocators.forBlockEntity(this));
    }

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
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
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
    public InternalInventory getSubInventory(Identifier id) {
        return id.equals(UPGRADES) ? logic.getUpgrades() : null;
    }

    // ---- stocking / auto return ------------------------------------------------------------

    @Override
    protected TickRateModulation onGridTick(IGridNode node, int ticksSinceLastCall) {
        super.onGridTick(node, ticksSinceLastCall);
        return behavior.tick();
    }

    @Override
    public boolean isAutoReturn() {
        return behavior.isAutoReturn();
    }

    @Override
    public boolean toggleAutoReturn() {
        return behavior.toggleAutoReturn();
    }

    // ---- naming ----------------------------------------------------------------------------

    @Override
    public Component getName() {
        return customName != null ? customName : getBlockState().getBlock().getName();
    }

    @Override
    @Nullable
    public Component getCustomName() {
        return customName;
    }

    public void setCustomName(@Nullable Component name) {
        customName = name;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(
                    getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        if (customName != null) output.store(CUSTOM_NAME, ComponentSerialization.CODEC, customName);
        tag.merge(output.buildResult());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ---- persistence / drops ---------------------------------------------------------------

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        behavior.save(output);
        if (customName != null) output.store(CUSTOM_NAME, ComponentSerialization.CODEC, customName);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        behavior.load(input);
        customName = input.read(CUSTOM_NAME, ComponentSerialization.CODEC).orElse(null);
    }

    @Override
    protected void addAdditionalDrops(List<ItemStack> drops) {
        behavior.addDrops(drops);
    }

    @Override
    protected void clearLogicContent() {
        behavior.clearContent();
    }
}
