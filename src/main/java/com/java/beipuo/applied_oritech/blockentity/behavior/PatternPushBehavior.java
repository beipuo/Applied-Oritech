package com.java.beipuo.applied_oritech.blockentity.behavior;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.helpers.patternprovider.PatternProviderLogic;

import com.java.beipuo.applied_oritech.AOConfig;
import com.java.beipuo.applied_oritech.machine.OritechMachineLink;
import com.java.beipuo.applied_oritech.machine.OritechOutputTransfer;

/**
 * Host-agnostic part of the ME pattern provider upgrade: initialises patterns, sweeps machine
 * outputs into the provider's return inventory, and persists the auto-return toggle and custom
 * name. NBT keys match the original addon.
 */
public final class PatternPushBehavior {
    private final PatternBehaviorHost host;
    private final IActionSource actionSource;
    private boolean autoReturn = AOConfig.autoReturnOutputsByDefault();
    private boolean patternsInitialised;
    @Nullable private Component customName;

    public PatternPushBehavior(PatternBehaviorHost host, IActionSource actionSource) {
        this.host = host;
        this.actionSource = actionSource;
    }

    private PatternProviderLogic logic() {
        return host.getLogic();
    }

    public boolean isAutoReturn() {
        return autoReturn;
    }

    public boolean toggleAutoReturn() {
        autoReturn = !autoReturn;
        host.getBlockEntity().setChanged();
        return autoReturn;
    }

    @Nullable
    public Component getCustomName() {
        return customName;
    }

    public void setCustomName(@Nullable Component name) {
        customName = name;
        var be = host.getBlockEntity();
        be.setChanged();
        var level = be.getLevel();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(
                    be.getBlockPos(), be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Decodes the stored patterns once. AE2's own block does this in {@code onReady()}; hosts call
     * this from their equivalent hook (first block tick for addons, node creation for cores) and the
     * grid tick calls it again as a safety net. Cheap after the first call.
     */
    public void ensurePatternsInitialised() {
        if (patternsInitialised) return;
        patternsInitialised = true;
        logic().updatePatterns();
    }

    /**
     * Output sweep, run from the host's AE2 grid ticker.
     *
     * @return {@code IDLE} when auto return is off, offline or unattached; {@code FASTER} when
     *         something moved; {@code SLOWER} otherwise
     */
    public TickRateModulation tick() {
        ensurePatternsInitialised();

        if (!autoReturn || !host.isNetworkOnline()) return TickRateModulation.IDLE;

        var link = host.getMachineLink();
        if (link == null) return TickRateModulation.IDLE;
        return returnOutputs(link) ? TickRateModulation.FASTER : TickRateModulation.SLOWER;
    }

    private boolean returnOutputs(OritechMachineLink link) {
        var returns = logic().getReturnInv();
        return OritechOutputTransfer.sweep(
                link,
                (key, amount, mode) -> returns.insert(key, amount, mode, actionSource),
                () -> host.hasMachineEnergy(AOConfig.rfPerTransfer()),
                () -> host.spendMachineEnergy(AOConfig.rfPerTransfer()));
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        writeCustomName(tag, registries);
        return tag;
    }

    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readCustomName(tag, registries);
    }

    private void writeCustomName(CompoundTag tag, HolderLookup.Provider registries) {
        if (customName != null) {
            tag.putString("CustomName", Component.Serializer.toJson(customName, registries));
        }
    }

    private void readCustomName(CompoundTag tag, HolderLookup.Provider registries) {
        customName =
                tag.contains("CustomName")
                        ? Component.Serializer.fromJson(tag.getString("CustomName"), registries)
                        : null;
    }

    public void save(CompoundTag nbt, HolderLookup.Provider registries) {
        logic().writeToNBT(nbt, registries);
        nbt.putBoolean("auto_return", autoReturn);
        writeCustomName(nbt, registries);
    }

    public void load(CompoundTag nbt, HolderLookup.Provider registries) {
        logic().readFromNBT(nbt, registries);
        autoReturn =
                nbt.contains("auto_return")
                        ? nbt.getBoolean("auto_return")
                        : AOConfig.autoReturnOutputsByDefault();
        readCustomName(nbt, registries);
    }

    public void addDrops(List<ItemStack> drops) {
        logic().addDrops(drops);
    }

    public void clearContent() {
        logic().clearContent();
    }
}
