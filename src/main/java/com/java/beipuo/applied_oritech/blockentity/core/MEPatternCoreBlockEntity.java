package com.java.beipuo.applied_oritech.blockentity.core;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import appeng.api.config.Actionable;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderTarget;
import appeng.menu.locator.MenuLocators;

import com.java.beipuo.applied_oritech.AOConfig;
import com.java.beipuo.applied_oritech.AOContent;
import com.java.beipuo.applied_oritech.blockentity.behavior.DirectPatternTargetHost;
import com.java.beipuo.applied_oritech.blockentity.behavior.PatternBehaviorHost;
import com.java.beipuo.applied_oritech.blockentity.behavior.PatternPushBehavior;
import com.java.beipuo.applied_oritech.machine.OritechPatternInputStorage;

/**
 * ME Pattern Core: a machine core that is also an AE2 pattern provider for the machine it belongs to.
 *
 * <p>AE2 normally pushes into the block next to a provider. A core sits inside the machine, so it
 * instead pushes straight into the controller's recipe input slots through an
 * {@link OritechPatternInputStorage} (see {@link DirectPatternTargetHost}).
 */
public class MEPatternCoreBlockEntity extends MECoreBlockEntity
        implements PatternBehaviorHost, DirectPatternTargetHost, Nameable {

    private final PatternProviderLogic logic;
    private final PatternPushBehavior behavior;
    private final IActionSource actionSource;
    private final MEStorage machineInput;

    public MEPatternCoreBlockEntity(BlockPos pos, BlockState state) {
        this(AOContent.ME_PATTERN_CORE_ENTITY.get(), pos, state, 9);
    }

    protected MEPatternCoreBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state);
        this.logic = new PatternProviderLogic(getMainNode(), this, slots);
        this.actionSource = IActionSource.ofMachine(this);
        this.behavior = new PatternPushBehavior(this, actionSource);
        this.machineInput =
                new OritechPatternInputStorage(() -> this, getBlockState().getBlock().getName());
        getMainNode().setIdlePowerUsage(AOConfig.upgradeIdlePower());
    }

    // ---- PatternProviderLogicHost ----------------------------------------------------------

    @Override
    public void openMEMenu(Player player) {
        openMenu(player, MenuLocators.forBlockEntity(this));
    }

    @Override
    public PatternProviderLogic getLogic() {
        return logic;
    }

    @Override
    public BlockEntity getBlockEntity() {
        return this;
    }

    /**
     * AE2 needs at least one side to iterate, but the side is only a key: the mixin replaces the
     * adjacent lookup with {@link #directPatternTarget()}. Prefer a face without an in-world grid
     * connection, because AE2 drops sides connected to other pattern providers.
     */
    @Override
    public EnumSet<Direction> getTargets() {
        if (!isNetworkOnline() || getMachineLink() == null) return EnumSet.noneOf(Direction.class);
        Set<Direction> exposed = exposedSides();
        for (var side : Direction.values()) {
            if (!exposed.contains(side)) return EnumSet.of(side);
        }
        return EnumSet.of(Direction.DOWN);
    }

    @Override
    @Nullable
    public PatternProviderTarget directPatternTarget() {
        if (getMachineLink() == null) return null;
        return new PatternProviderTarget() {
            @Override
            public long insert(AEKey what, long amount, Actionable type) {
                return machineInput.insert(what, amount, type, actionSource);
            }

            @Override
            public boolean containsPatternInput(Set<AEKey> patternInputs) {
                for (var stack : machineInput.getAvailableStacks()) {
                    if (patternInputs.contains(stack.getKey().dropSecondary())) return true;
                }
                return false;
            }
        };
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
        super.onMainNodeStateChanged(reason);
        logic.onMainNodeStateChanged();
    }

    // ---- auto return -----------------------------------------------------------------------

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
    protected TickRateModulation onGridTick(IGridNode node, int ticksSinceLastCall) {
        super.onGridTick(node, ticksSinceLastCall);
        return behavior.tick();
    }

    @Override
    protected void onNodeReady() {
        behavior.ensurePatternsInitialised();
    }

    // ---- naming / terminal group -----------------------------------------------------------

    @Nullable
    private BlockState controllerState() {
        var pos = controllerPos();
        return pos == null || level == null ? null : level.getBlockState(pos);
    }

    @Override
    public Component getName() {
        var customName = behavior.getCustomName();
        if (customName != null) return customName;
        var pos = controllerPos();
        if (pos != null && level != null) {
            if (level.getBlockEntity(pos) instanceof Nameable nameable) return nameable.getName();
            return level.getBlockState(pos).getBlock().getName();
        }
        return getBlockState().getBlock().getName();
    }

    @Override
    @Nullable
    public Component getCustomName() {
        return behavior.getCustomName();
    }

    public void setCustomName(@Nullable Component name) {
        behavior.setCustomName(name);
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        var controller = controllerState();
        var icon =
                behavior.getCustomName() == null && controller != null
                        ? AEItemKey.of(controller.getBlock())
                        : getTerminalIcon();
        if (icon == null) icon = getTerminalIcon();
        return new PatternContainerGroup(icon, getName(), List.of());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.merge(behavior.getUpdateTag(registries));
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
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        behavior.load(input);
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
